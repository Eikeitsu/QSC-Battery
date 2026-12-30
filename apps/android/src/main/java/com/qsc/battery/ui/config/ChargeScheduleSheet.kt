package com.qsc.battery.ui.config

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.qsc.battery.data.i18n.t
import com.qsc.battery.ui.design.charge.ChargeBottomSheet
import com.qsc.battery.ui.design.charge.ChargePrimaryButton
import com.qsc.battery.ui.design.charge.ChargeSecondaryButton
import com.qsc.battery.ui.design.charge.ChargeTextAction
import com.qsc.battery.ui.design.charge.ChargeTextField
import com.qsc.battery.ui.design.charge.ChargeTheme
import com.qsc.battery.ui.design.charge.chargeCaptionTextStyle

private val RANGE_RE = Regex("""^(\d{1,2}):(\d{2})\s*-\s*(\d{1,2}):(\d{2})$""")

internal fun normalizeScheduleRange(raw: String): String? {
    val m = RANGE_RE.matchEntire(raw.trim()) ?: return null
    val sh = m.groupValues[1].toIntOrNull() ?: return null
    val sm = m.groupValues[2].toIntOrNull() ?: return null
    val eh = m.groupValues[3].toIntOrNull() ?: return null
    val em = m.groupValues[4].toIntOrNull() ?: return null
    if (sh !in 0..23 || eh !in 0..23 || sm !in 0..59 || em !in 0..59) return null
    return "%02d:%02d-%02d:%02d".format(sh, sm, eh, em)
}

@Composable
internal fun ChargeScheduleSheet(
    title: String,
    ranges: List<String>,
    hint: String? = null,
    defaultRange: String = "23:00-07:00",
    onDismiss: () -> Unit,
    onSave: (List<String>) -> Unit,
    show: Boolean = true,
) {
    var draft by remember(ranges) { mutableStateOf(ranges) }
    var editing by remember { mutableStateOf<Int?>(null) }
    var startText by remember { mutableStateOf("23:00") }
    var endText by remember { mutableStateOf("07:00") }
    var error by remember { mutableStateOf<String?>(null) }
    val resolvedHint = hint ?: t("android.config.schedule.hint")
    val invalidFormat = t("android.config.schedule.invalid")

    fun openAdd() {
        editing = -1
        val parts = defaultRange.split("-", limit = 2)
        startText = parts.getOrNull(0) ?: "23:00"
        endText = parts.getOrNull(1) ?: "07:00"
        error = null
    }

    fun openEdit(i: Int) {
        editing = i
        val parsed = normalizeScheduleRange(draft[i]) ?: defaultRange
        val parts = parsed.split("-", limit = 2)
        startText = parts.getOrNull(0) ?: "23:00"
        endText = parts.getOrNull(1) ?: "07:00"
        error = null
    }

    fun confirmRange() {
        val normalized = normalizeScheduleRange("$startText-$endText")
        if (normalized == null) {
            error = invalidFormat
            return
        }
        val idx = editing ?: return
        draft = draft.toMutableList().also { list ->
            if (idx < 0) list.add(normalized) else list[idx] = normalized
        }
        editing = null
        error = null
    }

    ChargeBottomSheet(
        title = title,
        show = show,
        onDismissRequest = onDismiss,
    ) {
        Text(text = resolvedHint, style = chargeCaptionTextStyle(), color = ChargeTheme.colors.muted)

        if (draft.isEmpty()) {
            Text(
                text = t("android.config.schedule.empty"),
                style = chargeCaptionTextStyle(),
                color = ChargeTheme.colors.muted,
            )
        }
        draft.forEachIndexed { i, item ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ChargeSecondaryButton(
                    text = item,
                    equalHeight = true,
                    modifier = Modifier.weight(1f),
                    onClick = { openEdit(i) },
                )
                ChargeTextAction(
                    text = t("android.config.schedule.delete"),
                    onClick = { draft = draft.filterIndexed { idx, _ -> idx != i } },
                )
            }
        }

        if (editing != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ChargeTextField(
                    value = startText,
                    onValueChange = { startText = it },
                    label = t("android.config.schedule.start"),
                    modifier = Modifier.weight(1f),
                )
                ChargeTextField(
                    value = endText,
                    onValueChange = { endText = it },
                    label = t("android.config.schedule.end"),
                    modifier = Modifier.weight(1f),
                )
            }
            if (error != null) {
                Text(text = error!!, style = chargeCaptionTextStyle(), color = ChargeTheme.colors.danger)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ChargeSecondaryButton(
                    text = t("android.common.cancel"),
                    equalHeight = true,
                    modifier = Modifier.weight(1f),
                    onClick = { editing = null },
                )
                ChargePrimaryButton(
                    text = t(
                        if (editing!! < 0) {
                            "android.config.schedule.add"
                        } else {
                            "android.common.update"
                        },
                    ),
                    modifier = Modifier.weight(1f),
                    onClick = { confirmRange() },
                )
            }
        } else {
            ChargeSecondaryButton(
                text = t("android.config.schedule.add_range"),
                equalHeight = true,
                modifier = Modifier.fillMaxWidth(),
                onClick = { openAdd() },
            )
        }

        Spacer(modifier = Modifier.height(4.dp))
        ChargePrimaryButton(
            text = t("android.common.save"),
            onClick = { onSave(draft) },
        )
    }
}
