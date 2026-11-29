package com.kasho.app.ui

import androidx.test.core.app.ApplicationProvider
import com.kasho.app.KashoApp
import com.kasho.app.ui.appearance.AppearanceCheck
import com.kasho.app.ui.appearance.AppearanceConfig
import com.kasho.app.ui.appearance.ColorMath
import com.kasho.app.ui.appearance.ColorToken
import com.kasho.app.ui.appearance.SavedTheme
import com.kasho.app.ui.appearance.SectionToken
import com.kasho.app.ui.appearance.ThemePreset
import com.kasho.app.ui.appearance.UiDensity
import com.kasho.app.ui.glass.glassColorsFor
import com.kasho.app.ui.theme.resolveAppearance
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppearanceModelTest {

    @Test fun everyReadyMadeThemeIsReadableInBothModes() {
        ThemePreset.all.forEach { p ->
            val issues = AppearanceCheck.issuesBothModes(AppearanceConfig(presetId = p.id))
            assertTrue("${p.id}: $issues", issues.isEmpty())
        }
    }

    @Test fun defaultsReproduceTheStandardLook() {
        val r = resolveAppearance(false, AppearanceConfig())
        assertEquals("#8C2540", ColorMath.toHex(r.scheme.primary))
        assertEquals("#DD7489", ColorMath.toHex(resolveAppearance(true, AppearanceConfig()).scheme.primary))
    }

    @Test fun storesAndRestoresEverything() {
        val c = AppearanceConfig(
            presetId = "ocean_blue", fontScale = 1.15f, uiScale = 0.9f, cardScale = 1.1f, buttonScale = 0.9f, iconScale = 1.2f,
            density = UiDensity.COMPACT,
            light = mapOf(ColorToken.PRIMARY.key to "#1B5AA6"), dark = mapOf(SectionToken.DEBT_TOTAL.key to "#FFFFFF"),
            saved = listOf(SavedTheme("Mine", AppearanceConfig(presetId = "emerald"))),
        )
        assertEquals(c, AppearanceConfig.decode(AppearanceConfig.encode(c)))
        assertEquals(AppearanceConfig(), AppearanceConfig.decode("not json"))
        val clamped = AppearanceConfig.decode("""{"fontScale":9,"uiScale":0.1,"light":{"primary":"zzz"}}""")
        assertEquals(AppearanceConfig.FONT_MAX, clamped.fontScale)
        assertEquals(AppearanceConfig.UI_MIN, clamped.uiScale)
        assertTrue(clamped.light.isEmpty())

        val app = ApplicationProvider.getApplicationContext<KashoApp>()
        runBlocking {
            app.container.settings.setAppearance(c)
            assertEquals(c, app.container.settings.current().appearance)
            app.container.settings.setAppearance(AppearanceConfig())
        }
    }

    @Test fun unreadableColoursAreRefusedAndCanBeFixed() {
        // Near-white text on the light pearl background: unreadable.
        val bad = AppearanceConfig(light = mapOf(ColorToken.TEXT.key to "#F0F0F0", SectionToken.PRODUCT_PRICE.key to "#FFE0E0"))
        val issues = AppearanceCheck.issues(bad, dark = false).map { it.key }
        assertTrue(ColorToken.TEXT.key in issues)
        assertTrue(SectionToken.PRODUCT_PRICE.key in issues)
        val fixed = AppearanceCheck.autoFix(bad, dark = false)
        assertTrue(AppearanceCheck.issues(fixed, dark = false).isEmpty())
        // The fix keeps the user's hue family (a reddish price stays reddish).
        val price = fixed.color(SectionToken.PRODUCT_PRICE.key, false)!!
        assertTrue(price.red > price.blue)
        // Dark mode is untouched.
        assertTrue(fixed.dark.isEmpty())
    }

    @Test fun buttonTextFollowsTheButtonColour() {
        val yellow = AppearanceConfig(light = mapOf(ColorToken.BUTTON.key to "#F5D76E"))
        val g = glassColorsFor(false, yellow)
        assertNotEquals(androidx.compose.ui.graphics.Color.White, g.onAccent) // dark text on a light button
        assertTrue(AppearanceCheck.issues(yellow, false).none { it.key == ColorToken.BUTTON.key })
    }
}
