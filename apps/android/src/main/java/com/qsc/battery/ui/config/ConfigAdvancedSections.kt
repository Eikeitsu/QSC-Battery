package com.qsc.battery.ui.config

import androidx.compose.runtime.Composable
import com.qsc.battery.data.i18n.I18nMessages
import com.qsc.battery.data.i18n.LocalI18nMessages

internal val POWER_SAVING_KEYS = listOf(
    "power_saver",
    "power_profile",
    "screen_off_saver",
    "night_saver",
    "deep_idle_enable",
    "description_enable",
    "loop_interval_idle_sec",
    "loop_interval_idle_native_sec",
    "loop_interval_plugged_sec",
    "loop_interval_plugged_native_sec",
    "loop_interval_maintain_sec",
    "deep_after_sec",
    "deep_idle_sec",
    "heartbeat_sec",
)

internal val STOP_BEHAVIOR_KEYS = listOf(
    "wireless_policy",
    "unplug_restore",
    "switch_batch_blind",
    "switch_hard_verify",
)

internal val NOTIFY_SECTION_KEYS = listOf(
    "notify_charge_event",
    "notify_power_status",
    "notify_charge_kinds",
    "app_stop",
    "app_stop_list",
)

internal val LOW_BATT_KEYS = listOf(
    "low_batt_warn",
    "low_batt_shutdown",
    "low_batt_temp_shutdown",
    "low_batt_shutdown_delay_sec",
    "low_batt_shutdown_min_uptime_sec",
)

internal val SAMPLING_KEYS = listOf("history_enable", "chart_show")

internal val DAEMON_KEYS = listOf("native_daemon", "native_impl")

internal val ALL_ADVANCED_CONF_KEYS: List<String> =
    POWER_SAVING_KEYS + STOP_BEHAVIOR_KEYS + NOTIFY_SECTION_KEYS + LOW_BATT_KEYS + SAMPLING_KEYS + DAEMON_KEYS

@Composable
internal fun ConfigAdvancedSections(
    vm: ConfigViewModel,
    ui: ConfigUiState,
    setLocal: (String, String) -> Unit,
    onEdit: (ConfigEditField) -> Unit,
    onEditNightSchedules: () -> Unit = {},
    query: String = "",
) {
    val messages = LocalI18nMessages.current
    with(ConfigAdvancedScope(vm, ui, setLocal, onEdit, onEditNightSchedules, query, messages)) {
        PowerSavingSection()
        StopBehaviorSection()
        NotificationSection()
        LowBatterySection()
        ScheduleSummarySection()
        SamplingSection()
        CurrentControlSection()
        DaemonSection()
    }
}

/** 高级分区共享的读写上下文，各分区为其上的扩展 Composable。 */
internal class ConfigAdvancedScope(
    val vm: ConfigViewModel,
    val ui: ConfigUiState,
    val setLocal: (String, String) -> Unit,
    val onEdit: (ConfigEditField) -> Unit,
    val onEditNightSchedules: () -> Unit,
    val query: String,
    private val messages: I18nMessages,
) {
    val searching: Boolean = query.isNotBlank()

    fun v(key: String) = ui.conf[key].orEmpty()

    fun mod(key: String) = isConfModified(ui.conf, key)

    fun t(key: String, replacements: Map<String, Any?> = emptyMap()) = messages.t(key, replacements)
}
