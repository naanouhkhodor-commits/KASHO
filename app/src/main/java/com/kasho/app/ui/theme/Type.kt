package com.kasho.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.kasho.app.R

/** IBM Plex Sans Arabic: designed for both Arabic and Latin, highly legible numerals. */
val KashoFont = FontFamily(
    Font(R.font.kasho_regular, FontWeight.Normal),
    Font(R.font.kasho_medium, FontWeight.Medium),
    Font(R.font.kasho_semibold, FontWeight.SemiBold),
    Font(R.font.kasho_bold, FontWeight.Bold),
)

private fun style(size: Int, weight: FontWeight, line: Int, spacing: Double = 0.0) = TextStyle(
    fontFamily = KashoFont,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = spacing.sp,
)

val KashoTypography = Typography(
    displayLarge = style(48, FontWeight.SemiBold, 56, -0.5),
    displayMedium = style(38, FontWeight.SemiBold, 46, -0.25),
    displaySmall = style(32, FontWeight.SemiBold, 40),
    headlineLarge = style(28, FontWeight.SemiBold, 36),
    headlineMedium = style(24, FontWeight.SemiBold, 32),
    headlineSmall = style(20, FontWeight.SemiBold, 28),
    titleLarge = style(20, FontWeight.SemiBold, 28),
    titleMedium = style(16, FontWeight.SemiBold, 24, 0.1),
    titleSmall = style(14, FontWeight.Medium, 20, 0.1),
    bodyLarge = style(16, FontWeight.Normal, 24, 0.15),
    bodyMedium = style(14, FontWeight.Normal, 20, 0.15),
    bodySmall = style(12, FontWeight.Normal, 16, 0.2),
    labelLarge = style(14, FontWeight.Medium, 20, 0.1),
    labelMedium = style(12, FontWeight.Medium, 16, 0.3),
    labelSmall = style(11, FontWeight.Medium, 16, 0.4),
)
