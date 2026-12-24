package com.qsc.battery.ui.more

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Update
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.qsc.battery.BuildConfig
import com.qsc.battery.data.AppContainer
import com.qsc.battery.data.i18n.LocalI18nMessages
import com.qsc.battery.data.i18n.LocaleRepository
import com.qsc.battery.ui.AppViewModelFactory
import com.qsc.battery.ui.design.charge.ChargeChipTone
import com.qsc.battery.ui.design.charge.ChargeDivider
import com.qsc.battery.ui.design.charge.ChargeIconButton
import com.qsc.battery.ui.design.charge.ChargeListRow
import com.qsc.battery.ui.design.charge.ChargeScreen
import com.qsc.battery.ui.design.charge.ChargeSection
import com.qsc.battery.ui.design.charge.ChargeStatusChip
import com.qsc.battery.ui.design.charge.ChargeTheme
import com.qsc.battery.ui.design.charge.ChargeTopBar
import com.qsc.battery.ui.util.LifecycleResumeEffect
import com.qsc.battery.xposed.XpRuntime
import kotlinx.coroutines.launch

@Composable
fun MoreScreen(
    container: AppContainer,
    onOpenAppearance: () -> Unit,
    onOpenUpdates: () -> Unit,
    onOpenProfiles: () -> Unit,
    onOpenXp: () -> Unit,
    onOpenDebug: () -> Unit = {},
    snackbar: SnackbarHostState,
) {
    val scope = rememberCoroutineScope()
    val messages = LocalI18nMessages.current
    fun t(key: String, replacements: Map<String, Any?> = emptyMap()) = messages.t(key, replacements)
    val factory = remember(container) { AppViewModelFactory(container) }
    val vm: MoreViewModel = viewModel(factory = factory)
    val ui by vm.ui.collectAsStateWithLifecycle()
    val languageSelection by container.localeRepository.selection.collectAsStateWithLifecycle()
    var tileSheet by remember { mutableStateOf(false) }
    var languageDialog by remember { mutableStateOf(false) }

    LifecycleResumeEffect { vm.refreshMeta() }

    val permHint = ui.permHint
    val xpStatus = ui.xpStatus

    ChargeScreen(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            ChargeTopBar(
                title = t("android.more.title"),
                subtitle = buildString {
                    append("v${BuildConfig.VERSION_NAME}")
                    if (ui.rootEnv.isNotBlank()) {
                        append(" · ")
                        append(ui.rootEnv)
                    }
                },
                actions = {
                    ChargeIconButton(
                        icon = Icons.Outlined.Build,
                        contentDescription = t("android.more.debug_page.title"),
                        onClick = onOpenDebug,
                    )
                },
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(ChargeTheme.dimens.sectionGap),
        ) {
            val chips = buildList {
                add(Triple(if (ui.rootOk) "Root ✓" else "Root ✗", ui.rootOk, false))
                add(
                    Triple(
                        if (ui.modulePresent) {
                            t("android.more.status.module_chip_ok")
                        } else {
                            t("android.more.status.module_chip_missing")
                        },
                        ui.modulePresent,
                        false,
                    ),
                )
                add(
                    when (xpStatus?.level) {
                        XpRuntime.Level.Active ->
                            Triple(t("android.more.status.xp_active"), true, false)

                        XpRuntime.Level.Enabled ->
                            Triple(t("android.more.status.xp_enabled"), true, false)

                        XpRuntime.Level.Framework ->
                            Triple(t("android.more.status.xp_disabled"), false, true)

                        XpRuntime.Level.ManagerOnly ->
                            Triple(t("android.more.status.xp_manager_only"), false, true)

                        else -> Triple(t("android.more.status.xp_missing"), false, false)
                    },
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
                chips.forEach { (chip, ok, warn) ->
                    val tone = when {
                        ok -> ChargeTheme.colors.accent
                        warn -> ChargeTheme.colors.warn
                        else -> ChargeTheme.colors.danger
                    }
                    val fill = when {
                        ok -> ChargeTheme.colors.accent.copy(alpha = 0.16f)
                        warn -> ChargeTheme.colors.warn.copy(alpha = 0.14f)
                        else -> ChargeTheme.colors.danger.copy(alpha = 0.12f)
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = fill,
                        border = BorderStroke(1.dp, tone.copy(alpha = if (ok) 0.55f else 0.40f)),
                    ) {
                        Text(
                            text = chip,
                            style = ChargeTheme.typography.caption,
                            color = tone,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        )
                    }
                }
            }

            // 1. 常用工具箱（瘦身后集中高频入口）
            ChargeSection(title = t("android.more.toolbox")) {
                ChargeListRow(
                    title = t("android.more.appearance"),
                    summary = t("android.more.appearance_summary"),
                    leadingIcon = Icons.Outlined.Palette,
                    onClick = onOpenAppearance,
                )
                ChargeDivider()
                ChargeListRow(
                    title = t("android.more.updates"),
                    summary = t("android.more.updates_summary"),
                    leadingIcon = Icons.Outlined.Update,
                    onClick = onOpenUpdates,
                )
                ChargeDivider()
                ChargeListRow(
                    title = t("android.more.profiles"),
                    summary = t("android.more.profiles_summary"),
                    leadingIcon = Icons.Outlined.FolderCopy,
                    onClick = onOpenProfiles,
                )
                ChargeDivider()
                ChargeListRow(
                    title = "LSPosed / XP",
                    summary = xpStatus?.detail ?: t("android.more.permissions.xp_summary"),
                    leadingIcon = Icons.Outlined.Extension,
                    onClick = onOpenXp,
                )
                ChargeDivider()
                ChargeListRow(
                    title = t("android.more.debug_page.entry_title"),
                    leadingIcon = Icons.Outlined.BugReport,
                    summary = if (ui.debugOn) {
                        t("android.more.debug_page.entry_debug_on")
                    } else {
                        t("android.more.debug_page.entry_summary")
                    },
                    trailing = if (ui.recommended != null) {
                        {
                            ChargeStatusChip(
                                text = t("android.more.debug_page.recommend_badge"),
                                tone = ChargeChipTone.Update,
                            )
                        }
                    } else {
                        null
                    },
                    onClick = onOpenDebug,
                )
            }

            // 2. 偏好与权限
            ChargeSection(title = t("android.more.permissions.section")) {
                ChargeListRow(
                    title = t("android.language.title"),
                    leadingIcon = Icons.Outlined.Language,
                    value = when (languageSelection) {
                        LocaleRepository.DEFAULT_LOCALE -> t("android.language.zh_cn")
                        LocaleRepository.ENGLISH_LOCALE -> t("android.language.en_us")
                        else -> t("android.language.system")
                    },
                    onClick = { languageDialog = true },
                )
                ChargeDivider()
                ChargeListRow(
                    title = t("android.more.permissions.redetect"),
                    summary = permHint.ifBlank { t("android.more.permissions.summary") },
                    leadingIcon = Icons.Outlined.Security,
                    onClick = {
                        vm.requestReOnboarding {
                            snackbar.showSnackbar(t("android.more.permissions.onboarding_reset"))
                        }
                    },
                )
                ChargeDivider()
                ChargeListRow(
                    title = t("android.more.permissions.tiles"),
                    summary = t("android.more.permissions.tiles_summary"),
                    leadingIcon = Icons.Outlined.GridView,
                    onClick = { tileSheet = true },
                )
            }

            // 3. 关于
            ChargeSection(title = t("android.more.about")) {
                ChargeListRow(
                    title = t("android.more.version"),
                    value = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                )
                ChargeDivider()
                ChargeListRow(title = t("android.more.package_name"), summary = BuildConfig.APPLICATION_ID)
                ChargeDivider()
                ChargeListRow(title = t("android.more.module_id"), value = BuildConfig.MODULE_ID)
                ChargeDivider()
                ChargeListRow(
                    title = t("android.more.description"),
                    summary = t("android.more.description_summary"),
                )
            }
        }
    }

    if (languageDialog) {
        fun selectLanguage(selection: String) {
            languageDialog = false
            scope.launch {
                val moduleWritten = container.localeRepository.setLocale(selection)
                val message = if (moduleWritten) {
                    container.localeRepository.messages.value.t("android.language.saved")
                } else {
                    container.localeRepository.messages.value.t("android.language.module_write_failed")
                }
                snackbar.showSnackbar(message)
            }
        }
        AlertDialog(
            onDismissRequest = { languageDialog = false },
            title = { Text(t("android.language.title")) },
            text = {
                Column {
                    TextButton(onClick = { selectLanguage(LocaleRepository.SYSTEM_LOCALE) }) {
                        Text(t("android.language.system"))
                    }
                    TextButton(onClick = { selectLanguage(LocaleRepository.DEFAULT_LOCALE) }) {
                        Text(t("android.language.zh_cn"))
                    }
                    TextButton(onClick = { selectLanguage(LocaleRepository.ENGLISH_LOCALE) }) {
                        Text(t("android.language.en_us"))
                    }
                    TextButton(
                        onClick = {
                            languageDialog = false
                            scope.launch {
                                val ok = container.localeRepository.refreshLanguagePack()
                                snackbar.showSnackbar(
                                    container.localeRepository.messages.value.t(
                                        if (ok) {
                                            "android.language.refresh_success"
                                        } else {
                                            "android.language.refresh_failed"
                                        },
                                    ),
                                )
                            }
                        },
                    ) {
                        Text(t("android.language.refresh"))
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { languageDialog = false }) {
                    Text(t("android.common.cancel"))
                }
            },
        )
    }

    if (tileSheet) {
        AlertDialog(
            onDismissRequest = { tileSheet = false },
            title = { Text(t("android.more.permissions.tiles")) },
            text = {
                Text(t("android.more.dialog.tiles_body"))
            },
            confirmButton = {
                TextButton(onClick = { tileSheet = false }) {
                    Text(t("android.common.got_it"))
                }
            },
        )
    }
}
