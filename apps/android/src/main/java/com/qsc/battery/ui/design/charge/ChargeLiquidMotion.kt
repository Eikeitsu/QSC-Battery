package com.qsc.battery.ui.design.charge

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** 液体电池各路动画相位；全部只在绘制阶段读取，逐帧只重绘不重组。 */
@Stable
internal class LiquidMotion(
    /** 秒表（秒），供缓变扰动使用。 */
    val clock: ChargePhase,
    /** 气泡时钟（秒），充电时随电流加快。 */
    val bubbles: ChargePhase,
    val front: ChargePhase,
    val back: ChargePhase,
    val vortex: ChargePhase,
    val micro: ChargePhase,
    val feed: ChargePhase,
    val rise: ChargePhase,
    private val glow: ChargePhase,
    private val bolt: ChargePhase,
) {
    fun glowAlpha(): Float = 0.10f + 0.12f * wave01(glow.value)

    fun boltAlpha(): Float = 0.6f + 0.4f * wave01(bolt.value)
}

private fun wave01(phase: Float): Float = 0.5f - 0.5f * cos(phase * PI.toFloat() * 2f)

private const val LIQUID_IDLE_FRAME_MS = 33L

/** 每帧复用的路径与采样缓冲，避免绘制时反复分配。 */
internal class LiquidScratch {
    val body = Path()
    val fill = Path()
    val backLiquid = Path()
    val frontLiquid = Path()
    val frontLip = Path()
    val backLip = Path()
    val arm = Path()
    val merge = Path()
    val bolt = Path()
    val xs = FloatArray(49)
    val fronts = FloatArray(49)
    val backs = FloatArray(49)
    val depthOffsets = FloatArray(24)
}

/** ≈2.5A(e≈0.25) → ~0.40Hz；满档 10A(e=1) 才接近 0.9Hz。 */
private fun liquidSwayHz(charging: Boolean, energy: Float): Float {
    if (!charging) return 0.28f
    val e = energy.coerceIn(0f, 1f)
    return (0.30f + 0.28f * e + 0.42f * e * e).coerceIn(0.28f, 0.92f)
}

/** 浪速 ±8% 缓变，作用在推进速率上（乘在相位上会随时间越积越快）。 */
private fun liquidMoodSpeed(clock: Float): Float = 1f + 0.08f * sin(clock * 0.15f + 1.1f)

@Composable
internal fun rememberLiquidMotion(charging: Boolean, energy: Float, level: Float): LiquidMotion {
    val twoPi = PI.toFloat() * 2f
    val e = if (charging) energy.coerceIn(0f, 1f) else 0f
    // 待机只保留缓慢液面晃动与零星气泡，降到约 30fps
    val idleMs = if (charging) 0L else LIQUID_IDLE_FRAME_MS
    val shallow = (level / 0.28f).coerceIn(0f, 1f)
    val clock = rememberChargePhase(true, wrap = 3600f, minIntervalMs = idleMs) { 1f }
    val bubbles = rememberChargePhase(true, wrap = 3600f, minIntervalMs = idleMs) {
        if (charging) 0.8f + 0.6f * e else 1f
    }
    // 波形内相位还会乘 1.22 / 0.65，取 2π·100 为公共周期才能无缝回绕
    val front = rememberChargePhase(true, wrap = twoPi * 100f, minIntervalMs = idleMs) {
        twoPi * liquidSwayHz(charging, e) * liquidMoodSpeed(clock.value)
    }
    val back = rememberChargePhase(true, wrap = twoPi * 100f, minIntervalMs = idleMs) {
        0.82f * twoPi * liquidSwayHz(charging, e) * liquidMoodSpeed(clock.value)
    }
    val vortex = rememberChargePhase(charging, wrap = twoPi) {
        twoPi * (0.9f + 2.2f * e) * (0.7f + 0.3f * shallow)
    }
    val micro = rememberChargePhase(charging, wrap = twoPi) { twoPi * (1.4f + 2f * e) }
    val feed = rememberChargePhase(charging, wrap = twoPi) { 2.8f + 3.5f * e }
    val rise = rememberChargePhase(charging) { 1f / 2.2f }
    val glow = rememberChargePhase(charging) { 1f / 3f }
    val bolt = rememberChargePhase(charging) { 1f / 1.8f }
    return remember(clock, bubbles, front, back, vortex, micro, feed, rise, glow, bolt) {
        LiquidMotion(clock, bubbles, front, back, vortex, micro, feed, rise, glow, bolt)
    }
}

/**
 * 独立气泡演员：各自 rise/gap/start，避免同一波次齐生齐灭。
 * @param riseSec 从底部升到水面的时长
 * @param gapSec 到顶消失后到下次出现的等待（可很长，制造不确定性）
 * @param startAt 相对 clock 的首次出现偏移
 */
internal data class BubbleActor(
    val xFrac: Float,
    val size: Float,
    val sway: Float,
    val swayFreq: Float,
    val riseSec: Float,
    val gapSec: Float,
    val startAt: Float,
    /** 每个周期真正冒出的概率 0..1 */
    val spawnChance: Float,
)

/**
 * 屏内重力向下单位向量（x 右、y 下）。直立约为 (0,1)，倾斜时液体向低侧汇聚。
 * 只应在绘制阶段读取 [nx] / [ny]，传感器刷新时只触发重绘。
 */
@Stable
internal class GravityDown {
    private val rawX = mutableFloatStateOf(0f)
    private val rawY = mutableFloatStateOf(1f)

    val nx: Float get() = rawX.floatValue / length()

    val ny: Float get() = rawY.floatValue / length()

    private fun length(): Float {
        val x = rawX.floatValue
        val y = rawY.floatValue
        return sqrt(x * x + y * y).coerceAtLeast(0.001f)
    }

    fun smoothTowards(tx: Float, ty: Float) {
        val x = rawX.floatValue * 0.80f + tx * 0.20f
        val y = rawY.floatValue * 0.80f + ty * 0.20f
        // 静置时的传感器噪声不值得重绘
        if (abs(x - rawX.floatValue) + abs(y - rawY.floatValue) < 0.002f) return
        rawX.floatValue = x
        rawY.floatValue = y
    }
}

/** 上升进度 0..1；空档或本周期未抽中出现则返回 null。 */
internal fun bubbleRiseProgress(clock: Float, a: BubbleActor): Float? {
    val t = clock - a.startAt
    if (t < 0f) return null
    val cycle = (a.riseSec + a.gapSec).coerceAtLeast(0.05f)
    val cycleIndex = floor(t / cycle).toInt()
    // 周期内确定性伪随机：到点了也不一定冒泡
    val roll = ((cycleIndex * 1_103_515_245 + a.startAt.toRawBits()) ushr 16) and 0x7fff
    if (roll / 32767f > a.spawnChance) return null
    val m = t % cycle
    if (m > a.riseSec) return null
    return (m / a.riseSec).coerceIn(0f, 1f)
}

internal fun randomBubbleActors(
    charging: Boolean,
    seed: Int = if (charging) 91 else 37,
): List<BubbleActor> {
    val rnd = Random(seed)
    val count = if (charging) rnd.nextInt(7, 16) else rnd.nextInt(2, 7)
    return List(count) {
        BubbleActor(
            xFrac = 0.10f + rnd.nextFloat() * 0.80f,
            size = if (charging) {
                3.8f + rnd.nextFloat() * 12.5f
            } else {
                3.2f + rnd.nextFloat() * 10.5f
            },
            sway = 1.4f + rnd.nextFloat() * 7.2f,
            swayFreq = 0.7f + rnd.nextFloat() * 2.4f,
            riseSec = if (charging) {
                1.05f + rnd.nextFloat() * 2.9f
            } else {
                2.1f + rnd.nextFloat() * 4.8f
            },
            gapSec = 0.25f + rnd.nextFloat() * (if (charging) 4.2f else 7.5f),
            startAt = rnd.nextFloat() * 20f,
            spawnChance = if (charging) {
                0.45f + rnd.nextFloat() * 0.50f
            } else {
                0.30f + rnd.nextFloat() * 0.55f
            },
        )
    }
}

/** 充电中心充能气泡：底部中心连续冒出，螺旋上升后汇入闪电。 */
internal fun randomChargeFeedActors(seed: Int = 77): List<BubbleActor> {
    val rnd = Random(seed)
    return List(rnd.nextInt(12, 20)) {
        BubbleActor(
            xFrac = 0.44f + rnd.nextFloat() * 0.12f,
            size = 2.4f + rnd.nextFloat() * 8.5f,
            sway = 1.0f + rnd.nextFloat() * 4.5f,
            swayFreq = 1.0f + rnd.nextFloat() * 2.8f,
            riseSec = 1.15f + rnd.nextFloat() * 1.9f,
            gapSec = 0.04f + rnd.nextFloat() * 0.55f,
            startAt = rnd.nextFloat() * 8f,
            spawnChance = 0.78f + rnd.nextFloat() * 0.22f,
        )
    }
}

/** 界面级刷新率即可跟手；退到后台（ON_STOP）即注销，避免后台持续耗电。 */
@Composable
internal fun rememberGravityDown(): GravityDown {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val gravity = remember { GravityDown() }
    DisposableEffect(context, lifecycleOwner) {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = sm?.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (sm == null || sensor == null) {
            return@DisposableEffect onDispose { }
        }
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val ax = event.values.getOrNull(0) ?: return
                val ay = event.values.getOrNull(1) ?: return
                val len = sqrt(ax * ax + ay * ay).coerceAtLeast(0.15f)
                val tx = (ax / len).coerceIn(-0.95f, 0.95f)
                val ty = (ay / len).coerceIn(0.2f, 1f)
                gravity.smoothTowards(tx, ty)
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        var registered = false

        fun setRegistered(on: Boolean) {
            if (on == registered) return
            registered = on
            if (on) {
                sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
            } else {
                sm.unregisterListener(listener)
            }
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> setRegistered(true)
                Lifecycle.Event.ON_STOP -> setRegistered(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            setRegistered(false)
        }
    }
    return gravity
}
