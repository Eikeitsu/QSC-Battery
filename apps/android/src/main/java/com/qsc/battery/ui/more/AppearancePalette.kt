package com.qsc.battery.ui.more

import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamicColorScheme
import com.materialkolor.dynamiccolor.ColorSpec
import com.qsc.battery.data.i18n.t
import com.qsc.battery.ui.design.charge.ChargePickerRow
import com.qsc.battery.ui.design.charge.ChargeTheme
import com.qsc.battery.ui.design.charge.rememberChargeHaptics
import com.qsc.battery.ui.theme.PaletteStyleName
import com.qsc.battery.ui.theme.ThemeSettings
import com.qsc.battery.ui.theme.supportsSpec2025
import com.qsc.battery.ui.theme.wallpaperColorSupported

private val SeedPresets = listOf(
    0xFF0B6E4F,
    0xFF12B886,
    0xFF006A6A,
    0xFF1B6EF3,
    0xFF6750A4,
    0xFFB3261E,
    0xFF8B5000,
    0xFF7A5900,
    0xFF006E1C,
    0xFF006877,
)

@Composable
internal fun PaletteSwatchRow(
    settings: ThemeSettings,
    dark: Boolean,
    onSelectWallpaper: () -> Unit,
    onSelectSeed: (Int) -> Unit,
    embedded: Boolean = false,
) {
    val context = LocalContext.current
    val paletteStyle = runCatching {
        PaletteStyle.valueOf(settings.paletteStyle.wire)
    }.getOrDefault(PaletteStyle.TonalSpot)
    val specVersion = if (settings.colorSpec == "SPEC_2025" && supportsSpec2025(paletteStyle)) {
        ColorSpec.SpecVersion.SPEC_2025
    } else {
        ColorSpec.SpecVersion.SPEC_2021
    }
    val wallpaperSelected = settings.dynamicColor && wallpaperColorSupported
    val edge = if (embedded) 12.dp else ChargeTheme.dimens.pageHorizontal
    Row(
        modifier = Modifier
            .then(
                if (embedded) {
                    Modifier
                } else {
                    Modifier.layout { measurable, constraints ->
                        val extra = edge.roundToPx() * 2
                        val width = constraints.maxWidth + extra
                        val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
                        layout(constraints.maxWidth, placeable.height) {
                            placeable.place(-extra / 2, 0)
                        }
                    }
                },
            )
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = edge, vertical = if (embedded) 12.dp else 0.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val dynScheme = if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            TonalSwatchButton(
                scheme = dynScheme,
                selected = wallpaperSelected,
                label = t("android.appearance.palette.wallpaper"),
                badgeIcon = Icons.Outlined.AutoAwesome,
                onClick = onSelectWallpaper,
            )
        }
        SeedPresets.forEach { rawHex ->
            val scheme = remember(rawHex, dark, paletteStyle, specVersion) {
                dynamicColorScheme(
                    seedColor = Color(rawHex),
                    isDark = dark,
                    style = paletteStyle,
                    specVersion = specVersion,
                )
            }
            TonalSwatchButton(
                scheme = scheme,
                selected = !wallpaperSelected && settings.keyColor == rawHex.toInt(),
                label = "#" + rawHex.toString(16).takeLast(6).uppercase(),
                badgeIcon = null,
                onClick = { onSelectSeed(rawHex.toInt()) },
            )
        }
    }
}

@Composable
internal fun PaletteOptionRows(
    settings: ThemeSettings,
    styleIcon: ImageVector,
    specIcon: ImageVector,
    onSelectPaletteStyle: (PaletteStyleName) -> Unit,
    onColorSpecChange: (String) -> Unit,
) {
    val paletteStyle = runCatching {
        PaletteStyle.valueOf(settings.paletteStyle.wire)
    }.getOrDefault(PaletteStyle.TonalSpot)
    ChargePickerRow(
        title = t("android.appearance.palette.style_section"),
        options = PaletteStyleName.entries.map { it to t(paletteStyleKey(it)) },
        selected = settings.paletteStyle,
        leadingIcon = styleIcon,
        onSelect = onSelectPaletteStyle,
    )
    val specOptions = buildList {
        add("SPEC_2021" to t("android.appearance.palette.spec_2021"))
        if (supportsSpec2025(paletteStyle)) {
            add("SPEC_2025" to t("android.appearance.palette.spec_2025"))
        }
    }
    val selectedSpec = if (settings.colorSpec == "SPEC_2025" && supportsSpec2025(paletteStyle)) {
        "SPEC_2025"
    } else {
        "SPEC_2021"
    }
    ChargePickerRow(
        title = t("android.appearance.palette.spec_section"),
        options = specOptions,
        selected = selectedSpec,
        leadingIcon = specIcon,
        onSelect = onColorSpecChange,
    )
}

@Composable
private fun TonalSwatchButton(
    scheme: ColorScheme,
    selected: Boolean,
    label: String,
    badgeIcon: ImageVector?,
    onClick: () -> Unit,
) {
    val haptics = rememberChargeHaptics()
    val outer = if (selected) CircleShape else RoundedCornerShape(20.dp)
    Box(
        modifier = Modifier
            .size(68.dp)
            .clip(outer)
            .background(scheme.secondaryContainer.copy(alpha = 0.7f))
            .then(if (selected) Modifier.border(2.dp, scheme.primary, outer) else Modifier)
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = {
                    if (!selected) haptics.tick()
                    onClick()
                },
            )
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape),
        ) {
            val w = size.width
            val h = size.height
            drawRect(color = scheme.primaryContainer, topLeft = Offset.Zero, size = Size(w, h / 2f))
            drawRect(color = scheme.tertiaryContainer, topLeft = Offset(0f, h / 2f), size = Size(w / 2f, h / 2f))
            drawRect(color = scheme.secondary, topLeft = Offset(w / 2f, h / 2f), size = Size(w / 2f, h / 2f))
        }
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(scheme.primary),
            contentAlignment = Alignment.Center,
        ) {
            val glyph = if (selected) Icons.Filled.Check else badgeIcon
            if (glyph != null) {
                Icon(
                    imageVector = glyph,
                    contentDescription = null,
                    tint = scheme.onPrimary,
                    modifier = Modifier.size(15.dp),
                )
            }
        }
    }
}

private fun paletteStyleKey(style: PaletteStyleName): String = when (style) {
    PaletteStyleName.TonalSpot -> "android.appearance.palette.style.tonal_spot"
    PaletteStyleName.Neutral -> "android.appearance.palette.style.neutral"
    PaletteStyleName.Vibrant -> "android.appearance.palette.style.vibrant"
    PaletteStyleName.Expressive -> "android.appearance.palette.style.expressive"
    PaletteStyleName.Rainbow -> "android.appearance.palette.style.rainbow"
    PaletteStyleName.FruitSalad -> "android.appearance.palette.style.fruit_salad"
    PaletteStyleName.Monochrome -> "android.appearance.palette.style.monochrome"
    PaletteStyleName.Fidelity -> "android.appearance.palette.style.fidelity"
    PaletteStyleName.Content -> "android.appearance.palette.style.content"
}
