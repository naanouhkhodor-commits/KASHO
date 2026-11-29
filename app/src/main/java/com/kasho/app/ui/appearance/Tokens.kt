package com.kasho.app.ui.appearance

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** Size multipliers applied by the shared components (cards, buttons, icons, spacing). */
@Immutable
data class UiTokens(
    val card: Float = 1f,
    val button: Float = 1f,
    val icon: Float = 1f,
    val spacing: Float = 1f,
)

/**
 * Resolved per-section colours. Every screen reads its section colours from here, so a change in
 * Settings › Appearance reaches all of them. Defaults reproduce KASHO's standard look.
 */
@Immutable
data class SectionColors(
    val debtTotal: Color,
    val debtAmount: Color,
    val debtTitle: Color,
    val debtCardTint: Color?,
    val dateText: Color,
    val dateIcon: Color,
    val productName: Color,
    val productPrice: Color,
    val chartIncome: Color,
    val chartExpense: Color,
    val settingsIcon: Color,
    val heading: Color,
    val icon: Color,
)

val LocalUiTokens = staticCompositionLocalOf { UiTokens() }
val LocalSectionColors = staticCompositionLocalOf<SectionColors?> { null }
val LocalAppearance = staticCompositionLocalOf { AppearanceConfig() }

object Tokens {
    val ui: UiTokens @Composable get() = LocalUiTokens.current
    val section: SectionColors @Composable get() = LocalSectionColors.current ?: error("SectionColors not provided")
    val sectionOrNull: SectionColors? @Composable get() = LocalSectionColors.current
}
