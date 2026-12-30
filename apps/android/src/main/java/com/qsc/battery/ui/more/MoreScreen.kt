package com.qsc.battery.ui.more

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Update
import androidx.compose.material.icons.outlined.VolunteerActivism
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.qsc.battery.data.AppContainer
import com.qsc.battery.data.i18n.LocalI18nMessages
import com.qsc.battery.data.i18n.LocaleRepository
import com.qsc.battery.ui.AppViewModelFactory
import com.qsc.battery.ui.design.charge.ChargeChipTone
import com.qsc.battery.ui.design.charge.ChargeDialog
import com.qsc.battery.ui.design.charge.ChargeListRow
import com.qsc.battery.ui.design.charge.ChargeRadioRow
import com.qsc.battery.ui.design.charge.ChargeSecondaryButton
import com.qsc.battery.ui.design.charge.ChargeSection
import com.qsc.battery.ui.design.charge.ChargeStatusChip
import com.qsc.battery.ui.design.charge.ChargeTabScaffold
import com.qsc.battery.ui.design.charge.ChargeTheme
import com.qsc.battery.ui.design.charge.chargeCaptionTextStyle
import com.qsc.battery.ui.design.charge.chargeVerticalScroll
import com.qsc.battery.ui.theme.LocalBottomBarPadding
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
    val context = LocalContext.current
    val messages = LocalI18nMessages.current
    fun t(key: String, replacements: Map<String, Any?> = emptyMap()) = messages.t(key, replacements)
    val factory = remember(container) { AppViewModelFactory(container) }
    val vm: MoreViewModel = viewModel(factory = factory)
    val ui by vm.ui.collectAsStateWithLifecycle()
    val languageSelection by container.localeRepository.selection.collectAsStateWithLifecycle()
    var tileSheet by remember { mutableStateOf(false) }
    var languageDialog by remember { mutableStateOf(false) }
    var donateDialog by remember { mutableStateOf(false) }
    val bottomBarPad = LocalBottomBarPadding.current

    LifecycleResumeEffect { vm.refreshMeta() }

    val permHint = ui.permHint
    val xpStatus = ui.xpStatus

    ChargeTabScaffold(
        title = t("android.more.title"),
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .chargeVerticalScroll(rememberScrollState())
                .padding(innerPadding)
                .padding(horizontal = ChargeTheme.dimens.pageHorizontal)
                .padding(
                    top = ChargeTheme.dimens.pageContentTop,
                    bottom = bottomBarPad,
                ),
            verticalArrangement = Arrangement.spacedBy(ChargeTheme.dimens.sectionGap),
        ) {
            val (xpValue, xpTone) = when (xpStatus?.level) {
                XpRuntime.Level.Active -> t("android.more.info.xp_short_active") to ChargeChipTone.Ok

                XpRuntime.Level.Enabled -> t("android.more.info.xp_short_pending") to ChargeChipTone.Update

                XpRuntime.Level.Framework, XpRuntime.Level.ManagerOnly ->
                    t("android.more.info.xp_short_inactive") to ChargeChipTone.Caution

                else -> t("android.more.info.xp_short_missing") to ChargeChipTone.Neutral
            }
            val moduleVersion = splitModuleVersion(ui.moduleVersion)
            val moduleCellInfo = MoreInfoCell(
                label = t("android.more.info.module"),
                value = when {
                    !ui.modulePresent -> t("android.common.not_installed")
                    ui.moduleVersion.isNotBlank() -> moduleVersion.first
                    else -> t("android.more.info.module_installed")
                },
                tone = if (ui.modulePresent) ChargeChipTone.Ok else ChargeChipTone.Warn,
                detail = if (ui.modulePresent) moduleVersion.second else null,
            )
            MoreInfoCard(
                rootCell = MoreInfoCell(
                    label = t("android.more.info.root"),
                    value = compactRootEnvLabel(
                        raw = ui.rootEnv,
                        fallbackOk = t("android.onboarding.granted"),
                        fallbackMissing = t("android.onboarding.badge.unauthorized"),
                        rootOk = ui.rootOk,
                    ),
                    tone = if (ui.rootOk) ChargeChipTone.Ok else ChargeChipTone.Warn,
                ),
                moduleCell = moduleCellInfo,
                xpCell = MoreInfoCell(label = t("android.more.info.xp"), value = xpValue, tone = xpTone),
                onOpenXp = onOpenXp,
                onOpenUpdates = onOpenUpdates,
                onOpenDebug = onOpenDebug,
            )

            ChargeSection(title = t("android.more.section.appearance")) {
                ChargeListRow(
                    title = t("android.more.appearance"),
                    summary = t("android.more.appearance_summary"),
                    leadingIcon = Icons.Outlined.Palette,
                    showChevron = true,
                    onClick = onOpenAppearance,
                )
                ChargeListRow(
                    title = t("android.language.title"),
                    leadingIcon = Icons.Outlined.Language,
                    value = when (languageSelection) {
                        LocaleRepository.DEFAULT_LOCALE -> t("android.language.zh_cn")
                        LocaleRepository.ENGLISH_LOCALE -> t("android.language.en_us")
                        else -> t("android.language.system")
                    },
                    showChevron = true,
                    onClick = { languageDialog = true },
                )
            }

            ChargeSection(title = t("android.more.section.tools")) {
                ChargeListRow(
                    title = t("android.more.profiles"),
                    summary = t("android.more.profiles_summary"),
                    leadingIcon = Icons.Outlined.FolderCopy,
                    showChevron = true,
                    onClick = onOpenProfiles,
                )
                ChargeListRow(
                    title = t("android.more.updates"),
                    summary = t("android.more.updates_summary"),
                    leadingIcon = Icons.Outlined.Update,
                    showChevron = true,
                    onClick = onOpenUpdates,
                )
                ChargeListRow(
                    title = t("android.more.permissions.tiles"),
                    summary = t("android.more.permissions.tiles_summary"),
                    leadingIcon = Icons.Outlined.GridView,
                    showChevron = true,
                    onClick = { tileSheet = true },
                )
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
                    showChevron = true,
                    onClick = onOpenDebug,
                )
            }

            ChargeSection(title = t("android.more.permissions.section")) {
                ChargeListRow(
                    title = t("android.xp.title"),
                    summary = xpStatus?.detail ?: t("android.more.permissions.xp_summary"),
                    leadingIcon = Icons.Outlined.Extension,
                    showChevron = true,
                    onClick = onOpenXp,
                )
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
            }

            ChargeSection(title = t("android.more.about")) {
                ChargeListRow(
                    title = t("android.more.docs"),
                    summary = t("android.more.docs_summary"),
                    leadingIcon = Icons.AutoMirrored.Outlined.MenuBook,
                    showChevron = true,
                    onClick = {
                        openExternalLink(context, docsUrl(messages.locale)) {
                            scope.launch { snackbar.showSnackbar(t("android.more.link_failed")) }
                        }
                    },
                )
                ChargeListRow(
                    title = t("android.more.repo"),
                    summary = t("android.more.repo_summary"),
                    leadingIcon = Icons.Outlined.Code,
                    showChevron = true,
                    onClick = {
                        openExternalLink(context, REPO_URL) {
                            scope.launch { snackbar.showSnackbar(t("android.more.link_failed")) }
                        }
                    },
                )
                ChargeListRow(
                    title = t("android.more.donate"),
                    summary = t("android.more.donate_summary"),
                    leadingIcon = Icons.Outlined.VolunteerActivism,
                    showChevron = true,
                    onClick = { donateDialog = true },
                )
            }
            Text(
                text = t("android.more.about_note"),
                style = chargeCaptionTextStyle(),
                color = ChargeTheme.colors.muted,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
            )
        }
    }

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
    val activeLang = when (languageSelection) {
        LocaleRepository.DEFAULT_LOCALE, LocaleRepository.ENGLISH_LOCALE -> languageSelection
        else -> LocaleRepository.SYSTEM_LOCALE
    }
    ChargeDialog(
        show = languageDialog,
        title = t("android.language.title"),
        onDismissRequest = { languageDialog = false },
        dismissText = t("android.common.cancel"),
    ) {
        ChargeSection {
            Column(modifier = Modifier.selectableGroup()) {
                ChargeRadioRow(
                    title = t("android.language.system"),
                    selected = activeLang == LocaleRepository.SYSTEM_LOCALE,
                    onClick = { selectLanguage(LocaleRepository.SYSTEM_LOCALE) },
                )
                ChargeRadioRow(
                    title = t("android.language.zh_cn"),
                    selected = activeLang == LocaleRepository.DEFAULT_LOCALE,
                    onClick = { selectLanguage(LocaleRepository.DEFAULT_LOCALE) },
                )
                ChargeRadioRow(
                    title = t("android.language.en_us"),
                    selected = activeLang == LocaleRepository.ENGLISH_LOCALE,
                    onClick = { selectLanguage(LocaleRepository.ENGLISH_LOCALE) },
                )
            }
        }
        ChargeSecondaryButton(
            text = t("android.language.refresh"),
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
        )
    }

    ChargeDialog(
        show = tileSheet,
        title = t("android.more.permissions.tiles"),
        summary = t("android.more.dialog.tiles_body"),
        onDismissRequest = { tileSheet = false },
        confirmText = t("android.common.got_it"),
        onConfirm = { tileSheet = false },
    )

    DonateDialog(
        show = donateDialog,
        scope = scope,
        onDismiss = { donateDialog = false },
        onMessage = { snackbar.showSnackbar(it) },
    )
}

private const val DOCS_URL = "https://eikeitsu.github.io/QSC-Battery/"
private const val REPO_URL = "https://github.com/Eikeitsu/QSC-Battery"

private fun docsUrl(locale: String): String = if (locale.startsWith("en")) DOCS_URL + "en/" else DOCS_URL

private fun openExternalLink(context: Context, url: String, onFailed: () -> Unit) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }.onFailure { onFailed() }
}
