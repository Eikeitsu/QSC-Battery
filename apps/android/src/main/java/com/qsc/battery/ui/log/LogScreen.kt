@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import com.qsc.battery.ui.design.charge.ChargeDialog
import com.qsc.battery.ui.design.charge.ChargeIconButton
import com.qsc.battery.ui.design.charge.ChargeListLeading
import com.qsc.battery.ui.design.charge.ChargePresets
import com.qsc.battery.ui.design.charge.ChargeSkeletonBox
import com.qsc.battery.ui.design.charge.ChargeTabScaffold
import com.qsc.battery.ui.design.charge.ChargeTabs
import com.qsc.battery.ui.design.charge.ChargeTheme
import com.qsc.battery.ui.design.charge.chargeEventDetail
import com.qsc.battery.ui.design.charge.chargeEventIcon
import com.qsc.battery.ui.design.charge.chargeEventTint
import com.qsc.battery.ui.design.charge.chargeEventTypeLabel
import com.qsc.battery.ui.design.charge.chargeLazyOverscroll
import com.qsc.battery.ui.design.charge.chargeLazyOverscrollEffect
import com.qsc.battery.ui.design.charge.chargeSegmentedColors
import com.qsc.battery.ui.theme.LocalBottomBarPadding
import com.qsc.battery.ui.theme.LocalUiStyle
import com.qsc.battery.ui.theme.UiStyle
import java.time.LocalDate

private val eventFilters = listOf(
    ChargeChip("", "android.preset.log.all") to emptySet(),
    ChargeChip("power", "android.log.filter.power") to setOf("PLUG", "UNPLUG"),
    ChargeChip("charge", "android.log.filter.charge") to setOf("CHARGE_START", "CHARGE_STOP", "MAINTAIN"),
    ChargeChip("alert", "android.log.filter.alert") to setOf("THERMAL", "WARNING"),
)

private val LOG_PREFIX_RE = Regex("""^(?:(\d{4}-\d{2}-\d{2})[_\s])?(\d{2}:\d{2}:\d{2})\s*""")
private val LOG_LEVEL_RE = Regex("""^\[?(ERROR|WARN|WARNING|DEBUG|INFO)]?\s*:?\s*""", RegexOption.IGNORE_CASE)
private val LOG_EVENT_TAG_RE = Regex("""\s*\bqsc_event=[a-z0-9_]+\b\s*""", RegexOption.IGNORE_CASE)

/** 解析好的一行运行 / LSPosed 日志。 */
private data class LogEntry(
    val line: LogLine,
    val date: String,
    val time: String,
    val body: String,
)

/** 日志文件按时间追加；这里反转为最新在前，无时间戳的续行并入上一条。 */
private fun parseLogEntries(lines: List<LogLine>): List<LogEntry> {
    val out = ArrayList<LogEntry>(lines.size)
    for (line in lines) {
        val trimmed = line.raw.trim()
        if (trimmed.isEmpty()) continue
        val prefix = LOG_PREFIX_RE.find(trimmed)
        if (prefix == null) {
            val prev = out.lastOrNull()
            if (prev != null && prev.time.isNotEmpty()) {
                out[out.lastIndex] = prev.copy(body = prev.body + "\n" + trimmed)
            } else {
                out.add(LogEntry(line, "", "", trimmed))
            }
            continue
        }
        val rest = trimmed.substring(prefix.range.last + 1)
        val body = rest.replace(LOG_LEVEL_RE, "").replace(LOG_EVENT_TAG_RE, " ").trim().ifBlank { rest.ifBlank { trimmed } }
        out.add(LogEntry(line, prefix.groupValues[1], prefix.groupValues[2], body))
    }
    return out.asReversed()
}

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
    var confirmClear by remember { mutableStateOf(false) }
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
                onClick = { confirmClear = true },
            )
        },
    ) { innerPadding ->
        val pageH = ChargeTheme.dimens.pageHorizontal
        val isMiuixTabs = LocalUiStyle.current == UiStyle.Miuix
        val tabOptions = listOf(
            t("android.log.tab.runtime"),
            t("android.log.tab.events"),
            t("android.log.tab.lsp"),
        )
        val tabIndex = when (tab) {
            LogTab.Runtime -> 0
            LogTab.Events -> 1
            LogTab.Lsp -> 2
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ChargeTabs(
                    options = tabOptions,
                    selectedIndex = tabIndex,
                    modifier = if (isMiuixTabs) Modifier.padding(horizontal = pageH) else Modifier,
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
                ChargeChipGroup(
                    chips = if (tab == LogTab.Events) {
                        eventFilters.map { it.first }
                    } else {
                        ChargePresets.logLevels
                    },
                    selectedId = if (tab == LogTab.Events) eventFilter else level,
                    onSelect = { id ->
                        if (tab == LogTab.Events) eventFilter = id else vm.setLevel(id)
                    },
                    scrollable = true,
                    edgePadding = pageH,
                )
            }

            val isMiuix = LocalUiStyle.current == UiStyle.Miuix
            val source = if (tab == LogTab.Lsp) ui.xpLines else ui.lines
            val entries = remember(source) { parseLogEntries(source) }
            val listState = key(tab, level, eventFilter) { rememberLazyListState() }
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .chargeLazyOverscroll(),
                overscrollEffect = chargeLazyOverscrollEffect(),
                contentPadding = PaddingValues(
                    start = pageH,
                    end = pageH,
                    top = 4.dp,
                    bottom = bottomBarPad,
                ),
                verticalArrangement = Arrangement.spacedBy(
                    if (isMiuix) 0.dp else ListItemDefaults.SegmentedGap,
                ),
            ) {
                if (loading && (tab != LogTab.Lsp || ui.xpLines.isEmpty())) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            repeat(4) { ChargeSkeletonBox(height = 56.dp, cornerRadius = ChargeTheme.dimens.radiusLg) }
                        }
                    }
                    return@LazyColumn
                }
                when (tab) {
                    LogTab.Runtime, LogTab.Lsp -> {
                        val filtered = entries.filter { level.isEmpty() || it.line.level == level }
                        if (filtered.isEmpty()) {
                            item {
                                LogEmpty(
                                    t(
                                        when {
                                            entries.isNotEmpty() -> "android.log.empty.filtered"
                                            tab == LogTab.Runtime -> "android.log.empty.runtime"
                                            else -> "android.log.empty.lsp"
                                        },
                                    ),
                                )
                            }
                        } else {
                            var first = true
                            groupConsecutive(filtered) { it.date }.forEach { (date, dayEntries) ->
                                if (date.isNotEmpty()) {
                                    val isFirst = first
                                    item { LogDateHeader(date, isFirst) }
                                }
                                first = false
                                if (isMiuix) {
                                    item(key = "day-$date-${tab.name}") {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(20.dp))
                                                .background(ChargeTheme.colors.surface),
                                        ) {
                                            dayEntries.forEachIndexed { index, entry ->
                                                LogRuntimeRow(
                                                    entry = entry,
                                                    index = index,
                                                    count = dayEntries.size,
                                                    proportional = tab == LogTab.Runtime,
                                                    grouped = true,
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    itemsIndexed(dayEntries) { index, entry ->
                                        LogRuntimeRow(
                                            entry = entry,
                                            index = index,
                                            count = dayEntries.size,
                                            proportional = tab == LogTab.Runtime,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    LogTab.Events -> {
                        val types = eventFilters.firstOrNull { it.first.id == eventFilter }?.second.orEmpty()
                        val events = ui.events.filter { types.isEmpty() || it.type.uppercase() in types }
                        if (events.isEmpty()) {
                            item {
                                LogEmpty(t(if (ui.events.isNotEmpty()) "android.log.empty.filtered" else "android.log.empty.events"))
                            }
                        } else {
                            var first = true
                            events.groupBy { it.dateText }.forEach { (date, dayEvents) ->
                                val isFirst = first
                                first = false
                                item(key = "date-$date") { LogDateHeader(date, isFirst) }
                                if (isMiuix) {
                                    item(key = "events-$date") {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(20.dp))
                                                .background(ChargeTheme.colors.surface),
                                        ) {
                                            dayEvents.forEachIndexed { index, event ->
                                                EventTimelineRow(
                                                    event = event,
                                                    index = index,
                                                    count = dayEvents.size,
                                                    grouped = true,
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    itemsIndexed(dayEvents, key = { i, e -> "$date-$i-" + e.raw.hashCode() }) { index, event ->
                                        EventTimelineRow(
                                            event = event,
                                            index = index,
                                            count = dayEvents.size,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        ChargeDialog(
            show = confirmClear,
            title = t("android.log.clear.title", mapOf("tab" to tabOptions[tabIndex])),
            summary = t("android.log.clear.body"),
            onDismissRequest = { confirmClear = false },
            confirmText = t("android.common.clear"),
            onConfirm = {
                confirmClear = false
                vm.clearCurrent()
            },
            dismissText = t("android.common.cancel"),
        )
    }
}

private fun <T> groupConsecutive(items: List<T>, keyOf: (T) -> String): List<Pair<String, List<T>>> {
    val groups = ArrayList<Pair<String, MutableList<T>>>()
    for (item in items) {
        val k = keyOf(item)
        val last = groups.lastOrNull()
        if (last != null && last.first == k) last.second.add(item) else groups.add(k to mutableListOf(item))
    }
    return groups
}

@Composable
private fun groupShape(index: Int, count: Int, isMiuix: Boolean): Shape {
    val big = if (isMiuix) 20.dp else ChargeTheme.dimens.radiusLg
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
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 64.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(
                    if (LocalUiStyle.current == UiStyle.Material) {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    } else {
                        ChargeTheme.colors.surfaceHigh
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Outlined.Inbox,
                contentDescription = null,
                tint = if (LocalUiStyle.current == UiStyle.Material) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    ChargeTheme.colors.muted
                },
                modifier = Modifier.size(26.dp),
            )
        }
        Text(
            text = text,
            style = if (LocalUiStyle.current == UiStyle.Material) {
                MaterialTheme.typography.bodyLarge
            } else {
                ChargeTheme.typography.body
            },
            color = if (LocalUiStyle.current == UiStyle.Material) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                ChargeTheme.colors.muted
            },
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun LogDateHeader(date: String, first: Boolean) {
    val today = LocalDate.now()
    val label = when (date) {
        today.toString() -> t("android.log.date.today")
        today.minusDays(1).toString() -> t("android.log.date.yesterday")
        else -> date
    }
    Text(
        text = label,
        style = if (LocalUiStyle.current == UiStyle.Material) {
            MaterialTheme.typography.titleSmall
        } else {
            ChargeTheme.typography.label
        },
        color = if (LocalUiStyle.current == UiStyle.Material) {
            MaterialTheme.colorScheme.onSurfaceVariant
        } else {
            ChargeTheme.colors.muted
        },
        modifier = Modifier.padding(
            start = if (LocalUiStyle.current == UiStyle.Material) 16.dp else 12.dp,
            top = if (first) 6.dp else 18.dp,
            bottom = 8.dp,
        ),
    )
}

@Composable
private fun LogRuntimeRow(
    entry: LogEntry,
    index: Int,
    count: Int,
    proportional: Boolean,
    grouped: Boolean = false,
) {
    val line = entry.line
    val colors = ChargeTheme.colors
    val isMiuix = LocalUiStyle.current == UiStyle.Miuix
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
    val bodyStyle = if (proportional) {
        if (isMiuix) {
            ChargeTheme.typography.label.copy(fontWeight = FontWeight.Normal)
        } else {
            MaterialTheme.typography.bodyLarge
        }
    } else {
        ChargeTheme.typography.mono
    }

    if (!isMiuix) {
        SegmentedListItem(
            shapes = ListItemDefaults.segmentedShapes(index = index, count = count),
            colors = chargeSegmentedColors(),
            overlineContent = {
                Text(text = levelLabel, color = color)
            },
            trailingContent = if (entry.time.isNotBlank()) {
                { Text(text = entry.time) }
            } else {
                null
            },
            content = {
                Text(text = entry.body, style = bodyStyle)
            },
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (grouped) {
                    Modifier
                } else {
                    Modifier
                        .clip(groupShape(index, count, true))
                        .background(colors.surface)
                },
            )
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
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
            Text(
                text = levelLabel,
                style = ChargeTheme.typography.caption.copy(fontWeight = FontWeight.Medium),
                color = color,
                modifier = Modifier.weight(1f),
            )
            if (entry.time.isNotBlank()) {
                Text(
                    text = entry.time,
                    style = ChargeTheme.typography.caption.copy(fontFeatureSettings = "tnum"),
                    color = colors.muted,
                )
            }
        }
        Text(
            text = entry.body,
            style = bodyStyle,
            color = colors.ink,
        )
    }
    if (grouped && index < count - 1) {
        HorizontalDivider(color = colors.stroke.copy(alpha = 0.6f))
    }
}

@Composable
private fun EventTimelineRow(
    event: ChargeEvent,
    index: Int,
    count: Int,
    grouped: Boolean = false,
) {
    val colors = ChargeTheme.colors
    val messages = LocalI18nMessages.current
    val meta = buildList {
        event.level?.let { add("$it%") }
        event.temp?.let { add("$it°C") }
    }.joinToString(" · ")
    val sub = listOf(meta, chargeEventDetail(event, messages)).filter { it.isNotBlank() }.joinToString(" · ")
    if (LocalUiStyle.current == UiStyle.Material) {
        SegmentedListItem(
            shapes = ListItemDefaults.segmentedShapes(index = index, count = count),
            colors = chargeSegmentedColors(),
            leadingContent = {
                ChargeListLeading(
                    icon = chargeEventIcon(event.type),
                    tint = chargeEventTint(event.type),
                )
            },
            trailingContent = { Text(text = event.timeText) },
            supportingContent = if (sub.isNotBlank()) {
                { Text(text = sub) }
            } else {
                null
            },
            content = { Text(text = chargeEventTypeLabel(event.type, messages)) },
        )
        return
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (grouped) {
                    Modifier
                } else {
                    Modifier
                        .clip(groupShape(index, count, true))
                        .background(colors.surface)
                },
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ChargeListLeading(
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
                    style = ChargeTheme.typography.caption.copy(fontFeatureSettings = "tnum"),
                    color = colors.muted,
                )
            }
            val sub = listOf(meta, chargeEventDetail(event, messages)).filter { it.isNotBlank() }.joinToString(" · ")
            if (sub.isNotBlank()) {
                Text(text = sub, style = ChargeTheme.typography.caption, color = colors.muted)
            }
        }
    }
    if (grouped && index < count - 1) {
        HorizontalDivider(color = colors.stroke.copy(alpha = 0.6f))
    }
}
