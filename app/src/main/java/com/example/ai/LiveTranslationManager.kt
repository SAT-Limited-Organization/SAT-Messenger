package com.example.ai

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.LiveSession
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.liveGenerationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface LiveTranslationVoiceState {
    data object Idle : LiveTranslationVoiceState
    data object Connecting : LiveTranslationVoiceState
    data class Listening(val languageA: String, val languageB: String) : LiveTranslationVoiceState
    data class Error(val message: String) : LiveTranslationVoiceState
}

@OptIn(PublicPreviewAPI::class)
open class LiveTranslationManager {

    private val closeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow<LiveTranslationVoiceState>(LiveTranslationVoiceState.Idle)
    val state: StateFlow<LiveTranslationVoiceState> = _state.asStateFlow()

    private var activeSession: LiveSession? = null

    open suspend fun startSession(languageA: String, languageB: String) {
        closeActiveSessionSuspend()
        _state.value = LiveTranslationVoiceState.Connecting
        try {
            val systemInstruction = content {
                text(
                    "You are a real-time bidirectional voice interpreter inside SAT Messenger. " +
                        "Whenever someone speaks in $languageA, immediately speak ONLY the natural translation in $languageB. " +
                        "Whenever someone speaks in $languageB, immediately speak ONLY the natural translation in $languageA. " +
                        "Keep tone faithful, concise, and do not add commentary or answer questions."
                )
            }
            val model = Firebase.ai(backend = GenerativeBackend.googleAI()).liveModel(
                modelName = LIVE_MODEL_NAME,
                generationConfig = liveGenerationConfig {
                    responseModality = ResponseModality.AUDIO
                    speechConfig = SpeechConfig(voice = Voice("FENRIR"))
                },
                systemInstruction = systemInstruction
            )
            val session = model.connect()
            activeSession = session
            _state.value = LiveTranslationVoiceState.Listening(languageA, languageB)
            session.startAudioConversation()
        } catch (e: SecurityException) {
            Log.w(TAG, "Microphone permission missing for live voice translation", e)
            closeActiveSessionQuietly()
            _state.value = LiveTranslationVoiceState.Error(
                "Microphone permission is required for live voice translation."
            )
        } catch (e: CancellationException) {
            closeActiveSessionQuietly()
            _state.value = LiveTranslationVoiceState.Idle
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Live translation voice session failed", e)
            closeActiveSessionQuietly()
            val message = e.localizedMessage?.takeIf { it.isNotBlank() }
                ?: "Unable to start live voice interpreter. Check microphone and connection."
            _state.value = LiveTranslationVoiceState.Error(message)
        }
    }

    open fun stopSession() {
        closeActiveSessionQuietly()
        _state.value = LiveTranslationVoiceState.Idle
    }

    private suspend fun closeActiveSessionSuspend() {
        val session = activeSession
        activeSession = null
        if (session != null) {
            runCatching { session.stopAudioConversation() }
            runCatching { session.close() }
        }
    }

    private fun closeActiveSessionQuietly() {
        val session = activeSession
        activeSession = null
        if (session != null) {
            runCatching { session.stopAudioConversation() }
            closeScope.launch {
                runCatching { session.close() }
            }
        }
    }

    private companion object {
        const val TAG = "LiveTranslationManager"
        const val LIVE_MODEL_NAME = "gemini-2.5-flash-native-audio-preview-12-2025"
    }
}
