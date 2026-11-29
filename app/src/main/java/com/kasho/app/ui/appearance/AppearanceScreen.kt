@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.kasho.app.ui.appearance

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavHostController
import androidx.compose.foundation.isSystemInDarkTheme
import com.kasho.app.AppContainer
import com.kasho.app.R
import com.kasho.app.data.settings.ThemeMode
import com.kasho.app.ui.AppearanceScope
import com.kasho.app.ui.components.ConfirmDialog
import com.kasho.app.ui.components.IconTile
import com.kasho.app.ui.components.KashoBackground
import com.kasho.app.ui.components.KashoTopBar
import com.kasho.app.ui.components.LocalHaptics
import com.kasho.app.ui.components.SectionHeader
import com.kasho.app.ui.components.SelectChip
import com.kasho.app.ui.components.WarningBanner
import com.kasho.app.ui.glass.GlassButton
import com.kasho.app.ui.glass.GlassCard
import com.kasho.app.ui.glass.GlassSecondaryButton
import com.kasho.app.ui.glass.GlassTab
import com.kasho.app.ui.glass.GlassTextButton
import com.kasho.app.ui.glass.GlassTextField
import com.kasho.app.ui.glass.GlassTheme
import com.kasho.app.ui.navigation.kashoViewModel
import com.kasho.app.ui.theme.Kasho
import com.kasho.app.ui.theme.KashoTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Settings › Appearance. Every change goes to a draft shown in the live preview; nothing changes
 * in the rest of the app until "Apply". "Cancel" (or leaving) throws the draft away.
 */
class AppearanceViewModel(private val container: AppContainer) : ViewModel() {
    private val _saved = MutableStateFlow<AppearanceConfig?>(null)
    val saved: StateFlow<AppearanceConfig?> = _saved.asStateFlow()
    private val _draft = MutableStateFlow<AppearanceConfig?>(null)
    val draft: StateFlow<AppearanceConfig?> = _draft.asStateFlow()

    init {
        viewModelScope.launch {
            val s = container.data.filterNotNull().first().settings.appearance
            _saved.value = s; _draft.value = s
        }
    }

    fun edit(f: (AppearanceConfig) -> AppearanceConfig) = _draft.update { it?.let(f)?.sanitized() }

    fun cancel() { _draft.value = _saved.value }

    /** Saves the draft if every colour is readable. Returns false when blocked. */
    fun apply(): Boolean {
        val d = _draft.value ?: return false
        if (AppearanceCheck.issuesBothModes(d).isNotEmpty()) return false
        // Saved on the IO dispatcher: independent of the UI thread, survives quick navigation.
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) { container.settings.setAppearance(d) }
        _saved.value = d
        return true
    }

    fun saveTheme(name: String) = edit { c ->
        val n = name.trim().take(30)
        if (n.isEmpty()) c else c.copy(saved = c.saved.filterNot { it.name == n } + SavedTheme(n, c.lookOnly()))
    }

    fun useTheme(t: SavedTheme) = edit { c -> t.look.copy(saved = c.saved) }
    fun deleteTheme(t: SavedTheme) = edit { c -> c.copy(saved = c.saved - t) }
}

private val Swatches = listOf(
    0xFF8C2540, 0xFFB23C58, 0xFFDD7489, 0xFF6A3D9E, 0xFF1B5AA6, 0xFF4FA3B8,
    0xFF146B48, 0xFF5ACB95, 0xFFE0A100, 0xFFD9822B, 0xFF454B55, 0xFFC3C8D0,
    0xFF111316, 0xFF1E2128, 0xFF2A2D33, 0xFFF3F1F2, 0xFFFFFFFF, 0xFF7D8189,
).map { Color(it) }

@Composable
fun AppearanceScreen(nav: NavHostController) {
    val vm = kashoViewModel(key = "appearance") { AppearanceViewModel(it) }
    val draft by vm.draft.collectAsStateWithLifecycle()
    val saved by vm.saved.collectAsStateWithLifecycle()
    val haptics = LocalHaptics.current
    val d = draft ?: return
    val themeMode = com.kasho.app.ui.navigation.appContainer().data.collectAsStateWithLifecycle().value?.settings?.themeMode ?: ThemeMode.SYSTEM
    val systemDark = isSystemInDarkTheme()
    var editDark by remember { mutableStateOf(themeMode == ThemeMode.DARK || (themeMode == ThemeMode.SYSTEM && systemDark)) }
    var openKey by remember { mutableStateOf<String?>(null) }
    var themeName by remember { mutableStateOf("") }
    var confirmResetAll by remember { mutableStateOf(false) }
    var blocked by remember { mutableStateOf(false) }
    val issues = remember(d) { AppearanceCheck.issuesBothModes(d) }
    val dirty = d != saved

    KashoBackground {
        Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
            KashoTopBar(stringResource(R.string.appearance_custom), onBack = { vm.cancel(); nav.popBackStack() })
            // Live preview stays on top while scrolling the controls.
            Box(Modifier.padding(horizontal = 16.dp)) { LivePreview(d, editDark) }
            LazyColumn(
                Modifier.weight(1f).testTag("appearance_list"),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // ---- Text size ----
                item(key = "text") {
                    GlassCard(Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.text_size), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            Text("${(d.fontScale * 100).roundToInt()}%", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        }
                        ScaleSlider(d.fontScale, AppearanceConfig.FONT_MIN, AppearanceConfig.FONT_MAX, "slider_font") { v -> vm.edit { it.copy(fontScale = v) } }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            TextSizeStep.entries.forEach { step ->
                                SelectChip(stringResource(stepLabel(step)), kotlin.math.abs(d.fontScale - step.scale) < 0.02f, { haptics.tap(); vm.edit { it.copy(fontScale = step.scale) } }, Modifier.testTag("text_${step.name}"))
                            }
                        }
                        GlassTextButton(onClick = { vm.edit { it.resetText() } }) { Text(stringResource(R.string.reset_text_size)) }
                    }
                }
                // ---- Interface size ----
                item(key = "sizes") {
                    GlassCard(Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.interface_size), style = MaterialTheme.typography.titleSmall)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                            UiDensity.entries.forEach { den ->
                                SelectChip(stringResource(densityLabel(den)), d.density == den, { haptics.tap(); vm.edit { it.copy(density = den) } }, Modifier.testTag("density_${den.name}"))
                            }
                        }
                        LabeledSlider(R.string.size_whole, d.uiScale, AppearanceConfig.UI_MIN, AppearanceConfig.UI_MAX, "slider_ui") { v -> vm.edit { it.copy(uiScale = v) } }
                        LabeledSlider(R.string.size_cards, d.cardScale, AppearanceConfig.PART_MIN, AppearanceConfig.PART_MAX, "slider_cards") { v -> vm.edit { it.copy(cardScale = v) } }
                        LabeledSlider(R.string.size_buttons, d.buttonScale, AppearanceConfig.PART_MIN, AppearanceConfig.PART_MAX, "slider_buttons") { v -> vm.edit { it.copy(buttonScale = v) } }
                        LabeledSlider(R.string.size_icons, d.iconScale, AppearanceConfig.PART_MIN, AppearanceConfig.PART_MAX, "slider_icons") { v -> vm.edit { it.copy(iconScale = v) } }
                        GlassTextButton(onClick = { vm.edit { it.resetSizes() } }) { Text(stringResource(R.string.reset_sizes)) }
                    }
                }
                // ---- Ready-made themes ----
                item(key = "presets") {
                    GlassCard(Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.themes), style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(8.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ThemePreset.all.forEach { p ->
                                val selected = d.presetId == p.id && d.light.isEmpty() && d.dark.isEmpty()
                                PresetChip(p, selected, presetLabel(p.id)) {
                                    haptics.tap(); vm.edit { it.copy(presetId = p.id, light = emptyMap(), dark = emptyMap()) }
                                }
                            }
                        }
                        if (d.saved.isNotEmpty()) {
                            Spacer(Modifier.height(10.dp))
                            Text(stringResource(R.string.my_themes), style = MaterialTheme.typography.labelLarge)
                            d.saved.forEach { t ->
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable { haptics.tap(); vm.useTheme(t) }.padding(vertical = 6.dp).testTag("saved_${t.name}")) {
                                    Swatch(resolvePrimary(t.look, editDark), 22)
                                    Spacer(Modifier.width(10.dp))
                                    Text(t.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                    com.kasho.app.ui.glass.GlassIconButton(onClick = { vm.deleteTheme(t) }, size = 32.dp) {
                                        Icon(Icons.Filled.DeleteOutline, stringResource(R.string.delete), modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GlassTextField(
                                themeName, { themeName = it.take(30) },
                                modifier = Modifier.weight(1f).testTag("theme_name"),
                                placeholder = { Text(stringResource(R.string.theme_name_hint)) },
                                singleLine = true,
                            )
                            GlassSecondaryButton(onClick = { vm.saveTheme(themeName); themeName = "" }, enabled = themeName.isNotBlank(), modifier = Modifier.testTag("save_theme")) {
                                Text(stringResource(R.string.save_theme))
                            }
                        }
                    }
                }
                // ---- Colours (per light / dark) ----
                item(key = "mode") {
                    GlassTab(
                        listOf(stringResource(R.string.theme_light), stringResource(R.string.theme_dark)),
                        if (editDark) 1 else 0,
                        { editDark = it == 1; openKey = null },
                        Modifier.testTag("mode_tabs"),
                    )
                    Text(
                        stringResource(R.string.colors_per_mode_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp, start = 4.dp),
                    )
                }
                item(key = "app_colors") {
                    GlassCard(Modifier.fillMaxWidth(), padding = 10.dp) {
                        Text(stringResource(R.string.app_colors), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(4.dp))
                        ColorToken.entries.forEach { t ->
                            ColorRow(t.key, stringResource(tokenLabel(t)), d, editDark, openKey == t.key, { openKey = if (openKey == t.key) null else t.key }) { hex ->
                                vm.edit { it.withColor(t.key, hex, editDark) }
                            }
                        }
                    }
                }
                SectionGroup.entries.forEach { group ->
                    item(key = "group_${group.name}") {
                        GlassCard(Modifier.fillMaxWidth(), padding = 10.dp) {
                            Text(stringResource(groupLabel(group)), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(4.dp))
                            SectionToken.entries.filter { it.group == group }.forEach { t ->
                                ColorRow(t.key, stringResource(sectionLabel(t)), d, editDark, openKey == t.key, { openKey = if (openKey == t.key) null else t.key }) { hex ->
                                    vm.edit { it.withColor(t.key, hex, editDark) }
                                }
                            }
                        }
                    }
                }
                item(key = "resets") {
                    GlassCard(Modifier.fillMaxWidth()) {
                        GlassTextButton(onClick = { vm.edit { it.resetColors() } }, modifier = Modifier.testTag("reset_colors")) { Text(stringResource(R.string.reset_colors)) }
                        GlassTextButton(onClick = { vm.edit { it.resetText() } }) { Text(stringResource(R.string.reset_text_size)) }
                        GlassTextButton(onClick = { confirmResetAll = true }, modifier = Modifier.testTag("reset_all")) { Text(stringResource(R.string.reset_all_appearance), color = Kasho.colors.expense) }
                    }
                }
            }
            // ---- Readability guard + Apply / Cancel ----
            if (issues.isNotEmpty()) {
                val (modeDark, first) = issues.first()
                WarningBanner(
                    text = stringResource(
                        R.string.contrast_problem,
                        labelForKey(first.key),
                        stringResource(if (modeDark) R.string.theme_dark else R.string.theme_light),
                        String.format(java.util.Locale.US, "%.1f", first.ratio),
                    ),
                    modifier = Modifier.padding(horizontal = 16.dp).testTag("contrast_warning"),
                    action = stringResource(R.string.fix_automatically),
                    onAction = { haptics.tap(); vm.edit { AppearanceCheck.autoFix(AppearanceCheck.autoFix(it, false), true) } },
                )
            } else if (blocked) {
                blocked = false
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp).navigationBarsPadding(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                GlassSecondaryButton(onClick = { haptics.tap(); vm.cancel() }, enabled = dirty, modifier = Modifier.weight(1f).testTag("appearance_cancel")) {
                    Text(stringResource(R.string.cancel_changes))
                }
                GlassButton(
                    onClick = { if (vm.apply()) haptics.success() else { haptics.warning(); blocked = true } },
                    enabled = dirty && issues.isEmpty(),
                    modifier = Modifier.weight(1f).testTag("appearance_apply"),
                ) { Text(stringResource(R.string.apply_changes)) }
            }
        }
    }

    if (confirmResetAll) {
        ConfirmDialog(
            title = stringResource(R.string.reset_all_appearance),
            text = stringResource(R.string.reset_all_appearance_text),
            confirmLabel = stringResource(R.string.reset),
            onConfirm = { vm.edit { it.resetAll() } },
            onDismiss = { confirmResetAll = false },
        )
    }
}

/** A miniature of real KASHO UI rendered with the draft: text size, sizes and colours. */
@Composable
private fun LivePreview(cfg: AppearanceConfig, dark: Boolean) {
    AppearanceScope(cfg) {
        KashoTheme(if (dark) ThemeMode.DARK else ThemeMode.LIGHT, cfg) {
            GlassTheme(smooth = true, appearance = cfg) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 230.dp)
                        .background(com.kasho.app.ui.glass.Glass.colors.backdropBase, RoundedCornerShape(20.dp))
                        .padding(10.dp)
                        .testTag("live_preview")
                        .semantics { contentDescription = "preview" },
                ) {
                    androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(stringResource(R.string.preview), style = MaterialTheme.typography.titleMedium, color = Tokens.section.heading)
                            GlassCard(Modifier.fillMaxWidth(), padding = 12.dp, tint = Tokens.section.debtCardTint) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconTile(Icons.Filled.ShoppingBag, Tokens.section.settingsIcon, size = 32.dp)
                                    Spacer(Modifier.width(10.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(stringResource(R.string.preview_person), style = MaterialTheme.typography.bodyLarge, color = Tokens.section.debtTitle, maxLines = 1)
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Filled.CalendarMonth, null, tint = Tokens.section.dateIcon, modifier = Modifier.size(14.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("29/11", style = MaterialTheme.typography.labelSmall, color = Tokens.section.dateText)
                                            Spacer(Modifier.width(8.dp))
                                            Text(stringResource(R.string.preview_product), style = MaterialTheme.typography.labelSmall, color = Tokens.section.productName, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text("$500.00", style = MaterialTheme.typography.titleSmall, color = Tokens.section.debtTotal, fontWeight = FontWeight.SemiBold)
                                        Text("$300.00", style = MaterialTheme.typography.labelMedium, color = Tokens.section.debtAmount)
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Row {
                                    Text("+$3,650", style = MaterialTheme.typography.labelLarge, color = Kasho.colors.income, modifier = Modifier.weight(1f))
                                    Text("-$1,788", style = MaterialTheme.typography.labelLarge, color = Kasho.colors.expense, modifier = Modifier.weight(1f))
                                    Text("$25.00", style = MaterialTheme.typography.labelLarge, color = Tokens.section.productPrice)
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                GlassButton(onClick = {}, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.save), maxLines = 1) }
                                GlassSecondaryButton(onClick = {}, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.cancel), maxLines = 1) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScaleSlider(value: Float, min: Float, max: Float, tag: String, onChange: (Float) -> Unit) {
    Slider(
        value = value,
        onValueChange = { onChange((it * 100).roundToInt() / 100f) },
        valueRange = min..max,
        modifier = Modifier.testTag(tag),
        colors = SliderDefaults.colors(thumbColor = MaterialTheme.colorScheme.primary, activeTrackColor = MaterialTheme.colorScheme.primary),
    )
}

@Composable
private fun LabeledSlider(label: Int, value: Float, min: Float, max: Float, tag: String, onChange: (Float) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(label), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text("${(value * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    ScaleSlider(value, min, max, tag, onChange)
}

@Composable
private fun PresetChip(p: ThemePreset, selected: Boolean, label: Int, onClick: () -> Unit) {
    Column(
        Modifier
            .clip14()
            .clickable(onClick = onClick)
            .padding(6.dp)
            .testTag("preset_${p.id}"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(40.dp)
                .background(Brush.linearGradient(listOf(p.accentTop, p.accentBottom)), CircleShape)
                .border(if (selected) 2.dp else 1.dp, if (selected) MaterialTheme.colorScheme.onSurface else Color.White.copy(alpha = 0.3f), CircleShape),
            contentAlignment = Alignment.Center,
        ) { if (selected) Icon(Icons.Filled.Check, null, tint = ColorMath.onColor(p.accentTop), modifier = Modifier.size(18.dp)) }
        Text(stringResource(label), style = MaterialTheme.typography.labelSmall, maxLines = 1)
    }
}

private fun Modifier.clip14(): Modifier = this.clip(RoundedCornerShape(14.dp))

@Composable
private fun Swatch(c: Color, sizeDp: Int) {
    Box(Modifier.size(sizeDp.dp).background(c, CircleShape).border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f), CircleShape))
}

private fun resolvePrimary(c: AppearanceConfig, dark: Boolean): Color =
    c.color(ColorToken.PRIMARY.key, dark) ?: if (dark) c.preset.primaryDark else c.preset.primaryLight

/** One colour setting: swatch, name and HEX; tapping opens the inline colour picker. */
@Composable
private fun ColorRow(
    key: String,
    label: String,
    cfg: AppearanceConfig,
    dark: Boolean,
    open: Boolean,
    onToggle: () -> Unit,
    onPick: (String?) -> Unit,
) {
    val custom = cfg.color(key, dark)
    val current = custom ?: currentColorFor(key, cfg, dark)
    Column {
        Row(
            Modifier.fillMaxWidth().clip14().clickable(onClick = onToggle).padding(horizontal = 6.dp, vertical = 8.dp).testTag("color_$key"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Swatch(current, 26)
            Spacer(Modifier.width(12.dp))
            Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Text(
                if (custom != null) ColorMath.toHex(custom) else stringResource(R.string.color_default),
                style = MaterialTheme.typography.labelMedium.copy(textDirection = TextDirection.Ltr),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (open) ColorPicker(key, current, custom != null, onPick)
    }
}

/** Inline picker: hue / saturation / brightness sliders, HEX input and quick swatches. */
@Composable
private fun ColorPicker(key: String, initial: Color, isCustom: Boolean, onPick: (String?) -> Unit) {
    val hsv0 = remember(initial) { ColorMath.toHsv(initial) }
    var h by remember(key) { mutableStateOf(hsv0[0]) }
    var s by remember(key) { mutableStateOf(hsv0[1]) }
    var v by remember(key) { mutableStateOf(hsv0[2]) }
    var hex by remember(key) { mutableStateOf(ColorMath.toHex(initial)) }
    fun emit(c: Color) { hex = ColorMath.toHex(c); onPick(hex) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp).testTag("picker_$key")) {
        val hueColors = (0..6).map { ColorMath.fromHsv(it * 60f % 360f, 1f, 1f) }
        PickerSlider(R.string.hue, h / 360f, Brush.horizontalGradient(hueColors), "hue_$key") { h = it * 360f; emit(ColorMath.fromHsv(h, s, v)) }
        PickerSlider(R.string.saturation, s, Brush.horizontalGradient(listOf(ColorMath.fromHsv(h, 0f, v), ColorMath.fromHsv(h, 1f, v))), "sat_$key") { s = it; emit(ColorMath.fromHsv(h, s, v)) }
        PickerSlider(R.string.brightness, v, Brush.horizontalGradient(listOf(Color.Black, ColorMath.fromHsv(h, s, 1f))), "val_$key") { v = it; emit(ColorMath.fromHsv(h, s, v)) }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GlassTextField(
                hex,
                { t ->
                    hex = t.take(7)
                    ColorMath.parseHex(hex)?.let { c ->
                        val x = ColorMath.toHsv(c); h = x[0]; s = x[1]; v = x[2]; onPick(ColorMath.toHex(c))
                    }
                },
                modifier = Modifier.weight(1f).testTag("hex_$key"),
                singleLine = true,
                isError = ColorMath.parseHex(hex) == null,
                label = { Text("HEX") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                textStyle = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Ltr),
            )
            if (isCustom) {
                GlassTextButton(onClick = { onPick(null) }, modifier = Modifier.testTag("default_$key")) { Text(stringResource(R.string.color_default)) }
            }
        }
        Spacer(Modifier.height(6.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Swatches.forEach { c ->
                Box(Modifier.size(28.dp).clip14().clickable { val x = ColorMath.toHsv(c); h = x[0]; s = x[1]; v = x[2]; emit(c) }) { Swatch(c, 28) }
            }
        }
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
private fun PickerSlider(label: Int, value: Float, track: Brush, tag: String, onChange: (Float) -> Unit) {
    Text(stringResource(label), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Box(contentAlignment = Alignment.Center) {
        Box(Modifier.fillMaxWidth().padding(horizontal = 10.dp).height(8.dp).background(track, RoundedCornerShape(4.dp)))
        Slider(
            value = value.coerceIn(0f, 1f),
            onValueChange = onChange,
            modifier = Modifier.testTag(tag),
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = Color.Transparent,
                inactiveTrackColor = Color.Transparent,
            ),
        )
    }
}

/** The colour a token shows right now (preset / default), for rows without a custom value. */
private fun currentColorFor(key: String, cfg: AppearanceConfig, dark: Boolean): Color {
    val r = com.kasho.app.ui.theme.resolveAppearance(dark, cfg)
    val g = com.kasho.app.ui.glass.glassColorsFor(dark, cfg)
    val sc = r.sections
    return when (key) {
        ColorToken.PRIMARY.key -> r.scheme.primary
        ColorToken.SECONDARY.key -> r.scheme.secondary
        ColorToken.BACKGROUND.key -> g.backdropBase
        ColorToken.CARD.key -> ColorMath.over(g.fillTop, g.backdropBase)
        ColorToken.BUTTON.key -> ColorMath.mix(g.accentTop, g.accentBottom, 0.5f)
        ColorToken.BORDER.key -> ColorMath.over(g.rimTop, g.backdropBase)
        ColorToken.ICON.key -> sc.icon
        ColorToken.TEXT.key -> r.scheme.onSurface
        ColorToken.HEADING.key -> sc.heading
        ColorToken.SELECTION.key -> ColorMath.over(g.pressedOverlay.copy(alpha = 1f), g.backdropBase)
        ColorToken.GLOW.key -> g.backdropLight1.copy(alpha = 1f)
        SectionToken.DEBT_TOTAL.key -> sc.debtTotal
        SectionToken.DEBT_AMOUNT.key -> sc.debtAmount
        SectionToken.DEBT_TITLE.key -> sc.debtTitle
        SectionToken.DEBT_CARD.key -> sc.debtCardTint ?: ColorMath.over(g.fillTop, g.backdropBase)
        SectionToken.DATE_TEXT.key -> sc.dateText
        SectionToken.DATE_ICON.key -> sc.dateIcon
        SectionToken.PRODUCT_NAME.key -> sc.productName
        SectionToken.PRODUCT_PRICE.key -> sc.productPrice
        SectionToken.INCOME.key -> r.extra.income
        SectionToken.CHART_INCOME.key -> sc.chartIncome
        SectionToken.EXPENSE.key -> r.extra.expense
        SectionToken.CHART_EXPENSE.key -> sc.chartExpense
        SectionToken.ALERT.key -> r.extra.warning
        SectionToken.SETTINGS_ICON.key -> sc.settingsIcon
        else -> r.scheme.onSurface
    }
}

@Composable
private fun labelForKey(key: String): String =
    ColorToken.entries.firstOrNull { it.key == key }?.let { stringResource(tokenLabel(it)) }
        ?: SectionToken.entries.firstOrNull { it.key == key }?.let { stringResource(sectionLabel(it)) }
        ?: key

private fun stepLabel(s: TextSizeStep) = when (s) {
    TextSizeStep.SMALL -> R.string.size_small
    TextSizeStep.MEDIUM -> R.string.size_medium
    TextSizeStep.LARGE -> R.string.size_large
    TextSizeStep.EXTRA_LARGE -> R.string.size_extra_large
}

private fun densityLabel(d: UiDensity) = when (d) {
    UiDensity.COMPACT -> R.string.density_compact
    UiDensity.COMFORTABLE -> R.string.density_comfortable
    UiDensity.SPACIOUS -> R.string.density_spacious
}

private fun presetLabel(id: String) = when (id) {
    "gray_titanium" -> R.string.preset_gray_titanium
    "midnight_black" -> R.string.preset_midnight_black
    "ocean_blue" -> R.string.preset_ocean_blue
    "emerald" -> R.string.preset_emerald
    "purple_glass" -> R.string.preset_purple_glass
    "silver_titanium" -> R.string.preset_silver_titanium
    else -> R.string.preset_burgundy
}

private fun tokenLabel(t: ColorToken) = when (t) {
    ColorToken.PRIMARY -> R.string.color_primary
    ColorToken.SECONDARY -> R.string.color_secondary
    ColorToken.BACKGROUND -> R.string.color_background
    ColorToken.CARD -> R.string.color_card
    ColorToken.BUTTON -> R.string.color_button
    ColorToken.BORDER -> R.string.color_border
    ColorToken.ICON -> R.string.color_icon
    ColorToken.TEXT -> R.string.color_text
    ColorToken.HEADING -> R.string.color_heading
    ColorToken.SELECTION -> R.string.color_selection
    ColorToken.GLOW -> R.string.color_glow
}

private fun groupLabel(g: SectionGroup) = when (g) {
    SectionGroup.DEBTS -> R.string.group_debts
    SectionGroup.DATES -> R.string.group_dates
    SectionGroup.PRODUCTS -> R.string.group_products
    SectionGroup.PROFITS -> R.string.group_profits
    SectionGroup.EXPENSES -> R.string.group_expenses
    SectionGroup.ALERTS -> R.string.group_alerts
    SectionGroup.SETTINGS -> R.string.group_settings
}

private fun sectionLabel(t: SectionToken) = when (t) {
    SectionToken.DEBT_TOTAL -> R.string.sec_debt_total
    SectionToken.DEBT_AMOUNT -> R.string.sec_debt_amount
    SectionToken.DEBT_TITLE -> R.string.sec_debt_title
    SectionToken.DEBT_CARD -> R.string.sec_debt_card
    SectionToken.DATE_TEXT -> R.string.sec_date_text
    SectionToken.DATE_ICON -> R.string.sec_date_icon
    SectionToken.PRODUCT_NAME -> R.string.sec_product_name
    SectionToken.PRODUCT_PRICE -> R.string.sec_product_price
    SectionToken.INCOME -> R.string.sec_income
    SectionToken.CHART_INCOME -> R.string.sec_chart_income
    SectionToken.EXPENSE -> R.string.sec_expense
    SectionToken.CHART_EXPENSE -> R.string.sec_chart_expense
    SectionToken.ALERT -> R.string.sec_alert
    SectionToken.SETTINGS_ICON -> R.string.sec_settings_icon
}
