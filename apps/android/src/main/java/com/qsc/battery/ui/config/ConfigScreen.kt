package com.qsc.battery.ui.config

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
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
import com.qsc.battery.ui.design.charge.ChargeDialog
import com.qsc.battery.ui.design.charge.ChargeEditSheet
import com.qsc.battery.ui.design.charge.ChargeIconButton
import com.qsc.battery.ui.design.charge.ChargeListRow
import com.qsc.battery.ui.design.charge.ChargeMotion
import com.qsc.battery.ui.design.charge.ChargePageScaffold
import com.qsc.battery.ui.design.charge.ChargeSearchBar
import com.qsc.battery.ui.design.charge.ChargeSection
import com.qsc.battery.ui.design.charge.ChargeStatusChip
import com.qsc.battery.ui.design.charge.ChargeTabScaffold
import com.qsc.battery.ui.design.charge.ChargeTextAction
import com.qsc.battery.ui.design.charge.ChargeTheme
import com.qsc.battery.ui.design.charge.chargeVerticalScroll
import com.qsc.battery.ui.theme.LocalBottomBarPadding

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
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var resetAllDialog by remember { mutableStateOf(false) }

    val conf = ui.conf

    LaunchedEffect(Unit) { vm.reload() }
    DisposableEffect(vm) { onDispose { vm.flushNow() } }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { vm.flushNow() }
    val undoLabel = t("android.common.undo")
    LaunchedEffect(ui.lastSaveMessage) {
        ui.lastSaveMessage?.let { message ->
            val undoable = ui.saveUndoable
            snackbar.currentSnackbarData?.dismiss()
            val result = snackbar.showSnackbar(
                message = message,
                actionLabel = if (undoable) undoLabel else null,
                duration = SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed) vm.undoLastSave()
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
    val canEdit = ready && rootOk && moduleOk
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
    val tabBottomPad = LocalBottomBarPadding.current

    val topActions: @Composable RowScope.() -> Unit = {
        if (canEdit) {
            ChargeIconButton(
                icon = Icons.Outlined.Search,
                contentDescription = t("android.common.search"),
                tinted = searchOpen || query.isNotBlank(),
                onClick = {
                    searchOpen = !searchOpen
                    if (!searchOpen) query = ""
                },
            )
        }
        if (canEdit && modifiedAny) {
            ChargeTextAction(
                text = t("android.config.reset_all"),
                onClick = { resetAllDialog = true },
            )
        }
    }

    val body: @Composable (PaddingValues, Dp) -> Unit = { innerPadding, bottomPad ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .chargeVerticalScroll(rememberScrollState())
                .padding(innerPadding)
                .padding(horizontal = ChargeTheme.dimens.pageHorizontal)
                .padding(
                    top = ChargeTheme.dimens.pageContentTop,
                    bottom = bottomPad,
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
                            if (searchOpen || query.isNotBlank()) {
                                ChargeSearchBar(
                                    query = query,
                                    onQueryChange = { query = it },
                                    placeholder = t("android.config.search_placeholder"),
                                )
                            }
                            if (query.isBlank()) {
                                ConfigWindowSection(conf)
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
                                        leadingIcon = Icons.Outlined.Tune,
                                        showChevron = true,
                                        onClick = { onOpenAdvanced?.invoke() },
                                        trailing = if (advModifiedCount > 0) {
                                            {
                                                ChargeStatusChip(
                                                    text = t("android.config.modified_count", mapOf("count" to advModifiedCount)),
                                                    tone = ChargeChipTone.Neutral,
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
                            if (searchOpen || query.isNotBlank()) {
                                ChargeSearchBar(
                                    query = query,
                                    onQueryChange = { query = it },
                                    placeholder = t("android.config.search_placeholder"),
                                )
                            }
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
    }

    if (advancedOnly) {
        ChargePageScaffold(
            title = t("android.config.advanced_title"),
            onBack = onBack ?: {},
            actions = topActions,
        ) { innerPadding ->
            body(innerPadding, 28.dp)
        }
    } else {
        ChargeTabScaffold(
            title = t("android.config.title"),
            actions = topActions,
        ) { innerPadding ->
            body(innerPadding, tabBottomPad)
        }
    }

    val field = edit
    ChargeEditSheet(
        show = field != null,
        title = field?.title.orEmpty(),
        value = field?.get().orEmpty(),
        unit = field?.unit.orEmpty(),
        numeric = field?.numeric ?: true,
        step = field?.step,
        hint = field?.hint,
        onDismiss = { edit = null },
        onConfirm = {
            field?.set(it)
            edit = null
        },
    )

    ChargeScheduleSheet(
        show = editNight,
        title = t("android.config.advanced.night_schedule"),
        ranges = ui.nightSchedules,
        onDismiss = { editNight = false },
        onSave = {
            vm.saveNightSchedules(it)
            editNight = false
        },
    )

    ChargeDialog(
        show = resetAllDialog,
        title = t("android.config.reset_all_title"),
        summary = t("android.config.reset_all_body"),
        onDismissRequest = { resetAllDialog = false },
        confirmText = t("android.common.reset"),
        onConfirm = {
            resetAllDialog = false
            vm.resetKeys(ConfigKeys.ALL)
            if (advancedOnly) vm.resetCurrentSection()
        },
        dismissText = t("android.common.cancel"),
    )
}
