package com.kasho.app.ui.appearance

import androidx.compose.ui.graphics.Color
import com.kasho.app.ui.glass.effectiveCard
import com.kasho.app.ui.glass.glassColorsFor
import com.kasho.app.ui.theme.resolveAppearance

/**
 * Readability guard for custom colours. Every colour shown as text must reach WCAG 4.5:1 on the
 * cards and the background it sits on (icons 3:1). Apply is blocked while an issue exists, and
 * [autoFix] nudges the offending colours lighter / darker until they are readable.
 */
object AppearanceCheck {
    data class Issue(val key: String, val ratio: Double, val min: Double)

    private const val TEXT = 4.5
    private const val ICON = 3.0

    private class Check(val key: String, val fg: Color, val min: Double, val owner: String)

    private fun checks(cfg: AppearanceConfig, dark: Boolean): Pair<List<Check>, List<Color>> {
        val r = resolveAppearance(dark, cfg)
        val g = glassColorsFor(dark, cfg)
        val surfaces = listOf(g.effectiveCard(), g.backdropBase)
        val sc = r.sections
        val list = listOf(
            Check(ColorToken.TEXT.key, r.scheme.onSurface, TEXT, ColorToken.TEXT.key),
            Check(ColorToken.HEADING.key, sc.heading, TEXT, ColorToken.HEADING.key),
            Check(ColorToken.PRIMARY.key, r.scheme.primary, TEXT, ColorToken.PRIMARY.key),
            Check(ColorToken.SECONDARY.key, r.scheme.secondary, ICON, ColorToken.SECONDARY.key),
            Check(ColorToken.ICON.key, sc.icon, ICON, ColorToken.ICON.key),
            Check(SectionToken.DEBT_TOTAL.key, sc.debtTotal, TEXT, SectionToken.DEBT_TOTAL.key),
            Check(SectionToken.DEBT_AMOUNT.key, sc.debtAmount, TEXT, SectionToken.DEBT_AMOUNT.key),
            Check(SectionToken.DEBT_TITLE.key, sc.debtTitle, TEXT, SectionToken.DEBT_TITLE.key),
            Check(SectionToken.DATE_TEXT.key, sc.dateText, TEXT, SectionToken.DATE_TEXT.key),
            Check(SectionToken.DATE_ICON.key, sc.dateIcon, ICON, SectionToken.DATE_ICON.key),
            Check(SectionToken.PRODUCT_NAME.key, sc.productName, TEXT, SectionToken.PRODUCT_NAME.key),
            Check(SectionToken.PRODUCT_PRICE.key, sc.productPrice, TEXT, SectionToken.PRODUCT_PRICE.key),
            Check(SectionToken.INCOME.key, r.extra.income, TEXT, SectionToken.INCOME.key),
            Check(SectionToken.EXPENSE.key, r.extra.expense, TEXT, SectionToken.EXPENSE.key),
            Check(SectionToken.ALERT.key, r.extra.warning, TEXT, SectionToken.ALERT.key),
            Check(SectionToken.CHART_INCOME.key, sc.chartIncome, ICON, SectionToken.CHART_INCOME.key),
            Check(SectionToken.CHART_EXPENSE.key, sc.chartExpense, ICON, SectionToken.CHART_EXPENSE.key),
            Check(SectionToken.SETTINGS_ICON.key, sc.settingsIcon, ICON, SectionToken.SETTINGS_ICON.key),
        )
        return list to surfaces
    }

    /** Problems for one mode; also checks the text on filled buttons. */
    fun issues(cfg: AppearanceConfig, dark: Boolean): List<Issue> {
        val (list, surfaces) = checks(cfg, dark)
        val out = ArrayList<Issue>()
        for (c in list) {
            val worst = surfaces.minOf { ColorMath.contrast(c.fg, it) }
            if (worst < c.min) out += Issue(c.key, worst, c.min)
        }
        val g = glassColorsFor(dark, cfg)
        val button = ColorMath.mix(g.accentTop, g.accentBottom, 0.5f)
        val onButton = ColorMath.contrast(g.onAccent, button)
        if (onButton < TEXT) out += Issue(ColorToken.BUTTON.key, onButton, TEXT)
        return out
    }

    fun issuesBothModes(cfg: AppearanceConfig): List<Pair<Boolean, Issue>> =
        issues(cfg, false).map { false to it } + issues(cfg, true).map { true to it }

    /** Makes every failing colour readable for [dark] mode, keeping its hue. */
    fun autoFix(cfg: AppearanceConfig, dark: Boolean): AppearanceConfig {
        var c = cfg
        repeat(3) {
            val (list, surfaces) = checks(c, dark)
            val hardest = surfaces.maxByOrNull { ColorMath.luminance(it) }!!.let { light ->
                surfaces.minByOrNull { ColorMath.luminance(it) }!!.let { darkest -> light to darkest }
            }
            for (chk in list) {
                val worstBg = surfaces.minByOrNull { ColorMath.contrast(chk.fg, it) }!!
                if (ColorMath.contrast(chk.fg, worstBg) >= chk.min) continue
                // Must read on both the card and the background: fix against the harder one, then verify.
                var fixed = ColorMath.ensureContrast(chk.fg, worstBg, chk.min)
                val other = if (worstBg == hardest.first) hardest.second else hardest.first
                if (ColorMath.contrast(fixed, other) < chk.min) fixed = ColorMath.ensureContrast(fixed, other, chk.min)
                c = c.withColor(chk.owner, ColorMath.toHex(fixed), dark)
            }
            val g = glassColorsFor(dark, c)
            val button = ColorMath.mix(g.accentTop, g.accentBottom, 0.5f)
            if (ColorMath.contrast(g.onAccent, button) < TEXT) {
                val btn = c.color(ColorToken.BUTTON.key, dark) ?: button
                c = c.withColor(ColorToken.BUTTON.key, ColorMath.toHex(ColorMath.darken(btn, 0.25f)), dark)
            }
        }
        return c
    }
}
