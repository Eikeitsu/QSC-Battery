package com.qsc.battery.ui.log

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.qsc.battery.data.AppContainer
import com.qsc.battery.data.i18n.LocalI18nMessages
import com.qsc.battery.data.i18n.t
import com.qsc.battery.data.model.ChargeEvent
import com.qsc.battery.data.model.LogLine
import com.qsc.battery.ui.AppViewModelFactory
import com.qsc.battery.ui.design.charge.ChargeChipGroup
import com.qsc.battery.ui.design.charge.ChargePresets
import com.qsc.battery.ui.design.charge.ChargeSecondaryButton
import com.qsc.battery.ui.design.charge.ChargeSegmented
import com.qsc.battery.ui.design.charge.ChargeSkeletonBox
import com.qsc.battery.ui.design.charge.ChargeTheme
import com.qsc.battery.ui.design.charge.ChargeTopBar
import com.qsc.battery.ui.design.charge.chargeEventTypeLabel

@Composable
fun LogScreen(container: AppContainer, snackbar: SnackbarHostState) {
    val factory = remember(container) { AppViewModelFactory(container) }
    val vm: LogViewModel = viewModel(factory = factory)
    val ui by vm.ui.collectAsStateWithLifecycle()
    val tab = ui.tab
    val level = ui.level
    val lines = ui.lines
    val xpLines = ui.xpLines
    val events = ui.events
    val loading = ui.loading
    val exporting = ui.exporting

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
        // 已在动态页时再次从 XP 跳入
        val key = container.consumePendingLogTab() ?: return@LaunchedEffect
        vm.setTab(
            when (key.lowercase()) {
                "events" -> LogTab.Events
                "lsp" -> LogTab.Lsp
                else -> LogTab.Runtime
            },
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        ChargeTopBar(
            title = t("android.log.title"),
            subtitle = when (tab) {
                LogTab.Runtime -> t("android.log.subtitle.runtime")
                LogTab.Events -> t("android.log.subtitle.events")
                LogTab.Lsp -> t("android.log.subtitle.lsp")
            },
        )

        // 固定在顶栏下：不盖白底 sticky，氛围绿可接到分段控件
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = ChargeTheme.dimens.pageHorizontal)
                .padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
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
            if (tab == LogTab.Runtime || tab == LogTab.Lsp) {
                ChargeChipGroup(
                    chips = ChargePresets.logLevels,
                    selectedId = level,
                    onSelect = { vm.setLevel(it) },
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                ChargeSecondaryButton(
                    text = t("android.common.refresh"),
                    equalHeight = true,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        when (tab) {
                            LogTab.Lsp -> vm.refreshXp()
                            else -> vm.refresh()
                        }
                    },
                )
                ChargeSecondaryButton(
                    text = if (exporting) {
                        t("android.common.exporting")
                    } else {
                        t("android.common.export")
                    },
                    equalHeight = true,
                    modifier = Modifier.weight(1f),
                    onClick = { if (!exporting) vm.exportAndShare() },
                )
                ChargeSecondaryButton(
                    text = t("android.common.clear"),
                    equalHeight = true,
                    modifier = Modifier.weight(1f),
                    onClick = { vm.clearCurrent() },
                )
            }
        }

        // 轻量收口：列表上沿淡入，避免控件与内容硬切
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            ChargeTheme.colors.background.copy(alpha = 0.35f),
                            ChargeTheme.colors.background.copy(alpha = 0f),
                        ),
                    ),
                ),
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = 4.dp,
                bottom = ChargeTheme.dimens.bottomBarContentGap,
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (loading && tab != LogTab.Lsp) {
                item {
                    Column(
                        modifier = Modifier.padding(horizontal = ChargeTheme.dimens.pageHorizontal),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        repeat(4) { ChargeSkeletonBox(height = 48.dp) }
                    }
                }
            } else {
                when (tab) {
                    LogTab.Runtime -> {
                        val filtered = lines.filter { level.isEmpty() || it.level == level }
                        if (filtered.isEmpty()) {
                            item {
                                Text(
                                    text = t("android.log.empty.runtime"),
                                    style = ChargeTheme.typography.body,
                                    color = ChargeTheme.colors.muted,
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp),
                                )
                            }
                        } else {
                            items(filtered) { LogRuntimeRow(it) }
                        }
                    }

                    LogTab.Events -> {
                        if (events.isEmpty()) {
                            item {
                                Text(
                                    text = t("android.log.empty.events"),
                                    style = ChargeTheme.typography.body,
                                    color = ChargeTheme.colors.muted,
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp),
                                )
                            }
                        } else {
                            items(events.asReversed()) { EventRow(it) }
                        }
                    }

                    LogTab.Lsp -> {
                        val filtered = xpLines.filter { level.isEmpty() || it.level == level }
                        if (filtered.isEmpty()) {
                            item {
                                Text(
                                    text = t("android.log.empty.lsp"),
                                    style = ChargeTheme.typography.body,
                                    color = ChargeTheme.colors.muted,
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp),
                                )
                            }
                        } else {
                            items(filtered.asReversed()) { LogRuntimeRow(it) }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun LogRuntimeRow(line: LogLine) {
    val color = when (line.level) {
        "error" -> ChargeTheme.colors.danger
        "warn" -> ChargeTheme.colors.accent
        "debug" -> ChargeTheme.colors.muted
        else -> ChargeTheme.colors.ink
    }
    val levelLabel = when (line.level) {
        "error" -> t("android.log.level.error")
        "warn" -> t("android.log.level.warn")
        "debug" -> t("android.log.level.debug")
        "info" -> t("android.log.level.info")
        else -> line.level.ifBlank { t("android.log.level.generic") }
    }
    val time = Regex("""\d{2}:\d{2}:\d{2}""").find(line.raw)?.value.orEmpty()
    val message = line.raw
        .replace(Regex("""^\d{4}-\d{2}-\d{2}\s+\d{2}:\d{2}:\d{2}\s*"""), "")
        .replace(Regex("""\[(ERROR|WARN|DEBUG|INFO)\]\s*""", RegexOption.IGNORE_CASE), "")
        .ifBlank { line.raw }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ChargeTheme.dimens.pageHorizontal)
            .clip(RoundedCornerShape(12.dp))
            .background(ChargeTheme.colors.surface)
            .padding(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(36.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(color),
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = levelLabel,
                    style = ChargeTheme.typography.caption,
                    color = color,
                    fontWeight = FontWeight.SemiBold,
                )
                if (time.isNotBlank()) {
                    Text(
                        text = time,
                        style = ChargeTheme.typography.caption,
                        color = ChargeTheme.colors.muted,
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = message,
                style = ChargeTheme.typography.body,
                color = ChargeTheme.colors.ink,
            )
        }
    }
}

@Composable
private fun EventRow(e: ChargeEvent) {
    val messages = LocalI18nMessages.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ChargeTheme.dimens.pageHorizontal)
            .clip(RoundedCornerShape(12.dp))
            .background(ChargeTheme.colors.surface)
            .padding(14.dp),
    ) {
        Text(
            text = "${e.dateText} ${e.timeText} · ${chargeEventTypeLabel(e.type, messages)}",
            style = ChargeTheme.typography.label,
            color = ChargeTheme.colors.ink,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = buildString {
                e.level?.let {
                    append(t("android.log.event.level", mapOf("value" to it)))
                }
                e.temp?.let {
                    append(t("android.log.event.temp", mapOf("value" to it)))
                }
                append(e.detail)
            },
            style = ChargeTheme.typography.caption,
            color = ChargeTheme.colors.muted,
        )
    }
}
