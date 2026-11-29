package com.kasho.app.data.export

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import com.kasho.app.R
import com.kasho.app.core.money.MoneyFormatter
import com.kasho.app.core.util.Dates
import com.kasho.app.data.db.entity.DebtDirection
import com.kasho.app.data.db.entity.DebtEntity
import com.kasho.app.data.db.entity.DebtPaymentEntity
import com.kasho.app.data.db.entity.DebtProductEntity
import com.kasho.app.domain.DebtMath
import com.kasho.app.domain.PaymentMethod
import java.io.OutputStream
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * A printable A4 debt statement, made on the phone (no internet): person, dates, every product
 * with its date, totals (total / paid / remaining) and every payment with its method.
 * Text is laid out with Android's text engine, so Arabic is shaped and right-to-left.
 */
object DebtPdf {
    private const val W = 595 // A4 in points
    private const val H = 842
    private const val M = 40f

    data class Labels(
        val title: String,
        val generated: String,
        val person: String,
        val phone: String,
        val side: String,
        val debtDate: String,
        val dueDate: String,
        val products: String,
        val product: String,
        val date: String,
        val qtyPrice: String,
        val amount: String,
        val total: String,
        val paid: String,
        val remaining: String,
        val payments: String,
        val method: String,
        val note: String,
        val noPayments: String,
        val footer: String,
        val methodName: (PaymentMethod?) -> String,
        val originalAmount: String,
    )

    fun labels(context: Context, debt: DebtEntity): Labels {
        val r = context.resources
        return Labels(
            title = r.getString(R.string.pdf_title),
            generated = r.getString(R.string.pdf_generated, Dates.today().format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))),
            person = r.getString(R.string.person),
            phone = r.getString(R.string.phone_optional).substringBefore(" ("),
            side = r.getString(if (debt.direction == DebtDirection.OWED_TO_ME) R.string.owes_you else R.string.you_owe),
            debtDate = r.getString(R.string.debt_date),
            dueDate = r.getString(R.string.due_date),
            products = r.getString(R.string.products),
            product = r.getString(R.string.product_name),
            date = r.getString(R.string.date),
            qtyPrice = r.getString(R.string.quantity) + " × " + r.getString(R.string.price),
            amount = r.getString(R.string.amount),
            total = r.getString(R.string.debt_total),
            paid = r.getString(R.string.debt_paid),
            remaining = r.getString(R.string.remaining),
            payments = r.getString(R.string.payment_history),
            method = r.getString(R.string.payment_method),
            note = r.getString(R.string.note),
            noPayments = r.getString(R.string.no_payments_yet),
            footer = r.getString(R.string.pdf_footer),
            methodName = { m ->
                when (m) {
                    PaymentMethod.CASH -> r.getString(R.string.method_cash)
                    PaymentMethod.WHISH -> r.getString(R.string.method_whish)
                    PaymentMethod.OMT -> r.getString(R.string.method_omt)
                    PaymentMethod.BANK -> r.getString(R.string.method_bank)
                    PaymentMethod.OTHER -> r.getString(R.string.method_other)
                    null -> "—"
                }
            },
            originalAmount = r.getString(R.string.product_original_amount),
        )
    }

    /** Where pages are drawn: a real PDF on the phone, or bitmaps (tests, previews). */
    interface PageSink {
        fun startPage(number: Int): Canvas
        fun finishPage()
    }

    private class PdfSink(val doc: PdfDocument) : PageSink {
        private var page: PdfDocument.Page? = null
        override fun startPage(number: Int): Canvas =
            doc.startPage(PdfDocument.PageInfo.Builder(W, H, number).create()).also { page = it }.canvas
        override fun finishPage() { page?.let(doc::finishPage); page = null }
    }

    /** Renders pages into white A4 bitmaps (72 dpi). */
    class BitmapSink : PageSink {
        val pages = ArrayList<android.graphics.Bitmap>()
        override fun startPage(number: Int): Canvas {
            val b = android.graphics.Bitmap.createBitmap(W, H, android.graphics.Bitmap.Config.ARGB_8888)
            b.eraseColor(Color.WHITE)
            pages += b
            return Canvas(b)
        }
        override fun finishPage() {}
    }

    /** Writes the statement as a PDF to [out]; returns the number of pages. */
    fun write(
        context: Context,
        debt: DebtEntity,
        products: List<DebtProductEntity>,
        payments: List<DebtPaymentEntity>,
        rtl: Boolean,
        out: OutputStream,
        l: Labels = labels(context, debt),
    ): Int {
        val doc = PdfDocument()
        try {
            val pages = render(context, debt, products, payments, rtl, PdfSink(doc), l)
            doc.writeTo(out)
            return pages
        } finally {
            doc.close()
        }
    }

    /** Draws the statement into [sink]; returns the number of pages. */
    fun render(
        context: Context,
        debt: DebtEntity,
        products: List<DebtProductEntity>,
        payments: List<DebtPaymentEntity>,
        rtl: Boolean,
        sink: PageSink,
        l: Labels = labels(context, debt),
    ): Int {
        val regular = runCatching { ResourcesCompat.getFont(context, R.font.kasho_regular) }.getOrNull() ?: Typeface.DEFAULT
        val bold = runCatching { ResourcesCompat.getFont(context, R.font.kasho_bold) }.getOrNull() ?: Typeface.DEFAULT_BOLD
        val w = Writer(sink, rtl, regular, bold)
        val summary = DebtMath.Summary(total = debt.originalAmountMinor, paid = payments.sumOf { it.amountMinor })
        fun money(m: Long) = MoneyFormatter.format(m, debt.currency)
        // Numbers, phone numbers and "qty × price" always read left-to-right, even in Arabic.
        fun ltr(t: String) = "\u2066" + t + "\u2069"
        fun day(ms: Long) = Dates.toLocalDate(ms).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))

        // Header band
        w.band()
        w.text("KASHO", 20f, bold = true, color = Color.WHITE, atY = M + 6f)
        w.text(l.title, 13f, color = Color.WHITE, atY = M + 34f)
        w.text(l.generated, 9f, color = Color.argb(210, 255, 255, 255), atY = M + 58f)
        w.y = 130f

        // Person
        w.text(debt.personName, 18f, bold = true)
        w.text(l.side, 10f, color = MUTED)
        w.gap(6f)
        w.pairs(
            listOfNotNull(
                debt.phone?.let { l.phone to ltr(it) },
                l.debtDate to day(debt.date),
                debt.dueDate?.let { l.dueDate to day(it) },
            ),
        )
        w.gap(10f)

        // Totals
        w.totals(listOf(l.total to money(summary.total), l.paid to money(summary.paid), l.remaining to money(summary.remaining)))
        w.gap(16f)

        // Products
        w.section(l.products + " (${products.size})")
        val cols = floatArrayOf(0.40f, 0.22f, 0.20f, 0.18f)
        w.row(listOf(l.product, l.date, l.qtyPrice, l.amount), cols, header = true)
        products.forEach { p ->
            w.row(
                listOf(
                    p.productName.ifBlank { l.originalAmount },
                    day(if (p.date != 0L) p.date else debt.date),
                    ltr(DebtMath.formatQuantity(p.quantityMilli) + " × " + money(p.unitPriceMinor)),
                    money(p.totalPriceMinor),
                ),
                cols,
            )
        }
        w.gap(14f)

        // Payments
        w.section(l.payments + " (${payments.size})")
        if (payments.isEmpty()) {
            w.text(l.noPayments, 10f, color = MUTED)
        } else {
            val pc = floatArrayOf(0.24f, 0.24f, 0.22f, 0.30f)
            w.row(listOf(l.date, l.method, l.amount, l.note), pc, header = true)
            payments.sortedBy { it.date }.forEach { p ->
                w.row(listOf(day(p.date), l.methodName(PaymentMethod.fromCode(p.method)), money(p.amountMinor), p.note.orEmpty()), pc)
            }
        }
        w.gap(20f)
        w.text(l.footer, 8f, color = MUTED)
        return w.finish()
    }

    private val MUTED = Color.rgb(110, 114, 122)
    private val ACCENT = Color.rgb(122, 31, 53)

    /** Simple flowing page writer with automatic page breaks. */
    private class Writer(val sink: PageSink, val rtl: Boolean, val regular: Typeface, val bold: Typeface) {
        private var pageNo = 1
        var canvas: Canvas = sink.startPage(1)
        var y = M

        private fun ensure(h: Float) {
            if (y + h > H - M) {
                sink.finishPage()
                pageNo++
                canvas = sink.startPage(pageNo)
                y = M
            }
        }

        fun gap(h: Float) { y += h }

        fun band() {
            val p = Paint().apply { color = ACCENT }
            canvas.drawRect(0f, 0f, W.toFloat(), 114f, p)
        }

        private fun layout(s: String, size: Float, width: Int, bold: Boolean, color: Int, align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL): StaticLayout {
            val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = size
                typeface = if (bold) this@Writer.bold else regular
                this.color = color
            }
            return StaticLayout.Builder.obtain(s, 0, s.length, tp, width.coerceAtLeast(10))
                .setAlignment(align)
                .setTextDirection(if (rtl) TextDirectionHeuristics.RTL else TextDirectionHeuristics.LTR)
                .setIncludePad(false)
                .build()
        }

        fun text(s: String, size: Float, bold: Boolean = false, color: Int = Color.rgb(20, 22, 26), atY: Float? = null) {
            val lay = layout(s, size, (W - 2 * M).toInt(), bold, color)
            if (atY == null) ensure(lay.height.toFloat())
            canvas.save()
            canvas.translate(M, atY ?: y)
            lay.draw(canvas)
            canvas.restore()
            if (atY == null) y += lay.height + 4f
        }

        fun section(title: String) {
            ensure(30f)
            text(title, 13f, bold = true, color = ACCENT)
            val p = Paint().apply { color = Color.rgb(225, 222, 224); strokeWidth = 1f }
            canvas.drawLine(M, y, W - M, y, p)
            y += 6f
        }

        fun pairs(items: List<Pair<String, String>>) {
            items.forEach { (k, v) ->
                val half = ((W - 2 * M) / 2).toInt()
                val a = layout(k, 10f, half, false, MUTED)
                val b = layout(v, 10f, half, true, Color.rgb(20, 22, 26))
                val h = maxOf(a.height, b.height).toFloat()
                ensure(h)
                drawAt(a, if (rtl) M + half else M)
                drawAt(b, if (rtl) M else M + half)
                y += h + 3f
            }
        }

        fun totals(items: List<Pair<String, String>>) {
            val boxW = (W - 2 * M - 16f) / 3f
            ensure(54f)
            items.forEachIndexed { i, (k, v) ->
                val idx = if (rtl) items.lastIndex - i else i
                val x = M + idx * (boxW + 8f)
                val bg = Paint().apply { color = Color.rgb(246, 243, 244) }
                canvas.drawRoundRect(x, y, x + boxW, y + 50f, 10f, 10f, bg)
                drawAtXY(layout(k, 9f, (boxW - 16).toInt(), false, MUTED), x + 8f, y + 8f)
                drawAtXY(layout(v, 13f, (boxW - 16).toInt(), true, if (i == 2) ACCENT else Color.rgb(20, 22, 26)), x + 8f, y + 24f)
            }
            y += 56f
        }

        fun row(cells: List<String>, weights: FloatArray, header: Boolean = false) {
            val total = W - 2 * M
            val widths = weights.map { (it * total).toInt() }
            val lays = cells.mapIndexed { i, c -> layout(c, if (header) 9f else 10f, widths[i] - 6, header, if (header) MUTED else Color.rgb(20, 22, 26)) }
            val h = lays.maxOf { it.height }.toFloat() + 8f
            ensure(h)
            if (header) canvas.drawRect(M, y, W - M, y + h, Paint().apply { color = Color.rgb(246, 243, 244) })
            var x = if (rtl) W - M else M
            lays.forEachIndexed { i, lay ->
                val cw = widths[i]
                val left = if (rtl) x - cw else x
                drawAtXY(lay, left + 3f, y + 4f)
                x = if (rtl) x - cw else x + cw
            }
            y += h
            canvas.drawLine(M, y, W - M, y, Paint().apply { color = Color.rgb(235, 232, 234); strokeWidth = 0.6f })
        }

        private fun drawAt(lay: StaticLayout, x: Float) = drawAtXY(lay, x, y)

        private fun drawAtXY(lay: StaticLayout, x: Float, yy: Float) {
            canvas.save(); canvas.translate(x, yy); lay.draw(canvas); canvas.restore()
        }

        fun finish(): Int {
            sink.finishPage()
            return pageNo
        }
    }
}
