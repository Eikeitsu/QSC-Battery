package com.qsc.battery.ui.design.charge

import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import com.qsc.battery.ui.theme.LocalEnableBlur

internal class ChargeBackdrop(
    val layer: GraphicsLayer,
    val blurLayer: GraphicsLayer,
) {
    var coordinates: LayoutCoordinates? = null
}

/** 开启模糊时记录页面内容，供顶栏和底栏取样。 */
@Composable
internal fun rememberChargeBackdrop(): ChargeBackdrop? {
    if (!LocalEnableBlur.current) return null
    val layer = rememberGraphicsLayer()
    val blurLayer = rememberGraphicsLayer()
    return remember(layer, blurLayer) { ChargeBackdrop(layer, blurLayer) }
}

internal fun Modifier.chargeBackdropSource(backdrop: ChargeBackdrop?): Modifier {
    if (backdrop == null) return this
    return this
        .onGloballyPositioned { backdrop.coordinates = it }
        .drawWithContent {
            backdrop.layer.record {
                this@drawWithContent.drawContent()
            }
            drawLayer(backdrop.layer)
        }
}

/** 顶栏 / 底栏：开启模糊时取样身后页面并叠一层半透明底色。 */
@Composable
internal fun Modifier.chargeBlurBar(
    backdrop: ChargeBackdrop?,
    tint: Color,
    shape: Shape = RectangleShape,
): Modifier {
    if (backdrop == null) return this
    val overlay = remember { OverlayAnchor() }
    val canBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    return this
        .clip(shape)
        .onGloballyPositioned { overlay.coordinates = it }
        .drawBehind {
            val source = backdrop.coordinates
            val bar = overlay.coordinates
            if (source == null || bar == null || !source.isAttached || !bar.isAttached) {
                drawRect(tint.copy(alpha = 0.92f))
                return@drawBehind
            }
            val shift = source.localPositionOf(bar, Offset.Zero)
            if (canBlur) {
                val radius = 28.dp.toPx()
                backdrop.blurLayer.renderEffect = BlurEffect(radius, radius, TileMode.Clamp)
                backdrop.blurLayer.record {
                    translate(-shift.x, -shift.y) {
                        drawLayer(backdrop.layer)
                    }
                }
                drawLayer(backdrop.blurLayer)
                drawRect(tint.copy(alpha = 0.62f))
            } else {
                drawRect(tint.copy(alpha = 0.92f))
            }
        }
}

private class OverlayAnchor {
    var coordinates: LayoutCoordinates? = null
}
