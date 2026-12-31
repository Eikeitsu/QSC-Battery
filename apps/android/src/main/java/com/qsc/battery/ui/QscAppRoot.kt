package com.qsc.battery.ui

import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.qsc.battery.data.AppContainer
import com.qsc.battery.data.i18n.t
import com.qsc.battery.ui.config.ConfigScreen
import com.qsc.battery.ui.design.charge.ChargeMotion
import com.qsc.battery.ui.design.charge.ChargeNavTabItem
import com.qsc.battery.ui.design.charge.ChargeScaffold
import com.qsc.battery.ui.home.HomeScreen
import com.qsc.battery.ui.log.LogScreen
import com.qsc.battery.ui.more.AppearanceScreen
import com.qsc.battery.ui.more.DebugScreen
import com.qsc.battery.ui.more.ModuleInstallConsoleScreen
import com.qsc.battery.ui.more.MoreScreen
import com.qsc.battery.ui.more.ProfilesScreen
import com.qsc.battery.ui.more.UpdatesScreen
import com.qsc.battery.ui.more.XpPanelScreen
import com.qsc.battery.ui.nav.QscTab
import com.qsc.battery.ui.onboarding.OnboardingScreen
import com.qsc.battery.ui.update.StartupUpdatePrompt

private val tabRoutes = QscTab.entries.map { it.route }.toSet()

private fun AnimatedContentTransitionScope<NavBackStackEntry>.isTabSwitch(): Boolean {
    val from = initialState.destination.route
    val to = targetState.destination.route
    return from in tabRoutes && to in tabRoutes
}

private val tabEnter = fadeIn(animationSpec = tween(ChargeMotion.DURATION_MEDIUM))
private val tabExit = fadeOut(animationSpec = tween(ChargeMotion.DURATION_SHORT))

private val pushEnter = slideInHorizontally(
    animationSpec = tween(ChargeMotion.DURATION_MEDIUM, easing = ChargeMotion.emphasizedDecelerate),
    initialOffsetX = { it / 6 },
) + fadeIn(animationSpec = tween(ChargeMotion.DURATION_MEDIUM))
private val pushExit = slideOutHorizontally(
    animationSpec = tween(ChargeMotion.DURATION_MEDIUM, easing = ChargeMotion.emphasizedAccelerate),
    targetOffsetX = { -it / 12 },
) + fadeOut(animationSpec = tween(ChargeMotion.DURATION_SHORT))
private val popEnter = slideInHorizontally(
    animationSpec = tween(ChargeMotion.DURATION_MEDIUM, easing = ChargeMotion.emphasizedDecelerate),
    initialOffsetX = { -it / 12 },
) + fadeIn(animationSpec = tween(ChargeMotion.DURATION_MEDIUM))
private val popExit = slideOutHorizontally(
    animationSpec = tween(ChargeMotion.DURATION_MEDIUM, easing = ChargeMotion.emphasizedAccelerate),
    targetOffsetX = { it / 6 },
) + fadeOut(animationSpec = tween(ChargeMotion.DURATION_SHORT))

@Composable
fun QscAppRoot(container: AppContainer) {
    val onboardingDone by container.settingsRepository.onboardingDone
        .collectAsStateWithLifecycle(initialValue = null)
    val done = onboardingDone ?: return
    AnimatedContent(
        targetState = done,
        transitionSpec = {
            fadeIn(animationSpec = tween(ChargeMotion.DURATION_LONG)) togetherWith
                fadeOut(animationSpec = tween(ChargeMotion.DURATION_SHORT))
        },
        label = "rootPhase",
    ) { finished ->
        if (finished) {
            QscMainNav(container)
        } else {
            OnboardingScreen(container = container, onFinished = {})
        }
    }
}

@Composable
private fun QscMainNav(container: AppContainer) {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route ?: QscTab.Home.route
    val showBar = QscTab.entries.any { it.route == route }
    val snackbar = remember { SnackbarHostState() }

    val navItems = QscTab.entries.map { tab ->
        val (icon, selectedIcon) = when (tab) {
            QscTab.Home -> Icons.Outlined.Home to Icons.Filled.Home
            QscTab.Config -> Icons.Outlined.Tune to Icons.Filled.Tune
            QscTab.Log -> Icons.Outlined.Bolt to Icons.Filled.Bolt
            QscTab.More -> Icons.Outlined.Person to Icons.Filled.Person
        }
        ChargeNavTabItem(
            selected = route == tab.route,
            icon = icon,
            selectedIcon = selectedIcon,
            label = t(tab.labelKey),
            onClick = {
                nav.navigate(tab.route) {
                    popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                }
            },
        )
    }

    ChargeScaffold(
        snackbarHostState = snackbar,
        showBottomBar = showBar,
        navItems = navItems,
    ) {
        StartupUpdatePrompt(
            container = container,
            onGoUpdates = { nav.navigate("updates") },
        )
        NavHost(
            navController = nav,
            startDestination = QscTab.Home.route,
            enterTransition = { if (isTabSwitch()) tabEnter else pushEnter },
            exitTransition = { if (isTabSwitch()) tabExit else pushExit },
            popEnterTransition = { if (isTabSwitch()) tabEnter else popEnter },
            popExitTransition = { if (isTabSwitch()) tabExit else popExit },
        ) {
            composable(QscTab.Home.route) {
                HomeScreen(
                    container = container,
                    onOpenStrategy = {
                        nav.navigate(QscTab.Config.route) {
                            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onOpenUpdates = { nav.navigate("updates") },
                    onOpenXp = { nav.navigate("xp") },
                    onOpenDebug = { nav.navigate("debug") },
                    onOpenEvents = {
                        container.requestLogTab("events")
                        nav.navigate(QscTab.Log.route) {
                            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = false
                        }
                    },
                )
            }
            composable(QscTab.Config.route) {
                ConfigScreen(
                    container = container,
                    snackbar = snackbar,
                    onOpenAdvanced = { nav.navigate("config/advanced") },
                )
            }
            composable(QscTab.Log.route) { LogScreen(container, snackbar) }
            composable(QscTab.More.route) {
                MoreScreen(
                    container = container,
                    onOpenAppearance = { nav.navigate("appearance") },
                    onOpenUpdates = { nav.navigate("updates") },
                    onOpenProfiles = { nav.navigate("profiles") },
                    onOpenXp = { nav.navigate("xp") },
                    onOpenDebug = { nav.navigate("debug") },
                    snackbar = snackbar,
                )
            }
            composable("debug") {
                DebugScreen(
                    container = container,
                    onBack = { nav.popBackStack() },
                    onOpenXp = { nav.navigate("xp") },
                    onOpenLogs = {
                        nav.navigate(QscTab.Log.route) {
                            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    snackbar = snackbar,
                )
            }
            composable("appearance") {
                AppearanceScreen(
                    container = container,
                    onBack = { nav.popBackStack() },
                )
            }
            composable("xp") {
                XpPanelScreen(
                    container = container,
                    onBack = { nav.popBackStack() },
                    onOpenLspLog = {
                        container.requestLogTab("lsp")
                        nav.navigate(QscTab.Log.route) {
                            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = false
                        }
                    },
                    snackbar = snackbar,
                )
            }
            composable("updates") {
                UpdatesScreen(
                    container = container,
                    onBack = { nav.popBackStack() },
                    snackbar = snackbar,
                    onInstallModule = { zipUrl ->
                        val enc = Uri.encode(zipUrl)
                        nav.navigate("module-install/$enc")
                    },
                )
            }
            composable(
                route = "module-install/{url}",
                arguments = listOf(navArgument("url") { type = NavType.StringType }),
            ) { entry ->
                val raw = entry.arguments?.getString("url").orEmpty()
                val zipUrl = Uri.decode(raw)
                ModuleInstallConsoleScreen(
                    container = container,
                    zipUrl = zipUrl,
                    onBack = { nav.popBackStack() },
                    onFinished = {
                        nav.popBackStack()
                    },
                )
            }
            composable("profiles") {
                ProfilesScreen(
                    container = container,
                    onBack = { nav.popBackStack() },
                    snackbar = snackbar,
                )
            }
            composable("config/advanced") {
                ConfigScreen(
                    container = container,
                    snackbar = snackbar,
                    advancedOnly = true,
                    onBack = { nav.popBackStack() },
                )
            }
        }
    }
}
