package com.qsc.battery.ui.config

import androidx.compose.runtime.Composable
import com.qsc.battery.data.i18n.LocalI18nMessages
import com.qsc.battery.ui.design.charge.ChargeChoiceRow
import com.qsc.battery.ui.design.charge.ChargeDivider
import com.qsc.battery.ui.design.charge.ChargePresets
import com.qsc.battery.ui.design.charge.ChargeSection
import com.qsc.battery.ui.design.charge.ChargeToggleRow

@Composable
internal fun ConfigTempSection(
    conf: Map<String, String>,
    setLocal: (String, String) -> Unit,
    onEdit: (ConfigEditField) -> Unit,
) {
    fun v(key: String) = conf[key].orEmpty()
    val messages = LocalI18nMessages.current
    fun t(key: String, replacements: Map<String, Any?> = emptyMap()) = messages.t(key, replacements)
    val stopTitle = t("android.config.temp.stop")
    val resumeTitle = t("android.config.temp.resume")
    ChargeSection(title = t("android.config.temp.section")) {
        ChargeToggleRow(t("android.config.temp.enable"), v("temperature_switch") == "1") {
            setLocal("temperature_switch", if (it) "1" else "0")
        }
        ChargeChoiceRow(
            title = stopTitle,
            chips = ChargePresets.tempStop,
            selectedId = v("temperature_switch_stop").ifBlank { null },
            onSelect = { setLocal("temperature_switch_stop", it) },
            onCustom = {
                onEdit(
                    ConfigEditField(stopTitle, "°C", true, 1, { v("temperature_switch_stop") }) {
                        setLocal("temperature_switch_stop", it)
                    },
                )
            },
        )
        ChargeDivider()
        ChargeChoiceRow(
            title = resumeTitle,
            chips = ChargePresets.tempStart,
            selectedId = v("temperature_switch_start").ifBlank { null },
            onSelect = { setLocal("temperature_switch_start", it) },
            onCustom = {
                onEdit(
                    ConfigEditField(resumeTitle, "°C", true, 1, { v("temperature_switch_start") }) {
                        setLocal("temperature_switch_start", it)
                    },
                )
            },
        )
    }
}
