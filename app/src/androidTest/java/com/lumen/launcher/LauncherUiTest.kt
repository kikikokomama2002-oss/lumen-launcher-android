package com.lumen.launcher

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.lumen.launcher.domain.model.LauncherPreferences
import com.lumen.launcher.ui.onboarding.OnboardingFlow
import com.lumen.launcher.ui.theme.LumenTheme
import com.lumen.launcher.util.ColorTonalGenerator
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class LauncherUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun onboardingFlow_advancesThroughStepsAndCompletes() {
        var completed = false
        composeRule.setContent {
            LumenTheme(
                palette = ColorTonalGenerator.DefaultLightFallback,
                preferences = LauncherPreferences(),
                blurredWallpaper = null,
                grainTile = null,
                reducedMotion = true
            ) {
                OnboardingFlow(
                    hasNotificationListener = false,
                    hasAccessibilityEnabled = false,
                    isDefaultLauncher = false,
                    onRequestNotificationListener = {},
                    onRequestAccessibility = {},
                    onRequestDefaultLauncher = {},
                    onComplete = { completed = true }
                )
            }
        }

        composeRule.onNodeWithText("Welcome to Lumen").assertIsDisplayed()
        composeRule.onNodeWithText("Continue").performClick()
        composeRule.onNodeWithText("Badges & Media Controls").assertIsDisplayed()
        composeRule.onNodeWithText("Continue").performClick()
        composeRule.onNodeWithText("Optional Gesture Helper").assertIsDisplayed()
        composeRule.onNodeWithText("Continue").performClick()
        composeRule.onNodeWithText("Set Lumen as Home").assertIsDisplayed()
        composeRule.onNodeWithText("Enter Lumen").performClick()

        assertTrue(completed)
    }
}
