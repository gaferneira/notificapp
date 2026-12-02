package dev.gaferneira.notificapp.features.ruleeditor.ui.components

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.component.NotificappCard
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.domain.model.MAX_FLASH_COUNT
import dev.gaferneira.notificapp.domain.model.MAX_FLASH_DURATION_MS
import dev.gaferneira.notificapp.domain.model.MIN_FLASH_COUNT
import dev.gaferneira.notificapp.domain.model.MIN_FLASH_DURATION_MS
import dev.gaferneira.notificapp.domain.model.RuleAction
import dev.gaferneira.notificapp.domain.model.getFlashCount
import dev.gaferneira.notificapp.domain.model.getFlashDurationMs

/**
 * Composable for configuring the flash alert action: number of flashes and the duration of each
 * flash phase. Both ranges are clamped by [RuleAction.getFlashCount]/[RuleAction.getFlashDurationMs]
 * as a photosensitivity safety bound, not just here.
 *
 * @param flashCount Currently configured number of flashes
 * @param flashDurationMs Currently configured duration of each flash phase, in milliseconds
 * @param cooldownSeconds Currently configured rule-safety cooldown, in seconds (`0` = disabled)
 * @param onFlashCountChange Callback when the flash count changes
 * @param onFlashDurationChange Callback when the flash duration changes
 * @param onCooldownSecondsChange Callback when the cooldown changes
 * @param modifier Modifier for the component
 */
@Composable
fun FlashOptionsSelector(
    flashCount: Int,
    flashDurationMs: Long,
    cooldownSeconds: Int,
    onFlashCountChange: (Int) -> Unit,
    onFlashDurationChange: (Long) -> Unit,
    onCooldownSecondsChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = NotificappTheme.tokens
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(tokens.spacing.md)) {
        NotificappCard {
            Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.md)) {
                Text(
                    text = stringResource(R.string.flash_options_title),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = tokens.colors.textPrimary,
                )
                FlashCountSlider(flashCount = flashCount, onFlashCountChange = onFlashCountChange)
                FlashDurationSlider(flashDurationMs = flashDurationMs, onFlashDurationChange = onFlashDurationChange)
            }
        }

        AdvancedSettingsSection {
            CooldownSecondsSelector(
                selectedSeconds = cooldownSeconds,
                onSecondsChange = onCooldownSecondsChange,
            )
        }
    }
}

@Composable
private fun FlashCountSlider(
    flashCount: Int,
    onFlashCountChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.flash_count_label, flashCount),
            style = MaterialTheme.typography.bodyMedium,
            color = NotificappTheme.tokens.colors.textPrimary,
        )
        Slider(
            value = flashCount.toFloat(),
            onValueChange = { onFlashCountChange(it.toInt()) },
            valueRange = MIN_FLASH_COUNT.toFloat()..MAX_FLASH_COUNT.toFloat(),
            steps = MAX_FLASH_COUNT - MIN_FLASH_COUNT - 1,
            colors = SliderDefaults.colors(
                thumbColor = NotificappTheme.tokens.colorScheme.primary,
                activeTrackColor = NotificappTheme.tokens.colorScheme.primary,
            ),
        )
    }
}

@Composable
private fun FlashDurationSlider(
    flashDurationMs: Long,
    onFlashDurationChange: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.flash_speed_label, flashDurationMs.toInt()),
            style = MaterialTheme.typography.bodyMedium,
            color = NotificappTheme.tokens.colors.textPrimary,
        )
        Slider(
            value = flashDurationMs.toFloat(),
            onValueChange = { onFlashDurationChange(it.toLong()) },
            valueRange = MIN_FLASH_DURATION_MS.toFloat()..MAX_FLASH_DURATION_MS.toFloat(),
            colors = SliderDefaults.colors(
                thumbColor = NotificappTheme.tokens.colorScheme.primary,
                activeTrackColor = NotificappTheme.tokens.colorScheme.primary,
            ),
        )
    }
}

@Composable
private fun FlashOptionsSelectorPreviewContent() {
    NotificappTheme {
        FlashOptionsSelector(
            flashCount = 3,
            flashDurationMs = 300L,
            cooldownSeconds = 0,
            onFlashCountChange = {},
            onFlashDurationChange = {},
            onCooldownSecondsChange = {},
            modifier = Modifier.padding(NotificappTheme.tokens.spacing.lg),
        )
    }
}

@Preview(showBackground = true, name = "Flash options")
@Composable
private fun FlashOptionsSelectorPreview() = FlashOptionsSelectorPreviewContent()

@Preview(showBackground = true, name = "Flash options - Dark", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun FlashOptionsSelectorPreviewDark() = FlashOptionsSelectorPreviewContent()
