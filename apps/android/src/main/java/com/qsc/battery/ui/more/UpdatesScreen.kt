package com.qsc.battery.ui.more

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.qsc.battery.data.AppContainer
import com.qsc.battery.data.i18n.t
import com.qsc.battery.data.model.UpdateChannel
import com.qsc.battery.ui.design.charge.ChargeIconButton
import com.qsc.battery.ui.design.charge.ChargePageScaffold
import com.qsc.battery.ui.design.charge.ChargeTheme
import com.qsc.battery.ui.design.charge.chargeCaptionTextStyle
import com.qsc.battery.ui.design.charge.chargeVerticalScroll
import com.qsc.battery.ui.theme.LocalUiStyle
import com.qsc.battery.ui.theme.UiStyle
import com.qsc.battery.update.UpdateTarget
import com.qsc.battery.update.UpdateWork
import top.yukonga.miuix.kmp.basic.Card as MiuixCard

@Composable
fun UpdatesScreen(
    container: AppContainer,
    onBack: () -> Unit,
    snackbar: SnackbarHostState,
    onInstallModule: (zipUrl: String) -> Unit = {},
) {
    val session = container.updatesSession
    val channel by session.channel.collectAsState()
    val preferCdn by session.preferCdn.collectAsState()
    val result by session.result.collectAsState()
    val work by session.work.collectAsState()
    val actionError by session.actionError.collectAsState()
    val actionErrorTarget by session.actionErrorTarget.collectAsState()
    var showTech by remember { mutableStateOf(false) }
    var pendingCi by remember { mutableStateOf(false) }
    var pendingSwitch by remember { mutableStateOf<UpdateTarget?>(null) }
    val context = LocalContext.current
    val channelOptions = UpdateChannel.entries.map { t(it.labelKey) }
    val busy = work !is UpdateWork.Idle
    val checking = work is UpdateWork.Checking

    LaunchedEffect(Unit) {
        session.ensureBootstrapped()
        session.snackbar.collect { msg ->
            if (msg != null) {
                snackbar.showSnackbar(msg)
                session.consumeSnackbar()
            }
        }
    }

    UpdateCiConfirmDialog(
        visible = pendingCi,
        onDismiss = { pendingCi = false },
        onConfirm = {
            pendingCi = false
            session.setChannel(UpdateChannel.Ci)
        },
    )

    UpdateSwitchConfirmDialog(
        target = pendingSwitch,
        result = result,
        onDismiss = { pendingSwitch = null },
        onConfirm = { switchTarget, r ->
            pendingSwitch = null
            when (switchTarget) {
                UpdateTarget.Module -> {
                    val url = r?.moduleRemote?.zipUrl
                    if (!url.isNullOrBlank()) onInstallModule(url)
                }

                UpdateTarget.App, UpdateTarget.Daemon ->
                    session.updateTarget(switchTarget)
            }
        },
    )

    ChargePageScaffold(
        title = t("android.updates.title"),
        onBack = onBack,
        subtitle = t("android.updates.subtitle"),
        actions = {
            ChargeIconButton(
                icon = Icons.Outlined.Refresh,
                contentDescription = t("android.common.refresh"),
                enabled = !busy,
                spinning = checking,
                tinted = checking,
                onClick = { session.refresh() },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            if (checking) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp),
                    color = ChargeTheme.colors.accent,
                    trackColor = ChargeTheme.colors.stroke,
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .chargeVerticalScroll(rememberScrollState())
                    .padding(horizontal = ChargeTheme.dimens.pageHorizontal)
                    .padding(
                        top = ChargeTheme.dimens.pageContentTop,
                        bottom = 28.dp,
                    ),
                verticalArrangement = Arrangement.spacedBy(ChargeTheme.dimens.sectionGap),
            ) {
                UpdateChannelSection(
                    channel = channel,
                    channelOptions = channelOptions,
                    preferCdn = preferCdn,
                    busy = busy,
                    showTech = showTech,
                    onShowTechChange = { showTech = it },
                    onPendingCi = { pendingCi = true },
                    session = session,
                )

                if (channel == UpdateChannel.Prerelease) {
                    UpdateInlineNotice(
                        text = t("android.updates.prerelease_notice"),
                        tone = UpdateNoticeTone.Info,
                    )
                }

                if (result == null && checking) {
                    val checkingBody: @Composable () -> Unit = {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = ChargeTheme.colors.accent,
                            )
                            Text(
                                text = t("android.updates.checking"),
                                style = chargeCaptionTextStyle(),
                                color = ChargeTheme.colors.muted,
                                modifier = Modifier.padding(start = 10.dp),
                            )
                        }
                    }
                    if (LocalUiStyle.current == UiStyle.Material) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(
                                containerColor = ChargeTheme.colors.surface,
                            ),
                        ) {
                            checkingBody()
                        }
                    } else {
                        MiuixCard(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = ChargeTheme.dimens.radiusLg,
                            insideMargin = PaddingValues(0.dp),
                        ) {
                            checkingBody()
                        }
                    }
                }

                val r = result
                if (r != null) {
                    UpdateResultsSection(
                        r = r,
                        work = work,
                        busy = busy,
                        actionError = actionError,
                        actionErrorTarget = actionErrorTarget,
                        context = context,
                        session = session,
                        onInstallModule = onInstallModule,
                        onPendingSwitch = { pendingSwitch = it },
                    )
                }
            }
        }
    }
}
