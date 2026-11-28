package com.kasho.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.kasho.app.KashoApp
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Renders the real app (real database, real navigation) and walks through the main
 * screens. Run with KASHO_SCREENSHOTS=1 to write PNGs to docs/screenshots for review.
 */
@OptIn(ExperimentalRoborazziApi::class, ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xhdpi")
class AppScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private fun launch(seed: Boolean = true, arabic: Boolean = false) {
        val app = ApplicationProvider.getApplicationContext<KashoApp>()
        UiFixtures.reset(app.container)
        if (seed) UiFixtures.seed(app.container, arabic)
        compose.setContent {
            val data by app.container.data.collectAsStateWithLifecycle()
            KashoRoot(data, null) {}
        }
        compose.waitForIdle()
    }

    private fun shot(name: String) {
        compose.mainClock.advanceTimeBy(1_500)
        compose.waitForIdle()
        captureScreenRoboImage("${System.getProperty("roborazzi.output.dir") ?: "build/screenshots"}/$name.png")
    }

    private fun tab(route: String) {
        compose.onNodeWithTag("tab_$route").performClick()
        compose.waitForIdle()
    }

    @Test fun englishLight() {
        launch()
        shot("en_light_01_home")
        compose.onNodeWithContentDescription("Quick add").performClick()
        shot("en_light_02_quick_add")
        compose.onNodeWithText("Add expense").performClick()
        shot("en_light_03_add_expense")
        compose.onNodeWithContentDescription("Back").performClick()
        compose.waitForIdle()
        tab("activity"); shot("en_light_04_activity")
        tab("debts"); shot("en_light_05_debts")
        compose.onNodeWithText("Ahmad").performClick(); shot("en_light_06_debt_detail")
        compose.onNodeWithContentDescription("Back").performClick(); compose.waitForIdle()
        tab("plan"); shot("en_light_07_budget")
        compose.onNodeWithText("Savings").performClick(); shot("en_light_08_savings")
        tab("reports"); shot("en_light_09_reports")
        tab("home")
        compose.onNodeWithContentDescription("Settings").performClick(); shot("en_light_10_settings")
        compose.onNodeWithText("Exchange rates").performClick(); shot("en_light_11_rates")
        compose.onNodeWithContentDescription("Back").performClick(); compose.waitForIdle()
        compose.onNodeWithText("Backup & restore").performClick(); shot("en_light_12_backup")
    }

    @Test @Config(qualifiers = "ar-w400dp-h860dp-night-xhdpi") fun arabicDark() {
        launch(arabic = true)
        shot("ar_dark_01_home")
        tab("activity"); shot("ar_dark_02_activity")
        tab("debts"); shot("ar_dark_03_debts")
        tab("plan"); shot("ar_dark_04_budget")
        tab("reports"); shot("ar_dark_05_reports")
        tab("home")
        compose.onNodeWithContentDescription("إضافة سريعة").performClick()
        compose.onNodeWithText("إضافة مصروف").performClick()
        shot("ar_dark_06_add_expense")
    }

    @Test @Config(qualifiers = "ar-w400dp-h860dp-xhdpi") fun arabicLightHome() {
        launch(arabic = true)
        shot("ar_light_01_home")
        tab("debts")
        compose.onNodeWithText("أحمد").performClick(); shot("ar_light_02_debt_detail")
    }

    @Test fun onboarding() {
        launch(seed = false)
        shot("en_light_00_onboarding")
        compose.onNodeWithText("Get started").performClick()
        shot("en_light_00b_setup")
    }

    @Test @Config(qualifiers = "w400dp-h860dp-night-xhdpi") fun englishDarkHome() {
        launch()
        shot("en_dark_01_home")
        tab("reports"); shot("en_dark_02_reports")
    }

    @Test @Config(qualifiers = "w320dp-h640dp-xhdpi") fun smallPhoneHome() {
        launch()
        shot("en_small_01_home")
    }

}
