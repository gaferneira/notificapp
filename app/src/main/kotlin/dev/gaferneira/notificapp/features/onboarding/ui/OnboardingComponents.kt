package dev.gaferneira.notificapp.features.onboarding.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.component.PagerDot
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.core.ui.AppLinks

/**
 * Progress dots for the initial-setup flow, the same [PagerDot]s as App Selection's indicator so
 * the three steps (value statement, permission, app selection) read as one flow.
 *
 * @param currentStep Zero-based index of the active step.
 * @param totalSteps Total number of steps in the flow.
 */
@Composable
internal fun StepProgressIndicator(currentStep: Int, totalSteps: Int, modifier: Modifier = Modifier) {
    val description = stringResource(R.string.onboarding_step_indicator_cd, currentStep + 1, totalSteps)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = description },
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(totalSteps) { index ->
            PagerDot(selected = index == currentStep, modifier = Modifier.clearAndSetSemantics {})
        }
    }
}

/** The "processed locally on your device" privacy line shown under each step's call to action. */
@Composable
internal fun ProcessedLocallyLine(modifier: Modifier = Modifier) {
    val tokens = NotificappTheme.tokens
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(tokens.spacing.xs, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Default.Lock,
            contentDescription = null,
            modifier = Modifier.size(tokens.sizes.indicatorDot * 2),
            tint = tokens.colors.textSecondary,
        )
        Text(
            text = stringResource(R.string.onboarding_processed_locally),
            style = MaterialTheme.typography.labelSmall,
            color = tokens.colors.textSecondary,
        )
    }
}

/** Privacy Policy link: a [TextButton] so it has button semantics and a 48dp touch target. */
@Composable
internal fun PrivacyPolicyLink(modifier: Modifier = Modifier) {
    val uriHandler = LocalUriHandler.current
    TextButton(
        onClick = { uriHandler.openUri(AppLinks.PRIVACY_POLICY_URL) },
        modifier = modifier,
    ) {
        Text(
            text = stringResource(R.string.onboarding_read_privacy_policy),
            style = MaterialTheme.typography.labelMedium,
            textDecoration = TextDecoration.Underline,
        )
    }
}
