package com.kasho.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextClearance
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.core.app.ApplicationProvider
import com.kasho.app.KashoApp
import com.kasho.app.data.db.entity.TransactionType
import com.kasho.app.domain.FinanceCalculator
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Matches visible text ignoring the Unicode bidi isolates that wrap formatted amounts. */
fun hasCleanText(expected: String) = SemanticsMatcher("clean text == $expected") { node ->
    node.config.getOrNull(SemanticsProperties.Text)?.any { it.text.replace("\u2066", "").replace("\u2069", "") == expected } == true
}

/** End-to-end UI flows on the real app with a real database. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xhdpi")
class UiFlowTest {
    @get:Rule val compose = createComposeRule()
    private val app get() = ApplicationProvider.getApplicationContext<KashoApp>()

    private fun launch() {
        UiFixtures.reset(app.container)
        UiFixtures.seed(app.container)
        compose.setContent {
            val data by app.container.data.collectAsStateWithLifecycle()
            KashoRoot(data, null) {}
        }
        compose.waitForIdle()
    }

    private fun settle() {
        compose.mainClock.advanceTimeBy(1_000)
        compose.waitForIdle()
    }

    /** Room loads on background threads that Compose idling can't see, so wait for the UI. */
    private fun awaitTag(tag: String) = compose.waitUntil(20_000) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
    private fun awaitText(text: String) = compose.waitUntil(20_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    @Test fun addExpenseThroughQuickAdd() {
        launch()
        val before = app.container.data.value!!
        val cashId = before.settings.defaultWalletId!!
        val cashBefore = before.balances[cashId]!!

        compose.onNodeWithContentDescription("Quick add").performClick()
        compose.waitUntil(20_000) { compose.onAllNodesWithTag("more_details").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("more_details").performScrollTo().performClick()
        settle(); awaitTag("amount_input")
        compose.onNodeWithTag("amount_input").performTextInput("12.75")
        compose.onNodeWithText("What was it for?").performTextInput("Pharmacy")
        compose.onNodeWithText("Health").performClick()
        compose.onNodeWithText("Save").performClick()
        settle()
        compose.waitUntil(20_000) { app.container.data.value!!.transactions.any { it.title == "Pharmacy" } }

        // The new record is listed first in Activity, and every number updated consistently.
        // Saving returns to the quick-expense screen; go back home to reach the tabs.
        compose.onAllNodes(androidx.compose.ui.test.hasContentDescription("Back"))[0].performClick(); compose.mainClock.advanceTimeBy(800); compose.waitForIdle()
        compose.onNodeWithTag("tab_activity").performClick(); settle(); awaitText("Pharmacy")
        // During the tab cross-fade both screens can briefly hold the record: check the visible one.
        compose.waitUntil(20_000) { compose.onAllNodesWithTag("tab_activity").fetchSemanticsNodes().isNotEmpty() && compose.onAllNodesWithText("Pharmacy").fetchSemanticsNodes().size == 1 }
        compose.onNodeWithText("Pharmacy").assertIsDisplayed()
        val after = app.container.data.value!!
        val tx = after.transactions.first { it.title == "Pharmacy" }
        assertEquals(TransactionType.EXPENSE, tx.type)
        assertEquals(1275L, tx.amountMinor)
        assertEquals(cashBefore - 1275L, after.balances[cashId])
        val monthBefore = FinanceCalculator.periodSummary(before.transactions, 0L..Long.MAX_VALUE - 1, before.base, before.rates)
        val monthAfter = FinanceCalculator.periodSummary(after.transactions, 0L..Long.MAX_VALUE - 1, after.base, after.rates)
        assertEquals(monthBefore.expense + 1275L, monthAfter.expense)
        assertEquals(monthBefore.income, monthAfter.income)
    }

    @Test fun editAndDeleteExpenseThroughUi() {
        launch()
        compose.onNodeWithTag("tab_activity").performClick(); settle()
        awaitText("Coffee")
        compose.onNodeWithText("Coffee").performClick(); settle(); awaitTag("amount_input")
        awaitText("Edit expense") // the editor loads the record on a background thread
        compose.onNodeWithText("Edit expense").assertIsDisplayed()
        compose.onNodeWithTag("amount_input").performTextClearance()
        compose.onNodeWithTag("amount_input").performTextInput("6")
        compose.onNodeWithText("Save").performClick(); settle()
        compose.waitUntil(20_000) { app.container.data.value!!.transactions.first { it.title == "Coffee" }.amountMinor == 600L }
        assertEquals(600L, app.container.data.value!!.transactions.first { it.title == "Coffee" }.amountMinor)
        awaitText("Coffee")

        compose.onNodeWithText("Coffee").performClick(); settle(); awaitTag("amount_input")
        compose.onNodeWithContentDescription("Delete").performClick(); settle()
        compose.onNodeWithText("Delete record?").assertIsDisplayed()
        compose.onNodeWithTag("confirm_button").performClick(); settle()
        compose.waitUntil(20_000) { app.container.data.value!!.transactions.none { it.title == "Coffee" } }
        assertEquals(null, app.container.data.value!!.transactions.firstOrNull { it.title == "Coffee" })
    }

    @Test fun invalidAmountShowsClearError() {
        launch()
        compose.onNodeWithContentDescription("Quick add").performClick()
        compose.waitUntil(20_000) { compose.onAllNodesWithTag("more_details").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("add_income_link").performScrollTo().performClick(); settle(); awaitTag("amount_input")
        compose.onNodeWithText("Save").performClick(); settle()
        compose.onNodeWithText("Enter a valid amount.").assertIsDisplayed()
    }
}
