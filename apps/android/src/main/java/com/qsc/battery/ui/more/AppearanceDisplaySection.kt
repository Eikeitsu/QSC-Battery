package com.qsc.battery.ui.more

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BlurOn
import androidx.compose.material.icons.outlined.RadioButtonChecked
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.qsc.battery.data.i18n.t
import com.qsc.battery.ui.design.charge.ChargeHeaderAction
import com.qsc.battery.ui.design.charge.ChargeSection
import com.qsc.battery.ui.design.charge.ChargeSlider
import com.qsc.battery.ui.design.charge.ChargeTheme
import com.qsc.battery.ui.design.charge.ChargeToggleRow
import com.qsc.battery.ui.design.charge.chargeSectionItem
import com.qsc.battery.ui.theme.LocalUiStyle
import com.qsc.battery.ui.theme.UiScale
import com.qsc.battery.ui.theme.UiStyle
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
internal fun AppearanceDisplaySection(
    uiScale: Float,
    alternativeIcon: Boolean,
    enableBlur: Boolean,
    showBlur: Boolean,
    onUiScaleChange: (Float) -> Unit,
    onAlternativeIconChange: (Boolean) -> Unit,
    onEnableBlurChange: (Boolean) -> Unit,
) {
    ChargeSection(title = t("android.appearance.display_section")) {
        UiScaleItem(scale = uiScale, onCommit = onUiScaleChange)
        if (showBlur) {
            ChargeToggleRow(
                title = t("android.appearance.blur"),
                leadingIcon = Icons.Outlined.BlurOn,
                checked = enableBlur,
                summary = t("android.appearance.blur_summary"),
                onCheckedChange = onEnableBlurChange,
            )
        }
        ChargeToggleRow(
            title = t("android.appearance.alternative_icon"),
            leadingIcon = Icons.Outlined.RadioButtonChecked,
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
    val isMaterial = LocalUiStyle.current == UiStyle.Material
    // 拖动中只更新本地值，松手再写入：缩放会重排整页，边拖边应用会让滑块跑出手指下方
    var draft by remember(scale) { mutableFloatStateOf(scale) }
    Column(
        modifier = Modifier
            .chargeSectionItem()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.heightIn(min = 28.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Outlined.ZoomIn,
                contentDescription = null,
                tint = if (isMaterial) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    colors.ink.copy(alpha = 0.85f)
                },
                modifier = Modifier
                    .padding(end = 16.dp)
                    .size(24.dp),
            )
            Text(
                text = t("android.appearance.ui_scale"),
                style = if (isMaterial) MaterialTheme.typography.bodyLarge else ChargeTheme.typography.body,
                color = if (isMaterial) MaterialTheme.colorScheme.onSurface else colors.ink,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = (draft * 100).roundToInt().toString() + "%",
                style = if (isMaterial) MaterialTheme.typography.labelLarge else ChargeTheme.typography.label,
                color = if (isMaterial) MaterialTheme.colorScheme.onSurfaceVariant else colors.accent,
                modifier = Modifier.padding(start = 12.dp),
            )
        }
        Text(
            text = t("android.appearance.ui_scale_summary"),
            style = if (isMaterial) MaterialTheme.typography.bodyMedium else ChargeTheme.typography.caption,
            color = if (isMaterial) MaterialTheme.colorScheme.onSurfaceVariant else colors.muted,
        )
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
            Box(modifier = Modifier.align(Alignment.End).offset(x = 10.dp)) {
                ChargeHeaderAction(
                    text = t("android.appearance.ui_scale_reset"),
                    onClick = { onCommit(UiScale.DEFAULT) },
                )
            }
        }
    }
}
