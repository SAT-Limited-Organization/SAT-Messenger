package com.example.ui.screens.profile

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.PrivacySettings
import com.example.data.model.UserProfile
import com.example.data.repository.ThemePreferencesRepository
import com.example.ui.theme.SATMessengerTheme
import com.example.ui.theme.SatNavyDark
import com.example.ui.theme.SatSlate50
import com.example.ui.theme.ThemeMode
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h1200dp")
class ThemePreferencesAndUiTest {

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
    fun themePreferencesRepository_persistsAndRestoresAcrossInstances() = runBlocking {
        val prefsFile = File(tempFolder.root, "theme_test.preferences_pb")

        val job1 = SupervisorJob()
        val scope1 = CoroutineScope(job1 + Dispatchers.IO)
        val dataStore1 = PreferenceDataStoreFactory.create(
            scope = scope1,
            produceFile = { prefsFile }
        )
        val repo1 = ThemePreferencesRepository(dataStore1)

        assertEquals(ThemeMode.SYSTEM, repo1.themeModeFlow.first())

        repo1.setThemeMode(ThemeMode.DARK)
        assertEquals(ThemeMode.DARK, repo1.themeModeFlow.first())
        job1.cancelAndJoin()

        val job2 = SupervisorJob()
        val scope2 = CoroutineScope(job2 + Dispatchers.IO)
        val dataStore2 = PreferenceDataStoreFactory.create(
            scope = scope2,
            produceFile = { prefsFile }
        )
        val repo2 = ThemePreferencesRepository(dataStore2)

        assertEquals(ThemeMode.DARK, repo2.themeModeFlow.first())

        repo2.setThemeMode(ThemeMode.LIGHT)
        assertEquals(ThemeMode.LIGHT, repo2.themeModeFlow.first())
        job2.cancelAndJoin()
    }

    @Test
    fun profileScreen_themeToggleSwitchesBetweenSystemLightAndDark() {
        val selectedHistory = mutableListOf<ThemeMode>()

        composeRule.setContent {
            var currentTheme by remember { mutableStateOf(ThemeMode.SYSTEM) }
            SATMessengerTheme(
                darkTheme = when (currentTheme) {
                    ThemeMode.SYSTEM -> false
                    ThemeMode.LIGHT -> false
                    ThemeMode.DARK -> true
                }
            ) {
                ProfileScreen(
                    userProfile = UserProfile(
                        userId = "user-1",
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
                    selectedThemeMode = currentTheme,
                    onSelectThemeMode = { mode ->
                        selectedHistory.add(mode)
                        currentTheme = mode
                    }
                )
            }
        }

        composeRule.onNodeWithTag("theme_settings_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("theme_option_system").performScrollTo().assertIsDisplayed().assertIsSelected()
        composeRule.onNodeWithTag("theme_option_light").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("theme_option_dark").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("theme_option_dark").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("theme_option_dark").assertIsSelected()
        composeRule.onNodeWithTag("theme_active_description")
            .assertTextContains("Low-glare deep navy palette", substring = true)

        composeRule.onNodeWithTag("theme_option_light").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("theme_option_light").assertIsSelected()
        composeRule.onNodeWithTag("theme_active_description")
            .assertTextContains("Crisp daylight surface", substring = true)

        composeRule.onNodeWithTag("theme_option_system").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("theme_option_system").assertIsSelected()

        assertEquals(
            listOf(ThemeMode.DARK, ThemeMode.LIGHT, ThemeMode.SYSTEM),
            selectedHistory
        )
    }

    @Test
    fun satMessengerTheme_appliesDistinctLightAndDarkPalettes() {
        var lightBackground = Color.Unspecified
        var darkBackground = Color.Unspecified

        composeRule.setContent {
            SATMessengerTheme(darkTheme = false) {
                lightBackground = MaterialTheme.colorScheme.background
            }
            SATMessengerTheme(darkTheme = true) {
                darkBackground = MaterialTheme.colorScheme.background
            }
        }

        composeRule.waitForIdle()
        assertEquals(SatSlate50, lightBackground)
        assertEquals(SatNavyDark, darkBackground)
        assertNotEquals(lightBackground, darkBackground)
    }

    @Test
    fun profileScreen_backgroundRunningToggleAndBatterySettingsAction() {
        var backgroundRunning by mutableStateOf(true)
        var batterySettingsClicked = 0

        composeRule.setContent {
            SATMessengerTheme {
                ProfileScreen(
                    userProfile = UserProfile(
                        userId = "user-bg-1",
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
                    backgroundRunningEnabled = backgroundRunning,
                    isBackgroundServiceActive = backgroundRunning,
                    isIgnoringBatteryOptimizations = false,
                    onToggleBackgroundRunning = { backgroundRunning = it },
                    onOpenBatterySettings = { batterySettingsClicked++ }
                )
            }
        }

        composeRule.onNodeWithTag("background_running_switch").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("background_running_status_badge")
            .performScrollTo()
            .assertTextContains("Active")

        composeRule.onNodeWithTag("background_running_switch").performClick()
        composeRule.waitForIdle()
        assertEquals(false, backgroundRunning)
        composeRule.onNodeWithTag("background_running_status_badge")
            .assertTextContains("Paused")

        composeRule.onNodeWithTag("open_battery_settings_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(1, batterySettingsClicked)
    }
}
