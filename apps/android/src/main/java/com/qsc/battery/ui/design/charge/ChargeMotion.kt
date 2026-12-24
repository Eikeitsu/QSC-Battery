package com.qsc.battery.ui.design.charge

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback

/** 全局动效节奏：页面、卡片、数值都用同一套曲线与时长，避免各处快慢不一。 */
object ChargeMotion {
    val emphasized: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val emphasizedDecelerate: Easing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
    val emphasizedAccelerate: Easing = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)

    const val DURATION_SHORT = 150
    const val DURATION_MEDIUM = 300
    const val DURATION_LONG = 420

    /*
     * Material 3 Expressive 弹簧：位移/尺寸类（spatial）带轻微回弹，透明度/颜色类（effects）不回弹。
     * 整页切换用 standard 档，卡片展开、元素出现用 expressive 档。
     */
    fun <T> standardSpatial(): SpringSpec<T> = spring(dampingRatio = 0.9f, stiffness = 700f)

    fun <T> expressiveSpatialFast(): SpringSpec<T> = spring(dampingRatio = 0.6f, stiffness = 800f)

    fun <T> expressiveSpatial(): SpringSpec<T> = spring(dampingRatio = 0.8f, stiffness = 380f)

    fun <T> effectsFast(): SpringSpec<T> = spring(dampingRatio = 1f, stiffness = 3800f)

    fun <T> effects(): SpringSpec<T> = spring(dampingRatio = 1f, stiffness = 1600f)
}

/** 按下时轻微缩小、松手回弹；返回 State 以便在 graphicsLayer 中读取，不触发重组。 */
@Composable
fun rememberPressScale(
    interactionSource: MutableInteractionSource,
    enabled: Boolean = true,
    pressedScale: Float = 0.96f,
): State<Float> {
    val pressed by interactionSource.collectIsPressedAsState()
    return animateFloatAsState(
        targetValue = if (pressed && enabled) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "pressScale",
    )
}

fun Modifier.pressScale(scale: State<Float>): Modifier = graphicsLayer {
    scaleX = scale.value
    scaleY = scale.value
}

/** 触感反馈语义封装；系统关闭「触摸反馈」时由系统自行忽略。 */
@Immutable
class ChargeHaptics(private val haptic: HapticFeedback) {
    fun tap() = haptic.performHapticFeedback(HapticFeedbackType.ContextClick)

    fun tick() = haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)

    fun toggle(on: Boolean) = haptic.performHapticFeedback(
        if (on) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff,
    )

    fun confirm() = haptic.performHapticFeedback(HapticFeedbackType.Confirm)

    fun reject() = haptic.performHapticFeedback(HapticFeedbackType.Reject)

    fun threshold() = haptic.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
}

@Composable
fun rememberChargeHaptics(): ChargeHaptics {
    val haptic = LocalHapticFeedback.current
    return remember(haptic) { ChargeHaptics(haptic) }
}

/** 数值变化时旧值上滑淡出、新值自下而上滚入，替代文字瞬间替换。 */
@Composable
fun ChargeRollingText(
    value: String,
    modifier: Modifier = Modifier,
    content: @Composable (String) -> Unit,
) {
    AnimatedContent(
        targetState = value,
        modifier = modifier,
        transitionSpec = { rollTransform() },
        label = "rollingText",
    ) { target ->
        content(target)
    }
}

private fun rollTransform(): ContentTransform {
    val enter = slideInVertically(
        animationSpec = tween(ChargeMotion.DURATION_MEDIUM, easing = ChargeMotion.emphasizedDecelerate),
        initialOffsetY = { it / 2 },
    ) + fadeIn(animationSpec = tween(ChargeMotion.DURATION_MEDIUM))
    val exit = slideOutVertically(
        animationSpec = tween(ChargeMotion.DURATION_SHORT, easing = ChargeMotion.emphasizedAccelerate),
        targetOffsetY = { -it / 2 },
    ) + fadeOut(animationSpec = tween(ChargeMotion.DURATION_SHORT))
    return enter togetherWith exit
}
