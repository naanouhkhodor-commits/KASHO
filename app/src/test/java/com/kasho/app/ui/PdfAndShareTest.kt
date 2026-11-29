package com.kasho.app.ui

import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.core.app.ApplicationProvider
import com.kasho.app.KashoApp
import com.kasho.app.core.money.CurrencyCode
import com.kasho.app.data.db.entity.DebtDirection
import com.kasho.app.data.db.entity.DebtEntity
import com.kasho.app.data.db.entity.DebtPaymentEntity
import com.kasho.app.data.db.entity.DebtProductEntity
import com.kasho.app.data.export.DebtPdf
import com.kasho.app.data.export.ShareFiles
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xhdpi")
class PdfAndShareTest {
    @get:Rule val compose = createComposeRule()
    private val app get() = ApplicationProvider.getApplicationContext<KashoApp>()

    private fun debt() = DebtEntity(
        id = 7, direction = DebtDirection.OWED_TO_ME, personName = "أحمد Ahmad", phone = "+96170123456",
        originalAmountMinor = 50_000, currency = CurrencyCode.USD, date = 1_700_000_000_000, createdAt = 0, updatedAt = 0,
    )

    private fun product(i: Int) = DebtProductEntity(
        id = i.toLong(), debtId = 7, productName = if (i % 2 == 0) "هاتف $i" else "Phone $i",
        quantityMilli = 1000, unitPriceMinor = 1_000, totalPriceMinor = 1_000, sortOrder = i, createdAt = 0, date = 1_700_000_000_000,
    )

    @Test fun statementRendersAndBreaksPages() {
        // Robolectric has no native PdfDocument; the same drawing code is rendered to bitmaps instead.
        val sink = DebtPdf.BitmapSink()
        val pages = DebtPdf.render(app, debt(), (1..3).map(::product), listOf(DebtPaymentEntity(id = 1, debtId = 7, amountMinor = 20_000, date = 1_700_100_000_000, createdAt = 0, method = "WHISH")), rtl = true, sink = sink)
        assertEquals(1, pages)
        val page = sink.pages.single()
        // The header band is burgundy and the page has real content below it.
        assertEquals(android.graphics.Color.rgb(122, 31, 53), page.getPixel(5, 5))
        var inked = 0
        for (y in 120 until 800 step 4) for (x in 40 until 555 step 4) if (page.getPixel(x, y) != android.graphics.Color.WHITE) inked++
        assertTrue("content drawn: $inked", inked > 300)
        System.getProperty("roborazzi.output.dir")?.let { dir ->
            if (System.getenv("KASHO_SCREENSHOTS") != null) java.io.File(dir, "pdf_debt_statement_ar.png").outputStream().use { page.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
        // A long debt flows onto more pages instead of being cut.
        val long = DebtPdf.BitmapSink()
        assertTrue(DebtPdf.render(app, debt(), (1..80).map(::product), emptyList(), rtl = false, sink = long) >= 2)
        assertEquals(long.pages.size, DebtPdf.render(app, debt(), (1..80).map(::product), emptyList(), rtl = false, sink = DebtPdf.BitmapSink()))
    }

    @Test @Config(qualifiers = "ar-w400dp-h860dp-xhdpi") fun arabicStatementRenders() {
        val sink = DebtPdf.BitmapSink()
        DebtPdf.render(app, debt(), (1..3).map(::product), listOf(DebtPaymentEntity(id = 1, debtId = 7, amountMinor = 20_000, date = 1_700_100_000_000, createdAt = 0, method = "OMT", note = "دفعة أولى")), rtl = true, sink = sink)
        assertEquals(1, sink.pages.size)
        if (System.getenv("KASHO_SCREENSHOTS") != null) System.getProperty("roborazzi.output.dir")?.let { dir ->
            java.io.File(dir, "pdf_debt_statement_ar_locale.png").outputStream().use { sink.pages[0].compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    @Test fun shareSendsAReadOnlyFileToAnyApp() {
        val f = ShareFiles.newFile(app, "x.pdf").also { it.writeText("%PDF-1.4") }
        val old = ShareFiles.newFile(app, "y.pdf") // older export is cleaned
        assertTrue(!f.exists())
        old.writeText("%PDF")
        ShareFiles.share(app, old, "application/pdf", "Share")
        val chooser = shadowOf(app).nextStartedActivity
        assertEquals(Intent.ACTION_CHOOSER, chooser.action)
        val send = chooser.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)!!
        assertEquals(Intent.ACTION_SEND, send.action)
        assertEquals("application/pdf", send.type)
        assertTrue(send.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
    }

    @Test fun debtDetailSharesAPdfStatement() {
        UiFixtures.reset(app.container)
        UiFixtures.seed(app.container)
        compose.setContent {
            val data by app.container.data.collectAsStateWithLifecycle()
            KashoRoot(data, null) {}
        }
        compose.waitForIdle()
        compose.onNodeWithTag("tab_debts").performClick(); compose.mainClock.advanceTimeBy(800); compose.waitForIdle()
        compose.waitUntil(20_000) { compose.onAllNodesWithText("Ahmad").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Ahmad").performClick(); compose.mainClock.advanceTimeBy(800); compose.waitForIdle()
        compose.waitUntil(20_000) { compose.onAllNodesWithTag("debt_pdf").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("debt_pdf").performClick(); compose.waitForIdle()
        // Both actions are offered. (Writing the real PDF needs a phone: Robolectric has no PdfDocument.)
        compose.onNodeWithTag("pdf_save").assertExists()
        compose.onNodeWithTag("pdf_share").assertExists()
    }

    @Test fun lastBackupDateIsRemembered() = runBlocking {
        app.container.settings.setLastBackupAt(123L)
        assertEquals(123L, app.container.settings.current().lastBackupAt)
    }
}
