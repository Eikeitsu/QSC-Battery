@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
)

package com.qsc.battery.ui.design.charge

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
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
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.theme.MiuixTheme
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
 * 根导航外壳：同时支持常规贴底（Docked）与悬浮胶囊（Floating）两种底栏，
 * 并在 Material 3 与 HyperOS 风格下自动切换对应的底栏实现与内容底部安全留白。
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
    val floating = showBottomBar && barStyle == BottomBarStyle.Floating
    val docked = showBottomBar && barStyle == BottomBarStyle.Docked
    val navBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val contentBottomPadding = when {
        floating && uiStyle == UiStyle.Miuix -> 100.dp + navBottomInset
        floating -> 94.dp + navBottomInset
        docked -> 20.dp
        else -> 24.dp + navBottomInset
    }

    val backdrop = rememberChargeBackdrop()
    val barTint = if (uiStyle == UiStyle.Material) {
        MaterialTheme.colorScheme.surfaceContainer
    } else {
        ChargeTheme.colors.background
    }

    CompositionLocalProvider(LocalBottomBarPadding provides contentBottomPadding) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(barTint),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .chargeBackdropSource(backdrop),
                ) {
                    content()
                    snackbarHostState?.let {
                        SnackbarHost(
                            hostState = it,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(horizontal = 16.dp)
                                .padding(bottom = if (floating) 84.dp else 16.dp)
                                .then(
                                    if (docked) Modifier else Modifier.windowInsetsPadding(WindowInsets.navigationBars),
                                ),
                        )
                    }
                }
                if (docked && navItems.isNotEmpty()) {
                    Box(modifier = Modifier.chargeBlurBar(backdrop, barTint)) {
                        ChargeDockedBottomBar(
                            items = navItems,
                            uiStyle = uiStyle,
                            translucent = backdrop != null,
                        )
                    }
                }
            }
            if (floating && navItems.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth(),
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
            color = if (translucent) Color.Transparent else MiuixTheme.colorScheme.surface,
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
    ShortNavigationBar(
        containerColor = if (translucent) Color.Transparent else MaterialTheme.colorScheme.surfaceContainer,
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
    val translucent = backdrop != null
    if (uiStyle == UiStyle.Miuix) {
        Box(
            modifier = Modifier.chargeBlurBar(
                backdrop = backdrop,
                tint = tint,
                shape = RoundedCornerShape(50),
            ),
        ) {
            FloatingNavigationBar(
                color = if (translucent) Color.Transparent else MiuixTheme.colorScheme.surfaceContainer,
                showDivider = !translucent,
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
        }
        return
    }
    val floatingShape = RoundedCornerShape(28.dp)
    Card(
        modifier = Modifier
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .fillMaxWidth()
            .chargeBlurBar(backdrop, tint, floatingShape),
        shape = floatingShape,
        colors = CardDefaults.cardColors(
            containerColor = if (translucent) Color.Transparent else MaterialTheme.colorScheme.surface,
        ),
    ) {
        ShortNavigationBar(
            windowInsets = WindowInsets(0, 0, 0, 0),
            containerColor = Color.Transparent,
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
}

/**
 * 四个主 Tab（以及不折叠顶栏的控制台页）统一使用的页面骨架：
 * 保持一致的 64dp 顶栏高度与标题基线，彻底消除切换 Tab 时的顶栏跳高。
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
    val barTint = if (LocalUiStyle.current == UiStyle.Material) {
        MaterialTheme.colorScheme.surfaceContainer
    } else {
        colors.background
    }
    val barColor = if (backdrop != null) Color.Transparent else barTint
    if (LocalUiStyle.current == UiStyle.Miuix) {
        MiuixScaffold(
            modifier = modifier.fillMaxSize(),
            containerColor = colors.background,
            contentWindowInsets = WindowInsets.statusBars,
            topBar = {
                Box(modifier = Modifier.chargeBlurBar(backdrop, barTint)) {
                    SmallTopAppBar(
                        title = title,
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
                    )
                }
            },
        ) { padding ->
            Box(modifier = Modifier.fillMaxSize().chargeBackdropSource(backdrop)) {
                content(padding)
            }
        }
        return
    }

    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Box(modifier = Modifier.chargeBlurBar(backdrop, barTint)) {
                TopAppBar(
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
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
                            MaterialTheme.colorScheme.surfaceContainerHigh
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
    val barTint = if (LocalUiStyle.current == UiStyle.Material) {
        MaterialTheme.colorScheme.surfaceContainer
    } else {
        colors.background
    }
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
                    .nestedScroll(scrollBehavior.nestedScrollConnection)
                    .overScrollVertical(),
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
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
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
                            MaterialTheme.colorScheme.surfaceContainerHigh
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
                .verticalScroll(rememberScrollState())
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
