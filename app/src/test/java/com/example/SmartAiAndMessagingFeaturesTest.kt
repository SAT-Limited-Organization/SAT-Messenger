package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.data.local.OfflineMessageQueue
import com.example.data.local.PendingMessageStatus
import com.example.data.local.PendingOutgoingMessage
import com.example.data.model.Chat
import com.example.data.model.Message
import com.example.data.repository.ChatSummaryResult
import com.example.data.repository.parseChatSummaryJson
import com.example.data.repository.parseSmartRepliesJson
import com.example.ui.components.ChatSummaryDialog
import com.example.ui.components.ChatSummaryUiState
import com.example.ui.components.PendingOutgoingMessageRow
import com.example.ui.components.PinnedMessageBanner
import com.example.ui.components.SmartReplyChipRow
import com.example.ui.screens.chat.MessageInfoScreen
import com.example.ui.theme.SATMessengerTheme
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Date

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class SmartAiAndMessagingFeaturesTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun parseChatSummaryJsonExtractsStructuredFields() {
        val raw = """
            {
              "headline": "Friday launch plan finalized",
              "bulletPoints": ["Backend migration approved", "QA sign-off by 3 PM"],
              "actionItems": ["Send release notes to ops"]
            }
        """.trimIndent()
        val parsed = parseChatSummaryJson(raw)
        assertEquals("Friday launch plan finalized", parsed.headline)
        assertEquals(2, parsed.bulletPoints.size)
        assertEquals(listOf("Send release notes to ops"), parsed.actionItems)
    }

    @Test
    fun parseSmartRepliesJsonReturnsUpToThreeCleanSuggestions() {
        val raw = """{"replies": ["Sounds good!", "I'll check shortly", "On my way", "Extra fourth"]}"""
        val replies = parseSmartRepliesJson(raw)
        assertEquals(listOf("Sounds good!", "I'll check shortly", "On my way"), replies)
    }

    @Test
    fun offlineMessageQueueJsonRoundTripsAllFields() {
        val original = listOf(
            PendingOutgoingMessage(
                localId = "local-1",
                chatId = "chat-42",
                text = "Heading to the depot now",
                replyToId = "msg-9",
                replyToText = "ETA?",
                replyToSender = "Alex",
                disappearingTimerSeconds = 86400L,
                status = PendingMessageStatus.FAILED,
                errorMessage = "Network unavailable",
                createdAtMs = 1700000000000L
            )
        )
        val encoded = OfflineMessageQueue.encodePendingMessagesJson(original)
        val decoded = OfflineMessageQueue.decodePendingMessagesJson(encoded)
        assertEquals(original, decoded)
    }

    @Test
    fun messageExpirationDetectsPastAndFutureTimestamps() {
        val now = 1_700_000_000_000L
        val expired = Message(id = "m1", expiresAt = Timestamp(Date(now - 5_000L)))
        val active = Message(id = "m2", expiresAt = Timestamp(Date(now + 60_000L)))
        val persistent = Message(id = "m3", expiresAt = null)

        assertTrue(expired.isExpired(now))
        assertFalse(active.isExpired(now))
        assertFalse(persistent.isExpired(now))
    }

    @Test
    fun smartReplyChipRowDisplaysAndFiresSelection() {
        var picked: String? = null
        composeRule.setContent {
            SATMessengerTheme {
                SmartReplyChipRow(
                    suggestions = listOf("Yes, confirmed", "Talk soon"),
                    isLoading = false,
                    onSelectSuggestion = { picked = it },
                    onDismiss = {}
                )
            }
        }
        composeRule.onNodeWithTag("smart_reply_row").assertIsDisplayed()
        composeRule.onNodeWithTag("smart_reply_chip_0").assertIsDisplayed().performClick()
        assertEquals("Yes, confirmed", picked)
    }

    @Test
    fun chatSummaryDialogRendersReadyContent() {
        composeRule.setContent {
            SATMessengerTheme {
                ChatSummaryDialog(
                    chatTitle = "Operations Room",
                    state = ChatSummaryUiState.Ready(
                        ChatSummaryResult(
                            headline = "Shift handoff complete",
                            bulletPoints = listOf("Route A cleared"),
                            actionItems = listOf("Confirm Gate 2 lock")
                        )
                    ),
                    onRetry = {},
                    onDismiss = {}
                )
            }
        }
        composeRule.onNodeWithTag("chat_summary_dialog").assertIsDisplayed()
        composeRule.onNodeWithText("Shift handoff complete").assertIsDisplayed()
        composeRule.onNodeWithText("Route A cleared").assertIsDisplayed()
        composeRule.onNodeWithText("Confirm Gate 2 lock").assertIsDisplayed()
    }

    @Test
    fun pinnedMessageBannerHandlesTapAndUnpin() {
        var clicked = false
        var unpinned = false
        composeRule.setContent {
            SATMessengerTheme {
                PinnedMessageBanner(
                    senderName = "Maya",
                    previewText = "Meet at Entrance B at 09:00",
                    onClick = { clicked = true },
                    onUnpin = { unpinned = true }
                )
            }
        }
        composeRule.onNodeWithTag("pinned_message_banner").assertIsDisplayed().performClick()
        assertTrue(clicked)
        composeRule.onNodeWithTag("unpin_message_banner_button").performClick()
        assertTrue(unpinned)
    }

    @Test
    fun pendingOutgoingMessageRowTriggersRetryAndRemove() {
        var retried = false
        var removed = false
        val failed = PendingOutgoingMessage(
            localId = "p1",
            chatId = "c1",
            text = "Still sending offline",
            status = PendingMessageStatus.FAILED
        )
        composeRule.setContent {
            SATMessengerTheme {
                PendingOutgoingMessageRow(
                    item = failed,
                    onRetry = { retried = true },
                    onRemove = { removed = true }
                )
            }
        }
        composeRule.onNodeWithTag("retry_pending_p1").assertIsDisplayed().performClick()
        assertTrue(retried)
        composeRule.onNodeWithTag("remove_pending_p1").assertIsDisplayed().performClick()
        assertTrue(removed)
    }

    @Test
    fun messageInfoScreenShowsDisabledNoticeInDirectChatWhenReceiptsOff() {
        val chat = Chat(id = "c-direct", type = "direct", memberIds = listOf("me", "them"))
        val msg = Message(
            id = "m-1",
            chatId = "c-direct",
            senderId = "me",
            text = "Hello there",
            status = "read",
            readBy = mapOf("me" to true, "them" to true)
        )
        composeRule.setContent {
            SATMessengerTheme {
                MessageInfoScreen(
                    message = msg,
                    chat = chat,
                    directoryUsers = emptyList(),
                    readReceiptsEnabled = false,
                    onBack = {}
                )
            }
        }
        composeRule.onNodeWithTag("message_info_read_row").assertIsDisplayed()
        composeRule.onNodeWithText("Read receipts are turned off in your Privacy Settings.").assertIsDisplayed()
    }
}
