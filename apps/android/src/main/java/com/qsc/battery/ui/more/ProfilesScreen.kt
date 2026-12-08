package com.qsc.battery.ui.more

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.qsc.battery.core.ModulePaths
import com.qsc.battery.data.AppContainer
import com.qsc.battery.data.i18n.LocalI18nMessages
import com.qsc.battery.ui.design.charge.ChargeDivider
import com.qsc.battery.ui.design.charge.ChargeListRow
import com.qsc.battery.ui.design.charge.ChargePrimaryButton
import com.qsc.battery.ui.design.charge.ChargeSecondaryButton
import com.qsc.battery.ui.design.charge.ChargeSection
import com.qsc.battery.ui.design.charge.ChargeTextField
import com.qsc.battery.ui.design.charge.ChargeTheme
import com.qsc.battery.ui.design.charge.ChargeTopBar
import kotlinx.coroutines.launch

@Composable
fun ProfilesScreen(
    container: AppContainer,
    onBack: () -> Unit,
    snackbar: SnackbarHostState,
) {
    var profiles by remember { mutableStateOf<List<String>>(emptyList()) }
    var profileName by remember { mutableStateOf("") }
    var bundleText by remember { mutableStateOf("") }
    var editingName by remember { mutableStateOf(false) }
    var editingBundle by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val messages = LocalI18nMessages.current
    fun t(key: String, replacements: Map<String, Any?> = emptyMap()) = messages.t(key, replacements)

    LaunchedEffect(Unit) {
        profiles = container.profilesRepository.listNames()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        ChargeTopBar(title = t("android.profiles.title"), onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ChargeTheme.dimens.pageHorizontal)
                .padding(
                    top = ChargeTheme.dimens.pageContentTop,
                    bottom = ChargeTheme.dimens.sectionGap,
                ),
            verticalArrangement = Arrangement.spacedBy(ChargeTheme.dimens.sectionGap),
        ) {
            ChargeSection(title = t("android.profiles.section")) {
                ChargeListRow(
                    title = t("android.profiles.name"),
                    value = profileName.ifBlank { t("android.profiles.tap_to_fill") },
                    onClick = { editingName = true },
                )
                profiles.forEach { name ->
                    ChargeDivider()
                    ChargeListRow(
                        title = name,
                        summary = t("android.profiles.tap_to_apply"),
                        onClick = {
                            scope.launch {
                                val ok = container.profilesRepository.applyProfile(name, container.configRepository)
                                if (ok) {
                                    container.settingsRepository.setActiveConfigProfile(name)
                                }
                                snackbar.showSnackbar(
                                    if (ok) {
                                        t("android.profiles.applied", mapOf("name" to name))
                                    } else {
                                        t("android.profiles.apply_failed")
                                    },
                                )
                            }
                        },
                    )
                }
            }

            ChargePrimaryButton(
                text = t("android.profiles.save_current"),
                enabled = profileName.isNotBlank(),
                onClick = {
                    scope.launch {
                        val conf = container.configRepository.loadConf()
                        val current = container.root.readFile(ModulePaths.CURRENT)
                        val name = profileName.trim()
                        val ok = container.profilesRepository.saveProfile(name, conf, current)
                        if (ok) container.settingsRepository.setActiveConfigProfile(name)
                        profiles = container.profilesRepository.listNames()
                        snackbar.showSnackbar(
                            t(
                                if (ok) {
                                    "android.profiles.saved"
                                } else {
                                    "android.common.save_failed"
                                },
                            ),
                        )
                    }
                },
            )

            ChargeSection(title = t("android.profiles.import_export")) {
                ChargeListRow(
                    title = t("android.profiles.export"),
                    summary = t("android.profiles.export_summary"),
                    onClick = {
                        scope.launch {
                            bundleText = container.profilesRepository.exportBundle().orEmpty()
                            snackbar.showSnackbar(
                                if (bundleText.isNotBlank()) {
                                    t(
                                        "android.profiles.exported",
                                        mapOf("count" to bundleText.length),
                                    )
                                } else {
                                    t("android.profiles.export_failed")
                                },
                            )
                        }
                    },
                )
                ChargeDivider()
                ChargeListRow(
                    title = t("android.profiles.edit_json"),
                    summary = if (bundleText.isBlank()) {
                        t("android.profiles.tap_to_edit")
                    } else {
                        t("android.profiles.loaded", mapOf("count" to bundleText.length))
                    },
                    onClick = { editingBundle = true },
                )
            }

            ChargeSecondaryButton(
                text = t("android.profiles.import"),
                equalHeight = true,
                onClick = {
                    scope.launch {
                        val ok = container.profilesRepository.importBundle(bundleText, container.configRepository)
                        snackbar.showSnackbar(
                            t(
                                if (ok) {
                                    "android.profiles.import_success"
                                } else {
                                    "android.profiles.import_failed"
                                },
                            ),
                        )
                    }
                },
            )
        }
    }

    if (editingName) {
        AlertDialog(
            onDismissRequest = { editingName = false },
            title = { Text(t("android.profiles.name")) },
            text = {
                ChargeTextField(
                    value = profileName,
                    onValueChange = { profileName = it },
                    label = t("android.profiles.name_example"),
                )
            },
            confirmButton = {
                TextButton(onClick = { editingName = false }) { Text(t("android.common.confirm")) }
            },
            dismissButton = {
                TextButton(onClick = { editingName = false }) { Text(t("android.common.cancel")) }
            },
        )
    }
    if (editingBundle) {
        AlertDialog(
            onDismissRequest = { editingBundle = false },
            title = { Text(t("android.profiles.config_json")) },
            text = {
                ChargeTextField(
                    value = bundleText,
                    onValueChange = { bundleText = it },
                    singleLine = false,
                    minLines = 6,
                    label = t("android.profiles.paste_json"),
                )
            },
            confirmButton = {
                TextButton(onClick = { editingBundle = false }) { Text(t("android.common.confirm")) }
            },
            dismissButton = {
                TextButton(onClick = { editingBundle = false }) { Text(t("android.common.cancel")) }
            },
        )
    }
}
