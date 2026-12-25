package com.qsc.battery.ui.design.charge

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun ChargeSkeletonBox(
    modifier: Modifier = Modifier,
    height: Dp = 56.dp,
    cornerRadius: Dp? = null,
) {
    val transition = rememberInfiniteTransition(label = "skel")
    val alpha by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.72f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "skelAlpha",
    )
    val radius = cornerRadius ?: ChargeTheme.dimens.radiusMd
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(radius))
            .graphicsLayer { this.alpha = alpha }
            .background(ChargeTheme.colors.surfaceStrong),
    )
}

@Composable
fun ChargeMetricSkeleton() {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        repeat(2) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                repeat(2) {
                    ChargeSkeletonBox(
                        modifier = Modifier.weight(1f),
                        height = 88.dp,
                        cornerRadius = ChargeTheme.dimens.radiusLg,
                    )
                }
            }
        }
    }
}

@Composable
fun ChargeHomeSkeleton() {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ChargeSkeletonBox(height = 300.dp, cornerRadius = ChargeTheme.dimens.radiusXl)
        ChargeSkeletonBox(height = 76.dp, cornerRadius = ChargeTheme.dimens.radiusXl)
        ChargeMetricSkeleton()
        ChargeSkeletonBox(height = 136.dp, cornerRadius = ChargeTheme.dimens.radiusLg)
    }
}

@Composable
fun ChargeConfigSkeleton() {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(ChargeTheme.dimens.sectionGap),
    ) {
        ChargeSkeletonBox(height = 50.dp, cornerRadius = ChargeTheme.dimens.radiusLg)
        ChargeSkeletonBox(height = 220.dp, cornerRadius = ChargeTheme.dimens.radiusLg)
        ChargeSkeletonBox(height = 160.dp, cornerRadius = ChargeTheme.dimens.radiusLg)
    }
}
