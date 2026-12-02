package dev.gaferneira.notificapp.features.ruleeditor.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme

/** Bold label of a settings group inside an editor sheet (e.g. "Alarm options"). */
@Composable
internal fun SettingLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = NotificappTheme.tokens.colors.textPrimary,
        modifier = modifier,
    )
}

/** Small tinted pill echoing the value a custom slider currently has. */
@Composable
internal fun ValueBadge(text: String, modifier: Modifier = Modifier) {
    val tokens = NotificappTheme.tokens
    Box(
        modifier = modifier
            .background(tokens.colorScheme.primaryContainer, RoundedCornerShape(tokens.radius.control))
            .padding(horizontal = tokens.spacing.md, vertical = tokens.spacing.xs),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = tokens.colorScheme.onPrimaryContainer,
        )
    }
}

/**
 * Custom-value entry shared by the duration selectors: a [hint] with the current value badge, then
 * a slider from [min] to [max] bracketed by their [minLabel] / [maxLabel].
 */
@Composable
internal fun CustomValueSlider(
    hint: String,
    valueLabel: String,
    value: Int,
    range: IntRange,
    minLabel: String,
    maxLabel: String,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = NotificappTheme.tokens
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(tokens.spacing.xs)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = hint,
                style = MaterialTheme.typography.bodySmall,
                color = tokens.colors.textSecondary,
                modifier = Modifier.weight(1f),
            )
            ValueBadge(text = valueLabel)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text = minLabel, style = MaterialTheme.typography.bodySmall, color = tokens.colors.textSecondary)
            Slider(
                value = value.toFloat(),
                onValueChange = { onValueChange(it.toInt()) },
                valueRange = range.first.toFloat()..range.last.toFloat(),
                modifier = Modifier.weight(1f),
                colors = SliderDefaults.colors(
                    thumbColor = tokens.colorScheme.primary,
                    activeTrackColor = tokens.colorScheme.primary,
                ),
            )
            Text(text = maxLabel, style = MaterialTheme.typography.bodySmall, color = tokens.colors.textSecondary)
        }
    }
}
