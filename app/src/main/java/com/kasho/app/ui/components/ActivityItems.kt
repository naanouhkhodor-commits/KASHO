package com.kasho.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.PriceCheck
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kasho.app.R
import com.kasho.app.core.money.CurrencyCode
import com.kasho.app.data.db.entity.DebtDirection
import com.kasho.app.data.db.entity.TransactionType
import com.kasho.app.data.repository.FinanceData
import com.kasho.app.ui.theme.Kasho

enum class ActivityKind { EXPENSE, INCOME, TRANSFER, DEBT, PAYMENT }

/** Unified history entry built from any record type. */
data class ActivityItem(
    val key: String,
    val kind: ActivityKind,
    val recordId: Long,
    val debtId: Long?,
    val title: String,
    val categoryId: Long?,
    val walletId: Long?,
    val toWalletId: Long?,
    val amountMinor: Long,
    val currency: CurrencyCode,
    /** +1 money in, -1 money out, 0 neutral (transfers). */
    val sign: Int,
    val date: Long,
    val note: String?,
    val debtDirection: DebtDirection?,
    /** Creation time; orders records saved on the same day (newest first). */
    val createdAt: Long = 0,
    /** Frozen exchange-rate snapshot of the record (dual currency). */
    val snapBase: CurrencyCode? = null,
    val snapBaseRate: String? = null,
    val snapSecond: CurrencyCode? = null,
    val snapSecondRate: String? = null,
)

object ActivityBuilder {
    fun build(data: FinanceData): List<ActivityItem> {
        val out = ArrayList<ActivityItem>(data.transactions.size + data.debts.size + data.payments.size)
        data.transactions.forEach { t ->
            out += ActivityItem(
                key = "t${t.id}",
                kind = when (t.type) {
                    TransactionType.EXPENSE -> ActivityKind.EXPENSE
                    TransactionType.INCOME -> ActivityKind.INCOME
                    TransactionType.TRANSFER -> ActivityKind.TRANSFER
                },
                recordId = t.id,
                debtId = null,
                title = t.title,
                categoryId = t.categoryId,
                walletId = t.walletId,
                toWalletId = t.toWalletId,
                amountMinor = t.amountMinor,
                currency = t.currency,
                sign = when (t.type) {
                    TransactionType.EXPENSE -> -1
                    TransactionType.INCOME -> 1
                    TransactionType.TRANSFER -> 0
                },
                date = t.date,
                note = t.note,
                debtDirection = null,
                createdAt = t.createdAt,
                snapBase = t.baseCurrency, snapBaseRate = t.baseRate, snapSecond = t.secondCurrency, snapSecondRate = t.secondRate,
            )
        }
        data.debts.forEach { d ->
            out += ActivityItem(
                key = "d${d.id}", kind = ActivityKind.DEBT, recordId = d.id, debtId = d.id,
                title = d.personName, categoryId = null, walletId = d.walletId, toWalletId = null,
                amountMinor = d.originalAmountMinor, currency = d.currency,
                sign = if (d.direction == DebtDirection.OWED_TO_ME) -1 else 1,
                date = d.date, note = d.note, debtDirection = d.direction, createdAt = d.createdAt,
                snapBase = d.baseCurrency, snapBaseRate = d.baseRate, snapSecond = d.secondCurrency, snapSecondRate = d.secondRate,
            )
        }
        data.payments.forEach { p ->
            val d = data.debtById[p.debtId] ?: return@forEach
            out += ActivityItem(
                key = "p${p.id}", kind = ActivityKind.PAYMENT, recordId = p.id, debtId = d.id,
                title = d.personName, categoryId = null, walletId = p.walletId, toWalletId = null,
                amountMinor = p.amountMinor, currency = d.currency,
                sign = if (d.direction == DebtDirection.OWED_TO_ME) 1 else -1,
                date = p.date, note = p.note, debtDirection = d.direction, createdAt = p.createdAt,
                snapBase = p.baseCurrency, snapBaseRate = p.baseRate, snapSecond = p.secondCurrency, snapSecondRate = p.secondRate,
            )
        }
        out.sortWith(
            compareByDescending<ActivityItem> { it.date }
                .thenByDescending { it.createdAt }
                .thenByDescending { it.recordId },
        )
        return out
    }
}

@Composable
fun ActivityRow(item: ActivityItem, data: FinanceData, hidden: Boolean, onClick: () -> Unit) {
    val context = LocalContext.current
    val colors = Kasho.colors
    val (icon, tint) = when (item.kind) {
        ActivityKind.EXPENSE, ActivityKind.INCOME -> {
            val c = item.categoryId?.let { data.categoryById[it] }
            KashoIcons.category(c?.iconKey ?: "other") to (c?.let { Color(it.colorArgb) } ?: colors.neutral)
        }
        ActivityKind.TRANSFER -> Icons.Filled.SwapHoriz to colors.neutral
        ActivityKind.DEBT -> Icons.Filled.Handshake to MaterialTheme.colorScheme.primary
        ActivityKind.PAYMENT -> Icons.Filled.PriceCheck to MaterialTheme.colorScheme.primary
    }
    val subtitle = when (item.kind) {
        ActivityKind.EXPENSE, ActivityKind.INCOME ->
            Labels.categoryName(context, item.categoryId?.let { data.categoryById[it] }) +
                (item.walletId?.let { data.walletById[it]?.name }?.let { " · $it" } ?: "")
        ActivityKind.TRANSFER ->
            "${data.walletById[item.walletId]?.name ?: ""} → ${data.walletById[item.toWalletId]?.name ?: ""}"
        ActivityKind.DEBT -> stringResource(
            if (item.debtDirection == DebtDirection.OWED_TO_ME) R.string.debt_lent_label else R.string.debt_borrowed_label,
        )
        ActivityKind.PAYMENT -> stringResource(
            if (item.debtDirection == DebtDirection.OWED_TO_ME) R.string.payment_received_label else R.string.payment_made_label,
        )
    }
    val amountColor = when (item.kind) {
        ActivityKind.INCOME -> colors.income
        ActivityKind.EXPENSE -> colors.expense
        else -> MaterialTheme.colorScheme.onSurface
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconTile(icon, tint)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(item.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        val dual = DualDisplay.from(data)
        val signed = if (item.kind == ActivityKind.EXPENSE || item.kind == ActivityKind.INCOME) item.sign * item.amountMinor else item.amountMinor
        DualAmount(
            minor = signed,
            currency = item.currency,
            other = dual.frozen(signed, item.currency, item.snapBase, item.snapBaseRate, item.snapSecond, item.snapSecondRate),
            dual = dual,
            style = MaterialTheme.typography.titleSmall,
            color = amountColor,
            showSign = item.kind == ActivityKind.INCOME,
            hidden = hidden,
            alignEnd = true,
        )
    }
}
