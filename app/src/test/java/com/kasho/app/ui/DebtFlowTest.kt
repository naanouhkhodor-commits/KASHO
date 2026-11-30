package com.kasho.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.core.app.ApplicationProvider
import com.kasho.app.KashoApp
import com.kasho.app.data.db.entity.DebtDirection
import com.kasho.app.ui.components.HapticEvent
import com.kasho.app.ui.components.KashoHaptics
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.Collections

/** End-to-end flows of the redesigned debt section on the real app and database. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xhdpi")
class DebtFlowTest {
    @get:Rule val compose = createComposeRule()
    private val app get() = ApplicationProvider.getApplicationContext<KashoApp>()
    private val haptics: MutableList<HapticEvent> = Collections.synchronizedList(mutableListOf())

    @Before fun recordHaptics() { KashoHaptics.recorder = { haptics += it } }
    @After fun stopRecording() { KashoHaptics.recorder = null }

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
        compose.mainClock.advanceTimeBy(800)
        compose.waitForIdle()
    }

    private fun awaitTag(tag: String) = compose.waitUntil(20_000) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
    private fun awaitText(text: String) = compose.waitUntil(20_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
    private fun awaitData(cond: (com.kasho.app.data.repository.FinanceData) -> Boolean) =
        compose.waitUntil(20_000) { app.container.data.value?.let(cond) == true }

    private fun tag(t: String): SemanticsNodeInteraction = compose.onNodeWithTag(t)
    private fun type(t: String, text: String) = tag(t).apply { performScrollTo(); performTextClearance(); performTextInput(text) }
    private fun scrollList(to: androidx.compose.ui.test.SemanticsMatcher) = compose.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(to)

    private fun openDetail(name: String) {
        tag("tab_debts").performClick(); settle()
        awaitText(name)
        compose.onNodeWithText(name).performClick(); settle()
        awaitTag("record_payment")
    }

    @Test fun createDebtWithSeveralProducts() {
        launch()
        tag("tab_debts").performClick(); settle()
        tag("add_debt_fab").performClick(); settle()
        awaitTag("debt_person")
        type("debt_person", "Karim")

        // One line per product: name · price · date · +
        type("product_name", "Phone"); type("product_price", "250")
        tag("product_save").performScrollTo().performClick(); settle()
        type("product_name", "Headphones"); type("product_price", "50")
        tag("product_save").performScrollTo().performClick(); settle()
        type("product_name", "Charger"); type("product_price", "15")
        tag("product_save").performScrollTo().performClick(); settle()

        tag("debt_total").performScrollTo()
        compose.onNode(hasTestTag("debt_total") and hasCleanText("$315.00")).assertIsDisplayed()

        // Delete one draft product (with confirmation), total updates immediately.
        compose.onAllNodesWithContentDescription("Delete product")[2].performScrollTo().performClick(); settle()
        tag("confirm_button").performClick(); settle()
        compose.onNode(hasTestTag("debt_total") and hasCleanText("$300.00")).assertExists()

        tag("save_debt").performClick(); settle()
        awaitData { d -> d.debts.firstOrNull { it.personName == "Karim" }?.let { k -> d.productsByDebt[k.id]?.size == 2 } == true }
        val d = app.container.data.value!!
        val debt = d.debts.first { it.personName == "Karim" }
        assertEquals(DebtDirection.OWED_TO_ME, debt.direction)
        assertEquals(30_000L, debt.originalAmountMinor)
        assertEquals(listOf("Phone" to 25_000L, "Headphones" to 5_000L), d.productsByDebt[debt.id]!!.map { it.productName to it.totalPriceMinor })
        // Lands on the new debt's details.
        awaitTag("record_payment")
        assertTrue(HapticEvent.MEDIUM in haptics) // product added
        assertTrue(HapticEvent.WARNING in haptics) // delete confirmation
        assertTrue(HapticEvent.SUCCESS in haptics) // debt saved
    }

    @Test fun editAndDeleteProductsOnDetails() {
        launch()
        openDetail("Ahmad")
        val id = app.container.data.value!!.debts.first { it.personName == "Ahmad" }.id

        // Edit the phone: 1 x $400 -> 1 x $380
        scrollList(hasText("Phone"))
        compose.onAllNodesWithContentDescription("Edit product")[0].performClick(); settle()
        awaitTag("product_form")
        type("product_price", "380")
        tag("product_save").performScrollTo().performClick(); settle()
        awaitData { it.debtById[id]!!.originalAmountMinor == 48_000L && it.productsByDebt[id]?.any { p -> p.totalPriceMinor == 38_000L } == true }

        // Delete only the charger, after confirmation.
        scrollList(hasText("Charger"))
        compose.onAllNodesWithContentDescription("Delete product")[2].performClick(); settle()
        compose.onNodeWithText("Delete product?").assertIsDisplayed()
        tag("confirm_button").performClick(); settle()
        awaitData { it.debtById[id]!!.originalAmountMinor == 43_000L && it.productsByDebt[id]?.size == 2 }
        val names = app.container.data.value!!.productsByDebt[id]!!.map { it.productName }
        assertEquals(listOf("Phone", "Headphones"), names)

        // Add a product from the details page: the add line sits at the bottom of the products box.
        scrollList(hasTestTag("product_form"))
        type("product_name", "Case"); type("product_price", "20")
        tag("product_save").performScrollTo().performClick(); settle()
        awaitData { it.debtById[id]!!.originalAmountMinor == 45_000L && it.productsByDebt[id]?.size == 3 }
        // The new product carries today's date (the form's default), and all products sit in one box.
        val case = app.container.data.value!!.productsByDebt[id]!!.first { it.productName == "Case" }
        assertEquals(com.kasho.app.core.util.Dates.toEpochMillis(com.kasho.app.core.util.Dates.today()), case.date)
        tag("products_box").assertExists()
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("product_meta").fetchSemanticsNodes().size == 3 }
    }

    @Test fun paymentsAddEditRejectOverpayment() {
        launch()
        openDetail("Ahmad")
        val id = app.container.data.value!!.debts.first { it.personName == "Ahmad" }.id
        // total 500, paid 200 -> remaining 300
        tag("record_payment").performClick(); settle()
        awaitTag("payment_amount")
        type("payment_amount", "301")
        tag("payment_save").performScrollTo().performClick(); settle()
        compose.onNode(hasCleanText("The payment is larger than the remaining amount ($300.00).")).assertExists()
        assertEquals(200_00L, app.container.data.value!!.paidByDebt[id])
        assertTrue(HapticEvent.WARNING in haptics)

        type("payment_amount", "50")
        tag("payment_save").performScrollTo().performClick(); settle()
        awaitData { it.paidByDebt[id] == 25_000L }

        // Edit the newest payment ($50 -> $80)
        scrollList(hasText("Payment history (2)"))
        val newest = app.container.data.value!!.payments.filter { it.debtId == id }.maxBy { it.date * 1000 + it.id }
        assertEquals(5_000L, newest.amountMinor)
        scrollList(androidx.compose.ui.test.hasContentDescription("Edit payment"))
        compose.onAllNodesWithContentDescription("Edit payment")[0].performClick(); settle()
        awaitTag("payment_amount")
        type("payment_amount", "80")
        tag("payment_save").performScrollTo().performClick(); settle()
        awaitData { it.paidByDebt[id] == 28_000L }

        // Delete it again
        scrollList(androidx.compose.ui.test.hasContentDescription("Delete payment"))
        compose.onAllNodesWithContentDescription("Delete payment")[0].performClick(); settle()
        tag("confirm_button").performClick(); settle()
        awaitData { it.paidByDebt[id] == 20_000L }
    }

    @Test fun editAndDeleteWholeDebt() {
        launch()
        openDetail("Ahmad")
        val id = app.container.data.value!!.debts.first { it.personName == "Ahmad" }.id
        scrollList(hasTestTag("edit_debt"))
        tag("edit_debt").performClick(); settle()
        awaitTag("debt_person")
        type("debt_person", "Ahmad Saleh")
        tag("save_debt").performClick(); settle()
        awaitData { it.debtById[id]?.personName == "Ahmad Saleh" }
        assertEquals(3, app.container.data.value!!.productsByDebt[id]!!.size)
        assertEquals(50_000L, app.container.data.value!!.debtById[id]!!.originalAmountMinor)

        awaitTag("record_payment")
        scrollList(hasTestTag("delete_debt"))
        tag("delete_debt").performClick(); settle()
        compose.onNodeWithText("Delete debt?").assertIsDisplayed()
        tag("confirm_button").performClick(); settle()
        awaitData { it.debtById[id] == null }
        assertTrue(app.container.data.value!!.products.none { it.debtId == id })
        assertTrue(app.container.data.value!!.payments.none { it.debtId == id })
    }

    @Test fun searchAndSettleDebt() {
        launch()
        tag("tab_debts").performClick(); settle()
        compose.onNodeWithText("I owe").performClick(); settle()
        awaitText("Sami")
        tag("debt_search").performTextInput("zzz"); settle()
        compose.onNodeWithText("No matching records").assertIsDisplayed()
        tag("debt_search").performTextClearance(); tag("debt_search").performTextInput("sam"); settle()
        compose.onNodeWithText("Sami").performClick(); settle()
        awaitTag("record_payment")
        val id = app.container.data.value!!.debts.first { it.personName == "Sami" }.id
        // Settle in full opens the payment form with the whole remaining amount; pick Whish Money.
        compose.onNodeWithText("Settle in full").performClick(); settle()
        awaitTag("payment_form")
        tag("method_WHISH").performScrollTo().performClick(); settle()
        tag("open_payment_app").assertExists()
        tag("payment_save").performScrollTo().performClick(); settle()
        awaitData { it.debtSummary(it.debtById[id]!!).isSettled }
        val pay = app.container.data.value!!.payments.filter { it.debtId == id }.maxBy { it.id }
        assertEquals(com.kasho.app.domain.PaymentMethod.WHISH.code, pay.method)
        // The success haptic fires right after the save completes on the main thread.
        compose.waitUntil(20_000) { HapticEvent.SUCCESS in haptics }
    }

    @Test fun hapticsCanBeTurnedOff() {
        launch()
        runBlocking { app.container.settings.setHaptics(false) }
        awaitData { !it.settings.haptics }
        settle() // let the UI recompose with the new setting before recording
        haptics.clear()
        tag("tab_debts").performClick(); settle()
        compose.onNodeWithText("Owed to me").performClick(); settle()
        tag("add_debt_fab").performClick(); settle()
        assertTrue("unexpected haptics: $haptics", haptics.isEmpty())
    }
}
