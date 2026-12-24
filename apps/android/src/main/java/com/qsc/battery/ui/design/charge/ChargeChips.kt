package com.qsc.battery.ui.design.charge

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

enum class ChargeChipTone { Neutral, Ok, Update, Caution, Warn }

@Composable
fun ChargeStatusChip(
    text: String,
    tone: ChargeChipTone,
    modifier: Modifier = Modifier,
) {
    val targetBg = when (tone) {
        ChargeChipTone.Neutral -> ChargeTheme.colors.surfaceStrong
        ChargeChipTone.Ok -> ChargeTheme.colors.success.copy(alpha = 0.14f)
        ChargeChipTone.Update -> ChargeTheme.colors.accent.copy(alpha = 0.14f)
        ChargeChipTone.Caution -> ChargeTheme.colors.warn.copy(alpha = 0.15f)
        ChargeChipTone.Warn -> ChargeTheme.colors.danger.copy(alpha = 0.12f)
    }
    val targetFg = when (tone) {
        ChargeChipTone.Neutral -> ChargeTheme.colors.muted
        ChargeChipTone.Ok -> ChargeTheme.colors.success
        ChargeChipTone.Update -> ChargeTheme.colors.accent
        ChargeChipTone.Caution -> ChargeTheme.colors.warn
        ChargeChipTone.Warn -> ChargeTheme.colors.danger
    }
    val bg by animateColorAsState(targetBg, tween(260), label = "chipBg")
    val fg by animateColorAsState(targetFg, tween(260), label = "chipFg")
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(
            text = text,
            style = ChargeTheme.typography.caption,
            color = fg,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

enum class BannerTone { Info, Warn, Caution, Ok }

@Composable
fun ChargeBanner(text: String, tone: BannerTone = BannerTone.Info) {
    val targetBg = when (tone) {
        BannerTone.Info -> ChargeTheme.colors.accent.copy(alpha = 0.10f)
        BannerTone.Warn -> ChargeTheme.colors.danger.copy(alpha = 0.10f)
        BannerTone.Caution -> ChargeTheme.colors.warn.copy(alpha = 0.12f)
        BannerTone.Ok -> ChargeTheme.colors.success.copy(alpha = 0.12f)
    }
    val targetBorder = when (tone) {
        BannerTone.Info -> ChargeTheme.colors.accent.copy(alpha = 0.25f)
        BannerTone.Warn -> ChargeTheme.colors.danger.copy(alpha = 0.28f)
        BannerTone.Caution -> ChargeTheme.colors.warn.copy(alpha = 0.30f)
        BannerTone.Ok -> ChargeTheme.colors.success.copy(alpha = 0.28f)
    }
    val bg by animateColorAsState(targetBg, tween(280), label = "bannerBg")
    val border by animateColorAsState(targetBorder, tween(280), label = "bannerBorder")
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(ChargeTheme.dimens.radiusMd))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(ChargeTheme.dimens.radiusMd))
            .padding(16.dp),
    ) {
        Text(text = text, style = ChargeTheme.typography.body, color = ChargeTheme.colors.ink)
    }
}

@Composable
fun ChargeSegmented(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberChargeHaptics()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(ChargeTheme.dimens.radiusSm))
            .background(ChargeTheme.colors.surfaceStrong.copy(alpha = 0.55f))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        options.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            val bg by animateColorAsState(
                targetValue = if (selected) ChargeTheme.colors.surface else Color.Transparent,
                animationSpec = tween(ChargeMotion.DURATION_MEDIUM, easing = ChargeMotion.emphasized),
                label = "segBg",
            )
            val fg by animateColorAsState(
                targetValue = if (selected) ChargeTheme.colors.accent else ChargeTheme.colors.muted,
                animationSpec = tween(ChargeMotion.DURATION_MEDIUM),
                label = "segFg",
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(bg)
                    .clickable {
                        if (!selected) haptics.tick()
                        onSelect(index)
                    }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = ChargeTheme.typography.label,
                    color = fg,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                )
            }
        }
    }
}
