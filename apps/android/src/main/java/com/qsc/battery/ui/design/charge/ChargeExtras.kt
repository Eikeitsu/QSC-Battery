@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.qsc.battery.ui.design.charge

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.rememberSearchBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.qsc.battery.data.i18n.t
import com.qsc.battery.ui.theme.LocalUiStyle
import com.qsc.battery.ui.theme.UiStyle
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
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
    TextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        singleLine = singleLine,
        minLines = minLines,
        label = label?.let { { Text(it) } },
        suffix = if (!suffix.isNullOrBlank()) {
            { Text(suffix) }
        } else {
            null
        },
        keyboardOptions = keyboard,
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
    if (LocalUiStyle.current == UiStyle.Miuix) {
        val colors = ChargeTheme.colors
        Box(
            modifier = Modifier
                .heightIn(min = 32.dp)
                .clip(CircleShape)
                .background(if (selected) colors.accent else colors.surfaceHigh)
                .clickable {
                    haptics.tick()
                    onClick()
                }
                .padding(horizontal = 14.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = ChargeTheme.typography.label,
                color = if (selected) colors.onAccent else colors.ink,
                maxLines = 1,
            )
        }
        return
    }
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
    val haptics = rememberChargeHaptics()
    val customText = t(customLabel)
    val isCustom = onCustom != null && chips.none { it.id == selectedId }
    val optionIds = chips.map { it.id } + if (onCustom != null) listOf("__custom__") else emptyList()
    val optionLabels = chips.map { t(it.label) } + if (onCustom != null) {
        listOf(if (isCustom && !customValue.isNullOrBlank()) customValue else customText)
    } else {
        emptyList()
    }
    val currentValue = when {
        isCustom && !customValue.isNullOrBlank() -> customValue
        isCustom -> customText
        else -> chips.firstOrNull { it.id == selectedId }?.let { t(it.label) }.orEmpty()
    }
    val selectedIndex = when {
        isCustom -> optionIds.lastIndex.coerceAtLeast(0)
        else -> optionIds.indexOf(selectedId).coerceAtLeast(0)
    }
    val selectIndex: (Int) -> Unit = { index ->
        val id = optionIds.getOrNull(index)
        when {
            id == null -> Unit
            id == "__custom__" -> onCustom?.invoke()
            id != selectedId -> onSelect(id)
        }
    }
    val useDropdown = LocalUiStyle.current == UiStyle.Miuix && optionIds.size <= 6
    if (useDropdown) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OverlayDropdownPreference(
                items = optionLabels,
                selectedIndex = selectedIndex,
                title = if (modified) "$title •" else title,
                summary = summary,
                modifier = Modifier.weight(1f),
                maxHeight = 420.dp,
                renderInRootScaffold = false,
                onSelectedIndexChange = { index ->
                    if (index != selectedIndex || optionIds.getOrNull(index) == "__custom__") {
                        haptics.tick()
                    }
                    selectIndex(index)
                },
            )
            if (modified && onReset != null) {
                ChargeResetIconButton(onReset)
            }
        }
        return
    }

    var open by remember { mutableStateOf(false) }
    ChargeListRow(
        title = title,
        summary = summary,
        value = currentValue,
        modified = modified,
        onReset = onReset,
        showChevron = true,
        onClick = { open = true },
    )
    ChargeBottomSheet(show = open, onDismissRequest = { open = false }, title = title) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .chargeVerticalScroll(rememberScrollState())
                .selectableGroup(),
        ) {
            ChargeSection {
                chips.forEach { chip ->
                    ChargeRadioRow(
                        title = t(chip.label),
                        selected = !isCustom && chip.id == selectedId,
                        onClick = {
                            open = false
                            if (chip.id != selectedId) onSelect(chip.id)
                        },
                    )
                }
                if (onCustom != null) {
                    ChargeRadioRow(
                        title = if (isCustom && !customValue.isNullOrBlank()) {
                            "$customText · $customValue"
                        } else {
                            customText
                        },
                        selected = isCustom,
                        onClick = {
                            open = false
                            onCustom()
                        },
                    )
                }
            }
        }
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
    val searchBarState = rememberSearchBarState()
    val textFieldState = rememberTextFieldState(initialText = query)
    val latestQuery by rememberUpdatedState(query)
    val latestOnQueryChange by rememberUpdatedState(onQueryChange)
    LaunchedEffect(textFieldState) {
        snapshotFlow { textFieldState.text.toString() }.collect { text ->
            if (text != latestQuery) latestOnQueryChange(text)
        }
    }
    LaunchedEffect(query) {
        if (textFieldState.text.toString() != query) {
            textFieldState.setTextAndPlaceCursorAtEnd(query)
        }
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = SearchBarDefaults.inputFieldShape,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        SearchBarDefaults.InputField(
            textFieldState = textFieldState,
            searchBarState = searchBarState,
            onSearch = {},
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(text = placeholder) },
            leadingIcon = {
                Icon(imageVector = Icons.Outlined.Search, contentDescription = null)
            },
            trailingIcon = if (query.isNotEmpty()) {
                {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = t("android.common.clear"),
                        )
                    }
                }
            } else {
                null
            },
        )
    }
}
