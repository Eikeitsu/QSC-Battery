package com.qsc.battery.ui.design.charge

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.qsc.battery.ui.theme.LocalUiStyle
import com.qsc.battery.ui.theme.UiStyle
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.basic.Button as MiuixButton
import top.yukonga.miuix.kmp.basic.ButtonDefaults as MiuixButtonDefaults
import top.yukonga.miuix.kmp.basic.IconButton as MiuixIconButton
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton

/** 主按钮：MD3 Expressive 形变实心按钮 / HyperOS 主色圆角按钮。 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ChargePrimaryButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    compact: Boolean = false,
    onClick: () -> Unit,
) {
    val haptics = rememberChargeHaptics()
    val h = if (compact) 40.dp else ChargeTheme.dimens.primaryButton
    val click = {
        haptics.tap()
        onClick()
    }
    if (LocalUiStyle.current == UiStyle.Miuix) {
        MiuixButton(
            onClick = click,
            modifier = modifier.fillMaxWidth(),
            enabled = enabled,
            minHeight = h,
            colors = MiuixButtonDefaults.buttonColors(
                color = MiuixTheme.colorScheme.primary,
                contentColor = MiuixTheme.colorScheme.onPrimary,
            ),
        ) {
            MiuixText(
                text = text,
                color = if (enabled) {
                    MiuixTheme.colorScheme.onPrimary
                } else {
                    MiuixTheme.colorScheme.disabledOnPrimaryButton
                },
            )
        }
        return
    }
    Button(
        onClick = click,
        shapes = ButtonDefaults.shapes(),
        modifier = modifier
            .fillMaxWidth()
            .height(h),
        enabled = enabled,
    ) {
        Text(text = text, style = ChargeTheme.typography.label)
    }
}

/** 行内文字操作按钮。 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ChargeTextAction(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    if (LocalUiStyle.current == UiStyle.Miuix) {
        MiuixTextButton(
            text = text,
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            minWidth = 48.dp,
            minHeight = 34.dp,
            insideMargin = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
        )
        return
    }
    TextButton(
        onClick = onClick,
        shapes = ButtonDefaults.shapes(),
        modifier = modifier,
        enabled = enabled,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text(text = text, style = ChargeTheme.typography.label)
    }
}

/** 行尾紧凑操作：MD3 FilledTonalButton / HyperOS 次色胶囊。 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ChargeTonalButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    primary: Boolean = false,
    onClick: () -> Unit,
) {
    val haptics = rememberChargeHaptics()
    val click = {
        haptics.tap()
        onClick()
    }
    if (LocalUiStyle.current == UiStyle.Miuix) {
        val bg = if (primary) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.secondaryContainer
        val fg = if (primary) MiuixTheme.colorScheme.onPrimary else MiuixTheme.colorScheme.onSecondaryContainer
        MiuixButton(
            onClick = click,
            modifier = modifier,
            enabled = enabled,
            minWidth = 56.dp,
            minHeight = 36.dp,
            cornerRadius = 18.dp,
            insideMargin = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            colors = MiuixButtonDefaults.buttonColors(color = bg, contentColor = fg),
        ) {
            MiuixText(text = text, color = if (enabled) fg else MiuixTheme.colorScheme.disabledOnSecondary)
        }
        return
    }
    if (primary) {
        Button(
            onClick = click,
            shapes = ButtonDefaults.shapes(),
            modifier = modifier.height(36.dp),
            enabled = enabled,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
        ) {
            Text(text = text, style = ChargeTheme.typography.label)
        }
    } else {
        FilledTonalButton(
            onClick = click,
            shapes = ButtonDefaults.shapes(),
            modifier = modifier.height(36.dp),
            enabled = enabled,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
        ) {
            Text(text = text, style = ChargeTheme.typography.label)
        }
    }
}

/** 次级全宽按钮：采用柔和实心容器以确保禁用态依然清晰可读。 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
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
    if (LocalUiStyle.current == UiStyle.Miuix) {
        MiuixButton(
            onClick = onClick,
            modifier = modifier.fillMaxWidth(),
            enabled = enabled,
            minHeight = h,
        ) {
            MiuixText(
                text = text,
                color = if (enabled) MiuixTheme.colorScheme.onSecondaryContainer else MiuixTheme.colorScheme.disabledOnSecondary,
            )
        }
        return
    }
    val colors = ChargeTheme.colors
    FilledTonalButton(
        onClick = onClick,
        shapes = ButtonDefaults.shapes(),
        modifier = modifier
            .fillMaxWidth()
            .height(h),
        enabled = enabled,
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = colors.secondaryContainer,
            contentColor = colors.onSecondaryContainer,
            disabledContainerColor = colors.surfaceStrong,
            disabledContentColor = colors.muted.copy(alpha = 0.65f),
        ),
    ) {
        Text(text = text, style = ChargeTheme.typography.label)
    }
}

/** 顶栏图标按钮：默认干净无底圈，仅 [tinted] 时加柔和色底。 */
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
    val haptics = rememberChargeHaptics()
    val colors = ChargeTheme.colors
    val click = {
        haptics.tap()
        onClick()
    }
    if (LocalUiStyle.current == UiStyle.Miuix) {
        MiuixIconButton(
            onClick = click,
            modifier = modifier,
            enabled = enabled,
            minWidth = 40.dp,
            minHeight = 40.dp,
            backgroundColor = if (tinted) MiuixTheme.colorScheme.secondaryContainer else Color.Unspecified,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (tinted) colors.onSecondaryContainer else colors.ink,
                modifier = Modifier
                    .size(22.dp)
                    .graphicsLayer { rotationZ = angle },
            )
        }
        return
    }
    if (tinted) {
        FilledTonalIconButton(
            onClick = click,
            modifier = modifier.size(40.dp),
            enabled = enabled,
            colors = IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = colors.accentContainer,
                contentColor = colors.onAccentContainer,
            ),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier
                    .size(20.dp)
                    .graphicsLayer { rotationZ = angle },
            )
        }
    } else {
        IconButton(
            onClick = click,
            modifier = modifier.size(40.dp),
            enabled = enabled,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (enabled) colors.ink else colors.muted.copy(alpha = 0.5f),
                modifier = Modifier
                    .size(22.dp)
                    .graphicsLayer { rotationZ = angle },
            )
        }
    }
}
