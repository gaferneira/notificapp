package dev.gaferneira.notificapp.features.ruletrace.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.style.Style
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Science
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.component.IconBadge
import dev.gaferneira.notificapp.core.designsystem.component.NotificappCard
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.core.designsystem.theme.tokens
import dev.gaferneira.notificapp.features.ruletrace.contract.RuleTraceContract.Verdict

private data class VerdictVisual(val icon: ImageVector, val container: Color, val content: Color)

@Composable
private fun Verdict.visual(): VerdictVisual {
    val tokens = NotificappTheme.tokens
    val ok = VerdictVisual(Icons.Filled.Check, tokens.colors.successContainer, tokens.colors.onSuccessContainer)
    fun bad(icon: ImageVector) = VerdictVisual(icon, tokens.colorScheme.errorContainer, tokens.colorScheme.onErrorContainer)
    return when (this) {
        Verdict.Ran -> ok
        Verdict.DryRun -> VerdictVisual(Icons.Filled.Science, tokens.colors.warningContainer, tokens.colors.onWarningContainer)
        Verdict.RuleOff -> bad(Icons.Filled.PowerSettingsNew)
        Verdict.AppExcluded -> bad(Icons.Filled.Block)
        is Verdict.ConditionsFailed, Verdict.ActionFailed -> bad(Icons.Filled.Close)
        Verdict.Inconclusive -> VerdictVisual(Icons.Filled.HelpOutline, tokens.colors.tile, tokens.colors.textSecondary)
    }
}

/** The answer on top: a big status icon and one sentence, with the rule and app underneath. */
@Composable
internal fun VerdictCard(
    verdict: Verdict,
    ruleName: String?,
    appName: String?,
    fieldNames: Map<String, String>,
    modifier: Modifier = Modifier,
) {
    val tokens = NotificappTheme.tokens
    val visual = verdict.visual()
    NotificappCard(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(tokens.spacing.md)) {
            IconBadge(
                icon = visual.icon,
                style = Style {
                    background(visual.container)
                    size(tokens.sizes.actionButton)
                },
                iconTint = visual.content,
                iconSize = tokens.sizes.icon,
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(tokens.spacing.xs)) {
                Text(
                    text = verdict.headline(fieldNames),
                    style = MaterialTheme.typography.titleMedium,
                    color = tokens.colors.textPrimary,
                    modifier = Modifier.semantics { heading() },
                )
                val subtitle = listOfNotNull(ruleName, appName).joinToString(stringResource(R.string.rule_trace_subtitle_separator))
                if (subtitle.isNotEmpty()) {
                    Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = tokens.colors.textSecondary)
                }
            }
        }
    }
}

/** A non-interactive note under the verdict (content removed, rule edited since). */
@Composable
internal fun TraceNotice(text: String, modifier: Modifier = Modifier) {
    val tokens = NotificappTheme.tokens
    NotificappCard(modifier = modifier) {
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(tokens.spacing.md)) {
            Icon(
                imageVector = Icons.Filled.HelpOutline,
                contentDescription = null,
                tint = tokens.colors.warning,
                modifier = Modifier.size(tokens.sizes.iconSmall),
            )
            Text(text = text, style = MaterialTheme.typography.bodySmall, color = tokens.colors.textSecondary, modifier = Modifier.weight(1f))
        }
    }
}
