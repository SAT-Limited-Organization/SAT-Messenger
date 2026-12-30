package com.example

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import com.example.ai.LiveTranslationVoiceState
import com.example.data.model.Message
import com.example.data.repository.findSupportedLanguageByCode
import com.example.data.repository.parseTranslationResultJson
import com.example.ui.components.CreatePollDialog
import com.example.ui.components.MessageBubble
import com.example.ui.components.MessageTranslationUiState
import com.example.ui.screens.ai.LivePhraseTranslationState
import com.example.ui.screens.ai.LiveTranslationScreen
import com.example.ui.theme.SATMessengerTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class PollsAndTranslationTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun messagePollHelpers_countVotesAndUniqueVotersAccurately() {
        val poll = Message(
            id = "poll_1",
            chatId = "chat_1",
            senderId = "alice",
            senderName = "Alice",
            type = "poll",
            pollQuestion = "Best launch day?",
            pollOptions = listOf("Monday", "Wednesday", "Friday"),
            pollVotes = mapOf(
                "alice" to listOf("0", "2"),
                "bob" to listOf("2"),
                "charlie" to listOf("99") // invalid index ignored
            ),
            pollAllowMultiple = true,
            pollClosed = false
        )

        assertEquals(1, poll.getPollOptionVoteCount(0))
        assertEquals(0, poll.getPollOptionVoteCount(1))
        assertEquals(2, poll.getPollOptionVoteCount(2))
        assertTrue(poll.hasUserVotedOption("alice", 0))
        assertFalse(poll.hasUserVotedOption("alice", 1))
        assertTrue(poll.hasUserVotedOption("bob", 2))
        assertEquals(3, poll.totalPollVotes())
        assertEquals(2, poll.uniquePollVoterCount())
    }

    @Test
    fun parseTranslationResultJson_parsesValidAndRejectsEmpty() {
        val parsed = parseTranslationResultJson(
            """{"detectedLanguage":"Spanish","translatedText":"Hello team!"}"""
        )
        assertEquals("Spanish", parsed.detectedLanguage)
        assertEquals("Hello team!", parsed.translatedText)

        var threw = false
        try {
            parseTranslationResultJson("""{"detectedLanguage":"French","translatedText":"   "}""")
        } catch (_: IllegalStateException) {
            threw = true
        }
        assertTrue(threw)
    }

    @Test
    fun findSupportedLanguageByCode_returnsMatchOrEnglishFallback() {
        assertEquals("Shona", findSupportedLanguageByCode("sn").displayName)
        assertEquals("Spanish", findSupportedLanguageByCode("ES").displayName)
        assertEquals("English", findSupportedLanguageByCode("unknown").displayName)
    }

    @Test
    fun createPollDialog_validatesInputAndSubmitsPoll() {
        var submitted: Triple<String, List<String>, Boolean>? = null

        composeRule.setContent {
            SATMessengerTheme {
                CreatePollDialog(
                    onDismiss = {},
                    onCreatePoll = { q, opts, multi ->
                        submitted = Triple(q, opts, multi)
                    }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("poll_submit_button").performClick()
        composeRule.onNodeWithTag("poll_error_text").assertIsDisplayed()

        composeRule.onNodeWithTag("poll_question_input").performScrollTo().performTextInput("Dinner spot?")
        composeRule.onNodeWithTag("poll_option_input_0").performScrollTo().performTextInput("Pizza")
        composeRule.onNodeWithTag("poll_submit_button").performClick()
        composeRule.onNodeWithTag("poll_error_text").assertIsDisplayed()

        composeRule.onNodeWithTag("poll_option_input_1").performScrollTo().performTextInput("Sushi")
        composeRule.onNodeWithTag("poll_allow_multiple_switch").performScrollTo().performClick()
        composeRule.onNodeWithTag("poll_submit_button").performClick()

        assertEquals(Triple("Dinner spot?", listOf("Pizza", "Sushi"), true), submitted)
    }

    @Test
    fun messageBubble_rendersPollOptionsAndHandlesVoteAndClose() {
        var votedIndex = -1
        var closed = false
        val pollMessage = Message(
            id = "p_ui",
            chatId = "c1",
            senderId = "alice",
            senderName = "Alice",
            type = "poll",
            text = "Preferred time?",
            pollQuestion = "Preferred time?",
            pollOptions = listOf("09:00", "15:00"),
            pollVotes = mapOf("bob" to listOf("0")),
            pollAllowMultiple = false,
            pollClosed = false
        )

        composeRule.setContent {
            SATMessengerTheme {
                Box(modifier = Modifier.size(width = 411.dp, height = 800.dp)) {
                    MessageBubble(
                        message = pollMessage,
                        isOutgoing = true,
                        currentUserId = "alice",
                        onVotePoll = { votedIndex = it },
                        onClosePoll = { closed = true }
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("poll_card_p_ui", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("poll_option_p_ui_1", useUnmergedTree = true).performClick()
        assertEquals(1, votedIndex)
        composeRule.onNodeWithTag("poll_close_button_p_ui", useUnmergedTree = true).performClick()
        assertTrue(closed)
    }

    @Test
    fun messageBubble_showsTranslationStatesAndToggleOriginal() {
        var toggled = false
        val msg = Message(
            id = "t_msg",
            chatId = "c1",
            senderId = "bob",
            senderName = "Bob",
            type = "text",
            text = "Bonjour équipe"
        )

        composeRule.setContent {
            SATMessengerTheme {
                Box(modifier = Modifier.size(width = 411.dp, height = 800.dp)) {
                    MessageBubble(
                        message = msg,
                        isOutgoing = false,
                        currentUserId = "alice",
                        translationState = MessageTranslationUiState.Translated(
                            detectedSourceLanguage = "French",
                            targetLanguage = "English",
                            translatedText = "Hello team",
                            showOriginal = false
                        ),
                        onToggleShowOriginal = { toggled = true }
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("translation_block_t_msg", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("translated_text_t_msg", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("toggle_translation_t_msg", useUnmergedTree = true).performClick()
        assertTrue(toggled)
    }

    @Test
    fun liveTranslationScreen_supportsSwapAndPhraseTranslation() {
        var swapped = false
        var translatedPhrase = ""

        composeRule.setContent {
            SATMessengerTheme {
                LiveTranslationScreen(
                    languageACode = "en",
                    languageBCode = "es",
                    voiceState = LiveTranslationVoiceState.Idle,
                    phraseState = LivePhraseTranslationState.Success(
                        sourceLanguage = "English",
                        targetLanguage = "Spanish",
                        originalText = "Good morning",
                        translatedText = "Buenos días"
                    ),
                    onSelectLanguageA = {},
                    onSelectLanguageB = {},
                    onSwapLanguages = { swapped = true },
                    onStartVoiceSession = {},
                    onStopVoiceSession = {},
                    onTranslatePhrase = { translatedPhrase = it },
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("live_lang_swap_button").performClick()
        assertTrue(swapped)

        composeRule.onNodeWithTag("live_phrase_result_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("live_phrase_input").performScrollTo().performTextInput("Good morning")
        composeRule.onNodeWithTag("live_phrase_translate_button").performScrollTo().performClick()
        assertEquals("Good morning", translatedPhrase)
    }
}
