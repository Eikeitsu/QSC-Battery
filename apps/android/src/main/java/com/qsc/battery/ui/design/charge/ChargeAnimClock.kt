package com.qsc.battery.ui.design.charge

import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalContext
import kotlin.math.floor

/**
 * 逐帧累加的动画相位：速率随电流变化时只会变快变慢，不会让画面跳位。
 *
 * 只应在绘制阶段读取 [value]，这样每帧只触发重绘而不触发重组。
 * [wrap] 需取所有派生用法的公共周期（例如只取小数部分或 sin(2π·x) 时为 1）。
 */
@Stable
internal class ChargePhase(private val wrap: Float) {
    private val state = mutableFloatStateOf(0f)

    val value: Float get() = state.floatValue

    fun advance(delta: Float) {
        var v = state.floatValue + delta
        if (v >= wrap) v -= wrap * floor(v / wrap)
        state.floatValue = v
    }
}

/** 系统「动画时长缩放」；0 表示用户关闭了动画。 */
@Composable
internal fun rememberAnimatorScale(): Float {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        }.getOrDefault(1f)
    }
}

/**
 * @param running 为 false 时停止逐帧回调，画面停在当前相位（不充电时不再空转耗电）。
 * @param minIntervalMs 大于 0 时按该间隔合并推进，用于待机时降帧。
 * @param rate 每秒推进量，在帧回调里读取，可随电流平滑变化。
 */
@Composable
internal fun rememberChargePhase(
    running: Boolean,
    wrap: Float = 1f,
    minIntervalMs: Long = 0L,
    rate: () -> Float,
): ChargePhase {
    val phase = remember(wrap) { ChargePhase(wrap) }
    val currentRate by rememberUpdatedState(rate)
    val scale = rememberAnimatorScale()
    LaunchedEffect(phase, running, scale, minIntervalMs) {
        if (!running || scale <= 0f) return@LaunchedEffect
        val minIntervalNs = minIntervalMs * 1_000_000L
        var last = withFrameNanos { it }
        var pending = 0f
        var sincePublishNs = 0L
        while (true) {
            withFrameNanos { now ->
                val dtNs = now - last
                last = now
                pending += (dtNs / 1_000_000_000f).coerceIn(0f, 0.1f) * currentRate() / scale
                sincePublishNs += dtNs
                if (sincePublishNs >= minIntervalNs) {
                    phase.advance(pending)
                    pending = 0f
                    sincePublishNs = 0L
                }
            }
        }
    }
    return phase
}
