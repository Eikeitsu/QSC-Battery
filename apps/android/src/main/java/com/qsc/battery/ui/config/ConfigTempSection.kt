package com.qsc.battery.ui.config

import androidx.compose.runtime.Composable
import com.qsc.battery.data.i18n.LocalI18nMessages
import com.qsc.battery.ui.design.charge.ChargeChoiceRow
import com.qsc.battery.ui.design.charge.ChargeDivider
import com.qsc.battery.ui.design.charge.ChargePresets
import com.qsc.battery.ui.design.charge.ChargeSection
import com.qsc.battery.ui.design.charge.ChargeToggleRow
import com.qsc.battery.ui.design.charge.formatChargeValue

private val TEMP_SECTION_KEYS = listOf(
    "temperature_switch",
    "temperature_switch_stop",
    "temperature_switch_start",
)

@Composable
internal fun ConfigTempSection(
    conf: Map<String, String>,
    setLocal: (String, String) -> Unit,
    resetKey: (String) -> Unit,
    resetKeys: (Collection<String>) -> Unit,
    onEdit: (ConfigEditField) -> Unit,
    query: String = "",
) {
    fun v(key: String) = conf[key].orEmpty()
    fun mod(key: String) = isConfModified(conf, key)
    val messages = LocalI18nMessages.current
    fun t(key: String, replacements: Map<String, Any?> = emptyMap()) = messages.t(key, replacements)
    val sectionTitle = t("android.config.temp.section")
    val enableTitle = t("android.config.temp.enable")
    val stopTitle = t("android.config.temp.stop")
    val resumeTitle = t("android.config.temp.resume")

    val showEnable = matchesConfigQuery(query, sectionTitle, enableTitle, t("android.config.temp.enable_summary"), "temperature_switch")
    val showStop = matchesConfigQuery(query, sectionTitle, stopTitle, "temperature_switch_stop")
    val showResume = matchesConfigQuery(query, sectionTitle, resumeTitle, "temperature_switch_start")
    if (!showEnable && !showStop && !showResume) return

    val modCount = TEMP_SECTION_KEYS.count { mod(it) }
    ChargeSection(
        title = sectionTitle,
        onResetSection = if (modCount > 0) ({ resetKeys(TEMP_SECTION_KEYS) }) else null,
    ) {
        if (showEnable) {
            ChargeToggleRow(
                title = enableTitle,
                checked = v("temperature_switch") == "1",
                summary = t("android.config.temp.enable_summary"),
                modified = mod("temperature_switch"),
                onReset = { resetKey("temperature_switch") },
            ) {
                setLocal("temperature_switch", if (it) "1" else "0")
            }
        }
        if (showEnable && (showStop || showResume)) ChargeDivider()
        if (showStop) {
            ChargeChoiceRow(
                title = stopTitle,
                customValue = v("temperature_switch_stop").takeIf { it.isNotBlank() }?.let { formatChargeValue(it, "°C") },
                chips = ChargePresets.tempStop,
                selectedId = v("temperature_switch_stop").ifBlank { null },
                modified = mod("temperature_switch_stop"),
                onReset = { resetKey("temperature_switch_stop") },
                onSelect = { setLocal("temperature_switch_stop", it) },
                onCustom = {
                    onEdit(
                        ConfigEditField(stopTitle, "°C", true, 1, { v("temperature_switch_stop") }) {
                            setLocal("temperature_switch_stop", it)
                        },
                    )
                },
            )
        }
        if (showStop && showResume) ChargeDivider()
        if (showResume) {
            ChargeChoiceRow(
                title = resumeTitle,
                customValue = v("temperature_switch_start").takeIf { it.isNotBlank() }?.let { formatChargeValue(it, "°C") },
                chips = ChargePresets.tempStart,
                selectedId = v("temperature_switch_start").ifBlank { null },
                modified = mod("temperature_switch_start"),
                onReset = { resetKey("temperature_switch_start") },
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
}
