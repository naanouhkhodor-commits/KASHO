package com.kasho.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.onAllNodesWithTag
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
        compose.waitUntil(20_000) { compose.onAllNodesWithTag("more_details").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("more_details").performScrollTo().performClick()
        shot("en_light_03_add_expense")
        compose.onNodeWithContentDescription("Back").performClick()
        compose.waitForIdle()
        compose.onAllNodes(androidx.compose.ui.test.hasContentDescription("Back"))[0].performClick(); compose.mainClock.advanceTimeBy(800); compose.waitForIdle()
        tab("activity"); shot("en_light_04_activity")
        tab("debts"); shot("en_light_05_debts")
        compose.onNodeWithText("Ahmad").performClick(); shot("en_light_06_debt_detail")
        compose.onNodeWithContentDescription("Back").performClick(); compose.waitForIdle()
        tab("plan"); shot("en_light_07_budget")
        tab("reports"); shot("en_light_09_reports")
        tab("home")
        compose.onNodeWithContentDescription("Settings").performClick(); shot("en_light_10_settings")
        compose.onNodeWithTag("settings_currencies").performClick(); shot("en_light_11_currencies")
        compose.onNodeWithText("Exchange rates").performScrollTo().performClick(); shot("en_light_11b_rates")
        compose.onNodeWithContentDescription("Back").performClick(); compose.waitForIdle()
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
        compose.waitUntil(20_000) { compose.onAllNodesWithTag("more_details").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("more_details").performScrollTo().performClick()
        shot("ar_dark_06_add_expense")
    }

    @Test @Config(qualifiers = "ar-w400dp-h860dp-xhdpi") fun arabicLightHome() {
        launch(arabic = true)
        shot("ar_light_01_home")
        tab("debts")
        compose.onNodeWithText("أحمد").performClick(); shot("ar_light_02_debt_detail")
    }


    private fun debtTour(prefix: String, name: String, addDebt: String) {
        tab("debts"); shot("${prefix}_d1_list")
        compose.onNodeWithText(name).performClick()
        compose.waitUntil(20_000) { compose.onAllNodesWithTag("record_payment").fetchSemanticsNodes().isNotEmpty() }
        shot("${prefix}_d2_detail")
        compose.onAllNodesWithText(if (prefix.startsWith("ar")) "تسديد كامل" else "Settle in full")[0].performClick()
        compose.onNodeWithTag("method_WHISH").performScrollTo().performClick()
        shot("${prefix}_d2b_settle_form")
        compose.onNodeWithText(if (prefix.startsWith("ar")) "إلغاء" else "Cancel").performScrollTo().performClick(); compose.waitForIdle()
        compose.onAllNodes(androidx.compose.ui.test.hasScrollAction())[0].performScrollToNode(androidx.compose.ui.test.hasTestTag("product_form"))
        shot("${prefix}_d3_detail_products")
        compose.onNodeWithTag("record_payment").let { }
        compose.onAllNodes(androidx.compose.ui.test.hasScrollAction())[0].performScrollToNode(androidx.compose.ui.test.hasTestTag("delete_debt"))
        shot("${prefix}_d4_detail_bottom")
        compose.onAllNodes(androidx.compose.ui.test.hasScrollAction())[0].performScrollToNode(androidx.compose.ui.test.hasTestTag("record_payment"))
        compose.onNodeWithTag("record_payment").performClick()
        shot("${prefix}_d5_payment_form")
        compose.onNodeWithContentDescription(backLabel(prefix)).performClick(); compose.waitForIdle()
        compose.onNodeWithTag("add_debt_fab").performClick()
        compose.waitUntil(20_000) { compose.onAllNodesWithTag("debt_person").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("debt_person").performTextInput(addDebt)
        compose.onNodeWithTag("product_name").performScrollTo().performTextInput(if (prefix.startsWith("ar")) "هاتف" else "Phone")
        compose.onNodeWithTag("product_price").performTextInput("250")
        compose.onNodeWithTag("product_save").performScrollTo().performClick(); compose.waitForIdle()
        compose.onNodeWithTag("product_name").performTextInput(if (prefix.startsWith("ar")) "سماعات" else "Headphones")
        compose.onNodeWithTag("product_price").performTextInput("50")
        compose.onNodeWithTag("product_form").performScrollTo()
        shot("${prefix}_d6_editor_products")
        compose.onAllNodes(androidx.compose.ui.test.hasScrollAction())[0].performScrollToNode(androidx.compose.ui.test.hasTestTag("debt_person"))
        shot("${prefix}_d7_editor_top")
        compose.onNodeWithTag("product_date").performScrollTo().performClick()
        shot("${prefix}_d8_date_picker")
    }

    private fun backLabel(prefix: String) = if (prefix.startsWith("ar")) "رجوع" else "Back"

    private fun todayTour(prefix: String) {
        compose.onNodeWithTag("home_add_expense").performClick(); shot("${prefix}_t1_quick_expense")
        compose.onNodeWithTag("amount_input").performTextInput("8.75")
        compose.onNodeWithTag("quick_add_button").performClick(); shot("${prefix}_t2_quick_added")
    }

    @Test fun todayEnglishLight() { launch(); todayTour("en_light") }

    @Test @Config(qualifiers = "ar-w400dp-h860dp-night-xhdpi") fun todayArabicDark() { launch(arabic = true); todayTour("ar_dark") }

    private fun aboutTour(prefix: String, settings: String, about: String, privacy: String) {
        compose.onNodeWithContentDescription(settings).performClick(); shot("${prefix}_p1_settings")
        compose.onNodeWithText(about).performScrollTo().performClick(); shot("${prefix}_p2_about")
        compose.onNodeWithText(privacy).performScrollTo().performClick(); shot("${prefix}_p3_privacy")
    }

    @Test fun aboutEnglishLight() { launch(); aboutTour("en_light", "Settings", "About", "Privacy policy") }

    @Test @Config(qualifiers = "ar-w400dp-h860dp-night-xhdpi") fun aboutArabicDark() { launch(arabic = true); aboutTour("ar_dark", "الإعدادات", "حول التطبيق", "سياسة الخصوصية") }

    private fun appearanceTour(prefix: String, settings: String) {
        compose.onNodeWithContentDescription(settings).performClick()
        compose.onNodeWithTag("settings_appearance").performScrollTo().performClick()
        compose.waitUntil(20_000) { compose.onAllNodesWithTag("live_preview").fetchSemanticsNodes().isNotEmpty() }
        shot("${prefix}_a1_appearance")
        compose.onNodeWithTag("appearance_list").performScrollToNode(androidx.compose.ui.test.hasTestTag("preset_ocean_blue"))
        shot("${prefix}_a2_themes")
        compose.onNodeWithTag("appearance_list").performScrollToNode(androidx.compose.ui.test.hasTestTag("color_primary"))
        compose.onNodeWithTag("color_primary").performClick()
        compose.onNodeWithTag("appearance_list").performScrollToNode(androidx.compose.ui.test.hasTestTag("hex_primary"))
        shot("${prefix}_a3_color_picker")
    }

    @Test fun appearanceEnglishLight() { launch(); appearanceTour("en_light", "Settings") }

    @Test @Config(qualifiers = "ar-w400dp-h860dp-night-xhdpi") fun appearanceArabicDark() { launch(arabic = true); appearanceTour("ar_dark", "الإعدادات") }

    /** Every added language renders the home screen in its own words (Persian RTL, Chinese). */
    @Test @Config(qualifiers = "fa-w400dp-h860dp-night-xhdpi") fun persianDark() {
        launch(); compose.onNodeWithText("خانه").assertExists(); shot("fa_dark_01_home")
        tab("debts"); shot("fa_dark_02_debts")
    }

    @Test @Config(qualifiers = "zh-rCN-w400dp-h860dp-xhdpi") fun chineseLight() {
        launch(); compose.onNodeWithText("首页").assertExists(); shot("zh_light_01_home")
        tab("reports"); shot("zh_light_02_reports")
    }

    /** The language list fits and scrolls; onboarding offers every language too. */
    @Test fun languageMenus() {
        launch(seed = false)
        compose.onNodeWithTag("onboarding_language").performClick(); compose.waitForIdle()
        compose.onNodeWithText("简体中文").performScrollTo().assertExists()
        shot("en_light_lang_onboarding")
        compose.onNodeWithText("Français").performClick(); compose.waitForIdle()
    }

    @Test @Config(qualifiers = "ar-w400dp-h860dp-night-xhdpi") fun languageMenuSettingsArabic() {
        launch(arabic = true)
        compose.onNodeWithContentDescription("الإعدادات").performClick(); compose.waitForIdle()
        compose.onNodeWithText("اللغة").performScrollTo().performClick(); compose.waitForIdle()
        shot("ar_dark_lang_settings")
        compose.onNodeWithText("Bahasa Indonesia").performScrollTo().assertExists()
    }

    /** Recurring expense: added once, recorded for this month right away, listed with its day. */
    @Test @Config(qualifiers = "ar-w400dp-h860dp-night-xhdpi") fun recurringArabic() {
        launch(arabic = true)
        val app = ApplicationProvider.getApplicationContext<KashoApp>()
        compose.onNodeWithContentDescription("الإعدادات").performClick(); compose.waitForIdle()
        compose.onNodeWithTag("settings_recurring").performScrollTo().performClick(); compose.waitForIdle()
        shot("ar_dark_r1_recurring_empty")
        compose.onNodeWithTag("recurring_add").performClick(); compose.waitForIdle()
        compose.onNodeWithTag("recurring_title").performTextInput("إيجار")
        compose.onNodeWithTag("recurring_amount").performTextInput("300")
        shot("ar_dark_r2_recurring_new")
        compose.onNodeWithTag("recurring_save").performClick()
        compose.waitUntil(20_000) { kotlinx.coroutines.runBlocking { app.container.database.recurringDao().getAll() }.isNotEmpty() }
        compose.mainClock.advanceTimeBy(1_000); compose.waitForIdle()
        shot("ar_dark_r3_recurring_list")
    }

    @Test @Config(qualifiers = "ar-w400dp-h860dp-night-xhdpi") fun lockScreenArabic() {
        val app = ApplicationProvider.getApplicationContext<KashoApp>()
        UiFixtures.reset(app.container)
        UiFixtures.seed(app.container, arabic = true)
        kotlinx.coroutines.runBlocking { app.container.settings.setAppLock(true) }
        compose.setContent {
            val data by app.container.data.collectAsStateWithLifecycle()
            KashoRoot(data, null, locked = true, onUnlock = {}) {}
        }
        compose.waitUntil(20_000) { compose.onAllNodesWithTag("lock_screen").fetchSemanticsNodes().isNotEmpty() }
        shot("ar_dark_lock")
        kotlinx.coroutines.runBlocking { app.container.settings.setAppLock(false) }
    }

    /** The whole app with a custom look: Ocean Blue, large text, compact spacing, custom debt colours. */
    @Test @Config(qualifiers = "ar-w400dp-h860dp-night-xhdpi") fun customThemeEverywhere() {
        val app = ApplicationProvider.getApplicationContext<KashoApp>()
        UiFixtures.reset(app.container)
        UiFixtures.seed(app.container, arabic = true)
        kotlinx.coroutines.runBlocking {
            app.container.settings.setAppearance(
                com.kasho.app.ui.appearance.AppearanceConfig(
                    presetId = "ocean_blue", fontScale = 1.15f, density = com.kasho.app.ui.appearance.UiDensity.COMPACT,
                    dark = mapOf("debt_total" to "#79AEF5", "product_price" to "#F5D76E", "date_icon" to "#5ACB95"),
                ),
            )
        }
        compose.setContent {
            val data by app.container.data.collectAsStateWithLifecycle()
            KashoRoot(data, null) {}
        }
        compose.waitForIdle()
        shot("custom_01_home")
        tab("debts"); compose.onNodeWithText("أحمد").performClick()
        compose.waitUntil(20_000) { compose.onAllNodesWithTag("record_payment").fetchSemanticsNodes().isNotEmpty() }
        shot("custom_02_debt_detail")
        kotlinx.coroutines.runBlocking { app.container.settings.setAppearance(com.kasho.app.ui.appearance.AppearanceConfig()) }
    }

    @Test fun debtsEnglishLight() { launch(); debtTour("en_light", "Ahmad", "Karim") }

    @Test @Config(qualifiers = "ar-w400dp-h860dp-night-xhdpi") fun debtsArabicDark() { launch(arabic = true); debtTour("ar_dark", "أحمد", "كريم") }


    @Test fun dualCurrencyTour() {
        launch()
        kotlinx.coroutines.runBlocking { app().container.settings.setSecondaryCurrency(com.kasho.app.core.money.CurrencyCode.LBP) }
        compose.waitUntil(20_000) { app().container.data.value?.settings?.secondaryCurrency != null }
        // Freeze LBP rates for the seeded records like the app does on start.
        kotlinx.coroutines.runBlocking { app().container.backfillSnapshots() }
        shot("dual_01_home")
        tab("activity"); shot("dual_02_activity")
        tab("debts")
        compose.onNodeWithText("Ahmad").performClick()
        compose.waitUntil(20_000) { compose.onAllNodesWithTag("record_payment").fetchSemanticsNodes().isNotEmpty() }
        shot("dual_03_debt_detail")
        compose.onNodeWithContentDescription("Back").performClick(); compose.waitForIdle()
        tab("reports"); shot("dual_04_reports")
        tab("home")
        compose.onNodeWithContentDescription("Settings").performClick(); compose.waitForIdle()
        compose.onNodeWithTag("settings_currencies").performClick()
        compose.waitUntil(20_000) { compose.onAllNodesWithTag("pair_rate").fetchSemanticsNodes().isNotEmpty() }
        shot("dual_05_currencies")
    }

    private fun app() = ApplicationProvider.getApplicationContext<KashoApp>()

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
