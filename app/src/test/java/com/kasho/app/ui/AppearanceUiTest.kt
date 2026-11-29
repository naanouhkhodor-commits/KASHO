package com.kasho.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.core.app.ApplicationProvider
import com.kasho.app.KashoApp
import com.kasho.app.data.settings.ThemeMode
import com.kasho.app.ui.appearance.AppearanceConfig
import com.kasho.app.ui.appearance.ColorToken
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Settings › Customize appearance on the real app: draft + live preview, Apply, Cancel, guard. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xhdpi")
class AppearanceUiTest {
    @get:Rule val compose = createComposeRule()
    private val app get() = ApplicationProvider.getApplicationContext<KashoApp>()

    private fun launch() {
        UiFixtures.reset(app.container)
        UiFixtures.seed(app.container)
        runBlocking { app.container.settings.setThemeMode(ThemeMode.LIGHT) }
        compose.setContent {
            val data by app.container.data.collectAsStateWithLifecycle()
            KashoRoot(data, null) {}
        }
        compose.waitForIdle()
    }

    private fun settle() { compose.mainClock.advanceTimeBy(800); compose.waitForIdle() }
    private fun awaitTag(tag: String) = compose.waitUntil(20_000) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
    private fun saved(): AppearanceConfig = runBlocking { app.container.settings.current().appearance }
    private fun awaitSaved(what: String, cond: (AppearanceConfig) -> Boolean) {
        try {
            compose.waitUntil(40_000) { cond(saved()) }
        } catch (e: Throwable) {
            val apply = compose.onAllNodesWithTag("appearance_apply").fetchSemanticsNodes().map { it.config.toString() }
            throw AssertionError("$what not saved. saved=${saved()} apply=$apply", e)
        }
    }
    private fun scrollTo(tag: String) = compose.onNodeWithTag("appearance_list").performScrollToNode(hasTestTag(tag))

    private fun open() {
        compose.onAllNodes(hasContentDescription("Settings"))[0].performClick(); settle()
        compose.onNodeWithTag("settings_appearance").performScrollTo().performClick(); settle()
        awaitTag("live_preview")
    }

    @Test fun textSizeAndColourApplyOnlyAfterApply() {
        launch(); open()
        compose.onNodeWithTag("text_LARGE").performClick(); settle()
        assertEquals(1f, saved().fontScale) // still a draft
        // Interface slider: set exactly through the accessibility action.
        scrollTo("slider_ui")
        compose.onNodeWithTag("slider_ui").performSemanticsAction(SemanticsActions.SetProgress) { it(0.9f) }; settle()
        // Primary colour by HEX.
        scrollTo("color_primary")
        compose.onNodeWithTag("color_primary").performClick(); settle()
        scrollTo("hex_primary")
        compose.onNodeWithTag("hex_primary").performTextClearance()
        compose.onNodeWithTag("hex_primary").performTextInput("#1B5AA6"); settle()
        compose.onNodeWithTag("appearance_apply").performClick(); settle()
        awaitSaved("font") { it.fontScale == 1.15f }
        val s = saved()
        assertEquals(0.9f, s.uiScale)
        assertEquals("#1B5AA6", s.light[ColorToken.PRIMARY.key])
        assertTrue(s.dark.isEmpty())
        runBlocking { app.container.settings.setAppearance(AppearanceConfig()) }
    }

    @Test fun cancelDiscardsTheDraft() {
        launch(); open()
        scrollTo("preset_emerald")
        compose.onNodeWithTag("preset_emerald").performClick(); settle()
        compose.onNodeWithTag("appearance_cancel").performClick(); settle()
        compose.onNodeWithTag("appearance_apply").assertIsNotEnabled() // nothing left to apply
        assertEquals("burgundy", saved().presetId)
    }

    @Test fun unreadableTextIsBlockedUntilFixed_andThemesCanBeSaved() {
        launch(); open()
        scrollTo("color_text")
        compose.onNodeWithTag("color_text").performClick(); settle()
        scrollTo("hex_text")
        compose.onNodeWithTag("hex_text").performTextClearance()
        compose.onNodeWithTag("hex_text").performTextInput("#F3F1F2"); settle()
        awaitTag("contrast_warning")
        compose.onNodeWithTag("appearance_apply").assertIsNotEnabled()
        compose.onNodeWithText("Fix automatically").performClick(); settle()
        compose.waitUntil(20_000) { compose.onAllNodesWithTag("contrast_warning").fetchSemanticsNodes().isEmpty() }
        // Save it as a personal theme, then apply.
        scrollTo("theme_name")
        compose.onNodeWithTag("theme_name").performTextInput("My look"); settle()
        compose.onNodeWithTag("save_theme").performClick(); settle()
        compose.onNodeWithTag("appearance_apply").performClick(); settle()
        awaitSaved("theme") { it.saved.any { t -> t.name == "My look" } }
        assertTrue(saved().light.containsKey(ColorToken.TEXT.key))
        runBlocking { app.container.settings.setAppearance(AppearanceConfig()) }
    }
}
