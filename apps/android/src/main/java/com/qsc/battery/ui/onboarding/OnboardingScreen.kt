package com.qsc.battery.ui.onboarding

import android.Manifest
import android.app.Activity
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import com.qsc.battery.ui.design.charge.ChargeChipTone
import com.qsc.battery.ui.design.charge.ChargeMotion
import com.qsc.battery.ui.design.charge.ChargePage
import com.qsc.battery.ui.design.charge.ChargePrimaryButton
import com.qsc.battery.ui.design.charge.ChargeScaffold
import com.qsc.battery.ui.design.charge.ChargeSecondaryButton
import com.qsc.battery.ui.design.charge.ChargeStatusChip
import com.qsc.battery.ui.design.charge.ChargeTheme
import com.qsc.battery.ui.design.charge.chargeVerticalScroll
import com.qsc.battery.ui.theme.LocalUiStyle
import com.qsc.battery.ui.theme.UiStyle
import com.qsc.battery.ui.util.LifecycleResumeEffect
import com.qsc.battery.xposed.XpRuntime
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Card as MiuixCard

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
    var checking by remember { mutableStateOf(false) }

    suspend fun refresh(retryRoot: Boolean = false) {
        checking = true
        try {
            if (retryRoot) container.root.isRootAvailable(retry = true)
            val st = container.statusRepository.load()
            snap = checker.snapshot(st.modulePresent, container.root)
            xp = XpRuntime.probe(
                context,
                container.root,
                container.localeRepository.messages.value,
            )
        } finally {
            checking = false
        }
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.navigationBars),
        ) {
            ChargePage(
                modifier = Modifier
                    .weight(1f)
                    .chargeVerticalScroll(rememberScrollState()),
            ) {
                Text(
                    text = t("app.name"),
                    style = ChargeTheme.typography.title,
                    color = ChargeTheme.colors.ink,
                    fontWeight = FontWeight.Bold,
                )
                StepDots(total = 5, current = step)

                AnimatedContent(
                    targetState = step,
                    transitionSpec = {
                        val forward = targetState > initialState
                        val enter = slideInHorizontally(
                            animationSpec = tween(ChargeMotion.DURATION_LONG, easing = ChargeMotion.emphasizedDecelerate),
                            initialOffsetX = { if (forward) it / 4 else -it / 4 },
                        ) + fadeIn(animationSpec = tween(ChargeMotion.DURATION_MEDIUM, delayMillis = 60))
                        val exit = slideOutHorizontally(
                            animationSpec = tween(ChargeMotion.DURATION_MEDIUM, easing = ChargeMotion.emphasizedAccelerate),
                            targetOffsetX = { if (forward) -it / 6 else it / 6 },
                        ) + fadeOut(animationSpec = tween(ChargeMotion.DURATION_SHORT))
                        enter togetherWith exit
                    },
                    label = "onboardingStep",
                ) { target ->
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(ChargeTheme.dimens.sectionGap),
                    ) {
                        when (target) {
                            0 -> {
                                Text(
                                    text = t("android.onboarding.welcome"),
                                    style = ChargeTheme.typography.headline,
                                    color = ChargeTheme.colors.ink,
                                )
                                ChargeBanner(
                                    text = t("android.onboarding.welcome_body"),
                                )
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
                                val diagKind = container.root.lastDiagnostic()?.kind
                                val badge = when {
                                    checking -> t("android.onboarding.checking") to ChargeChipTone.Update
                                    root == PermStatus.Ok -> t("android.onboarding.granted") to ChargeChipTone.Ok
                                    diagKind == RootFailureKind.SuHidden -> t("android.onboarding.badge.su_hidden") to ChargeChipTone.Warn
                                    diagKind == RootFailureKind.Timeout -> t("android.onboarding.badge.timeout") to ChargeChipTone.Caution
                                    diagKind == RootFailureKind.Rejected -> t("android.onboarding.badge.rejected") to ChargeChipTone.Warn
                                    else -> t("android.onboarding.badge.unauthorized") to ChargeChipTone.Caution
                                }
                                StatusBlock(
                                    title = "Root",
                                    ok = root == PermStatus.Ok,
                                    checking = checking,
                                    caution = false,
                                    badge = badge,
                                    detail = when (root) {
                                        PermStatus.Ok -> t("android.onboarding.granted")

                                        else -> when (diagKind) {
                                            RootFailureKind.SuHidden -> t("android.onboarding.root_su_hidden")
                                            RootFailureKind.Timeout -> t("android.onboarding.root_timeout")
                                            RootFailureKind.Rejected -> t("android.onboarding.root_rejected")
                                            null -> t("android.onboarding.root_missing")
                                        }
                                    },
                                )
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
                                val nOk = n == PermStatus.Ok
                                StatusBlock(
                                    title = t("android.onboarding.send_notifications"),
                                    ok = nOk,
                                    checking = false,
                                    caution = true,
                                    badge = if (nOk) {
                                        t("android.onboarding.granted") to ChargeChipTone.Ok
                                    } else {
                                        t("android.onboarding.badge.optional") to ChargeChipTone.Neutral
                                    },
                                    detail = t(
                                        if (nOk) {
                                            "android.onboarding.granted"
                                        } else {
                                            "android.onboarding.notification_detail"
                                        },
                                    ),
                                )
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
                                val iOk = i == PermStatus.Ok
                                StatusBlock(
                                    title = t("android.onboarding.install_unknown"),
                                    ok = iOk,
                                    checking = false,
                                    caution = true,
                                    badge = if (iOk) {
                                        t("android.onboarding.allowed") to ChargeChipTone.Ok
                                    } else {
                                        t("android.onboarding.badge.optional") to ChargeChipTone.Neutral
                                    },
                                    detail = t(
                                        if (iOk) {
                                            "android.onboarding.allowed"
                                        } else {
                                            "android.onboarding.install_detail"
                                        },
                                    ),
                                )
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
                                val xpOk = status?.activated == true
                                StatusBlock(
                                    title = when (status?.level) {
                                        XpRuntime.Level.Active -> t("android.onboarding.xp_active")
                                        XpRuntime.Level.Enabled -> t("android.onboarding.xp_enabled")
                                        XpRuntime.Level.Framework -> t("android.onboarding.xp_framework")
                                        XpRuntime.Level.ManagerOnly -> t("android.onboarding.xp_manager")
                                        else -> t("android.onboarding.xp_missing")
                                    },
                                    ok = xpOk,
                                    checking = checking,
                                    caution = true,
                                    badge = if (xpOk) {
                                        t("android.onboarding.granted") to ChargeChipTone.Ok
                                    } else {
                                        t("android.onboarding.badge.optional") to ChargeChipTone.Neutral
                                    },
                                    detail = status?.detail
                                        ?: t("android.onboarding.xp_detail"),
                                )
                                ChargeBanner(
                                    text = if (snap?.modulePresent == true) {
                                        t("android.onboarding.module_active")
                                    } else {
                                        t("android.onboarding.module_missing")
                                    },
                                    tone = if (snap?.modulePresent == true) BannerTone.Ok else BannerTone.Caution,
                                )
                            }
                        }
                    }
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = ChargeTheme.dimens.pageHorizontal)
                    .padding(bottom = ChargeTheme.dimens.sectionGap),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OnboardingActions(
                    step = step,
                    snap = snap,
                    checking = checking,
                    onStart = { step = 1 },
                    onSkipRoot = { step = 2 },
                    onNextRoot = { step = 2 },
                    onRetryRoot = { scope.launch { refresh(retryRoot = true) } },
                    onSkipNotify = { step = 3 },
                    onNextNotify = { step = 3 },
                    onAuthorizeNotify = {
                        if (Build.VERSION.SDK_INT >= 33) {
                            notifyLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            (context as? Activity)?.let { checker.requestNotifications(it) }
                        }
                    },
                    onSkipInstall = { step = 4 },
                    onNextInstall = { step = 4 },
                    onOpenInstallSettings = { checker.openInstallPermissionSettings() },
                    onEnter = {
                        scope.launch {
                            container.settingsRepository.setOnboardingDone(true)
                            onFinished()
                        }
                    },
                    onBackPermissions = { step = 1 },
                )
            }
        }
    }
}

@Composable
private fun OnboardingActions(
    step: Int,
    snap: PermissionSnapshot?,
    checking: Boolean,
    onStart: () -> Unit,
    onSkipRoot: () -> Unit,
    onNextRoot: () -> Unit,
    onRetryRoot: () -> Unit,
    onSkipNotify: () -> Unit,
    onNextNotify: () -> Unit,
    onAuthorizeNotify: () -> Unit,
    onSkipInstall: () -> Unit,
    onNextInstall: () -> Unit,
    onOpenInstallSettings: () -> Unit,
    onEnter: () -> Unit,
    onBackPermissions: () -> Unit,
) {
    when (step) {
        0 -> ChargePrimaryButton(t("android.onboarding.start"), onClick = onStart)

        1 -> {
            val rootOk = snap?.root == PermStatus.Ok
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (rootOk) {
                    ChargeSecondaryButton(
                        text = t("android.onboarding.redetect"),
                        equalHeight = true,
                        enabled = !checking,
                        modifier = Modifier.weight(1f),
                        onClick = onRetryRoot,
                    )
                    ChargePrimaryButton(
                        text = t("android.common.next"),
                        modifier = Modifier.weight(1f),
                        onClick = onNextRoot,
                    )
                } else {
                    ChargeSecondaryButton(
                        text = t("android.onboarding.skip"),
                        equalHeight = true,
                        modifier = Modifier.weight(1f),
                        onClick = onSkipRoot,
                    )
                    ChargePrimaryButton(
                        text = t(
                            if (checking) {
                                "android.onboarding.checking"
                            } else {
                                "android.onboarding.request_root"
                            },
                        ),
                        enabled = !checking,
                        modifier = Modifier.weight(1f),
                        onClick = onRetryRoot,
                    )
                }
            }
        }

        2 -> {
            val nOk = snap?.notifications == PermStatus.Ok
            if (nOk) {
                ChargePrimaryButton(
                    text = t("android.common.next"),
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onNextNotify,
                )
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    ChargeSecondaryButton(
                        text = t("android.onboarding.skip"),
                        equalHeight = true,
                        modifier = Modifier.weight(1f),
                        onClick = onSkipNotify,
                    )
                    ChargePrimaryButton(
                        text = t("android.onboarding.authorize"),
                        modifier = Modifier.weight(1f),
                        onClick = onAuthorizeNotify,
                    )
                }
            }
        }

        3 -> {
            val iOk = snap?.installPackages == PermStatus.Ok
            if (iOk) {
                ChargePrimaryButton(
                    text = t("android.common.next"),
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onNextInstall,
                )
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    ChargeSecondaryButton(
                        text = t("android.onboarding.skip"),
                        equalHeight = true,
                        modifier = Modifier.weight(1f),
                        onClick = onSkipInstall,
                    )
                    ChargePrimaryButton(
                        text = t("android.onboarding.open_settings"),
                        modifier = Modifier.weight(1f),
                        onClick = onOpenInstallSettings,
                    )
                }
            }
        }

        else -> {
            ChargePrimaryButton(
                text = t("android.onboarding.enter"),
                onClick = onEnter,
            )
            ChargeSecondaryButton(
                text = t("android.onboarding.back_permissions"),
                equalHeight = true,
                onClick = onBackPermissions,
            )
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
            val selected = i == current
            val dotWidth by animateDpAsState(
                targetValue = if (selected) 22.dp else 8.dp,
                animationSpec = tween(220),
                label = "dotWidth",
            )
            val dotColor by animateColorAsState(
                targetValue = if (selected) {
                    ChargeTheme.colors.accent
                } else if (i < current) {
                    ChargeTheme.colors.accent.copy(alpha = 0.40f)
                } else {
                    ChargeTheme.colors.stroke
                },
                animationSpec = tween(220),
                label = "dotColor",
            )
            Box(
                modifier = Modifier
                    .width(dotWidth)
                    .height(8.dp)
                    .clip(CircleShape)
                    .background(dotColor),
            )
        }
    }
}

@Composable
private fun StatusBlock(
    title: String,
    ok: Boolean,
    checking: Boolean,
    caution: Boolean,
    badge: Pair<String, ChargeChipTone>?,
    detail: String,
) {
    val toneColor = when {
        checking -> ChargeTheme.colors.accent
        ok -> ChargeTheme.colors.success
        caution -> ChargeTheme.colors.warn
        else -> ChargeTheme.colors.danger
    }
    val body: @Composable () -> Unit = {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(toneColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                when {
                    checking -> CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = ChargeTheme.colors.accent,
                    )

                    ok -> Icon(
                        imageVector = Icons.Outlined.CheckCircle,
                        contentDescription = null,
                        tint = toneColor,
                        modifier = Modifier.size(20.dp),
                    )

                    caution -> Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        tint = toneColor,
                        modifier = Modifier.size(20.dp),
                    )

                    else -> Icon(
                        imageVector = Icons.Outlined.Warning,
                        contentDescription = null,
                        tint = toneColor,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = title,
                        style = ChargeTheme.typography.body,
                        color = ChargeTheme.colors.ink,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    badge?.let { (label, tone) ->
                        ChargeStatusChip(text = label, tone = tone)
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = detail,
                    style = ChargeTheme.typography.caption,
                    color = ChargeTheme.colors.muted,
                )
            }
        }
    }
    if (LocalUiStyle.current == UiStyle.Material) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = ChargeTheme.colors.surface,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ),
        ) {
            body()
        }
        return
    }
    MiuixCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = ChargeTheme.dimens.radiusLg,
        insideMargin = PaddingValues(0.dp),
    ) {
        body()
    }
}
