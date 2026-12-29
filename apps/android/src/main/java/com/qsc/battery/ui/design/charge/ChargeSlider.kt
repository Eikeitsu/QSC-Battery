package com.qsc.battery.ui.design.charge

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.qsc.battery.ui.theme.LocalUiStyle
import com.qsc.battery.ui.theme.UiStyle
import top.yukonga.miuix.kmp.basic.Slider as MiuixSlider

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChargeSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    steps: Int = 0,
    enabled: Boolean = true,
    onValueChangeFinished: (() -> Unit)? = null,
) {
    if (LocalUiStyle.current == UiStyle.Miuix) {
        MiuixSlider(
            value = value,
            onValueChange = onValueChange,
            modifier = modifier.fillMaxWidth(),
            enabled = enabled,
            valueRange = valueRange,
            steps = steps,
            onValueChangeFinished = onValueChangeFinished,
        )
    } else {
        val state = remember(steps, valueRange) {
            SliderState(value = value, steps = steps, trackRange = valueRange)
        }
        SideEffect { if (state.value != value) state.value = value }
        Slider(
            state = state,
            onValueChange = {
                state.value = it
                onValueChange(it)
            },
            modifier = modifier.fillMaxWidth(),
            enabled = enabled,
            onValueChangeFinished = onValueChangeFinished,
            colors = SliderDefaults.colors(
                thumbColor = ChargeTheme.colors.accent,
                activeTrackColor = ChargeTheme.colors.accent,
                inactiveTrackColor = ChargeTheme.colors.secondaryContainer,
                activeTickColor = ChargeTheme.colors.onAccent,
                inactiveTickColor = ChargeTheme.colors.onSecondaryContainer,
            ),
        )
    }
}
