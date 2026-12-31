@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
)

package com.qsc.battery.ui.design.charge

import androidx.compose.foundation.OverscrollEffect
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.rememberOverscrollEffect
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.qsc.battery.data.i18n.t
import com.qsc.battery.ui.theme.BottomBarStyle
import com.qsc.battery.ui.theme.LocalBottomBarPadding
import com.qsc.battery.ui.theme.LocalBottomBarStyle
import com.qsc.battery.ui.theme.LocalUiStyle
import com.qsc.battery.ui.theme.UiStyle
import top.yukonga.miuix.kmp.basic.FloatingNavigationBar
import top.yukonga.miuix.kmp.basic.FloatingNavigationBarItem
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.basic.NavigationBar as MiuixNavigationBar
import top.yukonga.miuix.kmp.basic.NavigationBarItem as MiuixNavigationBarItem
import top.yukonga.miuix.kmp.basic.Scaffold as MiuixScaffold
import top.yukonga.miuix.kmp.basic.TopAppBar as MiuixLargeTopAppBar

data class ChargeNavTabItem(
    val selected: Boolean,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
    val label: String,
    val onClick: () -> Unit,
)

@Composable
fun ChargeThemeProvider(
    colors: ChargeColors,
    content: @Composable () -> Unit,
    typography: ChargeTypography = chargeTypography(MaterialTheme.typography),
    dimens: ChargeDimens = ChargeDimens(),
) {
    CompositionLocalProvider(
        LocalChargeColors provides colors,
        LocalChargeTypography provides typography,
        LocalChargeDimens provides dimens,
        content = content,
    )
}

/**
 * 根导航外壳：底栏交给 Material 3 / HyperOS 各自的 Scaffold 槽位，
 * 同时支持常规贴底与悬浮胶囊两种底栏，页面只再留一小段额外空隙。
 */
@Composable
fun ChargeScaffold(
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState? = null,
    showBottomBar: Boolean = false,
    navItems: List<ChargeNavTabItem> = emptyList(),
    content: @Composable () -> Unit,
) {
    val uiStyle = LocalUiStyle.current
    val barStyle = LocalBottomBarStyle.current
    val showBar = showBottomBar && navItems.isNotEmpty()
    val floating = showBar && barStyle == BottomBarStyle.Floating
    val docked = showBar && barStyle == BottomBarStyle.Docked
    val navBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val density = LocalDensity.current
    var floatingBarHeight by remember { mutableStateOf(96.dp) }
    val contentBottomPadding = when {
        floating -> floatingBarHeight + 16.dp
        showBar -> 12.dp
        else -> 24.dp + navBottomInset
    }

    val backdrop = rememberChargeBackdrop()
    val pageColor = ChargeTheme.colors.background
    val barTint = ChargeTheme.colors.bar
    val snackbarHost: @Composable () -> Unit = {
        snackbarHostState?.let { SnackbarHost(hostState = it) }
    }
    val bottomBar: @Composable () -> Unit = {
        if (docked) {
            Box(modifier = Modifier.chargeBlurBar(backdrop, barTint)) {
                ChargeDockedBottomBar(
                    items = navItems,
                    uiStyle = uiStyle,
                    translucent = backdrop != null,
                )
            }
        }
    }
    val scaffoldContent: @Composable (PaddingValues) -> Unit = { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .chargeBackdropSource(backdrop),
        ) {
            content()
        }
    }

    CompositionLocalProvider(LocalBottomBarPadding provides contentBottomPadding) {
        Box(modifier = modifier.fillMaxSize()) {
            if (uiStyle == UiStyle.Miuix) {
                MiuixScaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = pageColor,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    bottomBar = bottomBar,
                    snackbarHost = snackbarHost,
                    content = scaffoldContent,
                )
            } else {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = pageColor,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    bottomBar = bottomBar,
                    snackbarHost = snackbarHost,
                    content = scaffoldContent,
                )
            }
            if (floating) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .onSizeChanged { size ->
                            floatingBarHeight = with(density) { size.height.toDp() }
                        },
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    ChargeFloatingBottomBar(
                        items = navItems,
                        uiStyle = uiStyle,
                        backdrop = backdrop,
                        tint = barTint,
                    )
                }
            }
        }
    }
}

@Composable
private fun ChargeDockedBottomBar(
    items: List<ChargeNavTabItem>,
    uiStyle: UiStyle,
    translucent: Boolean,
) {
    val haptics = rememberChargeHaptics()
    if (uiStyle == UiStyle.Miuix) {
        MiuixNavigationBar(
            color = if (translucent) Color.Transparent else ChargeTheme.colors.bar,
            showDivider = !translucent,
        ) {
            items.forEach { item ->
                MiuixNavigationBarItem(
                    selected = item.selected,
                    onClick = {
                        if (!item.selected) haptics.tick()
                        item.onClick()
                    },
                    icon = if (item.selected) item.selectedIcon else item.icon,
                    label = item.label,
                )
            }
        }
        return
    }
    NavigationBar(
        containerColor = if (translucent) Color.Transparent else NavigationBarDefaults.containerColor,
    ) {
        items.forEach { item ->
            ChargeNavItem(
                selected = item.selected,
                icon = item.icon,
                selectedIcon = item.selectedIcon,
                label = item.label,
                onClick = item.onClick,
            )
        }
    }
}

@Composable
private fun ChargeFloatingBottomBar(
    items: List<ChargeNavTabItem>,
    uiStyle: UiStyle,
    backdrop: ChargeBackdrop?,
    tint: Color,
) {
    val haptics = rememberChargeHaptics()
    if (uiStyle == UiStyle.Miuix) {
        FloatingNavigationBar(
            modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
            color = ChargeTheme.colors.floatingBar,
            shadowElevation = 16.dp,
        ) {
            items.forEach { item ->
                FloatingNavigationBarItem(
                    selected = item.selected,
                    onClick = {
                        if (!item.selected) haptics.tick()
                        item.onClick()
                    },
                    icon = if (item.selected) item.selectedIcon else item.icon,
                    label = item.label,
                )
            }
        }
        return
    }
    ChargeFloatingMd3Bar(items = items, backdrop = backdrop, tint = tint)
}

/** Material 3 悬浮导航：官方 ShortNavigationBar 放进胶囊容器。 */
@Composable
private fun ChargeFloatingMd3Bar(
    items: List<ChargeNavTabItem>,
    backdrop: ChargeBackdrop?,
    tint: Color,
) {
    val haptics = rememberChargeHaptics()
    val shape = MaterialTheme.shapes.extraLarge
    Surface(
        modifier = Modifier
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .fillMaxWidth()
            .chargeBlurBar(backdrop, tint, shape),
        shape = shape,
        color = if (backdrop != null) Color.Transparent else ChargeTheme.colors.floatingBar,
        shadowElevation = 8.dp,
        tonalElevation = 0.dp,
    ) {
        ShortNavigationBar(
            modifier = Modifier.fillMaxWidth(),
            containerColor = Color.Transparent,
            windowInsets = WindowInsets(0, 0, 0, 0),
        ) {
            Row(modifier = Modifier.fillMaxWidth()) {
                items.forEach { item ->
                    ShortNavigationBarItem(
                        selected = item.selected,
                        onClick = {
                            if (!item.selected) haptics.tick()
                            item.onClick()
                        },
                        icon = {
                            Icon(
                                imageVector = if (item.selected) item.selectedIcon else item.icon,
                                contentDescription = item.label,
                            )
                        },
                        label = {
                            Text(text = item.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

/**
 * 四个主 Tab 统一使用的页面骨架：大标题随滚动折叠，状态信息放进页面内容。
 */
@Composable
fun ChargeTabScaffold(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    titleTrailing: (@Composable RowScope.() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    val colors = ChargeTheme.colors
    val backdrop = rememberChargeBackdrop()
    val barTint = colors.background
    val barColor = if (backdrop != null) Color.Transparent else barTint
    if (LocalUiStyle.current == UiStyle.Miuix) {
        val scrollBehavior = MiuixScrollBehavior()
        MiuixScaffold(
            modifier = modifier.fillMaxSize(),
            containerColor = colors.background,
            contentWindowInsets = WindowInsets.statusBars,
            topBar = {
                Box(modifier = Modifier.chargeBlurBar(backdrop, barTint)) {
                    MiuixLargeTopAppBar(
                        title = title,
                        largeTitle = title,
                        color = barColor,
                        navigationIcon = {
                            if (onBack != null) {
                                ChargeIconButton(
                                    icon = Icons.AutoMirrored.Outlined.ArrowBack,
                                    contentDescription = t("android.common.back"),
                                    onClick = onBack,
                                )
                            }
                        },
                        actions = {
                            titleTrailing?.invoke(this)
                            actions()
                        },
                        scrollBehavior = scrollBehavior,
                    )
                }
            },
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .chargeBackdropSource(backdrop)
                    .nestedScroll(scrollBehavior.nestedScrollConnection),
            ) {
                content(padding)
            }
        }
        return
    }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = colors.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Box(modifier = Modifier.chargeBlurBar(backdrop, barTint)) {
                LargeTopAppBar(
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = title,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            titleTrailing?.invoke(this)
                        }
                    },
                    navigationIcon = {
                        if (onBack != null) {
                            ChargeIconButton(
                                icon = Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = t("android.common.back"),
                                onClick = onBack,
                            )
                        }
                    },
                    actions = actions,
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = barColor,
                        scrolledContainerColor = if (backdrop != null) {
                            Color.Transparent
                        } else {
                            colors.background
                        },
                    ),
                    scrollBehavior = scrollBehavior,
                )
            }
        },
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().chargeBackdropSource(backdrop)) {
            content(padding)
        }
    }
}

/**
 * 二级页统一骨架：
 * - Material 3：LargeFlexibleTopAppBar + exitUntilCollapsedScrollBehavior。
 * - HyperOS：miuix TopAppBar 大标题折叠 + MiuixScrollBehavior + 纵向回弹。
 */
@Composable
fun ChargePageScaffold(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    val colors = ChargeTheme.colors
    val backdrop = rememberChargeBackdrop()
    val barTint = colors.background
    val barColor = if (backdrop != null) Color.Transparent else barTint
    if (LocalUiStyle.current == UiStyle.Miuix) {
        val scrollBehavior = MiuixScrollBehavior()
        MiuixScaffold(
            modifier = modifier.fillMaxSize(),
            containerColor = colors.background,
            contentWindowInsets = WindowInsets.systemBars,
            topBar = {
                Box(modifier = Modifier.chargeBlurBar(backdrop, barTint)) {
                    MiuixLargeTopAppBar(
                        title = title,
                        largeTitle = title,
                        subtitle = subtitle.orEmpty(),
                        color = barColor,
                        navigationIcon = {
                            ChargeIconButton(
                                icon = Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = t("android.common.back"),
                                onClick = onBack,
                            )
                        },
                        actions = actions,
                        scrollBehavior = scrollBehavior,
                    )
                }
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .chargeBackdropSource(backdrop)
                    .nestedScroll(scrollBehavior.nestedScrollConnection),
            ) {
                content(innerPadding)
            }
        }
        return
    }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = colors.background,
        contentWindowInsets = WindowInsets.navigationBars,
        topBar = {
            Box(modifier = Modifier.chargeBlurBar(backdrop, barTint)) {
                LargeFlexibleTopAppBar(
                    title = {
                        Text(
                            text = title,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    subtitle = subtitle?.takeIf { it.isNotBlank() }?.let { sub ->
                        {
                            Text(
                                text = sub,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    },
                    navigationIcon = {
                        ChargeIconButton(
                            icon = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = t("android.common.back"),
                            onClick = onBack,
                        )
                    },
                    actions = actions,
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = barColor,
                        scrolledContainerColor = if (backdrop != null) {
                            Color.Transparent
                        } else {
                            colors.background
                        },
                    ),
                    scrollBehavior = scrollBehavior,
                )
            }
        },
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().chargeBackdropSource(backdrop)) {
            content(padding)
        }
    }
}

/** 带标准纵向滚动与页面边距的二级页面容器。 */
@Composable
fun ChargeScrollSubpage(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    ChargePageScaffold(
        title = title,
        onBack = onBack,
        modifier = modifier,
        subtitle = subtitle,
        actions = actions,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .chargeVerticalScroll(rememberScrollState())
                .padding(innerPadding)
                .padding(
                    start = ChargeTheme.dimens.pageHorizontal,
                    end = ChargeTheme.dimens.pageHorizontal,
                    top = ChargeTheme.dimens.pageContentTop,
                    bottom = 28.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(ChargeTheme.dimens.sectionGap),
            content = content,
        )
    }
}

@Composable
fun ChargePage(
    modifier: Modifier = Modifier,
    includeStatusSpacer: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = ChargeTheme.dimens.pageHorizontal)
            .padding(bottom = ChargeTheme.dimens.sectionGap),
        verticalArrangement = Arrangement.spacedBy(ChargeTheme.dimens.sectionGap),
    ) {
        if (includeStatusSpacer) {
            Spacer(modifier = Modifier.windowInsetsTopHeight(WindowInsets.statusBars))
        }
        Spacer(modifier = Modifier.height(0.dp))
        content()
    }
}

/** HyperOS 纵向回弹加在实际滚动容器上，并关掉系统默认回弹以免叠两层。 */
@Composable
fun Modifier.chargeVerticalScroll(state: ScrollState): Modifier = if (LocalUiStyle.current == UiStyle.Miuix) {
    overScrollVertical().verticalScroll(state = state, overscrollEffect = null)
} else {
    verticalScroll(state)
}

@Composable
fun Modifier.chargeLazyOverscroll(): Modifier = if (LocalUiStyle.current == UiStyle.Miuix) overScrollVertical() else this

@Composable
fun chargeLazyOverscrollEffect(): OverscrollEffect? = if (LocalUiStyle.current == UiStyle.Miuix) {
    null
} else {
    rememberOverscrollEffect()
}
