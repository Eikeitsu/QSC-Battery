package com.qsc.battery.ui.design.charge

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun ChargePrimaryButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    compact: Boolean = false,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(ChargeTheme.dimens.radiusMd)
    val interaction = remember { MutableInteractionSource() }
    val scale = rememberPressScale(interaction, enabled)
    val haptics = rememberChargeHaptics()
    val bg by animateColorAsState(
        targetValue = if (enabled) ChargeTheme.colors.accent else ChargeTheme.colors.accent.copy(alpha = 0.35f),
        animationSpec = tween(ChargeMotion.DURATION_MEDIUM),
        label = "primaryBg",
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(if (compact) 42.dp else ChargeTheme.dimens.primaryButton)
            .pressScale(scale)
            .clip(shape)
            .background(bg)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                enabled = enabled,
                role = Role.Button,
                onClick = {
                    haptics.tap()
                    onClick()
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = if (compact) ChargeTheme.typography.body else ChargeTheme.typography.headline,
            color = ChargeTheme.colors.onAccent,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

/** 行内文字操作，避免信息卡下再叠全宽主按钮。 */
@Composable
fun ChargeTextAction(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val scale = rememberPressScale(interaction, enabled, pressedScale = 0.94f)
    Text(
        text = text,
        style = ChargeTheme.typography.label,
        color = if (enabled) ChargeTheme.colors.accent else ChargeTheme.colors.muted,
        fontWeight = FontWeight.SemiBold,
        modifier = modifier
            .pressScale(scale)
            .clip(RoundedCornerShape(8.dp))
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 4.dp, vertical = 8.dp),
    )
}

/** 行尾紧凑更新按钮（tonal）。 */
@Composable
fun ChargeTonalButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val scale = rememberPressScale(interaction, enabled, pressedScale = 0.94f)
    val haptics = rememberChargeHaptics()
    Box(
        modifier = modifier
            .pressScale(scale)
            .clip(RoundedCornerShape(999.dp))
            .background(
                if (enabled) {
                    ChargeTheme.colors.accent.copy(alpha = 0.16f)
                } else {
                    ChargeTheme.colors.stroke.copy(alpha = 0.4f)
                },
            )
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                enabled = enabled,
                role = Role.Button,
                onClick = {
                    haptics.tap()
                    onClick()
                },
            )
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = ChargeTheme.typography.label,
            color = if (enabled) ChargeTheme.colors.accent else ChargeTheme.colors.muted,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
fun ChargeSecondaryButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    equalHeight: Boolean = false,
    height: Dp? = null,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(ChargeTheme.dimens.radiusMd)
    val h = height ?: if (equalHeight) ChargeTheme.dimens.primaryButton else ChargeTheme.dimens.secondaryButton
    val interaction = remember { MutableInteractionSource() }
    val scale = rememberPressScale(interaction, enabled)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(h)
            .pressScale(scale)
            .clip(shape)
            .border(1.dp, ChargeTheme.colors.stroke, shape)
            .background(ChargeTheme.colors.surface)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = ChargeTheme.typography.body,
            color = if (enabled) ChargeTheme.colors.ink else ChargeTheme.colors.muted,
            fontWeight = FontWeight.Medium,
        )
    }
}

/** 顶栏 38dp 圆形图标按钮（支持刷新旋转态）。 */
@Composable
fun ChargeIconButton(
    icon: ImageVector,
    contentDescription: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    spinning: Boolean = false,
    tinted: Boolean = false,
    onClick: () -> Unit,
) {
    val angle = if (spinning) {
        val transition = rememberInfiniteTransition(label = "iconSpin")
        val deg by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(900, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "iconSpinDeg",
        )
        deg
    } else {
        0f
    }
    val interaction = remember { MutableInteractionSource() }
    val scale = rememberPressScale(interaction, enabled, pressedScale = 0.88f)
    val haptics = rememberChargeHaptics()
    Box(
        modifier = modifier
            .size(38.dp)
            .pressScale(scale)
            .clip(CircleShape)
            .background(
                if (tinted) {
                    ChargeTheme.colors.accent.copy(alpha = 0.12f)
                } else {
                    ChargeTheme.colors.surface
                },
            )
            .border(
                width = 1.dp,
                color = if (tinted) ChargeTheme.colors.accent.copy(alpha = 0.28f) else ChargeTheme.colors.stroke,
                shape = CircleShape,
            )
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                enabled = enabled,
                role = Role.Button,
                onClick = {
                    haptics.tap()
                    onClick()
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = when {
                !enabled -> ChargeTheme.colors.muted
                tinted -> ChargeTheme.colors.accent
                else -> ChargeTheme.colors.ink
            },
            modifier = Modifier
                .size(20.dp)
                .graphicsLayer { rotationZ = angle },
        )
    }
}
