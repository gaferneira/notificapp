package dev.gaferneira.notificapp.features.alarm.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import coil.compose.SubcomposeAsyncImage
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.core.ui.utils.toBrush
import dev.gaferneira.notificapp.domain.model.AlarmBackgroundPreset
import dev.gaferneira.notificapp.domain.model.AlarmBackgroundType

/** Display content for the full-screen alarm, mirrored from the triggering notification. */
internal data class AlarmUi(val title: String, val text: String, val appName: String)

/** Snooze button state for the full-screen alarm, mirrored from the ringing alarm request. */
internal data class AlarmSnoozeUi(
    val enabled: Boolean,
    val durationMinutes: Int,
    val count: Int,
    val maxCount: Int,
) {
    val isAvailable: Boolean get() = enabled && count < maxCount
}

/** Full-screen background source, mirrored from the ringing alarm request. */
internal data class AlarmBackgroundUi(
    val type: AlarmBackgroundType,
    val presetId: String?,
    val imageUri: String?,
    val imageIsDark: Boolean,
)

/** Ring-content bundle for [AlarmScreenContent], grouped to stay under detekt's `LongParameterList`. */
internal data class AlarmCallUi(
    val content: AlarmUi,
    val snooze: AlarmSnoozeUi,
    val background: AlarmBackgroundUi,
)

internal const val ALARM_DISMISS_TAG = "alarm_dismiss"
internal const val ALARM_SNOOZE_TAG = "alarm_snooze"

/**
 * Wiring for the full-screen alarm: when the alarm stops from anywhere (notification action, or a
 * superseding ring), [onRingStopped] fires so the screen never lingers over a dead alarm.
 */
@Composable
internal fun AlarmScreen(
    ui: AlarmCallUi,
    isRinging: Boolean,
    onRingStopped: () -> Unit,
    onDismiss: () -> Unit,
    onSnooze: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LaunchedEffect(isRinging) {
        if (!isRinging) onRingStopped()
    }
    AlarmScreenContent(ui = ui, onDismiss = onDismiss, onSnooze = onSnooze, modifier = modifier)
}

@Composable
internal fun AlarmScreenContent(
    ui: AlarmCallUi,
    onDismiss: () -> Unit,
    onSnooze: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = NotificappTheme.tokens
    val content = ui.content
    val snooze = ui.snooze
    val background = ui.background
    // Failed image loads (revoked permission, deleted file) fall back to the same theme background
    // as AlarmBackgroundType.NONE, so the alarm stays legible and dismissible/snoozable regardless.
    var imageLoadFailed by remember(background.imageUri) { mutableStateOf(false) }
    val useThemeBackground = background.type == AlarmBackgroundType.NONE ||
        (background.type == AlarmBackgroundType.IMAGE && (background.imageUri == null || imageLoadFailed))

    val contentColors = rememberAlarmContentColors(background, imageLoadFailed)

    Surface(
        modifier = modifier.fillMaxSize(),
        color = if (useThemeBackground) tokens.colors.canvas else Color.Transparent,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            AlarmCallBackgroundLayer(background = background, imageLoadFailed = imageLoadFailed, onImageError = { imageLoadFailed = true })

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .padding(horizontal = tokens.spacing.xxl, vertical = tokens.spacing.xl),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                // Scrolls so large font sizes never push the actions off screen.
                AlarmCallContent(
                    ui = content,
                    titleColor = contentColors.title,
                    secondaryTextColor = contentColors.secondary,
                    modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                )
                Spacer(Modifier.size(tokens.spacing.xl))
                AlarmCallActions(snooze = snooze, contentColor = contentColors.title, onDismiss = onDismiss, onSnooze = onSnooze)
            }
        }
    }
}

/** Background-layer visuals for [AlarmScreenContent], split out to keep it under detekt's `LongMethod`/`CyclomaticComplexMethod` thresholds. */
@Composable
private fun AlarmCallBackgroundLayer(
    background: AlarmBackgroundUi,
    imageLoadFailed: Boolean,
    onImageError: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (background.type == AlarmBackgroundType.PRESET) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(AlarmBackgroundPreset.fromId(background.presetId).toBrush()),
        )
    } else if (background.type == AlarmBackgroundType.IMAGE && background.imageUri != null && !imageLoadFailed) {
        SubcomposeAsyncImage(
            model = background.imageUri,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            onError = { onImageError() },
            modifier = modifier.fillMaxSize(),
        )
        // Scrim for text contrast over an arbitrary user-picked image.
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = SCRIM_ALPHA)),
        )
    }
}

/** Title/secondary text colors resolved for [AlarmCallContent], grouped to stay under detekt's `LongParameterList`. */
private data class AlarmContentColors(val title: Color, val secondary: Color)

/**
 * Resolves the title/secondary text colors for the ringing alarm's content, based on whether the
 * rendered background reads as visually dark (see [AlarmBackgroundPreset.isDark] KDoc for why: a
 * dark preset like MIDNIGHT would otherwise get dark text from a light system theme).
 * `null` ("no opinion") falls back to following the system theme via the design-system text colors.
 */
@Composable
private fun rememberAlarmContentColors(background: AlarmBackgroundUi, imageLoadFailed: Boolean): AlarmContentColors {
    val colors = NotificappTheme.tokens.colors
    val contentIsDark: Boolean? = when {
        background.type == AlarmBackgroundType.PRESET -> AlarmBackgroundPreset.fromId(background.presetId).isDark
        background.type == AlarmBackgroundType.IMAGE && background.imageUri != null && !imageLoadFailed ->
            background.imageIsDark
        else -> null
    }
    return when (contentIsDark) {
        true -> AlarmContentColors(title = Color.White, secondary = Color.White.copy(alpha = SECONDARY_ALPHA))
        false -> AlarmContentColors(title = Color.Black, secondary = Color.Black.copy(alpha = SECONDARY_ALPHA))
        null -> AlarmContentColors(title = colors.textPrimary, secondary = colors.textSecondary)
    }
}

private const val SCRIM_ALPHA = 0.35f
private const val SECONDARY_ALPHA = 0.75f

@Composable
private fun AlarmCallContent(
    ui: AlarmUi,
    titleColor: Color,
    secondaryTextColor: Color,
    modifier: Modifier = Modifier,
) {
    val tokens = NotificappTheme.tokens
    Column(
        modifier = modifier.fillMaxWidth().padding(top = tokens.spacing.xxl),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = Icons.Default.Alarm,
            contentDescription = null,
            tint = tokens.colors.accent,
            modifier = Modifier.size(tokens.sizes.actionButton),
        )
        Spacer(Modifier.size(tokens.spacing.xl))
        if (ui.appName.isNotBlank()) {
            Text(
                text = ui.appName,
                style = tokens.typography.titleMedium,
                color = secondaryTextColor,
            )
            Spacer(Modifier.size(tokens.spacing.sm))
        }
        Text(
            text = ui.title,
            style = tokens.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            color = titleColor,
        )
        if (ui.text.isNotBlank()) {
            Spacer(Modifier.size(tokens.spacing.lg))
            Text(
                text = ui.text,
                style = tokens.typography.bodyLarge,
                textAlign = TextAlign.Center,
                color = secondaryTextColor,
            )
        }
    }
}

@Composable
private fun AlarmCallActions(
    snooze: AlarmSnoozeUi,
    contentColor: Color,
    onDismiss: () -> Unit,
    onSnooze: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = NotificappTheme.tokens
    val buttonShape = tokens.shapes.large
    Column(modifier = modifier.fillMaxWidth()) {
        if (snooze.isAvailable) {
            OutlinedButton(
                onClick = onSnooze,
                modifier = Modifier.fillMaxWidth().heightIn(min = tokens.sizes.actionButton).testTag(ALARM_SNOOZE_TAG),
                shape = buttonShape,
                border = BorderStroke(tokens.border.hairline, contentColor),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = contentColor),
            ) {
                Text(
                    stringResource(R.string.alarm_action_snooze_with_duration, snooze.durationMinutes),
                    style = tokens.typography.titleMedium,
                )
            }
            Spacer(Modifier.size(tokens.spacing.lg))
        }
        Button(
            onClick = onDismiss,
            modifier = Modifier.fillMaxWidth().heightIn(min = tokens.sizes.actionButton).testTag(ALARM_DISMISS_TAG),
            shape = buttonShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = tokens.colors.accent,
                contentColor = tokens.colors.onAccent,
            ),
        ) {
            Text(stringResource(R.string.alarm_action_dismiss), style = tokens.typography.titleMedium)
        }
    }
}
