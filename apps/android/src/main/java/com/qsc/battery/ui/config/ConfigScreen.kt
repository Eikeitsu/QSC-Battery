package com.qsc.battery.ui.config

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.qsc.battery.data.AppContainer
import com.qsc.battery.data.i18n.t
import com.qsc.battery.ui.AppViewModelFactory
import com.qsc.battery.ui.design.charge.BannerTone
import com.qsc.battery.ui.design.charge.ChargeBanner
import com.qsc.battery.ui.design.charge.ChargeEditSheet
import com.qsc.battery.ui.design.charge.ChargeListRow
import com.qsc.battery.ui.design.charge.ChargePrimaryButton
import com.qsc.battery.ui.design.charge.ChargeSection
import com.qsc.battery.ui.design.charge.ChargeSkeletonBox
import com.qsc.battery.ui.design.charge.ChargeStickyActionBar
import com.qsc.battery.ui.design.charge.ChargeTheme
import com.qsc.battery.ui.design.charge.ChargeTopBar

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

    Column(modifier = Modifier.fillMaxSize()) {
        ChargeTopBar(
            title = t(
                if (advancedOnly) "android.config.advanced_title" else "android.config.title",
            ),
            subtitle = if (advancedOnly) null else t("android.config.subtitle"),
            onBack = onBack,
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
            when {
                !ready -> {
                    ChargeSkeletonBox(height = 120.dp)
                    ChargeSkeletonBox(height = 80.dp)
                }

                !rootOk -> ChargeBanner(t("android.config.root_required"), BannerTone.Warn)

                !moduleOk -> ChargeBanner(t("android.config.module_missing"), BannerTone.Warn)

                !advancedOnly -> {
                    ConfigPowerSection(
                        conf = conf,
                        setLocal = vm::setLocal,
                        onEdit = { edit = it },
                    )
                    ConfigTempSection(
                        conf = conf,
                        setLocal = vm::setLocal,
                        onEdit = { edit = it },
                    )
                    ChargeSection(title = t("android.config.more")) {
                        ChargeListRow(
                            title = t("android.config.advanced_title"),
                            summary = t("android.config.advanced_summary"),
                            onClick = { onOpenAdvanced?.invoke() },
                        )
                    }
                }

                else -> {
                    ConfigAdvancedSections(
                        vm = vm,
                        ui = ui,
                        setLocal = vm::setLocal,
                        onEdit = { edit = it },
                        onEditNightSchedules = { editNight = true },
                    )
                }
            }
        }

        if (showSave) {
            ChargeStickyActionBar(clearSystemNav = advancedOnly) {
                ChargePrimaryButton(
                    text = t(
                        if (advancedOnly) "android.config.save_advanced" else "android.common.save",
                    ),
                    onClick = { vm.save(advancedOnly) },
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
}
