package com.qsc.battery.ui.more

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.qsc.battery.ui.design.charge.ChargeTextAction
import com.qsc.battery.ui.design.charge.ChargeTheme
import com.qsc.battery.ui.design.charge.chargeCaptionTextStyle
import com.qsc.battery.ui.theme.LocalUiStyle
import com.qsc.battery.ui.theme.UiStyle
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.CardDefaults as MiuixCardDefaults

internal enum class UpdateNoticeTone { Info, Warn }

@Composable
internal fun UpdateInlineNotice(
    text: String,
    tone: UpdateNoticeTone,
    action: String? = null,
    actionEnabled: Boolean = true,
    onAction: (() -> Unit)? = null,
) {
    val bg = when (tone) {
        UpdateNoticeTone.Info -> ChargeTheme.colors.secondaryContainer
        UpdateNoticeTone.Warn -> ChargeTheme.colors.dangerContainer
    }
    val fg = when (tone) {
        UpdateNoticeTone.Info -> ChargeTheme.colors.onSecondaryContainer
        UpdateNoticeTone.Warn -> ChargeTheme.colors.onDangerContainer
    }
    val hasAction = !action.isNullOrBlank() && onAction != null
    val body: @Composable () -> Unit = {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = 16.dp,
                    end = if (hasAction) 6.dp else 16.dp,
                    top = if (hasAction) 6.dp else 14.dp,
                    bottom = if (hasAction) 6.dp else 14.dp,
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = if (tone == UpdateNoticeTone.Warn) Icons.Outlined.ErrorOutline else Icons.Outlined.Info,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = text,
                style = chargeCaptionTextStyle(),
                color = fg,
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = if (hasAction) 8.dp else 0.dp),
            )
            if (!action.isNullOrBlank() && onAction != null) {
                ChargeTextAction(
                    text = action,
                    enabled = actionEnabled,
                    onClick = onAction,
                )
            }
        }
    }
    if (LocalUiStyle.current == UiStyle.Material) {
        val scheme = MaterialTheme.colorScheme
        val container = if (tone == UpdateNoticeTone.Warn) scheme.errorContainer else scheme.secondaryContainer
        val content = if (tone == UpdateNoticeTone.Warn) scheme.onErrorContainer else scheme.onSecondaryContainer
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = container, contentColor = content),
        ) {
            body()
        }
        return
    }
    MiuixCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = ChargeTheme.dimens.radiusLg,
        insideMargin = PaddingValues(0.dp),
        colors = MiuixCardDefaults.defaultColors(color = bg, contentColor = fg),
    ) {
        body()
    }
}
