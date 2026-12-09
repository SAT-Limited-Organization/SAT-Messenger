package com.example.ui.screens.manual

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.PrivacySettings
import com.example.data.model.UserProfile
import com.example.data.repository.AuthUiState
import com.example.media.VideoTutorialCatalog
import com.example.ui.screens.auth.SignInScreen
import com.example.ui.screens.profile.ProfileScreen
import com.example.ui.theme.SATMessengerTheme
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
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
class VideoTutorialsTest {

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
    fun bundledTutorialRawMp4Videos_existAndContainValidMp4Headers() {
        assertEquals(6, VideoTutorialCatalog.tutorials.size)
        VideoTutorialCatalog.tutorials.forEach { tutorial ->
            assertEquals(4, tutorial.chapters.size)
            context.resources.openRawResource(tutorial.rawResId).use { stream ->
                val header = ByteArray(12)
                val read = stream.read(header)
                assertTrue("Expected >= 8 bytes for ${tutorial.rawResName}", read >= 8)
                val boxType = String(header, 4, 4)
                assertEquals("ftyp", boxType)
            }
        }

        val adminMatches = VideoTutorialCatalog.filter("admin", "All")
        assertTrue(adminMatches.any { it.id == "groups_communities" })
        val collabMatches = VideoTutorialCatalog.filter("admin", "Collaboration")
        assertEquals(1, collabMatches.size)
        assertEquals("groups_communities", collabMatches.first().id)

        val aiCategory = VideoTutorialCatalog.filter("", "Messaging & AI")
        assertEquals(1, aiCategory.size)
        assertEquals("chats_ai_themes", aiCategory.first().id)
    }

    @Test
    fun videoTutorialsScreen_switchesTutorialsChaptersSpeedAndFiltersPlaylist() {
        var openManualCount = 0

        composeRule.setContent {
            SATMessengerTheme {
                VideoTutorialsScreen(
                    onBack = {},
                    onOpenManual = { openManualCount++ }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tutorial_player_card").assertIsDisplayed()
        composeRule.onNodeWithTag("tutorial_active_title")
            .assertTextContains("Getting Started", substring = true)

        // Cycle playback speed 1.0x -> 1.25x -> 1.5x
        composeRule.onNodeWithTag("tutorial_speed_button").assertTextContains("1.0x").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tutorial_speed_button").assertTextContains("1.25x").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tutorial_speed_button").assertTextContains("1.5x")

        // Jump to Chapter 3 inside active tutorial
        composeRule.onNodeWithTag("tutorial_chapter_2").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Zero-trust Google Auth keeps every workspace private.").assertIsDisplayed()

        // Search and select Groups & Communities tutorial
        composeRule.onNodeWithTag("tutorials_search_field").performScrollTo().performTextInput("Admin")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tutorial_card_groups_communities").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tutorial_active_title")
            .assertTextContains("Groups, Communities, Admins & Invite Links", substring = true)

        // Verify Manual button callback
        composeRule.onNodeWithTag("tutorials_open_manual_button").performClick()
        composeRule.waitForIdle()
        assertEquals(1, openManualCount)
    }

    @Test
    fun signInScreen_exposesVideoTutorials() {
        var signInTutorialsClicks = 0

        composeRule.setContent {
            SATMessengerTheme {
                SignInScreen(
                    authState = AuthUiState.Unauthenticated,
                    onGoogleSignInClick = {},
                    onOpenManual = {},
                    onOpenVideoTutorials = { signInTutorialsClicks++ }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("registration_video_tutorials_button")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        assertEquals(1, signInTutorialsClicks)
    }

    @Test
    fun appManualScreen_exposesVideoTutorials() {
        var manualTutorialsClicks = 0

        composeRule.setContent {
            SATMessengerTheme {
                AppManualScreen(
                    onBack = {},
                    onOpenVideoTutorials = { manualTutorialsClicks++ }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("manual_open_video_tutorials_button")
            .assertIsDisplayed()
            .performClick()
        assertEquals(1, manualTutorialsClicks)
    }

    @Test
    fun profileScreen_exposesVideoTutorials() {
        var profileTutorialsClicks = 0

        composeRule.setContent {
            SATMessengerTheme {
                ProfileScreen(
                    userProfile = UserProfile(
                        userId = "user-tut-1",
                        displayName = "Alex Mercer",
                        email = "alex@sat.com"
                    ),
                    privacySettings = PrivacySettings(),
                    blockedUsers = emptyList(),
                    onBack = {},
                    onUpdateProfile = { _, _, _ -> },
                    onUpdatePrivacy = { _, _ -> },
                    onUnblockUser = {},
                    onSignOut = {},
                    onDeleteAccount = {},
                    onOpenVideoTutorials = { profileTutorialsClicks++ }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("open_video_tutorials_profile_button")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        assertEquals(1, profileTutorialsClicks)
        assertTrue(composeRule.onAllNodesWithTag("open_manual_profile_button").fetchSemanticsNodes().isNotEmpty())
    }
}
