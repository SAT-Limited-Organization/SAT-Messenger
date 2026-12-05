package com.example.media

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.Chat
import com.example.data.model.CustomSticker
import com.example.data.model.Message
import com.example.data.model.UserProfile
import com.example.ui.screens.chat.ChatScreen
import com.example.ui.theme.SATMessengerTheme
import com.example.util.MediaAttachmentHelper
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.Timestamp
import org.junit.Assert.assertArrayEquals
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
import java.util.Date

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h1200dp")
class StickerGifFeatureTest {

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
    fun catalogAndMediaHelper_resolveBundledAssetsAndDataUrisCleanly() {
        assertEquals(12, StickerGifCatalog.stickers.size)
        assertEquals(8, StickerGifCatalog.gifs.size)

        val rocketStickers = StickerGifCatalog.searchStickers("deploy")
        assertEquals(1, rocketStickers.size)
        assertEquals("sat_rocket", rocketStickers.first().id)

        val celebrationGifs = StickerGifCatalog.searchGifs("", category = "Celebration")
        assertTrue(celebrationGifs.any { it.id == "gif_confetti_burst" })
        assertTrue(celebrationGifs.none { it.id == "gif_coffee_steam" })

        assertEquals(
            "file:///android_asset/stickers/sat_rocket.png",
            MediaAttachmentHelper.resolveImageModel("sat_sticker://sat_rocket")
        )
        assertEquals(
            "file:///android_asset/gifs/gif_rocket_launch.gif",
            MediaAttachmentHelper.resolveImageModel("sat_gif://gif_rocket_launch")
        )
        assertEquals(
            "file:///android_asset/stickers/sat_wave.png",
            MediaAttachmentHelper.resolveImageModel("sat_sticker://../sat_wave.png")
        )
        assertNull(MediaAttachmentHelper.resolveImageModel("sat_gif://"))

        assertTrue(MediaAttachmentHelper.isGifUrlOrMime("sat_gif://gif_radar_ping"))
        assertTrue(MediaAttachmentHelper.isGifUrlOrMime("data:image/gif;base64,R0lGODlh"))
        assertFalse(MediaAttachmentHelper.isGifUrlOrMime("sat_sticker://sat_rocket"))

        val resolvedBytes = MediaAttachmentHelper.resolveImageModel("data:image/gif;base64,R0lGODlh") as ByteArray
        assertArrayEquals("GIF89a".toByteArray(), resolvedBytes)

        assertTrue(MediaAttachmentHelper.isWebpUrlOrMime("image/webp"))
        assertTrue(MediaAttachmentHelper.isWebpUrlOrMime("STK-20260401-WA0001.webp"))
        assertTrue(MediaAttachmentHelper.isWebpUrlOrMime("data:image/webp;base64,UklGRg=="))
        assertFalse(MediaAttachmentHelper.isWebpUrlOrMime("sat_sticker://sat_rocket"))

        assertEquals("STK 2026 WA01", MediaAttachmentHelper.readableStickerLabel("STK_2026-WA01.webp"))
        assertEquals("WhatsApp Sticker", MediaAttachmentHelper.readableStickerLabel("Attachment"))

        val resolvedWebp = MediaAttachmentHelper.resolveImageModel("data:image/webp;base64,UklGRg==") as ByteArray
        assertEquals("RIFF", String(resolvedWebp))
    }

    @Test
    fun bundledStickerAndGifAssets_existInsideApkAssets() {
        val assetManager = context.assets
        StickerGifCatalog.stickers.forEach { sticker ->
            assetManager.open("stickers/${sticker.id}.png").use { stream ->
                val header = ByteArray(8)
                assertEquals(8, stream.read(header))
                // PNG magic bytes: 89 50 4E 47
                assertEquals(0x89.toByte(), header[0])
                assertEquals('P'.code.toByte(), header[1])
                assertEquals('N'.code.toByte(), header[2])
                assertEquals('G'.code.toByte(), header[3])
            }
        }
        StickerGifCatalog.gifs.forEach { gif ->
            assetManager.open("gifs/${gif.id}.gif").use { stream ->
                val header = ByteArray(6)
                assertEquals(6, stream.read(header))
                val magic = String(header)
                assertTrue("Expected GIF magic header for ${gif.id}, got $magic", magic.startsWith("GIF8"))
            }
        }
    }

    @Test
    fun chatScreen_stickerAndGifPickerSendsAndRendersBubbles() {
        val sentPayloads = mutableListOf<Triple<String, String, String>>()
        val chat = Chat(
            id = "chat_sticker_gif_1",
            type = "direct",
            memberIds = listOf("u1", "u2"),
            participantNames = mapOf("u1" to "Alice", "u2" to "Bob")
        )
        val users = listOf(
            UserProfile(userId = "u1", displayName = "Alice"),
            UserProfile(userId = "u2", displayName = "Bob")
        )
        val existingMessages = listOf(
            Message(
                id = "m_sticker",
                chatId = chat.id,
                senderId = "u2",
                senderName = "Bob",
                text = "",
                type = "sticker",
                attachmentUrl = "sat_sticker://sat_thumbs_up",
                fileName = "Approved",
                createdAt = Timestamp(Date())
            ),
            Message(
                id = "m_gif",
                chatId = chat.id,
                senderId = "u1",
                senderName = "Alice",
                text = "",
                type = "gif",
                attachmentUrl = "sat_gif://gif_rocket_launch",
                fileName = "Rocket Launch",
                createdAt = Timestamp(Date())
            )
        )

        composeRule.setContent {
            SATMessengerTheme {
                ChatScreen(
                    chat = chat,
                    currentUserId = "u1",
                    messages = existingMessages,
                    registeredUsers = users,
                    replyingTo = null,
                    onBack = {},
                    onSendMessage = { text, type, url ->
                        sentPayloads += Triple(text, type, url.orEmpty())
                    },
                    onSendMediaMessage = { caption, type, url, _, _, _ ->
                        sentPayloads += Triple(caption, type, url)
                    },
                    onSwitchUser = {},
                    onSetReplyingTo = {},
                    onDeleteMessage = {},
                    onBlockUser = { _, _ -> },
                    onReportUser = { _, _ -> }
                )
            }
        }

        // Verify sticker & GIF message bubbles are rendered cleanly
        composeRule.onNodeWithTag("sticker_attachment_m_sticker").assertIsDisplayed()
        composeRule.onNodeWithTag("gif_attachment_m_gif").assertIsDisplayed()
        composeRule.onNodeWithText("GIF").assertIsDisplayed()

        // Open Sticker & GIF picker tray
        composeRule.onNodeWithTag("sticker_gif_picker_button").performClick()
        composeRule.onNodeWithTag("sticker_gif_picker_tray").assertIsDisplayed()
        composeRule.onNodeWithTag("sticker_picker_grid").assertIsDisplayed()

        // Search stickers by keyword and pick one
        composeRule.onNodeWithTag("sticker_gif_search_input").performTextInput("rocket")
        composeRule.onNodeWithTag("sticker_item_sat_rocket").performClick()
        assertEquals(1, sentPayloads.size)
        assertEquals("sticker", sentPayloads[0].second)
        assertEquals("sat_sticker://sat_rocket", sentPayloads[0].third)

        // Tray closes automatically on send; reopen, switch to GIFs tab, and pick a GIF
        assertTrue(composeRule.onAllNodesWithTag("sticker_gif_picker_tray").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("sticker_gif_picker_button").performClick()
        composeRule.onNodeWithTag("picker_tab_gifs").performClick()
        composeRule.onNodeWithTag("gif_picker_grid").assertIsDisplayed()
        composeRule.onNodeWithTag("gif_item_gif_confetti_burst").performClick()

        assertEquals(2, sentPayloads.size)
        assertEquals("gif", sentPayloads[1].second)
        assertEquals("sat_gif://gif_confetti_burst", sentPayloads[1].third)
    }

    @Test
    fun chatScreen_whatsappStickerVault_linksPhoneAndSendsSyncedSticker() {
        val sentPayloads = mutableListOf<Triple<String, String, String>>()
        val linkedPhones = mutableListOf<String>()
        val chat = Chat(
            id = "chat_wa_vault_1",
            type = "direct",
            memberIds = listOf("u1", "u2"),
            participantNames = mapOf("u1" to "Alice", "u2" to "Bob")
        )
        val users = listOf(
            UserProfile(userId = "u1", displayName = "Alice"),
            UserProfile(userId = "u2", displayName = "Bob")
        )
        val customStickers = listOf(
            CustomSticker(
                id = "stk_wa_test_1",
                userId = "u1",
                label = "WA Salute",
                imageUrl = "data:image/webp;base64,UklGRh4AAABXRUJQVlA4TBEAAAAvAAAAAAfQ//73v/+BiOh/AAA=",
                sourceType = "whatsapp",
                linkedPhoneNumber = "+15550192834"
            )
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
                    onSendMessage = { text, type, url ->
                        sentPayloads += Triple(text, type, url.orEmpty())
                    },
                    onSendMediaMessage = { caption, type, url, _, _, _ ->
                        sentPayloads += Triple(caption, type, url)
                    },
                    onSwitchUser = {},
                    onSetReplyingTo = {},
                    onDeleteMessage = {},
                    onBlockUser = { _, _ -> },
                    onReportUser = { _, _ -> },
                    customStickers = customStickers,
                    linkedPhoneNumber = "+15550192834",
                    onLinkPhoneNumberForStickers = { phone -> linkedPhones += phone }
                )
            }
        }

        // Open picker -> WhatsApp Sticker Vault dialog
        composeRule.onNodeWithTag("sticker_gif_picker_button").performClick()
        composeRule.onNodeWithTag("open_whatsapp_stickers_button").performClick()
        composeRule.onNodeWithTag("whatsapp_sticker_import_dialog").assertIsDisplayed()
        composeRule.onNodeWithText("Linked to +15550192834").assertIsDisplayed()

        // Update linked phone number
        composeRule.onNodeWithTag("whatsapp_phone_input").performTextInput("9")
        composeRule.onNodeWithTag("save_whatsapp_phone_button").performClick()
        assertEquals(1, linkedPhones.size)
        assertTrue(linkedPhones.first().contains("+15550192834"))

        // Tap synced WhatsApp sticker inside vault dialog to send into chat
        composeRule.onNodeWithTag("vault_dialog_sticker_stk_wa_test_1").performClick()
        assertEquals(1, sentPayloads.size)
        assertEquals("sticker", sentPayloads.first().second)
        assertTrue(sentPayloads.first().third.startsWith("data:image/webp;base64,"))
    }
}
