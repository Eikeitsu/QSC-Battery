package com.qsc.battery.ui.log

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.qsc.battery.data.AppContainer
import com.qsc.battery.data.i18n.LocalI18nMessages
import com.qsc.battery.data.i18n.t
import com.qsc.battery.data.model.ChargeEvent
import com.qsc.battery.data.model.LogLine
import com.qsc.battery.ui.AppViewModelFactory
import com.qsc.battery.ui.design.charge.ChargeChip
import com.qsc.battery.ui.design.charge.ChargeChipGroup
import com.qsc.battery.ui.design.charge.ChargeIconButton
import com.qsc.battery.ui.design.charge.ChargeIconTile
import com.qsc.battery.ui.design.charge.ChargePresets
import com.qsc.battery.ui.design.charge.ChargeSegmented
import com.qsc.battery.ui.design.charge.ChargeSkeletonBox
import com.qsc.battery.ui.design.charge.ChargeTabScaffold
import com.qsc.battery.ui.design.charge.ChargeTheme
import com.qsc.battery.ui.design.charge.chargeEventIcon
import com.qsc.battery.ui.design.charge.chargeEventTint
import com.qsc.battery.ui.design.charge.chargeEventTypeLabel
import com.qsc.battery.ui.theme.LocalBottomBarPadding
import com.qsc.battery.ui.theme.LocalUiStyle
import com.qsc.battery.ui.theme.UiStyle
import java.time.LocalDate

private val eventFilters = listOf(
    ChargeChip("", "android.preset.log.all") to emptySet(),
    ChargeChip("power", "android.log.filter.power") to setOf("PLUG", "UNPLUG"),
    ChargeChip("charge", "android.log.filter.charge") to setOf("CHARGE_START", "CHARGE_STOP", "MAINTAIN"),
    ChargeChip("alert", "android.log.filter.alert") to setOf("THERMAL", "WARNING", "HEALTH"),
)

private val LOG_PREFIX_RE = Regex("""^(?:(\d{4}-\d{2}-\d{2})[_\s])?(\d{2}:\d{2}:\d{2})\s*""")
private val LOG_LEVEL_RE = Regex("""^\[?(ERROR|WARN|WARNING|DEBUG|INFO)]?\s*:?\s*""", RegexOption.IGNORE_CASE)

@Composable
fun LogScreen(container: AppContainer, snackbar: SnackbarHostState) {
    val factory = remember(container) { AppViewModelFactory(container) }
    val vm: LogViewModel = viewModel(factory = factory)
    val ui by vm.ui.collectAsStateWithLifecycle()
    val tab = ui.tab
    val level = ui.level
    val loading = ui.loading
    val exporting = ui.exporting
    var eventFilter by rememberSaveable { mutableStateOf("") }
    val bottomBarPad = LocalBottomBarPadding.current

    LaunchedEffect(Unit) {
        vm.toast.collect { snackbar.showSnackbar(it) }
    }

    LaunchedEffect(Unit) {
        val key = container.consumePendingLogTab()
        if (key != null) {
            vm.setTab(
                when (key.lowercase()) {
                    "events" -> LogTab.Events
                    "lsp" -> LogTab.Lsp
                    else -> LogTab.Runtime
                },
            )
        } else {
            vm.refresh()
        }
    }
    val pendingTab by container.pendingLogTab.collectAsStateWithLifecycle()
    LaunchedEffect(pendingTab) {
        val key = container.consumePendingLogTab() ?: return@LaunchedEffect
        vm.setTab(
            when (key.lowercase()) {
                "events" -> LogTab.Events
                "lsp" -> LogTab.Lsp
                else -> LogTab.Runtime
            },
        )
    }

    ChargeTabScaffold(
        title = t("android.log.title"),
        actions = {
            ChargeIconButton(
                icon = Icons.Outlined.Refresh,
                contentDescription = t("android.common.refresh"),
                spinning = loading,
                onClick = {
                    when (tab) {
                        LogTab.Lsp -> vm.refreshXp()
                        else -> vm.refresh()
                    }
                },
            )
            ChargeIconButton(
                icon = Icons.Outlined.IosShare,
                contentDescription = t(if (exporting) "android.common.exporting" else "android.common.export"),
                enabled = !exporting,
                onClick = { vm.exportAndShare() },
            )
            ChargeIconButton(
                icon = Icons.Outlined.DeleteOutline,
                contentDescription = t("android.common.clear"),
                onClick = { vm.clearCurrent() },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = ChargeTheme.dimens.pageHorizontal)
                    .padding(top = 4.dp, bottom = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ChargeSegmented(
                    options = listOf(
                        t("android.log.tab.runtime"),
                        t("android.log.tab.events"),
                        t("android.log.tab.lsp"),
                    ),
                    selectedIndex = when (tab) {
                        LogTab.Runtime -> 0
                        LogTab.Events -> 1
                        LogTab.Lsp -> 2
                    },
                    onSelect = {
                        vm.setTab(
                            when (it) {
                                1 -> LogTab.Events
                                2 -> LogTab.Lsp
                                else -> LogTab.Runtime
                            },
                        )
                    },
                )
                if (tab == LogTab.Events) {
                    ChargeChipGroup(
                        chips = eventFilters.map { it.first },
                        selectedId = eventFilter,
                        scrollable = true,
                        onSelect = { eventFilter = it },
                    )
                } else {
                    ChargeChipGroup(
                        chips = ChargePresets.logLevels,
                        selectedId = level,
                        scrollable = true,
                        onSelect = { vm.setLevel(it) },
                    )
                }
            }

            val isMiuix = LocalUiStyle.current == UiStyle.Miuix
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = ChargeTheme.dimens.pageHorizontal,
                    end = ChargeTheme.dimens.pageHorizontal,
                    top = 6.dp,
                    bottom = bottomBarPad,
                ),
                verticalArrangement = Arrangement.spacedBy(if (isMiuix) 0.dp else 2.dp),
            ) {
                if (loading && tab != LogTab.Lsp) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            repeat(4) { ChargeSkeletonBox(height = 56.dp, cornerRadius = ChargeTheme.dimens.radiusLg) }
                        }
                    }
                    return@LazyColumn
                }
                when (tab) {
                    LogTab.Runtime, LogTab.Lsp -> {
                        val source = if (tab == LogTab.Runtime) ui.lines else ui.xpLines.asReversed()
                        val filtered = source.filter { level.isEmpty() || it.level == level }
                        if (filtered.isEmpty()) {
                            item {
                                LogEmpty(t(if (tab == LogTab.Runtime) "android.log.empty.runtime" else "android.log.empty.lsp"))
                            }
                        } else {
                            itemsIndexed(filtered) { index, line ->
                                LogRuntimeRow(line, groupShape(index, filtered.size, isMiuix))
                            }
                        }
                    }

                    LogTab.Events -> {
                        val types = eventFilters.firstOrNull { it.first.id == eventFilter }?.second.orEmpty()
                        val events = ui.events.filter { types.isEmpty() || it.type.uppercase() in types }
                        if (events.isEmpty()) {
                            item { LogEmpty(t("android.log.empty.events")) }
                        } else {
                            events.groupBy { it.dateText }.forEach { (date, dayEvents) ->
                                item(key = "date-$date") { LogDateHeader(date) }
                                itemsIndexed(dayEvents, key = { i, e -> "$date-$i-${e.raw.hashCode()}" }) { index, event ->
                                    EventTimelineRow(
                                        event = event,
                                        shape = groupShape(index, dayEvents.size, isMiuix),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun groupShape(index: Int, count: Int, isMiuix: Boolean): Shape {
    val big = if (isMiuix) 16.dp else ChargeTheme.dimens.radiusLg
    val small = if (isMiuix) 0.dp else 4.dp
    return RoundedCornerShape(
        topStart = if (index == 0) big else small,
        topEnd = if (index == 0) big else small,
        bottomStart = if (index == count - 1) big else small,
        bottomEnd = if (index == count - 1) big else small,
    )
}

@Composable
private fun LogEmpty(text: String) {
    Text(
        text = text,
        style = ChargeTheme.typography.body,
        color = ChargeTheme.colors.muted,
        modifier = Modifier.padding(horizontal = 8.dp, vertical = 24.dp),
    )
}

@Composable
private fun LogDateHeader(date: String) {
    val today = LocalDate.now()
    val label = when (date) {
        today.toString() -> t("android.log.date.today")
        today.minusDays(1).toString() -> t("android.log.date.yesterday")
        else -> date
    }
    Text(
        text = label,
        style = ChargeTheme.typography.label,
        color = ChargeTheme.colors.accent,
        modifier = Modifier.padding(start = 14.dp, top = 14.dp, bottom = 6.dp),
    )
}

@Composable
private fun LogRuntimeRow(line: LogLine, shape: Shape) {
    val colors = ChargeTheme.colors
    val color = when (line.level) {
        "error" -> colors.danger
        "warn" -> colors.warn
        "debug" -> colors.muted
        else -> colors.accent
    }
    val levelLabel = when (line.level) {
        "error" -> t("android.log.level.error")
        "warn" -> t("android.log.level.warn")
        "debug" -> t("android.log.level.debug")
        "info" -> t("android.log.level.info")
        else -> line.level.ifBlank { t("android.log.level.generic") }
    }
    val trimmed = line.raw.trim()
    val prefixMatch = LOG_PREFIX_RE.find(trimmed)
    val stampLabel = prefixMatch?.let { m ->
        val d = m.groupValues[1]
        val tm = m.groupValues[2]
        if (d.length >= 10) "${d.substring(5)} $tm" else tm
    }.orEmpty()
    val stripped = trimmed
        .replace(LOG_PREFIX_RE, "")
        .replace(LOG_LEVEL_RE, "")
        .ifBlank { trimmed }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(color),
            )
            Text(text = levelLabel, style = ChargeTheme.typography.caption, color = color)
            if (stampLabel.isNotBlank()) {
                Text(
                    text = stampLabel,
                    style = ChargeTheme.typography.mono,
                    color = colors.muted,
                )
            }
        }
        Text(
            text = stripped,
            style = ChargeTheme.typography.mono,
            color = colors.ink,
        )
    }
}

@Composable
private fun EventTimelineRow(event: ChargeEvent, shape: Shape) {
    val colors = ChargeTheme.colors
    val messages = LocalI18nMessages.current
    val meta = buildList {
        event.level?.let { add("${it.trim()}%") }
        event.temp?.let { add("${it.trim()}°C") }
    }.joinToString(" · ")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ChargeIconTile(
            icon = chargeEventIcon(event.type),
            tint = chargeEventTint(event.type),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = chargeEventTypeLabel(event.type, messages),
                    style = ChargeTheme.typography.body,
                    color = colors.ink,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = event.timeText,
                    style = ChargeTheme.typography.mono,
                    color = colors.muted,
                )
            }
            if (meta.isNotBlank() || event.detail.isNotBlank()) {
                val sub = listOf(meta, event.detail).filter { it.isNotBlank() }.joinToString(" · ")
                Text(text = sub, style = ChargeTheme.typography.caption, color = colors.muted)
            }
        }
    }
}
