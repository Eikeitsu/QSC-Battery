package com.qsc.battery.ui.design.charge

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** 主按钮：MD3 filled button，全宽。 */
@Composable
fun ChargePrimaryButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    compact: Boolean = false,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val scale = rememberPressScale(interaction, enabled)
    val haptics = rememberChargeHaptics()
    Button(
        onClick = {
            haptics.tap()
            onClick()
        },
        modifier = modifier
            .fillMaxWidth()
            .height(if (compact) 40.dp else ChargeTheme.dimens.primaryButton)
            .pressScale(scale),
        enabled = enabled,
        interactionSource = interaction,
    ) {
        Text(text = text, style = ChargeTheme.typography.label)
    }
}

/** 行内文字操作：MD3 text button。 */
@Composable
fun ChargeTextAction(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    TextButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text(text = text, style = ChargeTheme.typography.label)
    }
}

/** 行尾紧凑操作：MD3 filled tonal button。 */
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
    FilledTonalButton(
        onClick = {
            haptics.tap()
            onClick()
        },
        modifier = modifier
            .height(36.dp)
            .pressScale(scale),
        enabled = enabled,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
        interactionSource = interaction,
    ) {
        Text(text = text, style = ChargeTheme.typography.label)
    }
}

/** 次按钮：MD3 outlined button，全宽。 */
@Composable
fun ChargeSecondaryButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    equalHeight: Boolean = false,
    height: Dp? = null,
    onClick: () -> Unit,
) {
    val h = height ?: if (equalHeight) ChargeTheme.dimens.primaryButton else ChargeTheme.dimens.secondaryButton
    val interaction = remember { MutableInteractionSource() }
    val scale = rememberPressScale(interaction, enabled)
    OutlinedButton(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .height(h)
            .pressScale(scale),
        enabled = enabled,
        interactionSource = interaction,
    ) {
        Text(text = text, style = ChargeTheme.typography.label)
    }
}

/** 顶栏图标按钮：MD3 filled tonal icon button（支持刷新旋转态）。 */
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
    val colors = ChargeTheme.colors
    FilledTonalIconButton(
        onClick = {
            haptics.tap()
            onClick()
        },
        modifier = modifier
            .size(40.dp)
            .pressScale(scale),
        enabled = enabled,
        colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = if (tinted) colors.accentContainer else colors.surfaceHigh,
            contentColor = if (tinted) colors.onAccentContainer else colors.ink,
        ),
        interactionSource = interaction,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            modifier = Modifier
                .size(20.dp)
                .graphicsLayer { rotationZ = angle },
        )
    }
}
