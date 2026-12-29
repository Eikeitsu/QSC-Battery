package com.qsc.battery.ui.design.charge

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.qsc.battery.data.i18n.t
import com.qsc.battery.ui.theme.LocalUiStyle
import com.qsc.battery.ui.theme.UiStyle
import top.yukonga.miuix.kmp.basic.TextField as MiuixTextField

data class ChargeChip(
    val id: String,
    val label: String,
    val editable: Boolean = false,
)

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
    val keyboard = KeyboardOptions(
        keyboardType = if (numeric) KeyboardType.Number else KeyboardType.Text,
    )
    if (LocalUiStyle.current == UiStyle.Miuix) {
        MiuixTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = modifier.fillMaxWidth(),
            label = label.orEmpty(),
            useLabelAsPlaceholder = true,
            singleLine = singleLine,
            minLines = minLines,
            keyboardOptions = keyboard,
            trailingIcon = if (!suffix.isNullOrBlank()) {
                {
                    Text(
                        text = suffix,
                        style = ChargeTheme.typography.label,
                        color = ChargeTheme.colors.muted,
                        modifier = Modifier.padding(end = 12.dp),
                    )
                }
            } else {
                null
            },
        )
        return
    }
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
        keyboardOptions = keyboard,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = ChargeTheme.colors.accent,
            unfocusedBorderColor = ChargeTheme.colors.outline,
            cursorColor = ChargeTheme.colors.accent,
            focusedTextColor = ChargeTheme.colors.ink,
            unfocusedTextColor = ChargeTheme.colors.ink,
            focusedLabelColor = ChargeTheme.colors.accent,
            unfocusedLabelColor = ChargeTheme.colors.muted,
        ),
    )
}

/**
 * 选项芯片组：
 * - 默认（[scrollable] = false）使用 [FlowRow] 自动折行，避免卡片内芯片被右侧腰斩。
 * - 传 [scrollable] = true 时作为单行横向滚动筛选条（如日志级别过滤）。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChargeChipGroup(
    chips: List<ChargeChip>,
    selectedId: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    multiSelect: Boolean = false,
    selectedIds: Set<String> = emptySet(),
    edgePadding: Dp = 0.dp,
    scrollable: Boolean = false,
    onToggle: ((String) -> Unit)? = null,
) {
    if (scrollable) {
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
                        editable = chip.editable,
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
        return
    }
    FlowRow(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = edgePadding),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(if (LocalUiStyle.current == UiStyle.Material) 8.dp else 4.dp),
    ) {
        chips.forEach { chip ->
            key(chip.id) {
                val selected = if (multiSelect) chip.id in selectedIds else chip.id == selectedId
                ChargeChipPill(
                    label = t(chip.label),
                    selected = selected,
                    editable = chip.editable,
                    onClick = {
                        if (multiSelect) onToggle?.invoke(chip.id) else onSelect(chip.id)
                    },
                )
            }
        }
    }
}

@Composable
private fun ChargeChipPill(
    label: String,
    selected: Boolean,
    editable: Boolean,
    onClick: () -> Unit,
) {
    val haptics = rememberChargeHaptics()
    FilterChip(
        selected = selected,
        onClick = {
            haptics.tick()
            onClick()
        },
        label = { Text(text = label) },
        leadingIcon = when {
            editable -> {
                {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(FilterChipDefaults.IconSize),
                    )
                }
            }

            selected -> {
                {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        modifier = Modifier.size(FilterChipDefaults.IconSize),
                    )
                }
            }

            else -> null
        },
    )
}

@Composable
fun ChargeChoiceRow(
    title: String,
    chips: List<ChargeChip>,
    selectedId: String?,
    onSelect: (String) -> Unit,
    summary: String? = null,
    customLabel: String = "android.common.custom",
    customValue: String? = null,
    modified: Boolean = false,
    onReset: (() -> Unit)? = null,
    onCustom: (() -> Unit)? = null,
) {
    Column(
        modifier = Modifier
            .chargeSectionItem()
            .padding(top = 10.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 32.dp)
                .padding(start = 16.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                ChargeModifiedTitle(title = title, modified = modified)
                if (!summary.isNullOrBlank()) {
                    Text(
                        text = summary,
                        style = ChargeTheme.typography.caption,
                        color = ChargeTheme.colors.muted,
                        modifier = Modifier.padding(end = 8.dp),
                    )
                }
            }
            if (modified && onReset != null) {
                ChargeResetIconButton(onReset)
            }
        }
        val isCustom = onCustom != null && chips.none { it.id == selectedId }
        val all = if (onCustom != null) {
            // 自定义值直接显示在芯片上，否则选了预设之外的数值就看不出当前是多少
            val shown = if (isCustom && !customValue.isNullOrBlank()) {
                ChargeChip("__custom__", customValue, editable = true)
            } else {
                ChargeChip("__custom__", customLabel)
            }
            chips + shown
        } else {
            chips
        }
        ChargeChipGroup(
            chips = all,
            edgePadding = 16.dp,
            scrollable = false,
            selectedId = if (isCustom) "__custom__" else selectedId,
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
    if (LocalUiStyle.current == UiStyle.Miuix) {
        MiuixTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = modifier.fillMaxWidth(),
            label = placeholder,
            useLabelAsPlaceholder = true,
            singleLine = true,
            leadingIcon = {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = null,
                    tint = ChargeTheme.colors.muted,
                    modifier = Modifier
                        .padding(start = 14.dp, end = 6.dp)
                        .size(20.dp),
                )
            },
            trailingIcon = if (query.isNotEmpty()) {
                {
                    IconButton(onClick = { onQueryChange("") }, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = t("android.common.clear"),
                            tint = ChargeTheme.colors.muted,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            } else {
                null
            },
        )
        return
    }
    var focused by remember { mutableStateOf(false) }
    val ring by animateColorAsState(
        targetValue = ChargeTheme.colors.accent.copy(alpha = if (focused) 0.6f else 0f),
        animationSpec = tween(200),
        label = "searchRing",
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(CircleShape)
            .background(ChargeTheme.colors.surface)
            .border(1.5.dp, ring, CircleShape)
            .padding(start = 16.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = Icons.Outlined.Search,
            contentDescription = null,
            tint = ChargeTheme.colors.muted,
            modifier = Modifier.size(20.dp),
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
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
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
            IconButton(onClick = { onQueryChange("") }) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = t("android.common.clear"),
                    tint = ChargeTheme.colors.muted,
                )
            }
        }
    }
}
