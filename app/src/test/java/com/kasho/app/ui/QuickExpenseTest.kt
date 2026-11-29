package com.kasho.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.core.app.ApplicationProvider
import com.kasho.app.KashoApp
import com.kasho.app.core.util.Dates
import com.kasho.app.data.db.entity.TransactionType
import com.kasho.app.data.repository.FinanceData
import com.kasho.app.ui.components.HapticEvent
import com.kasho.app.ui.components.KashoHaptics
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

/** Daily quick expense: add in a few taps, no double recording, edit, delete, Smooth Experience. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xhdpi")
class QuickExpenseTest {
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

    private fun settle() { compose.mainClock.advanceTimeBy(800); compose.waitForIdle() }
    private fun awaitTag(tag: String) = compose.waitUntil(10_000) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
    private fun awaitData(cond: (FinanceData) -> Boolean) = compose.waitUntil(10_000) { app.container.data.value?.let(cond) == true }
    private fun todayRange(): LongRange = Dates.toEpochMillis(Dates.today()) until Dates.toEpochMillis(Dates.today().plusDays(1))
    private fun named(d: FinanceData, title: String) = d.transactions.filter { it.title == title }

    @Test fun addExpenseFromHomeInAFewTaps_neverTwice() {
        launch()
        compose.onNodeWithTag("home_add_expense").performClick(); settle()
        awaitTag("quick_add_button")
        compose.onNodeWithTag("amount_input").performTextInput("12.50")
        compose.onNodeWithTag("quick_title").performTextInput("Lunch")
        // Double tap: the expense must be recorded exactly once.
        compose.onNodeWithTag("quick_add_button").performClick()
        compose.onNodeWithTag("quick_add_button").performClick()
        settle()
        awaitData { named(it, "Lunch").isNotEmpty() }
        settle()
        val d = app.container.data.value!!
        val lunch = named(d, "Lunch")
        assertEquals(1, lunch.size)
        assertEquals(1_250L, lunch.single().amountMinor)
        assertEquals(TransactionType.EXPENSE, lunch.single().type)
        assertTrue("dated today", lunch.single().date in todayRange())
        assertTrue(HapticEvent.SUCCESS in haptics)
        // Form is cleared for the next expense, the day's total includes it (Coffee 4.50 + Lunch 12.50).
        compose.waitUntil(5_000) { compose.onAllNodes(hasCleanText("$17.00").and(androidx.compose.ui.test.hasAnyAncestor(hasTestTag("today_total")))).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("quick_added").assertExists()
        // A second tap on the now-empty form records nothing and shows the amount error.
        compose.onNodeWithTag("quick_add_button").performClick(); settle()
        assertEquals(1, named(app.container.data.value!!, "Lunch").size)
        assertEquals(1, d.transactions.count { it.title == "Coffee" })
    }

    @Test fun editAndDeleteTodaysExpense() {
        launch()
        compose.onNodeWithTag("home_add_expense").performClick(); settle()
        awaitTag("quick_add_button")
        compose.onNodeWithTag("amount_input").performTextInput("3")
        compose.onNodeWithTag("quick_title").performTextInput("Bus")
        compose.onNodeWithTag("quick_add_button").performClick(); settle()
        awaitData { named(it, "Bus").size == 1 }
        val busId = named(app.container.data.value!!, "Bus").single().id

        // Edit: tap the row, change the amount, save.
        compose.onNodeWithText("Bus").performScrollTo().performClick(); settle()
        awaitTag("amount_input")
        compose.onNodeWithTag("amount_input").performTextClearance()
        compose.onNodeWithTag("amount_input").performTextInput("4.25")
        compose.onAllNodesWithText("Save")[0].performClick(); settle()
        awaitData { it.transactions.firstOrNull { t -> t.id == busId }?.amountMinor == 425L }

        // Delete with confirmation.
        awaitTag("quick_delete_$busId")
        compose.onNodeWithTag("quick_delete_$busId").performScrollTo().performClick(); settle()
        compose.onNodeWithTag("confirm_button").performClick(); settle()
        awaitData { it.transactions.none { t -> t.id == busId } }
        assertTrue(HapticEvent.WARNING in haptics)
        assertEquals(1, app.container.data.value!!.transactions.count { it.title == "Coffee" })
    }

    @Test fun smoothExperienceCanBeSwitchedOn() {
        launch()
        compose.onNodeWithTag("tab_home").assertExists()
        compose.onAllNodesWithTag("home_add_expense").fetchSemanticsNodes()
        compose.onNodeWithText("KASHO").assertExists()
        // Settings is reached from the gear on Home.
        compose.onAllNodes(androidx.compose.ui.test.hasContentDescription("Settings"))[0].performClick(); settle()
        awaitTag("smooth_switch")
        compose.onNodeWithTag("smooth_switch").performClick(); settle()
        awaitData { it.settings.reduceEffects }
        // The app keeps working with it on: open the quick expense screen and add one.
        compose.onAllNodes(androidx.compose.ui.test.hasContentDescription("Back"))[0].performClick(); settle()
        compose.onNodeWithTag("home_add_expense").performClick(); settle()
        awaitTag("quick_add_button")
        compose.onNodeWithTag("amount_input").performTextInput("1")
        compose.onNodeWithTag("quick_add_button").performClick(); settle()
        awaitData { d -> d.transactions.count { it.amountMinor == 100L && it.date in todayRange() } == 1 }
    }
}
