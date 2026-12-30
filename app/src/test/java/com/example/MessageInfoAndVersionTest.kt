package com.example

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import com.example.data.model.Chat
import com.example.data.model.Message
import com.example.data.model.UserProfile
import com.example.data.repository.AppVersionComparator
import com.example.ui.components.BetaVersionBadge
import com.example.ui.screens.chat.MessageInfoScreen
import com.example.ui.screens.chat.formatReceiptTimestamp
import com.example.ui.theme.SATMessengerTheme
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.Date

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class MessageInfoAndVersionTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun buildConfig_versionMatchesRequestedBetaRelease() {
        assertEquals("6.2.07.11.2026.14.5.1-beta", BuildConfig.VERSION_NAME)
        assertEquals(7, BuildConfig.VERSION_CODE)
        assertEquals("beta", BuildConfig.VERSION_LABEL)
        assertTrue(
            AppVersionComparator.compareVersions(
                "v${BuildConfig.VERSION_NAME}",
                "v6.2.07.11.2026.14.5.1"
            ) < 0
        )
    }

    @Test
    fun message_receiptHelpersComputeReadAndDeliveredAccurately() {
        val tDeliveredAlice = Timestamp(Date(1_700_000_060_000L))
        val tDeliveredBob = Timestamp(Date(1_700_000_120_000L))
        val tReadAlice = Timestamp(Date(1_700_000_180_000L))

        val message = Message(
            id = "m1",
            chatId = "g1",
            senderId = "me",
            text = "Same to you",
            status = "read",
            readBy = mapOf("me" to true, "alice" to true),
            readAt = mapOf("alice" to tReadAlice),
            deliveredBy = mapOf("alice" to true, "bob" to true),
            deliveredAt = mapOf("alice" to tDeliveredAlice, "bob" to tDeliveredBob)
        )

        assertEquals(listOf("alice"), message.readRecipientIds())
        assertEquals(listOf("alice", "bob"), message.deliveredRecipientIds())
        assertEquals(listOf("bob"), message.deliveredOnlyRecipientIds())
        assertEquals(tReadAlice, message.latestReadTimestamp())
        assertEquals(tDeliveredBob, message.latestDeliveredTimestamp())
        assertEquals("read", message.resolvedDeliveryStatus())
    }

    @Test
    fun formatReceiptTimestamp_formatsTodayAndYesterday() {
        val nowCal = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 29, 18, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val todayCal = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 29, 17, 4, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val yesterdayCal = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 28, 17, 2, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val todayStr = formatReceiptTimestamp(Timestamp(todayCal.time), nowCal.timeInMillis)
        val yesterdayStr = formatReceiptTimestamp(Timestamp(yesterdayCal.time), nowCal.timeInMillis)
        assertTrue(todayStr?.startsWith("Today, ") == true)
        assertTrue(yesterdayStr?.startsWith("Yesterday, ") == true)
    }

    @Test
    fun messageInfoScreen_directChatShowsPreviewReadAndDelivered() {
        val now = System.currentTimeMillis()
        val sentAt = Timestamp(Date(now - 10 * 60_000L))
        val deliveredAt = Timestamp(Date(now - 5 * 60_000L))
        val readAt = Timestamp(Date(now - 3 * 60_000L))

        val message = Message(
            id = "dm_1",
            chatId = "chat_dm",
            senderId = "me",
            senderName = "Me",
            text = "Same to you",
            replyToSender = "Auntie Carolina",
            replyToText = "Happy Christmas",
            status = "read",
            readBy = mapOf("me" to true, "carolina" to true),
            readAt = mapOf("carolina" to readAt),
            deliveredBy = mapOf("carolina" to true),
            deliveredAt = mapOf("carolina" to deliveredAt),
            createdAt = sentAt
        )
        val chat = Chat(
            id = "chat_dm",
            type = "direct",
            memberIds = listOf("me", "carolina")
        )

        composeRule.setContent {
            SATMessengerTheme {
                MessageInfoScreen(
                    message = message,
                    chat = chat,
                    directoryUsers = listOf(UserProfile(userId = "carolina", displayName = "Auntie Carolina")),
                    onBack = {}
                )
            }
        }

        composeRule.onNodeWithTag("message_info_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("message_info_preview_bubble").assertIsDisplayed()
        composeRule.onNodeWithText("Auntie Carolina").assertIsDisplayed()
        composeRule.onNodeWithText("Same to you").assertIsDisplayed()
        composeRule.onNodeWithTag("message_info_read_row").assertIsDisplayed()
        composeRule.onNodeWithTag("message_info_delivered_row").assertIsDisplayed()
        composeRule.onNodeWithTag("message_info_sent_row").assertIsDisplayed()
    }

    @Test
    fun messageInfoScreen_groupChatShowsReadersDeliveredAndRemaining() {
        val now = System.currentTimeMillis()
        val message = Message(
            id = "grp_1",
            chatId = "chat_grp",
            senderId = "me",
            text = "Standup starts in 5 minutes",
            status = "read",
            memberIds = listOf("me", "alice", "bob", "charlie"),
            readBy = mapOf("me" to true, "alice" to true),
            readAt = mapOf("alice" to Timestamp(Date(now - 60_000L))),
            deliveredBy = mapOf("alice" to true, "bob" to true),
            deliveredAt = mapOf("bob" to Timestamp(Date(now - 120_000L))),
            createdAt = Timestamp(Date(now - 180_000L))
        )
        val chat = Chat(
            id = "chat_grp",
            type = "group",
            name = "Engineering",
            memberIds = listOf("me", "alice", "bob", "charlie")
        )
        val users = listOf(
            UserProfile(userId = "alice", displayName = "Alice"),
            UserProfile(userId = "bob", displayName = "Bob"),
            UserProfile(userId = "charlie", displayName = "Charlie")
        )

        composeRule.setContent {
            SATMessengerTheme {
                MessageInfoScreen(
                    message = message,
                    chat = chat,
                    directoryUsers = users,
                    onBack = {}
                )
            }
        }

        composeRule.onNodeWithTag("message_info_read_section").assertIsDisplayed()
        composeRule.onNodeWithTag("message_info_reader_alice").assertIsDisplayed()
        composeRule.onNodeWithText("2 remaining").assertIsDisplayed()
        composeRule.onNodeWithTag("message_info_delivered_section").assertIsDisplayed()
        composeRule.onNodeWithTag("message_info_delivered_bob").assertIsDisplayed()
    }

    @Test
    fun betaVersionBadge_displaysBetaLabel() {
        composeRule.setContent {
            SATMessengerTheme {
                BetaVersionBadge()
            }
        }
        composeRule.onNodeWithTag("version_beta_badge").assertIsDisplayed()
        composeRule.onNodeWithText("BETA").assertIsDisplayed()
    }
}
