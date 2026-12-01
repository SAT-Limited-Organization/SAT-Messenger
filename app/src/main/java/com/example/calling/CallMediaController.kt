package com.example.calling

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.Ringtone
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.os.Build
import android.util.Log
import com.example.data.model.CallCandidate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.Camera2Enumerator
import org.webrtc.CameraVideoCapturer
import org.webrtc.DataChannel
import org.webrtc.DefaultVideoDecoderFactory
import org.webrtc.DefaultVideoEncoderFactory
import org.webrtc.EglBase
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpReceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.SurfaceTextureHelper
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoSource
import org.webrtc.VideoTrack

data class CallMediaState(
    val isWebRtcAvailable: Boolean = false,
    val isMuted: Boolean = false,
    val isSpeakerOn: Boolean = false,
    val isCameraEnabled: Boolean = false,
    val isFrontCamera: Boolean = true,
    val hasRemoteVideo: Boolean = false,
    val connectionStateLabel: String = "Initializing"
)

/**
 * Coordinates WebRTC peer-to-peer audio/video streams, Android audio routing,
 * camera switching, and incoming/outgoing ringtones. All native WebRTC calls
 * are safely guarded against UnsatisfiedLinkError for JVM/Robolectric tests.
 */
class CallMediaController(context: Context) {

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private val _mediaState = MutableStateFlow(CallMediaState())
    val mediaState: StateFlow<CallMediaState> = _mediaState.asStateFlow()

    private var eglBase: EglBase? = null
    private var peerConnectionFactory: PeerConnectionFactory? = null
    private var peerConnection: PeerConnection? = null
    private var audioSource: AudioSource? = null
    private var localAudioTrack: AudioTrack? = null
    private var videoSource: VideoSource? = null
    private var localVideoTrack: VideoTrack? = null
    private var remoteVideoTrack: VideoTrack? = null
    private var videoCapturer: CameraVideoCapturer? = null
    private var surfaceTextureHelper: SurfaceTextureHelper? = null

    private var localRenderer: SurfaceViewRenderer? = null
    private var remoteRenderer: SurfaceViewRenderer? = null

    private var previousAudioMode: Int? = null
    private var previousMicMute: Boolean? = null
    private var incomingRingtone: Ringtone? = null
    private var ringbackToneGenerator: ToneGenerator? = null

    private val appliedRemoteCandidateIds = mutableSetOf<String>()
    private val pendingRemoteCandidates = mutableListOf<IceCandidate>()
    private var remoteDescriptionSet = false
    private var activeCallId: String? = null

    fun getEglContext(): EglBase.Context? = runCatching { ensureEglBase()?.eglBaseContext }.getOrNull()

    private fun ensureEglBase(): EglBase? {
        if (eglBase != null) return eglBase
        return try {
            EglBase.create().also { eglBase = it }
        } catch (t: Throwable) {
            Log.w(TAG, "EglBase unavailable: ${t.message}")
            null
        }
    }

    private fun ensureFactory(): PeerConnectionFactory? {
        if (peerConnectionFactory != null) return peerConnectionFactory
        return try {
            val egl = ensureEglBase() ?: return null
            PeerConnectionFactory.initialize(
                PeerConnectionFactory.InitializationOptions.builder(appContext)
                    .createInitializationOptions()
            )
            val encoderFactory = DefaultVideoEncoderFactory(egl.eglBaseContext, true, true)
            val decoderFactory = DefaultVideoDecoderFactory(egl.eglBaseContext)
            PeerConnectionFactory.builder()
                .setVideoEncoderFactory(encoderFactory)
                .setVideoDecoderFactory(decoderFactory)
                .createPeerConnectionFactory()
                .also {
                    peerConnectionFactory = it
                    _mediaState.value = _mediaState.value.copy(isWebRtcAvailable = true)
                }
        } catch (t: Throwable) {
            Log.w(TAG, "WebRTC native runtime unavailable: ${t.message}")
            _mediaState.value = _mediaState.value.copy(isWebRtcAvailable = false)
            null
        }
    }

    fun startIncomingRingtone() {
        stopRingtones()
        runCatching {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            val ringtone = RingtoneManager.getRingtone(appContext, uri)
            if (ringtone != null) {
                ringtone.audioAttributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    ringtone.isLooping = true
                }
                ringtone.play()
                incomingRingtone = ringtone
            }
        }
    }

    fun startOutgoingRingback() {
        stopRingtones()
        runCatching {
            val gen = ToneGenerator(AudioManager.STREAM_VOICE_CALL, 45)
            gen.startTone(ToneGenerator.TONE_SUP_RINGTONE)
            ringbackToneGenerator = gen
        }
    }

    fun stopRingtones() {
        runCatching {
            incomingRingtone?.stop()
        }
        incomingRingtone = null
        runCatching {
            ringbackToneGenerator?.stopTone()
            ringbackToneGenerator?.release()
        }
        ringbackToneGenerator = null
    }

    fun prepareCallMedia(
        callId: String,
        isVideoCall: Boolean,
        hasMicPermission: Boolean,
        hasCameraPermission: Boolean,
        onIceCandidate: (sdpMid: String, sdpMLineIndex: Int, candidate: String) -> Unit
    ) {
        if (activeCallId == callId && peerConnection != null) return
        releaseSessionOnly()
        activeCallId = callId
        appliedRemoteCandidateIds.clear()
        pendingRemoteCandidates.clear()
        remoteDescriptionSet = false

        configureAudioRouting(speakerOn = isVideoCall, isMuted = false)
        _mediaState.value = CallMediaState(
            isWebRtcAvailable = false,
            isMuted = false,
            isSpeakerOn = isVideoCall,
            isCameraEnabled = isVideoCall && hasCameraPermission,
            isFrontCamera = true,
            hasRemoteVideo = false,
            connectionStateLabel = "Connecting..."
        )

        val factory = ensureFactory() ?: return
        val egl = ensureEglBase() ?: return

        try {
            val iceServers = listOf(
                PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer(),
                PeerConnection.IceServer.builder("stun:stun1.l.google.com:19302").createIceServer()
            )
            val rtcConfig = PeerConnection.RTCConfiguration(iceServers).apply {
                sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            }
            val pc = factory.createPeerConnection(rtcConfig, object : PeerConnection.Observer {
                override fun onSignalingChange(state: PeerConnection.SignalingState?) {}

                override fun onIceConnectionChange(state: PeerConnection.IceConnectionState?) {
                    val label = when (state) {
                        PeerConnection.IceConnectionState.CONNECTED,
                        PeerConnection.IceConnectionState.COMPLETED -> "Connected"
                        PeerConnection.IceConnectionState.CHECKING -> "Connecting..."
                        PeerConnection.IceConnectionState.DISCONNECTED -> "Reconnecting..."
                        PeerConnection.IceConnectionState.FAILED -> "Connection lost"
                        PeerConnection.IceConnectionState.CLOSED -> "Ended"
                        else -> _mediaState.value.connectionStateLabel
                    }
                    _mediaState.value = _mediaState.value.copy(connectionStateLabel = label)
                }

                override fun onIceConnectionReceivingChange(receiving: Boolean) {}
                override fun onIceGatheringChange(state: PeerConnection.IceGatheringState?) {}

                override fun onIceCandidate(candidate: IceCandidate?) {
                    if (candidate != null) {
                        onIceCandidate(
                            candidate.sdpMid ?: "0",
                            candidate.sdpMLineIndex,
                            candidate.sdp
                        )
                    }
                }

                override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>?) {}

                override fun onAddStream(stream: MediaStream?) {
                    val track = stream?.videoTracks?.firstOrNull()
                    if (track != null) {
                        remoteVideoTrack = track
                        remoteRenderer?.let { renderer -> runCatching { track.addSink(renderer) } }
                        _mediaState.value = _mediaState.value.copy(hasRemoteVideo = true)
                    }
                }

                override fun onRemoveStream(stream: MediaStream?) {}
                override fun onDataChannel(channel: DataChannel?) {}
                override fun onRenegotiationNeeded() {}

                override fun onAddTrack(receiver: RtpReceiver?, streams: Array<out MediaStream>?) {
                    val track = receiver?.track()
                    if (track is VideoTrack) {
                        remoteVideoTrack = track
                        remoteRenderer?.let { renderer -> runCatching { track.addSink(renderer) } }
                        _mediaState.value = _mediaState.value.copy(hasRemoteVideo = true)
                    }
                }
            }) ?: return

            peerConnection = pc

            if (hasMicPermission) {
                val aSource = factory.createAudioSource(MediaConstraints())
                val aTrack = factory.createAudioTrack("SAT_AUDIO_$callId", aSource).apply {
                    setEnabled(true)
                }
                audioSource = aSource
                localAudioTrack = aTrack
                pc.addTrack(aTrack, listOf("SAT_STREAM_$callId"))
            }

            if (isVideoCall && hasCameraPermission) {
                setupLocalVideoCapture(callId, factory, egl, pc)
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Failed preparing WebRTC peer connection: ${t.message}")
        }
    }

    private fun setupLocalVideoCapture(
        callId: String,
        factory: PeerConnectionFactory,
        egl: EglBase,
        pc: PeerConnection
    ) {
        try {
            val enumerator = Camera2Enumerator(appContext)
            val deviceNames = enumerator.deviceNames
            val chosenName = deviceNames.firstOrNull { enumerator.isFrontFacing(it) }
                ?: deviceNames.firstOrNull()
                ?: return

            val capturer = enumerator.createCapturer(chosenName, null) ?: return
            val textureHelper = SurfaceTextureHelper.create("SatCaptureThread", egl.eglBaseContext)
            val vSource = factory.createVideoSource(capturer.isScreencast)
            capturer.initialize(textureHelper, appContext, vSource.capturerObserver)
            capturer.startCapture(720, 1280, 24)

            val vTrack = factory.createVideoTrack("SAT_VIDEO_$callId", vSource).apply {
                setEnabled(true)
            }
            videoCapturer = capturer
            surfaceTextureHelper = textureHelper
            videoSource = vSource
            localVideoTrack = vTrack
            pc.addTrack(vTrack, listOf("SAT_STREAM_$callId"))
            localRenderer?.let { renderer -> runCatching { vTrack.addSink(renderer) } }
        } catch (t: Throwable) {
            Log.w(TAG, "Camera capture unavailable: ${t.message}")
        }
    }

    fun attachLocalRenderer(renderer: SurfaceViewRenderer?) {
        if (localRenderer === renderer) return
        localRenderer?.let { prev ->
            runCatching { localVideoTrack?.removeSink(prev) }
        }
        localRenderer = renderer
        val track = localVideoTrack
        if (renderer != null && track != null) {
            runCatching { track.addSink(renderer) }
        }
    }

    fun attachRemoteRenderer(renderer: SurfaceViewRenderer?) {
        if (remoteRenderer === renderer) return
        remoteRenderer?.let { prev ->
            runCatching { remoteVideoTrack?.removeSink(prev) }
        }
        remoteRenderer = renderer
        val track = remoteVideoTrack
        if (renderer != null && track != null) {
            runCatching { track.addSink(renderer) }
        }
    }

    fun createOffer(onOfferReady: (String) -> Unit) {
        val pc = peerConnection ?: return
        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", "true"))
        }
        pc.createOffer(object : SimpleSdpObserver() {
            override fun onCreateSuccess(sdp: SessionDescription?) {
                if (sdp != null) {
                    pc.setLocalDescription(SimpleSdpObserver(), sdp)
                    onOfferReady(sdp.description)
                }
            }
        }, constraints)
    }

    fun setRemoteOfferAndCreateAnswer(
        offerSdp: String,
        onAnswerReady: (String) -> Unit
    ) {
        val pc = peerConnection ?: return
        val offerDesc = SessionDescription(SessionDescription.Type.OFFER, offerSdp)
        pc.setRemoteDescription(object : SimpleSdpObserver() {
            override fun onSetSuccess() {
                remoteDescriptionSet = true
                flushPendingCandidates(pc)
                val constraints = MediaConstraints().apply {
                    mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
                    mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", "true"))
                }
                pc.createAnswer(object : SimpleSdpObserver() {
                    override fun onCreateSuccess(answer: SessionDescription?) {
                        if (answer != null) {
                            pc.setLocalDescription(SimpleSdpObserver(), answer)
                            onAnswerReady(answer.description)
                        }
                    }
                }, constraints)
            }
        }, offerDesc)
    }

    fun setRemoteAnswer(answerSdp: String) {
        val pc = peerConnection ?: return
        if (remoteDescriptionSet) return
        val answerDesc = SessionDescription(SessionDescription.Type.ANSWER, answerSdp)
        pc.setRemoteDescription(object : SimpleSdpObserver() {
            override fun onSetSuccess() {
                remoteDescriptionSet = true
                flushPendingCandidates(pc)
            }
        }, answerDesc)
    }

    fun applyRemoteCandidates(candidates: List<CallCandidate>, currentUserId: String) {
        val pc = peerConnection
        candidates.forEach { item ->
            if (item.senderId != currentUserId &&
                item.candidate.isNotBlank() &&
                appliedRemoteCandidateIds.add(item.id)
            ) {
                val ice = IceCandidate(item.sdpMid, item.sdpMLineIndex, item.candidate)
                if (pc != null && remoteDescriptionSet) {
                    runCatching { pc.addIceCandidate(ice) }
                } else {
                    pendingRemoteCandidates.add(ice)
                }
            }
        }
    }

    private fun flushPendingCandidates(pc: PeerConnection) {
        if (pendingRemoteCandidates.isEmpty()) return
        val copy = pendingRemoteCandidates.toList()
        pendingRemoteCandidates.clear()
        copy.forEach { ice -> runCatching { pc.addIceCandidate(ice) } }
    }

    fun setMuted(muted: Boolean) {
        runCatching { localAudioTrack?.setEnabled(!muted) }
        runCatching { audioManager?.isMicrophoneMute = muted }
        _mediaState.value = _mediaState.value.copy(isMuted = muted)
    }

    fun setSpeakerEnabled(enabled: Boolean) {
        configureAudioRouting(speakerOn = enabled, isMuted = _mediaState.value.isMuted)
        _mediaState.value = _mediaState.value.copy(isSpeakerOn = enabled)
    }

    fun setCameraEnabled(enabled: Boolean) {
        runCatching { localVideoTrack?.setEnabled(enabled) }
        _mediaState.value = _mediaState.value.copy(isCameraEnabled = enabled)
    }

    fun switchCamera() {
        val capturer = videoCapturer ?: return
        runCatching {
            capturer.switchCamera(object : CameraVideoCapturer.CameraSwitchHandler {
                override fun onCameraSwitchDone(isFrontCamera: Boolean) {
                    _mediaState.value = _mediaState.value.copy(isFrontCamera = isFrontCamera)
                    localRenderer?.setMirror(isFrontCamera)
                }

                override fun onCameraSwitchError(errorDescription: String?) {
                    Log.w(TAG, "Switch camera failed: $errorDescription")
                }
            })
        }
    }

    private fun configureAudioRouting(speakerOn: Boolean, isMuted: Boolean) {
        val manager = audioManager ?: return
        runCatching {
            if (previousAudioMode == null) {
                previousAudioMode = manager.mode
            }
            if (previousMicMute == null) {
                previousMicMute = manager.isMicrophoneMute
            }
            manager.mode = AudioManager.MODE_IN_COMMUNICATION
            manager.isMicrophoneMute = isMuted
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val targetType = if (speakerOn) {
                    AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
                } else {
                    AudioDeviceInfo.TYPE_BUILTIN_EARPIECE
                }
                val device = manager.availableCommunicationDevices.firstOrNull { it.type == targetType }
                if (device != null) {
                    manager.setCommunicationDevice(device)
                } else if (!speakerOn) {
                    manager.clearCommunicationDevice()
                }
            } else {
                @Suppress("DEPRECATION")
                manager.isSpeakerphoneOn = speakerOn
            }
        }
    }

    private fun restoreAudioRouting() {
        val manager = audioManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                manager.clearCommunicationDevice()
            } else {
                @Suppress("DEPRECATION")
                manager.isSpeakerphoneOn = false
            }
            previousMicMute?.let { manager.isMicrophoneMute = it }
            previousAudioMode?.let { manager.mode = it }
        }
        previousAudioMode = null
        previousMicMute = null
    }

    fun endMediaSession() {
        stopRingtones()
        releaseSessionOnly()
        restoreAudioRouting()
        _mediaState.value = CallMediaState(isWebRtcAvailable = peerConnectionFactory != null)
    }

    private fun releaseSessionOnly() {
        activeCallId = null
        appliedRemoteCandidateIds.clear()
        pendingRemoteCandidates.clear()
        remoteDescriptionSet = false

        runCatching { localRenderer?.let { localVideoTrack?.removeSink(it) } }
        runCatching { remoteRenderer?.let { remoteVideoTrack?.removeSink(it) } }
        localRenderer = null
        remoteRenderer = null

        runCatching { videoCapturer?.stopCapture() }
        runCatching { videoCapturer?.dispose() }
        videoCapturer = null

        runCatching { surfaceTextureHelper?.dispose() }
        surfaceTextureHelper = null

        runCatching { localVideoTrack?.dispose() }
        localVideoTrack = null
        remoteVideoTrack = null

        runCatching { videoSource?.dispose() }
        videoSource = null

        runCatching { localAudioTrack?.dispose() }
        localAudioTrack = null

        runCatching { audioSource?.dispose() }
        audioSource = null

        runCatching { peerConnection?.close() }
        runCatching { peerConnection?.dispose() }
        peerConnection = null
    }

    fun release() {
        endMediaSession()
        runCatching { peerConnectionFactory?.dispose() }
        peerConnectionFactory = null
        runCatching { eglBase?.release() }
        eglBase = null
    }

    private open class SimpleSdpObserver : SdpObserver {
        override fun onCreateSuccess(sdp: SessionDescription?) {}
        override fun onSetSuccess() {}
        override fun onCreateFailure(error: String?) {
            Log.w(TAG, "SDP create error: $error")
        }

        override fun onSetFailure(error: String?) {
            Log.w(TAG, "SDP set error: $error")
        }
    }

    companion object {
        private const val TAG = "CallMediaController"
    }
}
