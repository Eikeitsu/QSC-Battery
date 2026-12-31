package com.qsc.battery.ui.design.charge

import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.qsc.battery.ui.theme.LocalUiStyle
import com.qsc.battery.ui.theme.UiStyle
import top.yukonga.miuix.kmp.basic.ProgressIndicatorDefaults
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator as MiuixCircularProgressIndicator
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator as MiuixLinearProgressIndicator

/** 线性进度：Material 3 与 HyperOS 各用官方指示器。 */
@Composable
fun ChargeLinearProgress(
    modifier: Modifier = Modifier,
    progress: Float? = null,
    color: Color = Color.Unspecified,
    trackColor: Color = Color.Unspecified,
) {
    if (LocalUiStyle.current == UiStyle.Miuix) {
        val foreground = if (color == Color.Unspecified) ChargeTheme.colors.accent else color
        val colors = ProgressIndicatorDefaults.progressIndicatorColors(
            foregroundColor = foreground,
            disabledForegroundColor = foreground.copy(alpha = 0.4f),
            backgroundColor = if (trackColor == Color.Unspecified) ChargeTheme.colors.surfaceStrong else trackColor,
        )
        MiuixLinearProgressIndicator(
            progress = progress,
            modifier = modifier,
            colors = colors,
        )
        return
    }
    val indicatorColor = if (color == Color.Unspecified) MaterialTheme.colorScheme.primary else color
    val indicatorTrack = if (trackColor == Color.Unspecified) {
        MaterialTheme.colorScheme.surfaceContainerHighest
    } else {
        trackColor
    }
    if (progress != null) {
        LinearProgressIndicator(
            progress = { progress },
            modifier = modifier,
            color = indicatorColor,
            trackColor = indicatorTrack,
        )
    } else {
        LinearProgressIndicator(
            modifier = modifier,
            color = indicatorColor,
            trackColor = indicatorTrack,
        )
    }
}

/** 环形进度：Material 3 与 HyperOS 各用官方指示器。 */
@Composable
fun ChargeCircularProgress(
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
    strokeWidth: Dp = 3.dp,
) {
    if (LocalUiStyle.current == UiStyle.Miuix) {
        MiuixCircularProgressIndicator(
            modifier = modifier.size(size),
            strokeWidth = strokeWidth,
        )
        return
    }
    CircularProgressIndicator(
        modifier = modifier.size(size),
        strokeWidth = strokeWidth,
    )
}
