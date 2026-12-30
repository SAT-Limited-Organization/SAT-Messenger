package com.example.ui.screens

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.Chat
import com.example.data.model.Message
import com.example.data.repository.SatAiMessage
import com.example.data.repository.SatAiMode
import com.example.data.repository.SatAiUiState
import com.example.ui.components.MessageBubble
import com.example.ui.components.WindowWidthClass
import com.example.ui.components.responsiveBubbleMaxWidth
import com.example.ui.components.widthClassFor
import com.example.ui.screens.ai.SatLimitedAiScreen
import com.example.ui.screens.chat.ChatScreen
import com.example.ui.screens.chats.ChatListScreen
import com.example.ui.theme.SATMessengerTheme
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.Timestamp
import java.util.Date
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1000dp-h900dp")
class MessageEditingAndAdaptiveUiTest {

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
    }

    @Test
    fun messageModel_andAdaptiveHelpers_behaveAsExpected() {
        val defaultMsg = Message(id = "m1", text = "Hello")
        assertFalse(defaultMsg.edited)
        assertNull(defaultMsg.editedAt)

        val now = Timestamp(Date())
        val editedMsg = defaultMsg.copy(text = "Updated", edited = true, editedAt = now)
        assertTrue(editedMsg.edited)
        assertEquals(now, editedMsg.editedAt)

        assertEquals(WindowWidthClass.COMPACT, widthClassFor(320.dp))
        assertEquals(WindowWidthClass.COMPACT, widthClassFor(412.dp))
        assertEquals(WindowWidthClass.MEDIUM, widthClassFor(700.dp))
        assertEquals(WindowWidthClass.EXPANDED, widthClassFor(900.dp))

        assertTrue(responsiveBubbleMaxWidth(320.dp) < responsiveBubbleMaxWidth(412.dp))
        assertTrue(responsiveBubbleMaxWidth(900.dp) <= 520.dp)
    }

    @Test
    fun messageBubble_senderSeesEditActionAndEditedBadge() {
        var editedClicked = false
        val ownEditedMessage = Message(
            id = "m1",
            chatId = "c1",
            senderId = "alice",
            senderName = "Alice",
            text = "Corrected launch window",
            type = "text",
            edited = true
        )

        composeRule.setContent {
            SATMessengerTheme {
                Box(modifier = Modifier.size(400.dp)) {
                    MessageBubble(
                        message = ownEditedMessage,
                        currentUserId = "alice",
                        registeredUsers = emptyList(),
                        isOutgoing = true,
                        isGroup = false,
                        onReply = {},
                        onCopy = {},
                        onEdit = { editedClicked = true },
                        onDelete = {},
                        onReport = {},
                        onReact = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("message_edited_badge_m1", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("chat_bubble_m1").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("edit_message_action_m1").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertTrue(editedClicked)
    }

    @Test
    fun messageBubble_nonSenderDoesNotSeeEditAction() {
        val otherMessage = Message(
            id = "m2",
            chatId = "c1",
            senderId = "bob",
            senderName = "Bob",
            text = "Roger that",
            type = "text",
            edited = false
        )

        composeRule.setContent {
            SATMessengerTheme {
                Box(modifier = Modifier.size(400.dp)) {
                    MessageBubble(
                        message = otherMessage,
                        currentUserId = "alice",
                        registeredUsers = emptyList(),
                        isOutgoing = false,
                        isGroup = false,
                        onReply = {},
                        onCopy = {},
                        onEdit = {},
                        onDelete = {},
                        onReport = {},
                        onReact = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("message_edited_badge_m2", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithTag("chat_bubble_m2").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("edit_message_action_m2").assertDoesNotExist()
    }

    @Test
    fun chatScreen_editingBannerSavesUpdatedTextAndCancelsCleanly() {
        var savedEdit: Pair<String, String>? = null
        var clearedEdit = false
        val targetMsg = Message(
            id = "m_edit",
            chatId = "c_edit",
            senderId = "alice",
            senderName = "Alice",
            text = "Original text",
            type = "text"
        )
        val chat = Chat(
            id = "c_edit",
            type = "direct",
            memberIds = listOf("alice", "bob"),
            participantNames = mapOf("alice" to "Alice", "bob" to "Bob")
        )

        composeRule.setContent {
            SATMessengerTheme {
                ChatScreen(
                    chat = chat,
                    currentUserId = "alice",
                    messages = listOf(targetMsg),
                    registeredUsers = emptyList(),
                    replyingTo = null,
                    editingMessage = targetMsg,
                    onBack = {},
                    onSendMessage = { _, _, _ -> },
                    onSwitchUser = {},
                    onSetReplyingTo = {},
                    onSetEditingMessage = { if (it == null) clearedEdit = true },
                    onEditMessage = { msg, updated -> savedEdit = msg.id to updated },
                    onDeleteMessage = {},
                    onBlockUser = { _, _ -> },
                    onReportUser = { _, _ -> }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("editing_message_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("message_input_field").performTextReplacement("Edited message text")
        composeRule.onNodeWithTag("send_message_button").performClick()
        composeRule.waitForIdle()

        assertEquals("m_edit" to "Edited message text", savedEdit)

        composeRule.onNodeWithTag("cancel_edit_message_button").performClick()
        composeRule.waitForIdle()
        assertTrue(clearedEdit)
    }

    @Test
    fun chatListScreen_narrowPhoneShowsBottomNavAndPinnedSatAiRow() {
        var openedAiFromPinnedRow = false
        val aiHistory = listOf(
            SatAiMessage(id = "u1", role = "user", text = "Summarize telemetry"),
            SatAiMessage(id = "m1", role = "model", text = "Telemetry nominal.", modelLabel = "Smart")
        )

        composeRule.setContent {
            SATMessengerTheme {
                Box(modifier = Modifier.size(width = 360.dp, height = 740.dp)) {
                    ChatListScreen(
                        currentUserId = "alice",
                        userProfile = null,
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
                        onOpenSatAi = { openedAiFromPinnedRow = true },
                        satAiLastMessage = aiHistory.last()
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("whatsapp_bottom_navigation").assertIsDisplayed()
        composeRule.onNodeWithTag("tablet_navigation_rail").assertDoesNotExist()
        composeRule.onNodeWithTag("sat_ai_chat_row").assertIsDisplayed()
        composeRule.onNodeWithText("Telemetry nominal.").assertIsDisplayed()
        composeRule.onNodeWithTag("sat_ai_chat_row").performClick()
        composeRule.waitForIdle()
        assertTrue(openedAiFromPinnedRow)
    }

    @Test
    fun chatListScreen_tabletWidthSwitchesToNavigationRail() {
        composeRule.setContent {
            SATMessengerTheme {
                Box(modifier = Modifier.size(width = 900.dp, height = 740.dp)) {
                    ChatListScreen(
                        currentUserId = "alice",
                        userProfile = null,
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
                        onOpenSatAi = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("tablet_navigation_rail").assertIsDisplayed()
        composeRule.onNodeWithTag("whatsapp_bottom_navigation").assertDoesNotExist()
    }

    @Test
    fun satLimitedAiScreen_copyRegenerateAndEditPromptActionsWork() {
        var regeneratedId: String? = null
        var editedPromptText: String? = null
        val aiHistory = listOf(
            SatAiMessage(id = "u1", role = "user", text = "Summarize telemetry"),
            SatAiMessage(id = "m1", role = "model", text = "Telemetry nominal.", modelLabel = "Smart")
        )

        composeRule.setContent {
            SATMessengerTheme {
                SatLimitedAiScreen(
                    messages = aiHistory,
                    uiState = SatAiUiState.Success,
                    selectedMode = SatAiMode.SMART,
                    webGroundingEnabled = true,
                    onBack = {},
                    onSendPrompt = { _, _, _ -> },
                    onSelectMode = {},
                    onToggleWebGrounding = {},
                    onClearConversation = {},
                    onDismissError = {},
                    onRegenerateResponse = { regeneratedId = it },
                    onEditPrompt = { id, text -> editedPromptText = "$id:$text" }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("sat_ai_copy_m1").assertIsDisplayed()
        composeRule.onNodeWithTag("sat_ai_regenerate_m1").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals("m1", regeneratedId)

        composeRule.onNodeWithTag("sat_ai_edit_prompt_u1").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sat_ai_input").performTextReplacement("Summarize telemetry v2")
        composeRule.onNodeWithTag("sat_ai_send_button").performClick()
        composeRule.waitForIdle()
        assertEquals("u1:Summarize telemetry v2", editedPromptText)
    }

    @Test
    fun satLimitedAiScreen_streamingShowsStopButtonAndCancelsGeneration() {
        var cancelledStream = false
        val aiHistory = listOf(
            SatAiMessage(id = "u1", role = "user", text = "Summarize telemetry")
        )

        composeRule.setContent {
            SATMessengerTheme {
                SatLimitedAiScreen(
                    messages = aiHistory,
                    uiState = SatAiUiState.Streaming("Thinking through orbital windows"),
                    selectedMode = SatAiMode.SMART,
                    webGroundingEnabled = true,
                    onBack = {},
                    onSendPrompt = { _, _, _ -> },
                    onSelectMode = {},
                    onToggleWebGrounding = {},
                    onClearConversation = {},
                    onDismissError = {},
                    onCancelGeneration = { cancelledStream = true }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("sat_ai_stop_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertTrue(cancelledStream)
    }
}
