package com.qsc.battery.ui.more

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.qsc.battery.core.ModulePaths
import com.qsc.battery.data.AppContainer
import com.qsc.battery.data.i18n.LocalI18nMessages
import com.qsc.battery.ui.design.charge.ChargeDialog
import com.qsc.battery.ui.design.charge.ChargeListRow
import com.qsc.battery.ui.design.charge.ChargePrimaryButton
import com.qsc.battery.ui.design.charge.ChargeScrollSubpage
import com.qsc.battery.ui.design.charge.ChargeSecondaryButton
import com.qsc.battery.ui.design.charge.ChargeSection
import com.qsc.battery.ui.design.charge.ChargeTextField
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

    ChargeScrollSubpage(title = t("android.profiles.title"), onBack = onBack) {
        ChargeSection(title = t("android.profiles.name")) {
            ChargeListRow(
                title = t("android.profiles.name"),
                value = profileName.ifBlank { t("android.profiles.tap_to_fill") },
                showChevron = true,
                onClick = { editingName = true },
            )
        }

        ChargeSection(title = t("android.profiles.saved_section")) {
            if (profiles.isEmpty()) {
                ChargeListRow(title = t("android.common.no_data"))
            } else {
                profiles.forEach { name ->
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
        }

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
            ChargeListRow(
                title = t("android.profiles.edit_json"),
                summary = if (bundleText.isBlank()) {
                    t("android.profiles.tap_to_edit")
                } else {
                    t("android.profiles.loaded", mapOf("count" to bundleText.length))
                },
                showChevron = true,
                onClick = { editingBundle = true },
            )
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

    ChargeDialog(
        show = editingName,
        title = t("android.profiles.name"),
        onDismissRequest = { editingName = false },
        confirmText = t("android.common.confirm"),
        onConfirm = { editingName = false },
        dismissText = t("android.common.cancel"),
    ) {
        ChargeTextField(
            value = profileName,
            onValueChange = { profileName = it },
            label = t("android.profiles.name_example"),
        )
    }
    ChargeDialog(
        show = editingBundle,
        title = t("android.profiles.config_json"),
        onDismissRequest = { editingBundle = false },
        confirmText = t("android.common.confirm"),
        onConfirm = { editingBundle = false },
        dismissText = t("android.common.cancel"),
    ) {
        ChargeTextField(
            value = bundleText,
            onValueChange = { bundleText = it },
            singleLine = false,
            minLines = 6,
            label = t("android.profiles.paste_json"),
        )
    }
}
