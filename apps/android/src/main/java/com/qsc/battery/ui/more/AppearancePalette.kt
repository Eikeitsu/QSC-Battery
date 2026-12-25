package com.qsc.battery.ui.more

import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamicColorScheme
import com.materialkolor.dynamiccolor.ColorSpec
import com.qsc.battery.data.i18n.t
import com.qsc.battery.ui.design.charge.ChargeChip
import com.qsc.battery.ui.design.charge.ChargeChipGroup
import com.qsc.battery.ui.design.charge.ChargeSection
import com.qsc.battery.ui.design.charge.ChargeTheme
import com.qsc.battery.ui.design.charge.ChargeToggleRow
import com.qsc.battery.ui.design.charge.chargeSectionItem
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
internal fun PaletteStudioSection(
    settings: ThemeSettings,
    dark: Boolean,
    onSelectWallpaper: () -> Unit,
    onSelectSeed: (Int) -> Unit,
    onSelectPaletteStyle: (PaletteStyleName) -> Unit,
    onToggleSpec2025: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val paletteStyle = runCatching {
        PaletteStyle.valueOf(settings.paletteStyle.wire)
    }.getOrDefault(PaletteStyle.TonalSpot)
    val specAllowed = supportsSpec2025(paletteStyle)
    val specVersion = if (settings.colorSpec == "SPEC_2025" && specAllowed) {
        ColorSpec.SpecVersion.SPEC_2025
    } else {
        ColorSpec.SpecVersion.SPEC_2021
    }

    ChargeSection(title = t("android.appearance.palette_title")) {
        Column(
            modifier = Modifier
                .chargeSectionItem()
                .padding(vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val dynScheme = if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
                    val wallpaperSelected = settings.dynamicColor && wallpaperColorSupported
                    TonalSwatchButton(
                        topColor = dynScheme.primary,
                        bottomLeftColor = dynScheme.secondaryContainer,
                        bottomRightColor = dynScheme.tertiaryContainer,
                        selected = wallpaperSelected,
                        label = t("android.appearance.palette.wallpaper"),
                        badgeIcon = Icons.Outlined.AutoAwesome,
                        onClick = onSelectWallpaper,
                    )
                }
                SeedPresets.forEach { rawHex ->
                    val seedColor = Color(rawHex)
                    val scheme = remember(rawHex, dark, paletteStyle, specVersion) {
                        dynamicColorScheme(
                            seedColor = seedColor,
                            isDark = dark,
                            style = paletteStyle,
                            specVersion = specVersion,
                        )
                    }
                    val selected = !(settings.dynamicColor && wallpaperColorSupported) &&
                        settings.keyColor == rawHex.toInt()
                    TonalSwatchButton(
                        topColor = scheme.primary,
                        bottomLeftColor = scheme.secondaryContainer,
                        bottomRightColor = scheme.tertiaryContainer,
                        selected = selected,
                        label = null,
                        badgeIcon = null,
                        onClick = { onSelectSeed(rawHex.toInt()) },
                    )
                }
            }

            if (!(settings.dynamicColor && wallpaperColorSupported)) {
                Text(
                    text = t("android.appearance.palette.style_section"),
                    style = ChargeTheme.typography.caption,
                    color = ChargeTheme.colors.muted,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                val styleChips = PaletteStyleName.entries.map { item ->
                    ChargeChip(item.wire, paletteStyleKey(item))
                }
                ChargeChipGroup(
                    chips = styleChips,
                    selectedId = settings.paletteStyle.wire,
                    edgePadding = 16.dp,
                    scrollable = true,
                    onSelect = { wire ->
                        onSelectPaletteStyle(PaletteStyleName.fromWire(wire))
                    },
                )
            }
        }

        if (!(settings.dynamicColor && wallpaperColorSupported) && specAllowed) {
            ChargeToggleRow(
                title = t("android.appearance.palette.spec_2025"),
                checked = settings.colorSpec == "SPEC_2025",
                summary = t("android.appearance.palette.spec_2025_summary"),
                onCheckedChange = onToggleSpec2025,
            )
        }
    }
}

@Composable
private fun TonalSwatchButton(
    topColor: Color,
    bottomLeftColor: Color,
    bottomRightColor: Color,
    selected: Boolean,
    label: String?,
    badgeIcon: ImageVector?,
    onClick: () -> Unit,
) {
    val colors = ChargeTheme.colors
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(if (selected) colors.secondaryContainer else colors.surfaceHigh.copy(alpha = 0.65f))
                .border(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) colors.accent else colors.stroke.copy(alpha = 0.4f),
                    shape = RoundedCornerShape(18.dp),
                )
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape),
            ) {
                val w = size.width
                val h = size.height
                drawRect(color = topColor, topLeft = Offset.Zero, size = Size(w, h / 2f))
                drawRect(color = bottomLeftColor, topLeft = Offset(0f, h / 2f), size = Size(w / 2f, h / 2f))
                drawRect(color = bottomRightColor, topLeft = Offset(w / 2f, h / 2f), size = Size(w / 2f, h / 2f))
            }
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(colors.accent),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        tint = colors.onAccent,
                        modifier = Modifier.size(14.dp),
                    )
                }
            } else if (badgeIcon != null) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(colors.surface.copy(alpha = 0.9f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = badgeIcon,
                        contentDescription = null,
                        tint = colors.ink,
                        modifier = Modifier.size(12.dp),
                    )
                }
            }
        }
        if (!label.isNullOrBlank()) {
            Text(
                text = label,
                style = ChargeTheme.typography.caption,
                color = if (selected) colors.accent else colors.muted,
                maxLines = 1,
            )
        } else {
            Spacer(modifier = Modifier.height(16.dp))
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
