package com.qsc.battery.ui.design.charge

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.qsc.battery.data.i18n.I18nMessages
import com.qsc.battery.data.i18n.t

data class ChargeChip(
    val id: String,
    val label: String,
)

@Composable
fun ChargeTopBar(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    subtitle: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    // 顶栏节奏：状态栏 → 标题区 → 与正文的明确空隙。
    // 空隙与页面同色，不是分割线；用来建立层级，避免标题贴内容。
    // 透明顶栏：让 ChargeScaffold 左上角氛围渐变连贯穿过标题区，避免白条切断
    Column(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = ChargeTheme.dimens.pageHorizontal)
                .padding(top = ChargeTheme.dimens.topBarTitleTop, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onBack != null) {
                val backInteraction = remember { MutableInteractionSource() }
                val backScale = rememberPressScale(backInteraction, pressedScale = 0.86f)
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = t("android.common.back"),
                    tint = ChargeTheme.colors.ink,
                    modifier = Modifier
                        .size(40.dp)
                        .pressScale(backScale)
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = backInteraction,
                            indication = LocalIndication.current,
                            onClick = onBack,
                        )
                        .padding(8.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = ChargeTheme.typography.title,
                    color = ChargeTheme.colors.ink,
                )
                if (!subtitle.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = subtitle,
                        style = ChargeTheme.typography.caption,
                        color = ChargeTheme.colors.muted,
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = actions,
            )
        }
        Spacer(modifier = Modifier.height(ChargeTheme.dimens.topBarContentGap))
    }
}

@Composable
fun ChargeTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    suffix: String? = null,
    singleLine: Boolean = true,
    numeric: Boolean = false,
    minLines: Int = 1,
) {
    val shape = RoundedCornerShape(ChargeTheme.dimens.radiusMd)
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        singleLine = singleLine,
        minLines = minLines,
        label = label?.let { { Text(it) } },
        suffix = if (!suffix.isNullOrBlank()) {
            { Text(suffix, color = ChargeTheme.colors.muted) }
        } else {
            null
        },
        shape = shape,
        keyboardOptions = KeyboardOptions(
            keyboardType = if (numeric) KeyboardType.Number else KeyboardType.Text,
        ),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = ChargeTheme.colors.accent,
            unfocusedBorderColor = ChargeTheme.colors.stroke,
            cursorColor = ChargeTheme.colors.accent,
            focusedTextColor = ChargeTheme.colors.ink,
            unfocusedTextColor = ChargeTheme.colors.ink,
            focusedContainerColor = ChargeTheme.colors.surface,
            unfocusedContainerColor = ChargeTheme.colors.surface,
            focusedLabelColor = ChargeTheme.colors.accent,
            unfocusedLabelColor = ChargeTheme.colors.muted,
        ),
    )
}

@Composable
fun ChargeChipGroup(
    chips: List<ChargeChip>,
    selectedId: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    multiSelect: Boolean = false,
    selectedIds: Set<String> = emptySet(),
    edgePadding: Dp = 0.dp,
    onToggle: ((String) -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (edgePadding > 0.dp) {
            Spacer(modifier = Modifier.width(edgePadding))
        }
        chips.forEachIndexed { idx, chip ->
            if (idx > 0) {
                Spacer(modifier = Modifier.width(8.dp))
            }
            key(chip.id) {
                val selected = if (multiSelect) chip.id in selectedIds else chip.id == selectedId
                ChargeChipPill(
                    label = t(chip.label),
                    selected = selected,
                    onClick = {
                        if (multiSelect) onToggle?.invoke(chip.id) else onSelect(chip.id)
                    },
                )
            }
        }
        if (edgePadding > 0.dp) {
            Spacer(modifier = Modifier.width(edgePadding))
        }
    }
}

@Composable
private fun ChargeChipPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(999.dp)
    val interaction = remember { MutableInteractionSource() }
    val scale = rememberPressScale(interaction, pressedScale = 0.93f)
    val haptics = rememberChargeHaptics()
    val bg by animateColorAsState(
        targetValue = if (selected) ChargeTheme.colors.accent else ChargeTheme.colors.surfaceStrong.copy(alpha = 0.72f),
        animationSpec = tween(ChargeMotion.DURATION_MEDIUM),
        label = "chipBg",
    )
    val fg by animateColorAsState(
        targetValue = if (selected) ChargeTheme.colors.onAccent else ChargeTheme.colors.ink,
        animationSpec = tween(ChargeMotion.DURATION_MEDIUM),
        label = "chipFg",
    )
    Box(
        modifier = Modifier
            .pressScale(scale)
            .clip(shape)
            .background(bg)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                onClick = {
                    if (!selected) haptics.tick()
                    onClick()
                },
            )
            .padding(horizontal = 14.dp, vertical = 7.dp),
    ) {
        Text(
            text = label,
            style = ChargeTheme.typography.label,
            color = fg,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
        )
    }
}

@Composable
fun ChargeChoiceRow(
    title: String,
    chips: List<ChargeChip>,
    selectedId: String?,
    onSelect: (String) -> Unit,
    summary: String? = null,
    customLabel: String = "android.common.custom",
    modified: Boolean = false,
    onReset: (() -> Unit)? = null,
    onCustom: (() -> Unit)? = null,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            ChargeModifiedTitle(title = title, modified = modified, onReset = onReset)
            if (!summary.isNullOrBlank()) {
                Text(text = summary, style = ChargeTheme.typography.caption, color = ChargeTheme.colors.muted)
            }
        }
        val all = if (onCustom != null) chips + ChargeChip("__custom__", customLabel) else chips
        ChargeChipGroup(
            chips = all,
            edgePadding = 16.dp,
            selectedId = if (chips.any { it.id == selectedId }) {
                selectedId
            } else if (onCustom != null) {
                "__custom__"
            } else {
                selectedId
            },
            onSelect = { id ->
                if (id == "__custom__") onCustom?.invoke() else onSelect(id)
            },
        )
    }
}

@Composable
fun ChargeSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(999.dp)
    val border by animateColorAsState(
        targetValue = if (focused) ChargeTheme.colors.accent else ChargeTheme.colors.stroke,
        animationSpec = tween(200),
        label = "searchBorder",
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(46.dp)
            .clip(shape)
            .background(ChargeTheme.colors.surface)
            .border(width = if (focused) 1.5.dp else 1.dp, color = border, shape = shape)
            .padding(start = 14.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = Icons.Outlined.Search,
            contentDescription = null,
            tint = if (focused) ChargeTheme.colors.accent else ChargeTheme.colors.muted,
            modifier = Modifier.size(19.dp),
        )
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (query.isEmpty()) {
                Text(
                    text = placeholder,
                    style = ChargeTheme.typography.body,
                    color = ChargeTheme.colors.muted,
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = ChargeTheme.typography.body.copy(color = ChargeTheme.colors.ink),
                cursorBrush = SolidColor(ChargeTheme.colors.accent),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { focused = it.isFocused },
            )
        }
        if (query.isNotEmpty()) {
            Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = t("android.common.clear"),
                tint = ChargeTheme.colors.muted,
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .clickable { onQueryChange("") }
                    .padding(6.dp),
            )
        }
    }
}

@Composable
fun ChargeSkeletonBox(
    modifier: Modifier = Modifier,
    height: Dp = 56.dp,
    cornerRadius: Dp? = null,
) {
    val transition = rememberInfiniteTransition(label = "skel")
    val alpha by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.72f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "skelAlpha",
    )
    val radius = cornerRadius ?: ChargeTheme.dimens.radiusMd
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(radius))
            .graphicsLayer { this.alpha = alpha }
            .background(ChargeTheme.colors.surfaceStrong),
    )
}

@Composable
fun ChargeMetricSkeleton() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        repeat(3) {
            ChargeSkeletonBox(modifier = Modifier.weight(1f), height = 76.dp)
        }
    }
}

/** 与首页真实卡片排布一致的骨架屏，避免数据到达时布局剧烈跳动。 */
@Composable
fun ChargeHomeSkeleton() {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(ChargeTheme.dimens.sectionGap),
    ) {
        ChargeSkeletonBox(height = 208.dp, cornerRadius = ChargeTheme.dimens.radiusLg)
        ChargeSkeletonBox(height = 68.dp, cornerRadius = ChargeTheme.dimens.radiusLg)
        ChargeMetricSkeleton()
        ChargeSkeletonBox(height = 116.dp, cornerRadius = ChargeTheme.dimens.radiusLg)
    }
}

/** 与策略页卡片一致的骨架屏。 */
@Composable
fun ChargeConfigSkeleton() {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(ChargeTheme.dimens.sectionGap),
    ) {
        ChargeSkeletonBox(height = 54.dp, cornerRadius = ChargeTheme.dimens.radiusLg)
        ChargeSkeletonBox(height = 220.dp, cornerRadius = ChargeTheme.dimens.radiusLg)
        ChargeSkeletonBox(height = 160.dp, cornerRadius = ChargeTheme.dimens.radiusLg)
    }
}

@Composable
fun ChargeScreen(
    topBar: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = modifier.fillMaxSize()) {
        topBar()
        Column(
            modifier = Modifier
                .weight(1f, fill = true)
                .fillMaxWidth()
                .padding(horizontal = ChargeTheme.dimens.pageHorizontal)
                .padding(
                    top = ChargeTheme.dimens.pageContentTop,
                    bottom = ChargeTheme.dimens.bottomBarContentGap,
                ),
            verticalArrangement = Arrangement.spacedBy(ChargeTheme.dimens.sectionGap),
            content = content,
        )
    }
}

/** Presets aligned with WebUI. Labels are i18n keys (or literal units). */
object ChargePresets {
    val powerStop = listOf(
        ChargeChip("80", "80%"),
        ChargeChip("85", "85%"),
        ChargeChip("90", "90%"),
        ChargeChip("95", "95%"),
        ChargeChip("100", "100%"),
        ChargeChip("110", "android.common.close"),
    )
    val powerStart = listOf(
        ChargeChip("70", "70%"),
        ChargeChip("75", "75%"),
        ChargeChip("80", "80%"),
        ChargeChip("85", "85%"),
        ChargeChip("90", "90%"),
        ChargeChip("95", "95%"),
    )
    val tempStop = listOf(
        ChargeChip("45", "45°C"),
        ChargeChip("50", "50°C"),
        ChargeChip("55", "55°C"),
        ChargeChip("60", "60°C"),
    )
    val tempStart = listOf(
        ChargeChip("35", "35°C"),
        ChargeChip("40", "40°C"),
        ChargeChip("45", "45°C"),
        ChargeChip("50", "50°C"),
    )
    val currentA = listOf(
        ChargeChip("2000000", "2A"),
        ChargeChip("3000000", "3A"),
        ChargeChip("5000000", "5A"),
        ChargeChip("6000000", "6A"),
        ChargeChip("8000000", "8A"),
    )
    val bypassMode = listOf(
        ChargeChip("sim", "android.preset.bypass.sim"),
        ChargeChip("auto", "android.preset.bypass.auto"),
        ChargeChip("oplus", "android.preset.bypass.oplus"),
    )
    val trickleMode = listOf(
        ChargeChip("auto", "android.preset.trickle.auto"),
        ChargeChip("current", "android.preset.trickle.current"),
        ChargeChip("time", "android.preset.trickle.time"),
    )
    val nativeImpl = listOf(
        ChargeChip("rust", "android.preset.daemon.rust"),
        ChargeChip("c", "android.preset.daemon.c"),
        ChargeChip("off", "android.preset.daemon.off"),
    )
    val wireless = listOf(
        ChargeChip("same", "android.preset.wireless.same"),
        ChargeChip("ignore", "android.preset.wireless.ignore"),
    )
    val notifyKinds = listOf(
        ChargeChip("stop", "android.preset.notify.stop"),
        ChargeChip("resume", "android.preset.notify.resume"),
        ChargeChip("fail", "android.preset.notify.fail"),
    )
    val logLevels = listOf(
        ChargeChip("", "android.preset.log.all"),
        ChargeChip("info", "android.preset.log.info"),
        ChargeChip("warn", "android.preset.log.warn"),
        ChargeChip("error", "android.preset.log.error"),
        ChargeChip("debug", "android.preset.log.debug"),
    )
}

fun batteryStatusLabel(
    raw: String,
    powered: Boolean = false,
    stopped: Boolean = false,
    messages: I18nMessages = I18nMessages.Empty,
): String {
    if (stopped) return messages.t("android.charge.status.stopped")
    return when (raw.trim().lowercase()) {
        "charging", "2" ->
            if (powered) {
                messages.t("android.charge.status.charging")
            } else {
                messages.t("android.charge.status.not_charging")
            }

        "full", "5" ->
            if (powered) {
                messages.t("android.charge.status.full")
            } else {
                messages.t("android.charge.status.not_charging")
            }

        "discharging", "3" -> messages.t("android.charge.status.not_charging")

        "not charging", "not_charging", "4" ->
            if (powered) {
                messages.t("android.charge.status.powering")
            } else {
                messages.t("android.charge.status.not_charging")
            }

        "unknown", "1", "" ->
            if (powered) {
                messages.t("android.charge.status.plugged")
            } else {
                messages.t("android.charge.status.unknown")
            }

        else -> when {
            powered -> raw.ifBlank { messages.t("android.charge.status.plugged") }
            else -> messages.t("android.charge.status.not_charging")
        }
    }
}

fun chargeEventTypeLabel(
    type: String,
    messages: I18nMessages = I18nMessages.Empty,
): String = when (type.uppercase()) {
    "PLUG" -> messages.t("android.charge.event.plug")
    "UNPLUG" -> messages.t("android.charge.event.unplug")
    "CHARGE_START" -> messages.t("android.charge.event.charge_start")
    "CHARGE_STOP" -> messages.t("android.charge.event.charge_stop")
    "MAINTAIN" -> messages.t("android.charge.event.maintain")
    "HEALTH" -> messages.t("android.charge.event.health")
    "THERMAL" -> messages.t("android.charge.event.thermal")
    "WARNING" -> messages.t("android.charge.event.warning")
    "CUSTOM" -> messages.t("android.charge.event.custom")
    else -> type
}

/**
 * 是否展示充电动效 / 「充电中」角标。
 * 必须已插电且未停充；未插电时即使 status=2 也不显示充电中。
 */
fun isActivelyCharging(statusRaw: String, powered: Boolean, stopped: Boolean): Boolean {
    if (stopped || !powered) return false
    return when (statusRaw.trim().lowercase()) {
        "3", "discharging" -> false

        "charging", "2" -> true

        "full", "5" -> true

        // MCA 插电常报 Not charging：文案走「供电中」，不要标成「充电中」动效
        "not charging", "not_charging", "4" -> false

        "unknown", "1", "" -> true

        else -> true
    }
}
