package com.qsc.battery.ui.config

import androidx.compose.runtime.Composable
import com.qsc.battery.data.i18n.LocalI18nMessages
import com.qsc.battery.data.model.ConfigKeys
import com.qsc.battery.ui.design.charge.ChargeChoiceRow
import com.qsc.battery.ui.design.charge.ChargeDivider
import com.qsc.battery.ui.design.charge.ChargeListRow
import com.qsc.battery.ui.design.charge.ChargePresets
import com.qsc.battery.ui.design.charge.ChargeSection
import com.qsc.battery.ui.design.charge.ChargeToggleRow
import com.qsc.battery.ui.design.charge.formatChargeValue

internal fun isConfModified(conf: Map<String, String>, key: String): Boolean {
    val def = ConfigKeys.DEFAULTS[key] ?: return false
    val cur = conf[key] ?: return false
    return cur != def
}

internal fun matchesConfigQuery(query: String, vararg texts: String?): Boolean {
    val q = query.trim()
    if (q.isEmpty()) return true
    return texts.any { it?.contains(q, ignoreCase = true) == true }
}

private val POWER_SECTION_KEYS = listOf(
    "power_stop",
    "power_start",
    "power_stop_time",
    "charge_full",
    "charge_full_mode",
    "power_reset",
    "compatibility_mode",
)

@Composable
internal fun ConfigPowerSection(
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

    val sectionTitle = t("android.config.power.section")
    val showStop = matchesConfigQuery(query, sectionTitle, t("android.config.power.stop"), "power_stop")
    val showResume = matchesConfigQuery(query, sectionTitle, t("android.config.power.resume"), "power_start")
    val showDelay = matchesConfigQuery(query, sectionTitle, t("android.config.power.stop_delay"), "power_stop_time")
    val showFull = matchesConfigQuery(
        query,
        sectionTitle,
        t("android.config.power.full_then_stop"),
        t("android.config.power.full_then_stop_summary"),
        "charge_full",
    )
    val showTrickle = matchesConfigQuery(query, sectionTitle, t("android.config.power.trickle_mode"), "charge_full_mode")
    val showReplug = matchesConfigQuery(
        query,
        sectionTitle,
        t("android.config.power.auto_replug"),
        t("android.config.power.auto_replug_summary"),
        "power_reset",
    )
    val showCompat = matchesConfigQuery(query, sectionTitle, t("android.config.power.compatibility"), t("android.config.power.compatibility_summary"), "compatibility_mode")

    if (!showStop && !showResume && !showDelay && !showFull && !showTrickle && !showReplug && !showCompat) {
        return
    }

    val modCount = POWER_SECTION_KEYS.count { mod(it) }
    ChargeSection(
        title = sectionTitle,
        onResetSection = if (modCount > 0) ({ resetKeys(POWER_SECTION_KEYS) }) else null,
    ) {
        var hasRow = false

        @Composable
        fun nextRow() {
            if (hasRow) ChargeDivider()
            hasRow = true
        }

        if (showStop) {
            nextRow()
            ChargeChoiceRow(
                title = t("android.config.power.stop"),
                customValue = v("power_stop").takeIf { it.isNotBlank() }?.let { formatChargeValue(it, "%") },
                chips = ChargePresets.powerStop,
                selectedId = v("power_stop").ifBlank { null },
                modified = mod("power_stop"),
                onReset = { resetKey("power_stop") },
                onSelect = {
                    setLocal("power_stop", it)
                    if (it != "100" && v("charge_full") == "1") {
                        setLocal("charge_full", "0")
                    }
                },
                onCustom = {
                    onEdit(
                        ConfigEditField(t("android.config.power.stop_level"), "%", true, 1, { v("power_stop") }) {
                            setLocal("power_stop", it)
                            if (it != "100" && v("charge_full") == "1") {
                                setLocal("charge_full", "0")
                            }
                        },
                    )
                },
            )
        }
        if (showResume) {
            nextRow()
            ChargeChoiceRow(
                title = t("android.config.power.resume"),
                customValue = v("power_start").takeIf { it.isNotBlank() }?.let { formatChargeValue(it, "%") },
                chips = ChargePresets.powerStart,
                selectedId = v("power_start").ifBlank { null },
                modified = mod("power_start"),
                onReset = { resetKey("power_start") },
                onSelect = { setLocal("power_start", it) },
                onCustom = {
                    onEdit(
                        ConfigEditField(t("android.config.power.resume_level"), "%", true, 1, { v("power_start") }) {
                            setLocal("power_start", it)
                        },
                    )
                },
            )
        }
        if (showDelay) {
            nextRow()
            ChargeListRow(
                title = t("android.config.power.stop_delay"),
                value = t(
                    "android.common.seconds_value",
                    mapOf("value" to v("power_stop_time").ifBlank { "--" }),
                ),
                summary = if (v("charge_full") == "1" && v("power_stop") == "100") {
                    t("android.config.power.delay_ignored")
                } else {
                    null
                },
                modified = mod("power_stop_time"),
                onReset = { resetKey("power_stop_time") },
                showChevron = true,
                onClick = {
                    onEdit(
                        ConfigEditField(
                            t("android.config.power.stop_delay"),
                            t("android.common.seconds"),
                            true,
                            1,
                            { v("power_stop_time") },
                        ) {
                            setLocal("power_stop_time", it)
                        },
                    )
                },
            )
        }
        if (showFull) {
            nextRow()
            ChargeToggleRow(
                title = t("android.config.power.full_then_stop"),
                checked = v("charge_full") == "1" && v("power_stop") == "100",
                summary = if (v("power_stop") == "100") {
                    t("android.config.power.full_then_stop_summary")
                } else {
                    t("android.config.power.full_then_stop_requirement")
                },
                enabled = v("power_stop") == "100",
                modified = mod("charge_full"),
                onReset = { resetKey("charge_full") },
                onCheckedChange = {
                    if (it && v("power_stop") != "100") return@ChargeToggleRow
                    setLocal("charge_full", if (it) "1" else "0")
                },
            )
        }
        if (showTrickle && v("charge_full") == "1" && v("power_stop") == "100") {
            nextRow()
            ChargeChoiceRow(
                title = t("android.config.power.trickle_mode"),
                chips = ChargePresets.trickleMode,
                selectedId = v("charge_full_mode").ifBlank { "auto" },
                summary = when (v("charge_full_mode")) {
                    "time" -> t("android.config.power.trickle_time")
                    "current" -> t("android.config.power.trickle_current")
                    else -> t("android.config.power.trickle_auto")
                },
                modified = mod("charge_full_mode"),
                onReset = { resetKey("charge_full_mode") },
                onSelect = { setLocal("charge_full_mode", it) },
            )
        }
        if (showReplug) {
            nextRow()
            ChargeToggleRow(
                title = t("android.config.power.auto_replug"),
                checked = v("power_reset") == "1",
                summary = t("android.config.power.auto_replug_summary"),
                modified = mod("power_reset"),
                onReset = { resetKey("power_reset") },
                onCheckedChange = {
                    setLocal("power_reset", if (it) "1" else "0")
                },
            )
        }
        if (showCompat) {
            nextRow()
            ChargeToggleRow(
                title = t("android.config.power.compatibility"),
                summary = t("android.config.power.compatibility_summary"),
                checked = v("compatibility_mode") == "1",
                modified = mod("compatibility_mode"),
                onReset = { resetKey("compatibility_mode") },
            ) {
                setLocal("compatibility_mode", if (it) "1" else "0")
            }
        }
    }
}
