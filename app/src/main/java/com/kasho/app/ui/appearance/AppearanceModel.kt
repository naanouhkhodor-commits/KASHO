package com.kasho.app.ui.appearance

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.math.max
import kotlin.math.min

/**
 * KASHO's appearance design tokens, chosen by the user in Settings › Appearance.
 *
 * Everything here is display-only: it never touches accounts, amounts or the database.
 * It is stored as JSON in the app's settings (DataStore), so it survives restarts and updates.
 * Colours are stored per light / dark mode because a text colour that reads well on a dark
 * background is unreadable on a light one.
 */
@Serializable
data class AppearanceConfig(
    /** Ready-made theme the custom colours start from (see [ThemePreset]). */
    val presetId: String = ThemePreset.DEFAULT_ID,
    /** Text size multiplier, 0.85 (small) … 1.35 (extra large). */
    val fontScale: Float = 1f,
    /** Whole-interface size (everything measured in dp), 0.85 … 1.20. */
    val uiScale: Float = 1f,
    /** Individual component sizes, 0.8 … 1.3. */
    val cardScale: Float = 1f,
    val buttonScale: Float = 1f,
    val iconScale: Float = 1f,
    /** Spacing / information density. */
    val density: UiDensity = UiDensity.COMFORTABLE,
    /** Colour overrides by [ColorToken] / [SectionToken] key, "#RRGGBB". */
    val light: Map<String, String> = emptyMap(),
    val dark: Map<String, String> = emptyMap(),
    /** Themes the user saved. */
    val saved: List<SavedTheme> = emptyList(),
) {
    fun colors(dark: Boolean): Map<String, String> = if (dark) this.dark else light

    fun color(key: String, dark: Boolean): Color? = colors(dark)[key]?.let { ColorMath.parseHex(it) }

    fun withColor(key: String, hex: String?, dark: Boolean): AppearanceConfig {
        val m = colors(dark).toMutableMap()
        if (hex == null) m.remove(key) else m[key] = hex
        return if (dark) copy(dark = m) else copy(light = m)
    }

    val preset: ThemePreset get() = ThemePreset.byId(presetId)

    /** Same look without the saved-theme list (what a saved theme stores). */
    fun lookOnly(): AppearanceConfig = copy(saved = emptyList())

    fun resetColors() = copy(presetId = ThemePreset.DEFAULT_ID, light = emptyMap(), dark = emptyMap())
    fun resetText() = copy(fontScale = 1f)
    fun resetSizes() = copy(uiScale = 1f, cardScale = 1f, buttonScale = 1f, iconScale = 1f, density = UiDensity.COMFORTABLE)
    fun resetAll() = AppearanceConfig(saved = saved)

    companion object {
        const val FONT_MIN = 0.85f
        const val FONT_MAX = 1.35f
        const val UI_MIN = 0.85f
        const val UI_MAX = 1.20f
        const val PART_MIN = 0.8f
        const val PART_MAX = 1.3f

        private val json = Json { ignoreUnknownKeys = true; encodeDefaults = false }

        fun decode(text: String?): AppearanceConfig =
            text?.let { runCatching { json.decodeFromString(serializer(), it) }.getOrNull() }?.sanitized() ?: AppearanceConfig()

        fun encode(c: AppearanceConfig): String = json.encodeToString(serializer(), c)
    }

    /** Clamps everything into the supported ranges (protects against bad stored values). */
    fun sanitized() = copy(
        fontScale = fontScale.coerceIn(FONT_MIN, FONT_MAX),
        uiScale = uiScale.coerceIn(UI_MIN, UI_MAX),
        cardScale = cardScale.coerceIn(PART_MIN, PART_MAX),
        buttonScale = buttonScale.coerceIn(PART_MIN, PART_MAX),
        iconScale = iconScale.coerceIn(PART_MIN, PART_MAX),
        light = light.filterValues { ColorMath.parseHex(it) != null },
        dark = dark.filterValues { ColorMath.parseHex(it) != null },
    )
}

@Serializable
data class SavedTheme(val name: String, val look: AppearanceConfig)

@Serializable
enum class UiDensity(val factor: Float) { COMPACT(0.8f), COMFORTABLE(1f), SPACIOUS(1.2f) }

/** Text-size steps shown under the slider. */
enum class TextSizeStep(val scale: Float) { SMALL(0.9f), MEDIUM(1f), LARGE(1.15f), EXTRA_LARGE(1.3f) }

/** App-wide colours the user can change. [text] = it is used for text and must stay readable. */
enum class ColorToken(val key: String, val text: Boolean) {
    PRIMARY("primary", true),
    SECONDARY("secondary", true),
    BACKGROUND("background", false),
    CARD("card", false),
    BUTTON("button", false),
    BORDER("border", false),
    ICON("icon", false),
    TEXT("text", true),
    HEADING("heading", true),
    SELECTION("selection", false),
    GLOW("glow", false),
}

/** Per-section colours. Every one of them is shown as text or an icon on cards. */
enum class SectionToken(val key: String, val group: SectionGroup) {
    DEBT_TOTAL("debt_total", SectionGroup.DEBTS),
    DEBT_AMOUNT("debt_amount", SectionGroup.DEBTS),
    DEBT_TITLE("debt_title", SectionGroup.DEBTS),
    DEBT_CARD("debt_card", SectionGroup.DEBTS),
    DATE_TEXT("date_text", SectionGroup.DATES),
    DATE_ICON("date_icon", SectionGroup.DATES),
    PRODUCT_NAME("product_name", SectionGroup.PRODUCTS),
    PRODUCT_PRICE("product_price", SectionGroup.PRODUCTS),
    INCOME("income", SectionGroup.PROFITS),
    CHART_INCOME("chart_income", SectionGroup.PROFITS),
    EXPENSE("expense", SectionGroup.EXPENSES),
    CHART_EXPENSE("chart_expense", SectionGroup.EXPENSES),
    ALERT("alert", SectionGroup.ALERTS),
    SETTINGS_ICON("settings_icon", SectionGroup.SETTINGS);

    /** Card tints are backgrounds, not text. */
    val isText: Boolean get() = this != DEBT_CARD
}

enum class SectionGroup { DEBTS, DATES, PRODUCTS, PROFITS, EXPENSES, ALERTS, SETTINGS }

/**
 * A ready-made colour system: primary (light / dark), button glass (top / bottom), backdrop glow
 * and a secondary accent. The neutral titanium surfaces stay, so every preset is readable.
 */
data class ThemePreset(
    val id: String,
    val primaryLight: Color,
    val primaryDark: Color,
    val accentTop: Color,
    val accentBottom: Color,
    val glow: Color,
    val secondary: Color,
    val backgroundLight: Color? = null,
    val backgroundDark: Color? = null,
) {
    companion object {
        const val DEFAULT_ID = "burgundy"

        val all = listOf(
            ThemePreset("burgundy", Color(0xFF8C2540), Color(0xFFDD7489), Color(0xFFB23C58), Color(0xFF6A1A2E), Color(0xFF7A1F35), Color(0xFF7D8189)),
            ThemePreset("gray_titanium", Color(0xFF454B55), Color(0xFFC3C8D0), Color(0xFF6B717C), Color(0xFF353A42), Color(0xFF5A606B), Color(0xFF8A9099)),
            ThemePreset("midnight_black", Color(0xFF1E2128), Color(0xFFE4E6EA), Color(0xFF3A3E47), Color(0xFF111317), Color(0xFF2A2D34), Color(0xFF7D8189), backgroundDark = Color(0xFF020203)),
            ThemePreset("ocean_blue", Color(0xFF1B5AA6), Color(0xFF79AEF5), Color(0xFF2F6FD0), Color(0xFF163E7A), Color(0xFF1D4F96), Color(0xFF4FA3B8)),
            ThemePreset("emerald", Color(0xFF146B48), Color(0xFF5ACB95), Color(0xFF1E8A5E), Color(0xFF0E4D34), Color(0xFF13603F), Color(0xFF7BAA8F)),
            ThemePreset("purple_glass", Color(0xFF6A3D9E), Color(0xFFBDA0F2), Color(0xFF8250C8), Color(0xFF412270), Color(0xFF5B2E8E), Color(0xFFB07CC6)),
            ThemePreset("silver_titanium", Color(0xFF4F5764), Color(0xFFD5DAE1), Color(0xFF7A828D), Color(0xFF474D56), Color(0xFF9AA2AD), Color(0xFF9AA1AB), backgroundLight = Color(0xFFF4F5F7)),
        )

        fun byId(id: String?): ThemePreset = all.firstOrNull { it.id == id } ?: all.first()
    }
}

/** Colour maths: HEX, HSV, WCAG contrast and readability fixes. */
object ColorMath {
    fun parseHex(s: String?): Color? {
        val t = s?.trim()?.removePrefix("#") ?: return null
        if (t.length != 6 || !t.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }) return null
        return Color(0xFF000000 or t.toLong(16))
    }

    fun toHex(c: Color): String = "#%06X".format(c.toArgb() and 0xFFFFFF)

    fun luminance(c: Color): Double {
        fun ch(v: Float): Double = if (v <= 0.03928f) v / 12.92 else Math.pow((v + 0.055) / 1.055, 2.4)
        return 0.2126 * ch(c.red) + 0.7152 * ch(c.green) + 0.0722 * ch(c.blue)
    }

    /** WCAG contrast ratio, 1 … 21. */
    fun contrast(a: Color, b: Color): Double {
        val la = luminance(a); val lb = luminance(b)
        return (max(la, lb) + 0.05) / (min(la, lb) + 0.05)
    }

    /** Colour of [fg] (with alpha) painted over opaque [bg]. */
    fun over(fg: Color, bg: Color): Color = Color(
        red = fg.red * fg.alpha + bg.red * (1 - fg.alpha),
        green = fg.green * fg.alpha + bg.green * (1 - fg.alpha),
        blue = fg.blue * fg.alpha + bg.blue * (1 - fg.alpha),
    )

    fun mix(a: Color, b: Color, t: Float): Color = Color(
        red = a.red + (b.red - a.red) * t,
        green = a.green + (b.green - a.green) * t,
        blue = a.blue + (b.blue - a.blue) * t,
    )

    fun lighten(c: Color, t: Float) = mix(c, Color.White, t)
    fun darken(c: Color, t: Float) = mix(c, Color.Black, t)

    /**
     * Nudges [fg] lighter or darker (keeping its hue) until it reaches [min] contrast with [bg].
     * Used by "Fix automatically" so a chosen colour stays recognisable but readable.
     */
    fun ensureContrast(fg: Color, bg: Color, min: Double): Color {
        if (contrast(fg, bg) >= min) return fg
        val towardWhite = luminance(bg) < 0.4
        for (i in 1..20) {
            val c = if (towardWhite) lighten(fg, i * 0.05f) else darken(fg, i * 0.05f)
            if (contrast(c, bg) >= min) return c
        }
        return if (towardWhite) Color.White else Color.Black
    }

    /** Readable text colour on a filled [bg] (e.g. a button): white or near-black. */
    fun onColor(bg: Color): Color = if (contrast(Color.White, bg) >= contrast(Color(0xFF111316), bg)) Color.White else Color(0xFF111316)

    fun toHsv(c: Color): FloatArray {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(c.toArgb(), hsv)
        return hsv
    }

    fun fromHsv(h: Float, s: Float, v: Float): Color = Color(android.graphics.Color.HSVToColor(floatArrayOf(h, s, v)))
}
