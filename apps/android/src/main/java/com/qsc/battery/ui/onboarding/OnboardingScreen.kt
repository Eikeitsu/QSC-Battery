package com.qsc.battery.ui.onboarding

import android.Manifest
import android.app.Activity
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.qsc.battery.core.PermStatus
import com.qsc.battery.core.PermissionChecker
import com.qsc.battery.core.PermissionSnapshot
import com.qsc.battery.core.RootFailureKind
import com.qsc.battery.data.AppContainer
import com.qsc.battery.data.i18n.t
import com.qsc.battery.ui.design.charge.BannerTone
import com.qsc.battery.ui.design.charge.ChargeBanner
import com.qsc.battery.ui.design.charge.ChargePage
import com.qsc.battery.ui.design.charge.ChargePrimaryButton
import com.qsc.battery.ui.design.charge.ChargeScaffold
import com.qsc.battery.ui.design.charge.ChargeSecondaryButton
import com.qsc.battery.ui.design.charge.ChargeTheme
import com.qsc.battery.ui.util.LifecycleResumeEffect
import com.qsc.battery.xposed.XpRuntime
import kotlinx.coroutines.launch

@Composable
fun OnboardingScreen(
    container: AppContainer,
    onFinished: () -> Unit,
) {
    val context = LocalContext.current
    val checker = remember { PermissionChecker(context) }
    val scope = rememberCoroutineScope()
    var step by remember { mutableIntStateOf(0) }
    var snap by remember { mutableStateOf<PermissionSnapshot?>(null) }
    var xp by remember { mutableStateOf<XpRuntime.Status?>(null) }

    suspend fun refresh(retryRoot: Boolean = false) {
        if (retryRoot) container.root.isRootAvailable(retry = true)
        val st = container.statusRepository.load()
        snap = checker.snapshot(st.modulePresent, container.root)
        xp = XpRuntime.probe(
            context,
            container.root,
            container.localeRepository.messages.value,
        )
    }

    // 打开 App 即检测（会申请 Root），从系统设置返回也刷新通知 / 安装权限 / XP 状态
    LifecycleResumeEffect { refresh() }

    // 进入 Root 权限页时，若启动时那次没拿到 Root（被拒/超时/弹窗没出来），再正式申请一次：
    // libsu 失败后会缓存非 root shell，不主动重建就再也不会执行 su。
    // 用 LaunchedEffect 而非 ON_RESUME，避免授权窗关闭回到本页时反复弹窗
    LaunchedEffect(step) {
        if (step == 1 && snap?.root != PermStatus.Ok) {
            refresh(retryRoot = true)
        }
    }

    val notifyLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { scope.launch { refresh() } }

    ChargeScaffold {
        ChargePage(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
        ) {
            Text(
                text = t("app.name"),
                style = ChargeTheme.typography.title,
                color = ChargeTheme.colors.ink,
                fontWeight = FontWeight.Bold,
            )
            StepDots(total = 5, current = step)

            when (step) {
                0 -> {
                    Text(
                        text = t("android.onboarding.welcome"),
                        style = ChargeTheme.typography.headline,
                        color = ChargeTheme.colors.ink,
                    )
                    ChargeBanner(
                        text = t("android.onboarding.welcome_body"),
                    )
                    ChargePrimaryButton(t("android.onboarding.start"), onClick = { step = 1 })
                }

                1 -> {
                    Text(
                        text = t("android.onboarding.root_title"),
                        style = ChargeTheme.typography.headline,
                        color = ChargeTheme.colors.ink,
                    )
                    ChargeBanner(
                        text = t("android.onboarding.root_body"),
                    )
                    val root = snap?.root
                    StatusBlock(
                        title = "Root",
                        ok = root == PermStatus.Ok,
                        detail = when (root) {
                            PermStatus.Ok -> t("android.onboarding.granted")

                            else -> when (container.root.lastDiagnostic()?.kind) {
                                RootFailureKind.SuHidden -> t("android.onboarding.root_su_hidden")
                                RootFailureKind.Timeout -> t("android.onboarding.root_timeout")
                                RootFailureKind.Rejected -> t("android.onboarding.root_rejected")
                                null -> t("android.onboarding.root_missing")
                            }
                        },
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        ChargeSecondaryButton(
                            text = t("android.onboarding.redetect"),
                            equalHeight = true,
                            modifier = Modifier.weight(1f),
                            onClick = { scope.launch { refresh(retryRoot = true) } },
                        )
                        ChargePrimaryButton(
                            text = t(
                                if (root == PermStatus.Ok) {
                                    "android.common.next"
                                } else {
                                    "android.onboarding.skip"
                                },
                            ),
                            modifier = Modifier.weight(1f),
                            onClick = { step = 2 },
                        )
                    }
                }

                2 -> {
                    Text(
                        text = t("android.onboarding.notification_title"),
                        style = ChargeTheme.typography.headline,
                        color = ChargeTheme.colors.ink,
                    )
                    ChargeBanner(
                        text = t("android.onboarding.notification_body"),
                    )
                    val n = snap?.notifications
                    StatusBlock(
                        title = t("android.onboarding.send_notifications"),
                        ok = n == PermStatus.Ok,
                        detail = t(
                            if (n == PermStatus.Ok) {
                                "android.onboarding.granted"
                            } else {
                                "android.onboarding.notification_detail"
                            },
                        ),
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        ChargeSecondaryButton(
                            text = t(
                                if (n == PermStatus.Ok) {
                                    "android.common.done"
                                } else {
                                    "android.onboarding.authorize"
                                },
                            ),
                            equalHeight = true,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                if (Build.VERSION.SDK_INT >= 33) {
                                    notifyLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    (context as? Activity)?.let { checker.requestNotifications(it) }
                                }
                            },
                        )
                        ChargePrimaryButton(
                            text = t("android.common.next"),
                            modifier = Modifier.weight(1f),
                            onClick = { step = 3 },
                        )
                    }
                }

                3 -> {
                    Text(
                        text = t("android.onboarding.install_title"),
                        style = ChargeTheme.typography.headline,
                        color = ChargeTheme.colors.ink,
                    )
                    ChargeBanner(
                        text = t("android.onboarding.install_body"),
                    )
                    val i = snap?.installPackages
                    StatusBlock(
                        title = t("android.onboarding.install_unknown"),
                        ok = i == PermStatus.Ok,
                        detail = t(
                            if (i == PermStatus.Ok) {
                                "android.onboarding.allowed"
                            } else {
                                "android.onboarding.install_detail"
                            },
                        ),
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        ChargeSecondaryButton(
                            text = t(
                                if (i == PermStatus.Ok) {
                                    "android.common.done"
                                } else {
                                    "android.onboarding.open_settings"
                                },
                            ),
                            equalHeight = true,
                            modifier = Modifier.weight(1f),
                            onClick = { checker.openInstallPermissionSettings() },
                        )
                        ChargePrimaryButton(
                            text = t("android.common.next"),
                            modifier = Modifier.weight(1f),
                            onClick = { step = 4 },
                        )
                    }
                }

                else -> {
                    Text(
                        text = t("android.onboarding.xp_title"),
                        style = ChargeTheme.typography.headline,
                        color = ChargeTheme.colors.ink,
                    )
                    ChargeBanner(
                        text = t("android.onboarding.xp_body"),
                    )
                    val status = xp
                    StatusBlock(
                        title = when (status?.level) {
                            XpRuntime.Level.Active -> t("android.onboarding.xp_active")
                            XpRuntime.Level.Enabled -> t("android.onboarding.xp_enabled")
                            XpRuntime.Level.Framework -> t("android.onboarding.xp_framework")
                            XpRuntime.Level.ManagerOnly -> t("android.onboarding.xp_manager")
                            else -> t("android.onboarding.xp_missing")
                        },
                        ok = status?.activated == true,
                        detail = status?.detail
                            ?: t("android.onboarding.xp_detail"),
                    )
                    ChargeBanner(
                        text = if (snap?.modulePresent == true) {
                            t("android.onboarding.module_active")
                        } else {
                            t("android.onboarding.module_missing")
                        },
                    )
                    ChargePrimaryButton(
                        text = t("android.onboarding.enter"),
                        onClick = {
                            scope.launch {
                                container.settingsRepository.setOnboardingDone(true)
                                onFinished()
                            }
                        },
                    )
                    ChargeSecondaryButton(
                        text = t("android.onboarding.back_permissions"),
                        equalHeight = true,
                        onClick = { step = 1 },
                    )
                }
            }
        }
    }
}

@Composable
private fun StepDots(total: Int, current: Int) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(vertical = 4.dp),
    ) {
        repeat(total) { i ->
            Box(
                modifier = Modifier
                    .size(if (i == current) 10.dp else 8.dp)
                    .clip(CircleShape)
                    .background(
                        if (i == current) {
                            ChargeTheme.colors.accent
                        } else {
                            ChargeTheme.colors.stroke
                        },
                    ),
            )
        }
    }
}

@Composable
private fun StatusBlock(title: String, ok: Boolean, detail: String) {
    ChargeBanner(
        text = "${if (ok) "✓" else "○"} $title\n$detail",
        tone = if (ok) BannerTone.Ok else BannerTone.Info,
    )
}
