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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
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
    showDot: Boolean = false,
) {
    val targetBg = when (tone) {
        ChargeChipTone.Neutral -> ChargeTheme.colors.surfaceStrong
        ChargeChipTone.Ok -> ChargeTheme.colors.success.copy(alpha = 0.12f)
        ChargeChipTone.Update -> ChargeTheme.colors.accent.copy(alpha = 0.12f)
        ChargeChipTone.Caution -> ChargeTheme.colors.warn.copy(alpha = 0.14f)
        ChargeChipTone.Warn -> ChargeTheme.colors.danger.copy(alpha = 0.12f)
    }
    val targetFg = when (tone) {
        ChargeChipTone.Neutral -> ChargeTheme.colors.muted
        ChargeChipTone.Ok -> ChargeTheme.colors.success
        ChargeChipTone.Update -> ChargeTheme.colors.accent
        ChargeChipTone.Caution -> ChargeTheme.colors.warn
        ChargeChipTone.Warn -> ChargeTheme.colors.danger
    }
    val bg by animateColorAsState(targetBg, tween(240), label = "chipBg")
    val fg by animateColorAsState(targetFg, tween(240), label = "chipFg")
    val shape = RoundedCornerShape(999.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(bg)
            .border(
                width = 1.dp,
                color = if (tone == ChargeChipTone.Neutral) {
                    ChargeTheme.colors.stroke
                } else {
                    fg.copy(alpha = 0.22f)
                },
                shape = shape,
            )
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (showDot) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(fg),
            )
        }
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
        BannerTone.Info -> ChargeTheme.colors.accent.copy(alpha = 0.09f)
        BannerTone.Warn -> ChargeTheme.colors.danger.copy(alpha = 0.10f)
        BannerTone.Caution -> ChargeTheme.colors.warn.copy(alpha = 0.12f)
        BannerTone.Ok -> ChargeTheme.colors.success.copy(alpha = 0.11f)
    }
    val targetBorder = when (tone) {
        BannerTone.Info -> ChargeTheme.colors.accent.copy(alpha = 0.22f)
        BannerTone.Warn -> ChargeTheme.colors.danger.copy(alpha = 0.26f)
        BannerTone.Caution -> ChargeTheme.colors.warn.copy(alpha = 0.28f)
        BannerTone.Ok -> ChargeTheme.colors.success.copy(alpha = 0.26f)
    }
    val bg by animateColorAsState(targetBg, tween(260), label = "bannerBg")
    val border by animateColorAsState(targetBorder, tween(260), label = "bannerBorder")
    val shape = RoundedCornerShape(ChargeTheme.dimens.radiusMd)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(bg)
            .border(1.dp, border, shape)
            .padding(15.dp),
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
            .clip(RoundedCornerShape(12.dp))
            .background(ChargeTheme.colors.surfaceStrong.copy(alpha = 0.72f))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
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
            val segShape = RoundedCornerShape(9.dp)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(segShape)
                    .background(bg)
                    .then(
                        if (selected) {
                            Modifier.border(1.dp, ChargeTheme.colors.stroke, segShape)
                        } else {
                            Modifier
                        },
                    )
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
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                )
            }
        }
    }
}
