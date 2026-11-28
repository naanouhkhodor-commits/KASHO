package com.kasho.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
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
    private fun awaitTag(tag: String) = compose.waitUntil(10_000) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
    private fun awaitText(text: String) = compose.waitUntil(10_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    @Test fun addExpenseThroughQuickAdd() {
        launch()
        val before = app.container.data.value!!
        val cashId = before.settings.defaultWalletId!!
        val cashBefore = before.balances[cashId]!!

        compose.onNodeWithContentDescription("Quick add").performClick()
        compose.onNodeWithText("Add expense").performClick()
        settle(); awaitTag("amount_input")
        compose.onNodeWithTag("amount_input").performTextInput("12.75")
        compose.onNodeWithText("What was it for?").performTextInput("Pharmacy")
        compose.onNodeWithText("Health").performClick()
        compose.onNodeWithText("Save").performClick()
        settle()
        compose.waitUntil(10_000) { app.container.data.value!!.transactions.any { it.title == "Pharmacy" } }

        // The new record is listed first in Activity, and every number updated consistently.
        compose.onNodeWithTag("tab_activity").performClick(); settle(); awaitText("Pharmacy")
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

    @Test fun debtDetailReflectsPaymentsAndSettlement() {
        launch()
        val debt = app.container.data.value!!.debts.first { it.personName == "Ahmad" }
        runBlocking { app.container.debts.addPayment(debt.id, 10_000, null, debt.date, null) }
        compose.onNodeWithTag("tab_debts").performClick(); settle()
        compose.onNodeWithText("Ahmad").performClick(); settle()
        compose.onNode(hasCleanText("Paid $300.00 of $500.00")).assertIsDisplayed()
        // "Settle in full" uses a confirmation dialog, then records the exact remaining amount.
        compose.onNodeWithText("Settle in full").performClick(); settle()
        compose.onNode(hasCleanText("Record a final payment of $200.00 and close this debt?")).assertIsDisplayed()
        compose.onNodeWithTag("confirm_button").performClick(); settle()
        compose.waitUntil(10_000) { app.container.data.value!!.remaining(debt) == 0L }
        settle()
        assertEquals(0L, app.container.data.value!!.remaining(debt))
        compose.onNodeWithText("Fully settled ✓").assertIsDisplayed()
        // Debt payments never become income.
        val income = app.container.data.value!!.transactions.filter { it.type == TransactionType.INCOME }.sumOf { it.amountMinor }
        val stored = runBlocking { app.container.database.transactionDao().getAll() }.filter { it.type == TransactionType.INCOME }.sumOf { it.amountMinor }
        assertEquals(stored, income)
    }

    @Test fun editAndDeleteExpenseThroughUi() {
        launch()
        compose.onNodeWithTag("tab_activity").performClick(); settle()
        compose.onNodeWithText("Coffee").performClick(); settle(); awaitTag("amount_input")
        compose.onNodeWithText("Edit expense").assertIsDisplayed()
        compose.onNodeWithTag("amount_input").performTextClearance()
        compose.onNodeWithTag("amount_input").performTextInput("6")
        compose.onNodeWithText("Save").performClick(); settle()
        compose.waitUntil(10_000) { app.container.data.value!!.transactions.first { it.title == "Coffee" }.amountMinor == 600L }
        assertEquals(600L, app.container.data.value!!.transactions.first { it.title == "Coffee" }.amountMinor)
        awaitText("Coffee")

        compose.onNodeWithText("Coffee").performClick(); settle(); awaitTag("amount_input")
        compose.onNodeWithContentDescription("Delete").performClick(); settle()
        compose.onNodeWithText("Delete record?").assertIsDisplayed()
        compose.onNodeWithTag("confirm_button").performClick(); settle()
        compose.waitUntil(10_000) { app.container.data.value!!.transactions.none { it.title == "Coffee" } }
        assertEquals(null, app.container.data.value!!.transactions.firstOrNull { it.title == "Coffee" })
    }

    @Test fun invalidAmountShowsClearError() {
        launch()
        compose.onNodeWithContentDescription("Quick add").performClick()
        compose.onNodeWithText("Add income").performClick(); settle(); awaitTag("amount_input")
        compose.onNodeWithText("Save").performClick(); settle()
        compose.onNodeWithText("Enter a valid amount.").assertIsDisplayed()
    }
}
