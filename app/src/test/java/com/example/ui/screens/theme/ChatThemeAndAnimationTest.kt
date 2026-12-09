package com.example.ui.screens.theme

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.Chat
import com.example.data.model.Message
import com.example.data.model.UserProfile
import com.example.data.repository.ThemePreferencesRepository
import com.example.ui.screens.chat.ChatScreen
import com.example.ui.theme.ChatMessageAnimationStyle
import com.example.ui.theme.ChatThemeCatalog
import com.example.ui.theme.ChatThemeConfig
import com.example.ui.theme.ChatWallpaperPattern
import com.example.ui.theme.SATMessengerTheme
import com.example.ui.viewmodel.AiChatThemeGenState
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.Timestamp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.Date

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h1200dp")
class ChatThemeAndAnimationTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val tempFolder = TemporaryFolder()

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
    fun chatThemeConfig_roundTripsJsonAndResolvesContrastSafeTheme() {
        val original = ChatThemeConfig(
            presetId = ChatThemeCatalog.AI_CUSTOM_PRESET_ID,
            customOutgoingHex = 0xFFCDE4FFL,
            customIncomingHex = 0xFF132743L,
            customWallpaperUri = "file:///data/user/0/com.example/files/chat_wallpapers/wall.jpg",
            aiThemeName = "Arctic Glow",
            aiBackgroundStartHex = 0xFF0A192FL,
            aiBackgroundEndHex = 0xFF1E3A5FL,
            aiPattern = ChatWallpaperPattern.TOPO_WAVES,
            wallpaperDimAlpha = 0.25f
        )

        val serialized = original.toJsonString()
        val parsed = ChatThemeConfig.fromJsonString(serialized)
        assertNotNull(parsed)
        assertEquals(original.presetId, parsed!!.presetId)
        assertEquals(original.customOutgoingHex, parsed.customOutgoingHex)
        assertEquals(original.customIncomingHex, parsed.customIncomingHex)
        assertEquals(original.customWallpaperUri, parsed.customWallpaperUri)
        assertEquals(original.aiThemeName, parsed.aiThemeName)
        assertEquals(ChatWallpaperPattern.TOPO_WAVES, parsed.aiPattern)
        assertEquals(0.25f, parsed.wallpaperDimAlpha, 0.001f)

        val resolved = ChatThemeCatalog.resolve(parsed, isAppDarkTheme = false)
        assertEquals("Arctic Glow", resolved.name)
        assertEquals(Color(0xFFCDE4FFL), resolved.outgoingBubbleColor)
        assertEquals(Color(0xFF0F172A), resolved.outgoingTextColor)
        assertEquals(Color(0xFF132743L), resolved.incomingBubbleColor)
        assertEquals(Color.White, resolved.incomingTextColor)
    }

    @Test
    fun themePreferencesRepository_persistsChatThemesPerChatGlobalAndAnimationStyle() = runBlocking {
        val prefsFile = File(tempFolder.root, "chat_theme_prefs.preferences_pb")
        val job = SupervisorJob()
        val scope = CoroutineScope(job + Dispatchers.IO)
        val dataStore = PreferenceDataStoreFactory.create(
            scope = scope,
            produceFile = { prefsFile }
        )
        val repo = ThemePreferencesRepository(dataStore)

        assertEquals(ChatThemeCatalog.DEFAULT_PRESET_ID, repo.defaultChatThemeFlow.first().presetId)
        assertEquals(ChatMessageAnimationStyle.SPRING_POP, repo.chatMessageAnimationStyleFlow.first())

        val desertTheme = ChatThemeConfig(presetId = "desert_dusk", wallpaperDimAlpha = 0.14f)
        repo.setDefaultChatTheme(desertTheme)
        assertEquals("desert_dusk", repo.defaultChatThemeFlow.first().presetId)

        val obsidianTheme = ChatThemeConfig(presetId = "obsidian_waves")
        repo.setChatThemeForChat("chat_alpha", obsidianTheme)
        assertEquals("obsidian_waves", repo.perChatThemesFlow.first()["chat_alpha"]?.presetId)

        repo.clearChatThemeForChat("chat_alpha")
        assertTrue(repo.perChatThemesFlow.first().isEmpty())

        repo.setChatThemeForChat("chat_beta", obsidianTheme)
        repo.applyChatThemeToAllChats(ChatThemeConfig(presetId = "red_canyon"))
        assertEquals("red_canyon", repo.defaultChatThemeFlow.first().presetId)
        assertTrue(repo.perChatThemesFlow.first().isEmpty())

        repo.setChatMessageAnimationStyle(ChatMessageAnimationStyle.SLIDE_GLIDE)
        assertEquals(ChatMessageAnimationStyle.SLIDE_GLIDE, repo.chatMessageAnimationStyleFlow.first())

        job.cancelAndJoin()
    }

    @Test
    fun chatThemeScreen_rendersCarouselsSelectsPresetsBubblesAiAndAnimationStyle() {
        var selectedConfig by mutableStateOf(ChatThemeConfig())
        var animationStyle by mutableStateOf(ChatMessageAnimationStyle.SPRING_POP)
        var capturedAiPrompt: Pair<String, Boolean>? = null
        var appliedAllCount = 0

        composeRule.setContent {
            SATMessengerTheme {
                ChatThemeScreen(
                    currentConfig = selectedConfig,
                    isDarkTheme = false,
                    chatTitle = "Design Team",
                    selectedAnimationStyle = animationStyle,
                    aiThemeState = AiChatThemeGenState.Idle,
                    onBack = {},
                    onSelectConfig = { selectedConfig = it },
                    onApplyToAllChats = {
                        selectedConfig = it
                        appliedAllCount++
                    },
                    onResetToDefault = { selectedConfig = ChatThemeConfig() },
                    onSelectAnimationStyle = { animationStyle = it },
                    onGenerateAiTheme = { prompt, includeImg ->
                        capturedAiPrompt = prompt to includeImg
                    }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chat_theme_bubble_button").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_theme_wallpaper_button").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_theme_use_ai_button").assertIsDisplayed()

        composeRule.onNodeWithTag("chat_theme_card_desert_dusk").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals("desert_dusk", selectedConfig.presetId)

        composeRule.onNodeWithTag("chat_theme_card_red_canyon").performScrollTo().assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals("red_canyon", selectedConfig.presetId)

        composeRule.onNodeWithTag("chat_theme_card_default_minimal").performScrollTo().assertIsDisplayed()

        // Customize bubble color from top circular Chat bubble button
        composeRule.onNodeWithTag("chat_theme_bubble_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chat_bubble_picker_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("bubble_swatch_terracotta").performClick()
        composeRule.waitForIdle()
        assertEquals(ChatThemeCatalog.colorToArgbLong(Color(0xFFD96D4B)), selectedConfig.customOutgoingHex)
        composeRule.onNodeWithText("Done").performClick()
        composeRule.waitForIdle()

        // Animation style selector
        composeRule.onNodeWithTag("chat_animation_style_slide_glide").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chat_animation_style_slide_glide").assertIsSelected()
        assertEquals(ChatMessageAnimationStyle.SLIDE_GLIDE, animationStyle)

        // Use AI modal
        composeRule.onNodeWithTag("chat_theme_use_ai_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("use_ai_theme_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("ai_theme_prompt_input").performTextInput("Aurora Night")
        composeRule.onNodeWithTag("ai_theme_generate_button").performClick()
        composeRule.waitForIdle()
        assertEquals("Aurora Night" to false, capturedAiPrompt)
        composeRule.onNodeWithTag("ai_theme_close_button").performClick()
        composeRule.waitForIdle()

        // Overflow menu -> Apply to all chats
        composeRule.onNodeWithTag("chat_theme_menu_button").performClick()
        composeRule.onNodeWithTag("chat_theme_apply_all_menu").performClick()
        composeRule.waitForIdle()
        assertEquals(1, appliedAllCount)
    }

    @Test
    fun chatScreen_appliesThemeBackdropMenuActionAndAnimatedStickersAndMessages() {
        var openThemeCalled = 0
        val chat = Chat(
            id = "chat_themed_1",
            type = "direct",
            memberIds = listOf("u1", "u2"),
            participantNames = mapOf("u1" to "Alice", "u2" to "Bob")
        )
        val users = listOf(
            UserProfile(userId = "u1", displayName = "Alice"),
            UserProfile(userId = "u2", displayName = "Bob")
        )
        val initialMessages = listOf(
            Message(
                id = "msg_text_1",
                chatId = chat.id,
                senderId = "u2",
                senderName = "Bob",
                text = "Love the new desert chat theme!",
                type = "text",
                createdAt = Timestamp(Date(1000L))
            ),
            Message(
                id = "msg_sticker_1",
                chatId = chat.id,
                senderId = "u1",
                senderName = "Alice",
                text = "",
                type = "sticker",
                attachmentUrl = "sat_sticker://sat_rocket",
                fileName = "Rocket",
                createdAt = Timestamp(Date(2000L)),
                readBy = mapOf("u1" to true, "u2" to true)
            )
        )

        val resolvedTheme = ChatThemeCatalog.resolve(
            ChatThemeConfig(presetId = "desert_dusk"),
            isAppDarkTheme = false
        )

        composeRule.setContent {
            var msgs by remember { mutableStateOf(initialMessages) }
            SATMessengerTheme {
                ChatScreen(
                    chat = chat,
                    currentUserId = "u1",
                    messages = msgs,
                    registeredUsers = users,
                    replyingTo = null,
                    onBack = {},
                    onSendMessage = { text, type, url ->
                        msgs = msgs + Message(
                            id = "msg_new_${msgs.size}",
                            chatId = chat.id,
                            senderId = "u1",
                            senderName = "Alice",
                            text = text,
                            type = type,
                            attachmentUrl = url,
                            createdAt = Timestamp(Date())
                        )
                    },
                    onSwitchUser = {},
                    onSetReplyingTo = {},
                    onDeleteMessage = {},
                    onBlockUser = { _, _ -> },
                    onReportUser = { _, _ -> },
                    resolvedChatTheme = resolvedTheme,
                    messageAnimationStyle = ChatMessageAnimationStyle.SPRING_POP,
                    onOpenChatTheme = { openThemeCalled++ }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chat_theme_backdrop").assertIsDisplayed()
        composeRule.onNodeWithText("Love the new desert chat theme!").assertIsDisplayed()

        // Tap sticker to trigger interactive bounce/sparkle animation without breaking rendering
        composeRule.onNodeWithTag("sticker_attachment_msg_sticker_1").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sticker_attachment_msg_sticker_1").assertIsDisplayed()

        // Open Chat menu -> Chat Theme entry point
        composeRule.onNodeWithTag("chat_menu_button").performClick()
        composeRule.onNodeWithTag("menu_chat_theme").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals(1, openThemeCalled)
    }
}
