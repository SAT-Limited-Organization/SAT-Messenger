package com.example.ui.screens

import android.Manifest
import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.example.calling.CallMediaState
import com.example.data.model.CallSession
import com.example.data.model.CallStatus
import com.example.data.model.CallType
import com.example.data.model.Chat
import com.example.data.model.Community
import com.example.data.model.Message
import com.example.data.model.UserProfile
import com.example.ui.screens.calls.ActiveCallScreen
import com.example.ui.screens.calls.CallsHistoryScreen
import com.example.ui.screens.calls.IncomingCallOverlay
import com.example.ui.screens.chat.ChatDetailsScreen
import com.example.ui.screens.chat.ChatScreen
import com.example.ui.screens.chats.ChatListScreen
import com.example.ui.screens.communities.CommunitiesScreen
import com.example.ui.screens.dialogs.NewChatDialog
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

    @Test
    fun newChatDialog_createsGroupEvenWithZeroSelectedMembers() {
        var createdName: String? = null
        var createdMembers: List<String>? = null

        composeRule.setContent {
            SATMessengerTheme {
                NewChatDialog(
                    users = emptyList(),
                    onDismiss = {},
                    onSelectUser = {},
                    onCreateGroup = { name, members, _ ->
                        createdName = name
                        createdMembers = members
                    }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("New Group").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("group_name_input").performTextInput("Telemetry Command")
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("create_group_button")
            .assertIsDisplayed()
            .assertIsEnabled()
            .performClick()
        composeRule.waitForIdle()

        assertEquals("Telemetry Command", createdName)
        assertEquals(emptyList<String>(), createdMembers)
    }

    @Test
    fun chatScreen_groupChatShowsVoiceVideoButtonsAndLiveJoinBanner() {
        var voiceStarted = false
        var videoStarted = false
        var joinedCallId: String? = null

        val groupChat = Chat(
            id = "grp_call_1",
            type = "group",
            name = "Launch Ops Room",
            memberIds = listOf("u1", "u2", "u3")
        )
        val liveCall = CallSession(
            id = "call_grp_live",
            chatId = "grp_call_1",
            callScope = "group",
            groupTitle = "Launch Ops Room",
            callerId = "u2",
            callerName = "Bob",
            calleeId = "grp_call_1",
            participantIds = listOf("u1", "u2", "u3"),
            activeParticipantIds = listOf("u2", "u3"),
            callType = CallType.VIDEO.raw,
            status = CallStatus.ACTIVE.raw
        )

        composeRule.setContent {
            SATMessengerTheme {
                ChatScreen(
                    chat = groupChat,
                    currentUserId = "u1",
                    messages = emptyList(),
                    registeredUsers = emptyList(),
                    replyingTo = null,
                    onBack = {},
                    onSendMessage = { _, _, _ -> },
                    onSwitchUser = {},
                    onSetReplyingTo = {},
                    onDeleteMessage = {},
                    onBlockUser = { _, _ -> },
                    onReportUser = { _, _ -> },
                    onStartVoiceCall = { voiceStarted = true },
                    onStartVideoCall = { videoStarted = true },
                    activeGroupCall = liveCall,
                    onJoinActiveCall = { joinedCallId = it.id }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("chat_voice_call_button").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("chat_video_call_button").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("chat_active_group_call_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_join_group_call_button").assertIsDisplayed().performClick()

        assertTrue(voiceStarted)
        assertTrue(videoStarted)
        assertEquals("call_grp_live", joinedCallId)
    }

    @Test
    fun communitiesScreen_rendersCommunityCallButtonsAndCreateDialog() {
        var voiceCommId: String? = null
        var videoCommId: String? = null
        var createdCommName: String? = null

        val community = Community(
            id = "comm_test_1",
            name = "SAT Engineering",
            description = "All engineering pods",
            creatorId = "u1",
            adminIds = listOf("u1"),
            memberIds = listOf("u1", "u2"),
            announcementsChatId = "ann_1"
        )

        composeRule.setContent {
            SATMessengerTheme {
                CommunitiesScreen(
                    currentUserId = "u1",
                    communities = listOf(community),
                    allChats = emptyList(),
                    onOpenChat = {},
                    onCreateCommunity = { name, _, _ -> createdCommName = name },
                    onJoinCommunity = {},
                    onStartCommunityVoiceCall = { voiceCommId = it.id },
                    onStartCommunityVideoCall = { videoCommId = it.id },
                    onAddCommunitySubgroup = { _, _ -> }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("community_voice_call_comm_test_1").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("community_video_call_comm_test_1").assertIsDisplayed().performClick()
        assertEquals("comm_test_1", voiceCommId)
        assertEquals("comm_test_1", videoCommId)

        composeRule.onNodeWithTag("create_community_fab").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("create_community_name_input").performTextInput("Orbital Security")
        composeRule.onNodeWithTag("create_community_submit_button").assertIsEnabled().performClick()
        composeRule.waitForIdle()

        assertEquals("Orbital Security", createdCommName)
    }

    @Test
    fun incomingCallOverlay_groupAndCommunityCallDisplaysTitle() {
        val incomingGroupCall = CallSession(
            id = "call_in_comm",
            callScope = "community",
            groupTitle = "SAT Global Hub",
            communityId = "comm_1",
            callerId = "u2",
            callerName = "Elena Vance",
            calleeId = "comm_1",
            participantIds = listOf("u1", "u2", "u3"),
            activeParticipantIds = listOf("u2"),
            callType = CallType.AUDIO.raw,
            status = CallStatus.RINGING.raw
        )
        assertTrue(incomingGroupCall.shouldRingFor("u1"))
        assertFalse(incomingGroupCall.shouldRingFor("u2"))
        assertEquals("SAT Global Hub", incomingGroupCall.displayTitle("u1"))

        composeRule.setContent {
            SATMessengerTheme {
                IncomingCallOverlay(
                    call = incomingGroupCall,
                    currentUserId = "u1",
                    onAccept = {},
                    onDecline = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("incoming_call_peer_name").assertTextEquals("SAT Global Hub")
    }

    @Test
    fun callsHistoryScreen_groupAndCommunityRedialWorks() {
        var redialedSessionId: String? = null
        var redialIsVideo: Boolean? = null

        val historyCall = CallSession(
            id = "call_hist_comm",
            callScope = "community",
            groupTitle = "SAT Global Hub",
            communityId = "comm_1",
            callerId = "u2",
            callerName = "Elena Vance",
            calleeId = "comm_1",
            participantIds = listOf("u1", "u2", "u3"),
            activeParticipantIds = listOf("u2"),
            callType = CallType.AUDIO.raw,
            status = CallStatus.ENDED.raw,
            durationSeconds = 65
        )
        composeRule.setContent {
            SATMessengerTheme {
                CallsHistoryScreen(
                    currentUserId = "u1",
                    calls = listOf(historyCall),
                    directoryUsers = emptyList(),
                    onStartVoiceCall = {},
                    onStartVideoCall = {},
                    onRedialGroupOrCommunityCall = { session, isVid ->
                        redialedSessionId = session.id
                        redialIsVideo = isVid
                    }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("call_history_item_call_hist_comm").assertIsDisplayed()
        composeRule.onNodeWithTag("call_history_video_button_call_hist_comm").performClick()

        assertEquals("call_hist_comm", redialedSessionId)
        assertEquals(true, redialIsVideo)
    }

    @Test
    fun chatListScreen_displaysStackedAiAndPlusFabsAndAskAiSearchBar() {
        var aiClicked = false
        var newChatClicked = false

        composeRule.setContent {
            SATMessengerTheme {
                ChatListScreen(
                    currentUserId = "u1",
                    userProfile = UserProfile(userId = "u1", displayName = "Simba", email = "simba@sat.com"),
                    chats = emptyList(),
                    directoryUsers = emptyList(),
                    statuses = emptyList(),
                    channels = emptyList(),
                    communities = emptyList(),
                    onChatClick = {},
                    onProfileClick = {},
                    onNewChatClick = { newChatClicked = true },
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
                    onOpenSatAi = { aiClicked = true }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("ask_ai_search_pill").assertIsDisplayed()
        composeRule.onNodeWithTag("sat_ai_fab").assertIsDisplayed().performClick()
        assertTrue(aiClicked)

        composeRule.onNodeWithTag("new_chat_fab").assertIsDisplayed().performClick()
        assertTrue(newChatClicked)
    }

    @Test
    fun selectContactDialog_showsQuickActionsAndSelfChatRow() {
        var selfChatClicked = false
        var newCommunityClicked = false
        val me = UserProfile(userId = "u1", displayName = "Simba", email = "simba@sat.com")
        val colleague = UserProfile(userId = "u2", displayName = "Aaron Chisha", email = "aaron@sat.com")

        composeRule.setContent {
            SATMessengerTheme {
                NewChatDialog(
                    users = listOf(me, colleague),
                    onDismiss = {},
                    onSelectUser = {},
                    onCreateGroup = { _, _, _ -> },
                    onOpenFindFriends = {},
                    onOpenJoinInvite = {},
                    currentUserProfile = me,
                    onMessageYourself = { selfChatClicked = true },
                    onOpenNewCommunity = { newCommunityClicked = true }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Select contact").assertIsDisplayed()
        composeRule.onNodeWithText("New Group").assertIsDisplayed()
        composeRule.onNodeWithText("New contact").assertIsDisplayed()
        composeRule.onNodeWithText("New community").assertIsDisplayed()
        composeRule.onNodeWithTag("select_contact_self_chat_row").assertIsDisplayed().performClick()
        assertTrue(selfChatClicked)

        composeRule.onNodeWithText("New community").performClick()
        assertTrue(newCommunityClicked)
    }

    @Test
    fun chatDetailsScreen_groupSettingsEditAllowedOnlyForAdmin() {
        var updatedName: String? = null
        var updatedDesc: String? = null
        val groupChat = Chat(
            id = "grp_admin_1",
            type = "group",
            name = "Mission Control",
            description = "Old Charter",
            memberIds = listOf("u_admin", "u_member"),
            adminIds = listOf("u_admin"),
            createdBy = "u_admin"
        )

        // Non-admin member cannot see Edit Settings
        composeRule.setContent {
            SATMessengerTheme {
                ChatDetailsScreen(
                    chat = groupChat,
                    currentUserId = "u_member",
                    messages = emptyList(),
                    directoryUsers = emptyList(),
                    onBack = {},
                    onDirectMessageUser = {},
                    onBlockUser = { _, _ -> },
                    onReportUser = { _, _ -> },
                    onUpdateGroupSettings = { n, d ->
                        updatedName = n
                        updatedDesc = d
                    }
                )
            }
        }
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithTag("group_edit_settings_button").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun chatDetailsScreen_groupAdminCanEditNameAndDescription() {
        var updatedName: String? = null
        var updatedDesc: String? = null
        val groupChat = Chat(
            id = "grp_admin_2",
            type = "group",
            name = "Mission Control",
            description = "Old Charter",
            memberIds = listOf("u_admin", "u_member"),
            adminIds = listOf("u_admin"),
            createdBy = "u_admin"
        )

        composeRule.setContent {
            SATMessengerTheme {
                ChatDetailsScreen(
                    chat = groupChat,
                    currentUserId = "u_admin",
                    messages = emptyList(),
                    directoryUsers = emptyList(),
                    onBack = {},
                    onDirectMessageUser = {},
                    onBlockUser = { _, _ -> },
                    onReportUser = { _, _ -> },
                    onUpdateGroupSettings = { n, d ->
                        updatedName = n
                        updatedDesc = d
                    }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("group_edit_settings_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("group_settings_name_input").performTextReplacement("Flight Operations")
        composeRule.onNodeWithTag("group_settings_description_input").performTextReplacement("New Charter")
        composeRule.onNodeWithTag("group_settings_save_button").performClick()

        assertEquals("Flight Operations", updatedName)
        assertEquals("New Charter", updatedDesc)
    }

    @Test
    fun communitiesScreen_settingsButtonGatedByAdminAndSavesChanges() {
        var savedName: String? = null
        var savedDesc: String? = null
        val commAdmin = Community(
            id = "comm_admin",
            name = "Orbital",
            description = "Original Desc",
            creatorId = "u_admin",
            adminIds = listOf("u_admin"),
            memberIds = listOf("u_admin", "u_member")
        )
        val commMemberOnly = Community(
            id = "comm_member",
            name = "Payloads",
            description = "Readonly",
            creatorId = "u_other",
            adminIds = listOf("u_other"),
            memberIds = listOf("u_other", "u_admin")
        )

        composeRule.setContent {
            SATMessengerTheme {
                CommunitiesScreen(
                    currentUserId = "u_admin",
                    communities = listOf(commAdmin, commMemberOnly),
                    allChats = emptyList(),
                    onOpenChat = {},
                    onCreateCommunity = { _, _, _ -> },
                    onJoinCommunity = {},
                    onUpdateCommunitySettings = { _, name, desc ->
                        savedName = name
                        savedDesc = desc
                    }
                )
            }
        }
        composeRule.waitForIdle()

        // Admin sees settings button on comm_admin, NOT on comm_member
        assertTrue(composeRule.onAllNodesWithTag("community_settings_comm_member").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("community_settings_comm_admin").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("community_settings_name_input").performTextReplacement("Orbital Command")
        composeRule.onNodeWithTag("community_settings_description_input").performTextReplacement("Updated Org")
        composeRule.onNodeWithTag("community_settings_save_button").performClick()

        assertEquals("Orbital Command", savedName)
        assertEquals("Updated Org", savedDesc)
    }

    @Test
    fun chatScreen_groupOverflowMenuShowsGroupSettingsOnlyForAdminAndOpensEditor() {
        var savedName: String? = null
        var savedDesc: String? = null
        val groupChat = Chat(
            id = "grp_menu_admin",
            type = "group",
            name = "Alpha Pod",
            description = "Initial Topic",
            memberIds = listOf("u_admin", "u_member"),
            adminIds = listOf("u_admin"),
            createdBy = "u_admin"
        )

        composeRule.setContent {
            SATMessengerTheme {
                ChatScreen(
                    chat = groupChat,
                    currentUserId = "u_admin",
                    messages = emptyList(),
                    registeredUsers = emptyList(),
                    replyingTo = null,
                    onBack = {},
                    onSendMessage = { _, _, _ -> },
                    onSwitchUser = {},
                    onSetReplyingTo = {},
                    onDeleteMessage = {},
                    onBlockUser = { _, _ -> },
                    onReportUser = { _, _ -> },
                    onUpdateGroupSettings = { n, d ->
                        savedName = n
                        savedDesc = d
                    }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("chat_menu_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("menu_group_settings").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("group_settings_name_input").performTextReplacement("Alpha Ops")
        composeRule.onNodeWithTag("group_settings_description_input").performTextReplacement("Updated Topic")
        composeRule.onNodeWithTag("group_settings_save_button").performClick()

        assertEquals("Alpha Ops", savedName)
        assertEquals("Updated Topic", savedDesc)
    }
}

