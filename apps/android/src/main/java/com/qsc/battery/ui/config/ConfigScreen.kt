package com.qsc.battery.ui.config

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.qsc.battery.data.AppContainer
import com.qsc.battery.data.i18n.t
import com.qsc.battery.data.model.ConfigKeys
import com.qsc.battery.ui.AppViewModelFactory
import com.qsc.battery.ui.design.charge.BannerTone
import com.qsc.battery.ui.design.charge.ChargeBanner
import com.qsc.battery.ui.design.charge.ChargeChipTone
import com.qsc.battery.ui.design.charge.ChargeConfigSkeleton
import com.qsc.battery.ui.design.charge.ChargeEditSheet
import com.qsc.battery.ui.design.charge.ChargeListRow
import com.qsc.battery.ui.design.charge.ChargeMotion
import com.qsc.battery.ui.design.charge.ChargePrimaryButton
import com.qsc.battery.ui.design.charge.ChargeSearchBar
import com.qsc.battery.ui.design.charge.ChargeSection
import com.qsc.battery.ui.design.charge.ChargeStatusChip
import com.qsc.battery.ui.design.charge.ChargeStickyActionBar
import com.qsc.battery.ui.design.charge.ChargeTextAction
import com.qsc.battery.ui.design.charge.ChargeTheme
import com.qsc.battery.ui.design.charge.ChargeTopBar
import com.qsc.battery.ui.design.charge.pressScale
import com.qsc.battery.ui.design.charge.rememberChargeHaptics
import com.qsc.battery.ui.design.charge.rememberPressScale

private enum class ConfigPhase { Loading, RootMissing, ModuleMissing, Basic, Advanced }

@Composable
fun ConfigScreen(
    container: AppContainer,
    snackbar: SnackbarHostState,
    advancedOnly: Boolean = false,
    onOpenAdvanced: (() -> Unit)? = null,
    onBack: (() -> Unit)? = null,
) {
    val factory = remember(container) { AppViewModelFactory(container) }
    val vm: ConfigViewModel = viewModel(factory = factory)
    val ui by vm.ui.collectAsStateWithLifecycle()
    var edit by remember { mutableStateOf<ConfigEditField?>(null) }
    var editNight by remember { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var resetAllDialog by remember { mutableStateOf(false) }

    // 直接订阅 ui.conf / ui.current：编辑草稿必须从 Compose 状态读，否则芯片/开关不重绘
    val conf = ui.conf

    LaunchedEffect(Unit) { vm.reload() }
    LaunchedEffect(ui.lastSaveMessage) {
        ui.lastSaveMessage?.let {
            snackbar.showSnackbar(it)
            vm.consumeSaveMessage()
        }
    }
    LaunchedEffect(ui.lastDaemonMessage) {
        ui.lastDaemonMessage?.let {
            snackbar.showSnackbar(it)
            vm.consumeDaemonMessage()
        }
    }

    val ready = ui.ready
    val rootOk = ui.rootOk
    val moduleOk = ui.moduleOk
    val showSave = ready && rootOk && moduleOk
    val phase = when {
        !ready -> ConfigPhase.Loading
        !rootOk -> ConfigPhase.RootMissing
        !moduleOk -> ConfigPhase.ModuleMissing
        advancedOnly -> ConfigPhase.Advanced
        else -> ConfigPhase.Basic
    }
    val phaseEnterOffset = with(LocalDensity.current) { 16.dp.roundToPx() }
    val modifiedAny = remember(conf) {
        ConfigKeys.ALL.any { isConfModified(conf, it) }
    }
    val advModifiedCount = remember(conf) {
        ALL_ADVANCED_CONF_KEYS.count { isConfModified(conf, it) }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        ChargeTopBar(
            title = t(
                if (advancedOnly) "android.config.advanced_title" else "android.config.title",
            ),
            subtitle = if (advancedOnly) null else t("android.config.subtitle"),
            onBack = onBack,
            actions = {
                if (showSave && modifiedAny) {
                    ChargeTextAction(
                        text = t("android.config.reset_all"),
                        onClick = { resetAllDialog = true },
                    )
                }
            },
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ChargeTheme.dimens.pageHorizontal)
                .padding(
                    top = ChargeTheme.dimens.pageContentTop,
                    bottom = ChargeTheme.dimens.bottomBarContentGap,
                ),
            verticalArrangement = Arrangement.spacedBy(ChargeTheme.dimens.sectionGap),
        ) {
            AnimatedContent(
                targetState = phase,
                transitionSpec = {
                    val enter = fadeIn(animationSpec = tween(ChargeMotion.DURATION_MEDIUM, delayMillis = 60)) +
                        slideInVertically(
                            animationSpec = tween(ChargeMotion.DURATION_LONG, easing = ChargeMotion.emphasizedDecelerate),
                            initialOffsetY = { phaseEnterOffset },
                        )
                    enter togetherWith fadeOut(animationSpec = tween(ChargeMotion.DURATION_SHORT))
                },
                label = "configPhase",
            ) { current ->
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(ChargeTheme.dimens.sectionGap),
                ) {
                    when (current) {
                        ConfigPhase.Loading -> ChargeConfigSkeleton()

                        ConfigPhase.RootMissing -> ChargeBanner(t("android.config.root_required"), BannerTone.Warn)

                        ConfigPhase.ModuleMissing -> ChargeBanner(t("android.config.module_missing"), BannerTone.Warn)

                        ConfigPhase.Basic -> {
                            ChargeSearchBar(
                                query = query,
                                onQueryChange = { query = it },
                                placeholder = t("android.config.search_placeholder"),
                            )

                            if (query.isBlank()) {
                                val stopLevelLabel = t("android.config.power.stop_level")
                                ConfigQuickStrip(
                                    conf = conf,
                                    onEditStop = {
                                        edit = ConfigEditField(
                                            stopLevelLabel,
                                            "%",
                                            true,
                                            1,
                                            { conf["power_stop"].orEmpty() },
                                        ) {
                                            vm.setLocal("power_stop", it)
                                            if (it != "100" && conf["charge_full"] == "1") {
                                                vm.setLocal("charge_full", "0")
                                            }
                                        }
                                    },
                                    onToggleTemp = {
                                        val next = if (conf["temperature_switch"] == "1") "0" else "1"
                                        vm.setLocal("temperature_switch", next)
                                    },
                                    onToggleUnplug = {
                                        val next = if (conf["unplug_restore"] != "0") "0" else "1"
                                        vm.setLocal("unplug_restore", next)
                                    },
                                )
                            }

                            ConfigPowerSection(
                                conf = conf,
                                setLocal = vm::setLocal,
                                resetKey = vm::resetKey,
                                resetKeys = vm::resetKeys,
                                onEdit = { edit = it },
                                query = query,
                            )
                            ConfigTempSection(
                                conf = conf,
                                setLocal = vm::setLocal,
                                resetKey = vm::resetKey,
                                resetKeys = vm::resetKeys,
                                onEdit = { edit = it },
                                query = query,
                            )

                            if (query.isNotBlank()) {
                                // 主策略页输入搜索词时，直接跨页搜索全部高级项，免去来回翻找
                                ConfigAdvancedSections(
                                    vm = vm,
                                    ui = ui,
                                    setLocal = vm::setLocal,
                                    onEdit = { edit = it },
                                    onEditNightSchedules = { editNight = true },
                                    query = query,
                                )
                            } else {
                                ChargeSection(title = t("android.config.more")) {
                                    ChargeListRow(
                                        title = t("android.config.advanced_title"),
                                        summary = t("android.config.advanced_summary"),
                                        onClick = { onOpenAdvanced?.invoke() },
                                        trailing = if (advModifiedCount > 0) {
                                            {
                                                ChargeStatusChip(
                                                    text = t("android.config.modified_count", mapOf("count" to advModifiedCount)),
                                                    tone = ChargeChipTone.Update,
                                                )
                                            }
                                        } else {
                                            null
                                        },
                                    )
                                }
                            }
                        }

                        ConfigPhase.Advanced -> {
                            ChargeSearchBar(
                                query = query,
                                onQueryChange = { query = it },
                                placeholder = t("android.config.search_placeholder"),
                            )
                            ConfigAdvancedSections(
                                vm = vm,
                                ui = ui,
                                setLocal = vm::setLocal,
                                onEdit = { edit = it },
                                onEditNightSchedules = { editNight = true },
                                query = query,
                            )
                        }
                    }
                }
            }
        }

        if (showSave) {
            ChargeStickyActionBar(clearSystemNav = advancedOnly) {
                ChargePrimaryButton(
                    text = t(
                        if (advancedOnly) "android.config.save_advanced" else "android.common.save",
                    ),
                    onClick = { vm.save(advancedOnly || query.isNotBlank()) },
                )
            }
        }
    }

    val field = edit
    if (field != null) {
        ChargeEditSheet(
            title = field.title,
            value = field.get(),
            unit = field.unit,
            numeric = field.numeric,
            step = field.step,
            onDismiss = { edit = null },
            onConfirm = {
                field.set(it)
                edit = null
            },
        )
    }

    if (editNight) {
        ChargeScheduleSheet(
            title = t("android.config.advanced.night_schedule"),
            ranges = ui.nightSchedules,
            onDismiss = { editNight = false },
            onSave = {
                vm.saveNightSchedules(it)
                editNight = false
            },
        )
    }

    if (resetAllDialog) {
        AlertDialog(
            onDismissRequest = { resetAllDialog = false },
            title = { Text(t("android.config.reset_all_title")) },
            text = { Text(t("android.config.reset_all_body")) },
            confirmButton = {
                TextButton(
                    onClick = {
                        resetAllDialog = false
                        vm.resetKeys(ConfigKeys.ALL)
                        if (advancedOnly) vm.resetCurrentSection()
                    },
                ) {
                    Text(t("android.common.reset"))
                }
            },
            dismissButton = {
                TextButton(onClick = { resetAllDialog = false }) {
                    Text(t("android.common.cancel"))
                }
            },
        )
    }
}

/** 策略页顶部常用三项等宽快捷卡片：停充阈值、温控开关、拔线恢复充电。 */
@Composable
private fun ConfigQuickStrip(
    conf: Map<String, String>,
    onEditStop: () -> Unit,
    onToggleTemp: () -> Unit,
    onToggleUnplug: () -> Unit,
) {
    val stopRaw = conf["power_stop"].orEmpty()
    val stopNum = stopRaw.toIntOrNull()
    val stopOn = stopNum != null && stopNum in 1..100
    val tempOn = conf["temperature_switch"] == "1"
    val unplugOn = conf["unplug_restore"] != "0"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Max),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        QuickToggleCard(
            title = t("android.config.power.stop"),
            status = if (stopOn) "$stopRaw%" else t("android.common.off"),
            active = stopOn,
            onClick = onEditStop,
        )
        QuickToggleCard(
            title = t("android.config.temp.enable"),
            status = if (tempOn) {
                "${conf["temperature_switch_stop"] ?: "60"}°C"
            } else {
                t("android.common.off")
            },
            active = tempOn,
            onClick = onToggleTemp,
        )
        QuickToggleCard(
            title = t("android.config.advanced.unplug_restore"),
            status = t(if (unplugOn) "android.common.on" else "android.common.off"),
            active = unplugOn,
            onClick = onToggleUnplug,
        )
    }
}

@Composable
private fun RowScope.QuickToggleCard(
    title: String,
    status: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(ChargeTheme.dimens.radiusMd)
    val interaction = remember { MutableInteractionSource() }
    val scale = rememberPressScale(interaction, pressedScale = 0.95f)
    val haptics = rememberChargeHaptics()
    val tint = if (active) {
        ChargeTheme.colors.accent.copy(alpha = 0.08f)
    } else {
        Color.Transparent
    }
    val border = if (active) {
        ChargeTheme.colors.accent.copy(alpha = 0.28f)
    } else {
        ChargeTheme.colors.stroke
    }
    Column(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .pressScale(scale)
            .clip(shape)
            .background(ChargeTheme.colors.surface)
            .background(tint)
            .border(1.dp, border, shape)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                onClick = {
                    haptics.tick()
                    onClick()
                },
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = ChargeTheme.typography.caption,
            color = ChargeTheme.colors.muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(5.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(
                        if (active) {
                            ChargeTheme.colors.accent
                        } else {
                            ChargeTheme.colors.muted.copy(alpha = 0.4f)
                        },
                    ),
            )
            Text(
                text = status,
                style = ChargeTheme.typography.label,
                color = if (active) ChargeTheme.colors.accent else ChargeTheme.colors.muted,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
