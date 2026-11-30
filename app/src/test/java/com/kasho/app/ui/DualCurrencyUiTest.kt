package com.kasho.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.core.app.ApplicationProvider
import com.kasho.app.KashoApp
import com.kasho.app.core.money.CurrencyCode
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xhdpi")
class DualCurrencyUiTest {
    @get:Rule val compose = createComposeRule()
    private val app get() = ApplicationProvider.getApplicationContext<KashoApp>()

    private fun settle() { compose.mainClock.advanceTimeBy(800); compose.waitForIdle() }
    private fun awaitTag(t: String) = compose.waitUntil(20_000) { compose.onAllNodesWithTag(t).fetchSemanticsNodes().isNotEmpty() }

    @Test fun chooseSecondCurrencyInSettingsThenSeeConversions() {
        UiFixtures.reset(app.container)
        UiFixtures.seed(app.container)
        compose.setContent {
            val data by app.container.data.collectAsStateWithLifecycle()
            KashoRoot(data, null) {}
        }
        settle()
        // Settings -> Currencies -> second currency = LBP
        compose.onNodeWithContentDescription("Settings").performClick(); settle()
        compose.onNodeWithTag("settings_currencies").performClick(); settle()
        awaitTag("secondary_currency")
        compose.onNodeWithTag("secondary_currency").performClick(); settle()
        compose.onNodeWithText("LBP · Lebanese Pound").performScrollTo().performClick(); settle()
        compose.waitUntil(20_000) { app.container.data.value?.settings?.secondaryCurrency == CurrencyCode.LBP }
        compose.onNode(hasCleanText("1 USD = 89,500 LBP")).assertIsDisplayed()

        // New expense: the converted amount and the rate are shown live.
        compose.onNodeWithContentDescription("Back").performClick(); settle()
        compose.onNodeWithContentDescription("Back").performClick(); settle()
        compose.onNodeWithContentDescription("Quick add").performClick(); settle()
        compose.waitUntil(20_000) { compose.onAllNodesWithTag("more_details").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("more_details").performScrollTo().performClick(); settle()
        awaitTag("amount_input")
        compose.onNodeWithTag("amount_input").performTextInput("100")
        settle()
        compose.onNode(hasCleanText("≈ 8,950,000 LBP  ·  1 USD = 89,500 LBP")).assertIsDisplayed()
        compose.onNodeWithText("Save").performClick(); settle()
        compose.waitUntil(20_000) { app.container.data.value!!.transactions.any { it.amountMinor == 10_000L && it.title == "Other" } }
        val t = app.container.data.value!!.transactions.first { it.amountMinor == 10_000L && it.title == "Other" }
        assertEquals(8_950_000L, t.secondAmountMinor)
        assertEquals("89500", t.secondRate)

        // Reports can be switched to the second currency.
        compose.onAllNodes(androidx.compose.ui.test.hasContentDescription("Back"))[0].performClick(); compose.mainClock.advanceTimeBy(800); compose.waitForIdle()
        compose.onNodeWithTag("tab_reports").performClick(); settle()
        compose.waitUntil(20_000) { compose.onAllNodesWithTag("report_secondary").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("report_secondary").performClick(); settle()
        compose.onAllNodesWithText("LBP", substring = true).fetchSemanticsNodes().isNotEmpty().let { assert(it) }
    }


    /** Lebanese habit: typing 100 in LBP saves 100,000 LBP, and the field says so. */
    @Test fun lbpIsTypedInThousands() {
        UiFixtures.reset(app.container)
        UiFixtures.seed(app.container)
        compose.setContent {
            val data by app.container.data.collectAsStateWithLifecycle()
            KashoRoot(data, null) {}
        }
        settle()
        compose.onNodeWithContentDescription("Quick add").performClick(); settle()
        compose.waitUntil(20_000) { compose.onAllNodesWithTag("more_details").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("more_details").performScrollTo().performClick(); settle()
        awaitTag("amount_input")
        compose.onNodeWithText("USD").performClick(); settle()
        compose.onNodeWithText("Lebanese Pound").performScrollTo().performClick(); settle()
        compose.onNodeWithTag("amount_input").performTextInput("100"); settle()
        compose.onNode(hasCleanText("= 100,000 LBP")).assertIsDisplayed()
        compose.onNodeWithText("Save").performClick(); settle()
        compose.waitUntil(20_000) { app.container.data.value!!.transactions.any { it.currency == CurrencyCode.LBP && it.amountMinor == 100_000L } }
    }
}
