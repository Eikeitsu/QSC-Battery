package com.qsc.battery.ui.more

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.qsc.battery.data.i18n.t
import com.qsc.battery.ui.design.charge.ChargeSection
import com.qsc.battery.ui.design.charge.ChargeSlider
import com.qsc.battery.ui.design.charge.ChargeTextAction
import com.qsc.battery.ui.design.charge.ChargeTheme
import com.qsc.battery.ui.design.charge.ChargeToggleRow
import com.qsc.battery.ui.design.charge.chargeSectionItem
import com.qsc.battery.ui.theme.UiScale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
internal fun AppearanceDisplaySection(
    uiScale: Float,
    alternativeIcon: Boolean,
    onUiScaleChange: (Float) -> Unit,
    onAlternativeIconChange: (Boolean) -> Unit,
) {
    ChargeSection(title = t("android.appearance.display_section")) {
        UiScaleItem(scale = uiScale, onCommit = onUiScaleChange)
        ChargeToggleRow(
            title = t("android.appearance.alternative_icon"),
            checked = alternativeIcon,
            summary = t("android.appearance.alternative_icon_summary"),
            onCheckedChange = onAlternativeIconChange,
        )
    }
}

@Composable
private fun UiScaleItem(
    scale: Float,
    onCommit: (Float) -> Unit,
) {
    val colors = ChargeTheme.colors
    // 拖动中只更新本地值，松手再写入：缩放会重排整页，边拖边应用会让滑块跑出手指下方
    var draft by remember(scale) { mutableFloatStateOf(scale) }
    Column(
        modifier = Modifier
            .chargeSectionItem()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = t("android.appearance.ui_scale"),
                    style = ChargeTheme.typography.body,
                    color = colors.ink,
                )
                Text(
                    text = t("android.appearance.ui_scale_summary"),
                    style = ChargeTheme.typography.caption,
                    color = colors.muted,
                )
            }
            Text(
                text = "${(draft * 100).roundToInt()}%",
                style = ChargeTheme.typography.body.copy(fontWeight = FontWeight.SemiBold),
                color = colors.accent,
                modifier = Modifier.padding(start = 12.dp),
            )
        }
        ChargeSlider(
            value = draft,
            onValueChange = { draft = it },
            valueRange = UiScale.MIN..UiScale.MAX,
            steps = UiScale.sliderSteps,
            onValueChangeFinished = {
                val next = UiScale.sanitize(draft)
                if (abs(next - scale) > 0.001f) onCommit(next)
            },
        )
        if (abs(scale - UiScale.DEFAULT) > 0.001f) {
            ChargeTextAction(
                text = t("android.appearance.ui_scale_reset"),
                onClick = { onCommit(UiScale.DEFAULT) },
            )
        }
    }
}
