package com.example.ui.screens

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.PrivacySettings
import com.example.data.model.UserProfile
import com.example.data.repository.AuthUiState
import com.example.ui.screens.auth.SignInScreen
import com.example.ui.screens.chats.ChatListScreen
import com.example.ui.screens.legal.TERMS_SECTIONS
import com.example.ui.screens.legal.TermsOfServiceScreen
import com.example.ui.screens.profile.ProfileScreen
import com.example.ui.theme.SATMessengerTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h1200dp")
class TermsOfServiceTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("sat_legal_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    @Test
    fun termsOfServiceScreen_displaysClausesFiltersBySearchAndPersistsAcknowledgment() {
        var manualOpened = false

        assertEquals(8, TERMS_SECTIONS.size)

        composeRule.setContent {
            SATMessengerTheme {
                TermsOfServiceScreen(
                    onBack = {},
                    onOpenManual = { manualOpened = true }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("SAT Messenger Terms of App Service").assertIsDisplayed()
        composeRule.onNodeWithTag("terms_acknowledge_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Acknowledged").assertIsDisplayed()

        composeRule.onNodeWithTag("terms_open_manual_button").performClick()
        composeRule.waitForIdle()
        assertTrue(manualOpened)

        composeRule.onNodeWithTag("terms_search_field").performTextInput("App Check")
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("terms_lazy_column")
            .performScrollToNode(hasTestTag("terms_card_sat_limited_ai"))
        composeRule.onNodeWithTag("terms_card_sat_limited_ai").assertIsDisplayed()
    }

    @Test
    fun signInScreen_displaysTermsButtonAndOpensTerms() {
        var termsOpened = false

        composeRule.setContent {
            SATMessengerTheme {
                SignInScreen(
                    authState = AuthUiState.Unauthenticated,
                    onGoogleSignInClick = {},
                    onOpenTermsOfService = { termsOpened = true }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("signin_terms_button")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()

        assertTrue(termsOpened)
    }

    @Test
    fun profileScreen_andChatListMenu_exposeTermsOfServiceActions() {
        var profileTermsOpened = false

        composeRule.setContent {
            SATMessengerTheme {
                ProfileScreen(
                    userProfile = UserProfile(userId = "u1", displayName = "Alice"),
                    privacySettings = PrivacySettings(userId = "u1"),
                    blockedUsers = emptyList(),
                    onBack = {},
                    onUpdateProfile = { _, _, _ -> },
                    onUpdatePrivacy = { _, _ -> },
                    onUnblockUser = {},
                    onSignOut = {},
                    onDeleteAccount = {},
                    onOpenTermsOfService = { profileTermsOpened = true }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("open_terms_profile_button")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()
        assertTrue(profileTermsOpened)
    }

    @Test
    fun chatListScreen_topOverflowMenuOpensTermsOfService() {
        var chatMenuTermsOpened = false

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
                    onOpenTermsOfService = { chatMenuTermsOpened = true }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("topbar_more_menu_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("open_terms_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        assertTrue(chatMenuTermsOpened)
    }
}
