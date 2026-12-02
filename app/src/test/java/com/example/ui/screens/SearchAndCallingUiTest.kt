package com.example.ui.screens

import android.Manifest
import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.calling.CallMediaState
import com.example.data.model.CallSession
import com.example.data.model.CallStatus
import com.example.data.model.CallType
import com.example.data.model.Chat
import com.example.data.model.Message
import com.example.data.model.UserProfile
import com.example.ui.screens.calls.ActiveCallScreen
import com.example.ui.screens.calls.CallsHistoryScreen
import com.example.ui.screens.calls.IncomingCallOverlay
import com.example.ui.screens.chat.ChatScreen
import com.example.ui.screens.chats.ChatListScreen
import com.example.ui.theme.SATMessengerTheme
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.util.Date

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h1200dp")
class SearchAndCallingUiTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(
                context,
                FirebaseOptions.Builder()
                    .setApplicationId("1:815554441605:android:test")
                    .setApiKey("AIzaSyTestKeyForUnitTestsOnly")
                    .setProjectId("sat-limited")
                    .build()
            )
        }
        val app = context.applicationContext as Application
        Shadows.shadowOf(app).grantPermissions(
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.CAMERA
        )
    }

    @Test
    fun chatScreen_keywordSearchFiltersNavigatesAndSkipsDeletedMessages() {
        val chat = Chat(
            id = "chat_search_1",
            type = "direct",
            memberIds = listOf("u1", "u2"),
            participantNames = mapOf("u1" to "Alice", "u2" to "Bob")
        )
        val users = listOf(
            UserProfile(userId = "u1", displayName = "Alice"),
            UserProfile(userId = "u2", displayName = "Bob")
        )
        val messages = listOf(
            Message(
                id = "m1",
                chatId = "chat_search_1",
                senderId = "u2",
                senderName = "Bob",
                text = "Checking orbital telemetry window"
            ),
            Message(
                id = "m2",
                chatId = "chat_search_1",
                senderId = "u1",
                senderName = "Alice",
                text = "Lunch at noon"
            ),
            Message(
                id = "m3",
                chatId = "chat_search_1",
                senderId = "u2",
                senderName = "Bob",
                text = "Attached updated orbital flight checklist"
            ),
            Message(
                id = "m4",
                chatId = "chat_search_1",
                senderId = "u1",
                senderName = "Alice",
                text = "Deleted orbital secret",
                deleted = true
            )
        )

        composeRule.setContent {
            SATMessengerTheme {
                ChatScreen(
                    chat = chat,
                    currentUserId = "u1",
                    messages = messages,
                    registeredUsers = users,
                    replyingTo = null,
                    onBack = {},
                    onSendMessage = { _, _, _ -> },
                    onSwitchUser = {},
                    onSetReplyingTo = {},
                    onDeleteMessage = {},
                    onBlockUser = { _, _ -> },
                    onReportUser = { _, _ -> }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("chat_search_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("chat_message_search_input")
            .assertIsDisplayed()
            .performTextInput("orbital")
        composeRule.waitForIdle()

        // m1 and m3 match; deleted m4 is excluded; newest match (m3 -> 2/2) is focused first
        composeRule.onNodeWithTag("chat_search_match_count").assertTextEquals("2/2")
        composeRule.onNodeWithTag("chat_bubble_m1").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_bubble_m3").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("chat_bubble_m2").fetchSemanticsNodes().size)

        composeRule.onNodeWithTag("chat_search_prev_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chat_search_match_count").assertTextEquals("1/2")

        composeRule.onNodeWithTag("chat_search_next_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chat_search_match_count").assertTextEquals("2/2")

        composeRule.onNodeWithTag("chat_search_clear_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chat_message_search_input").performTextInput("zzzz_nomatch")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chat_search_empty_state").assertIsDisplayed()

        composeRule.onNodeWithTag("chat_search_close_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chat_bubble_m2").assertIsDisplayed()
    }

    @Test
    fun chatScreen_voiceAndVideoCallButtonsTriggerCallbacks() {
        var voiceCalled = false
        var videoCalled = false

        val chat = Chat(
            id = "chat_call_1",
            type = "direct",
            memberIds = listOf("u1", "u2"),
            participantNames = mapOf("u1" to "Alice", "u2" to "Bob")
        )
        val users = listOf(
            UserProfile(userId = "u1", displayName = "Alice"),
            UserProfile(userId = "u2", displayName = "Bob")
        )

        composeRule.setContent {
            SATMessengerTheme {
                ChatScreen(
                    chat = chat,
                    currentUserId = "u1",
                    messages = emptyList(),
                    registeredUsers = users,
                    replyingTo = null,
                    onBack = {},
                    onSendMessage = { _, _, _ -> },
                    onSwitchUser = {},
                    onSetReplyingTo = {},
                    onDeleteMessage = {},
                    onBlockUser = { _, _ -> },
                    onReportUser = { _, _ -> },
                    onStartVoiceCall = { voiceCalled = true },
                    onStartVideoCall = { videoCalled = true }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("chat_voice_call_button").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("chat_video_call_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        assertTrue(voiceCalled)
        assertTrue(videoCalled)
    }

    @Test
    fun incomingCallOverlay_rendersAndHandlesAcceptAndDecline() {
        var accepted = false
        var declined = false

        val incoming = CallSession(
            id = "call_in_1",
            callerId = "u2",
            callerName = "Elena Vance",
            calleeId = "u1",
            calleeName = "Alice",
            participantIds = listOf("u2", "u1"),
            callType = CallType.VIDEO.raw,
            status = CallStatus.RINGING.raw
        )

        composeRule.setContent {
            SATMessengerTheme {
                IncomingCallOverlay(
                    call = incoming,
                    currentUserId = "u1",
                    onAccept = { accepted = true },
                    onDecline = { declined = true }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("incoming_call_overlay").assertIsDisplayed()
        composeRule.onNodeWithTag("incoming_call_peer_name").assertTextEquals("Elena Vance")
        composeRule.onNodeWithTag("incoming_call_accept_button").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("incoming_call_decline_button").assertIsDisplayed().performClick()

        assertTrue(accepted)
        assertTrue(declined)
    }

    @Test
    fun activeCallScreen_controlsAndSafelyRendersWithoutNativeWebRtc() {
        var muteClicks = 0
        var speakerClicks = 0
        var cameraClicks = 0
        var flipClicks = 0
        var endClicks = 0

        val active = CallSession(
            id = "call_act_1",
            callerId = "u1",
            callerName = "Alice",
            calleeId = "u2",
            calleeName = "Marcus Reid",
            participantIds = listOf("u1", "u2"),
            callType = CallType.VIDEO.raw,
            status = CallStatus.ACTIVE.raw,
            answeredAt = Timestamp(Date())
        )

        composeRule.setContent {
            SATMessengerTheme {
                ActiveCallScreen(
                    call = active,
                    currentUserId = "u1",
                    mediaState = CallMediaState(
                        isWebRtcAvailable = false,
                        isMuted = false,
                        isSpeakerOn = true,
                        isCameraEnabled = true,
                        isFrontCamera = true,
                        connectionStateLabel = "Connected"
                    ),
                    eglContext = null,
                    onAttachLocalRenderer = {},
                    onAttachRemoteRenderer = {},
                    onToggleMute = { muteClicks++ },
                    onToggleSpeaker = { speakerClicks++ },
                    onToggleCamera = { cameraClicks++ },
                    onFlipCamera = { flipClicks++ },
                    onEndCall = { endClicks++ }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("active_call_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("active_call_peer_name").assertTextEquals("Marcus Reid")
        composeRule.onNodeWithTag("active_call_status").assertTextEquals("Connected")
        composeRule.onNodeWithTag("active_call_timer").assertIsDisplayed()

        composeRule.onNodeWithTag("call_mute_button").performClick()
        composeRule.onNodeWithTag("call_speaker_button").performClick()
        composeRule.onNodeWithTag("call_camera_toggle_button").performClick()
        composeRule.onNodeWithTag("call_flip_camera_button").performClick()
        composeRule.onNodeWithTag("call_end_button").performClick()

        assertEquals(1, muteClicks)
        assertEquals(1, speakerClicks)
        assertEquals(1, cameraClicks)
        assertEquals(1, flipClicks)
        assertEquals(1, endClicks)
    }

    @Test
    fun callsHistoryScreen_filtersRedialsAndDeletes() {
        var voiceRedialTarget: String? = null
        var videoRedialTarget: String? = null
        var deletedId: String? = null

        val users = listOf(
            UserProfile(userId = "u1", displayName = "Alice"),
            UserProfile(userId = "u2", displayName = "Bob"),
            UserProfile(userId = "u3", displayName = "Clara")
        )
        val calls = listOf(
            CallSession(
                id = "c1",
                callerId = "u2",
                callerName = "Bob",
                calleeId = "u1",
                calleeName = "Alice",
                participantIds = listOf("u2", "u1"),
                callType = CallType.AUDIO.raw,
                status = CallStatus.MISSED.raw,
                durationSeconds = 0
            ),
            CallSession(
                id = "c2",
                callerId = "u1",
                callerName = "Alice",
                calleeId = "u3",
                calleeName = "Clara",
                participantIds = listOf("u1", "u3"),
                callType = CallType.VIDEO.raw,
                status = CallStatus.ENDED.raw,
                durationSeconds = 95
            )
        )

        composeRule.setContent {
            SATMessengerTheme {
                CallsHistoryScreen(
                    currentUserId = "u1",
                    calls = calls,
                    directoryUsers = users,
                    onStartVoiceCall = { voiceRedialTarget = it.userId },
                    onStartVideoCall = { videoRedialTarget = it.userId },
                    onDeleteCallLog = { deletedId = it }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("call_history_item_c1").assertIsDisplayed()
        composeRule.onNodeWithTag("call_history_item_c2").assertIsDisplayed()

        composeRule.onNodeWithTag("calls_filter_missed").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("call_history_item_c1").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("call_history_item_c2").fetchSemanticsNodes().size)

        composeRule.onNodeWithTag("call_history_voice_button_c1").performClick()
        assertEquals("u2", voiceRedialTarget)

        composeRule.onNodeWithTag("calls_filter_video").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("call_history_item_c2").assertIsDisplayed()
        composeRule.onNodeWithTag("call_history_video_button_c2").performClick()
        assertEquals("u3", videoRedialTarget)

        composeRule.onNodeWithTag("call_history_delete_button_c2").performClick()
        assertEquals("c2", deletedId)
    }

    @Test
    fun chatListScreen_switchesToCallsTab() {
        val sampleCall = CallSession(
            id = "c_tab_1",
            callerId = "u2",
            callerName = "Dana",
            calleeId = "u1",
            calleeName = "Alice",
            participantIds = listOf("u2", "u1"),
            callType = CallType.AUDIO.raw,
            status = CallStatus.ENDED.raw,
            durationSeconds = 42
        )

        composeRule.setContent {
            SATMessengerTheme {
                ChatListScreen(
                    currentUserId = "u1",
                    userProfile = UserProfile(userId = "u1", displayName = "Alice"),
                    chats = emptyList(),
                    directoryUsers = emptyList(),
                    statuses = emptyList(),
                    channels = emptyList(),
                    communities = emptyList(),
                    onChatClick = {},
                    onProfileClick = {},
                    onNewChatClick = {},
                    onManualClick = {},
                    onPostStatus = { _, _, _ -> },
                    onDeleteStatus = {},
                    onMarkStatusViewed = {},
                    onReplyToStatus = { _, _ -> },
                    onToggleFollowChannel = {},
                    onCreateChannel = { _, _, _, _, _, _, _ -> },
                    onOpenChannel = {},
                    onCreateCommunity = { _, _, _ -> },
                    onJoinCommunity = {},
                    onOpenUserSearch = {},
                    onDirectMessageUser = {},
                    calls = listOf(sampleCall)
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("tab_calls").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("call_history_item_c_tab_1").assertIsDisplayed()
        composeRule.onNodeWithText("Dana").assertIsDisplayed()
    }

    @Test
    fun manifest_declaresCallingPermissionsWithoutBroadStorage() {
        @Suppress("DEPRECATION")
        val pkgInfo = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS
        )
        val requested = pkgInfo.requestedPermissions?.toSet() ?: emptySet()

        assertTrue(requested.contains(Manifest.permission.CAMERA))
        assertTrue(requested.contains(Manifest.permission.RECORD_AUDIO))
        assertTrue(requested.contains(Manifest.permission.MODIFY_AUDIO_SETTINGS))
        assertFalse(requested.contains("android.permission.READ_EXTERNAL_STORAGE"))
        assertFalse(requested.contains("android.permission.READ_MEDIA_IMAGES"))
    }
}
