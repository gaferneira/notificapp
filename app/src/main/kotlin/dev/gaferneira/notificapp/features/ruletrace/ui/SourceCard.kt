package dev.gaferneira.notificapp.features.ruletrace.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.component.NotificappCard
import dev.gaferneira.notificapp.core.designsystem.component.SectionHeader
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.core.ui.components.AppIcon
import dev.gaferneira.notificapp.features.ruletrace.contract.RuleTraceContract.SourceNotification
import java.text.DateFormat
import java.util.Date

/** The footer: which notification the rule was checked against. */
@Composable
internal fun SourceCard(source: SourceNotification, modifier: Modifier = Modifier) {
    val tokens = NotificappTheme.tokens
    // Follow the app's locale (in-app language picker), not just the JVM default.
    val locale = LocalConfiguration.current.locales[0]
    val formatter = remember(locale) { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, locale) }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(tokens.spacing.headerGap)) {
        SectionHeader(title = stringResource(R.string.rule_trace_section_source))
        NotificappCard(modifier = Modifier.testTag(RuleTraceTestTags.SOURCE)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(tokens.spacing.md)) {
                AppIcon(packageName = source.packageName, appName = source.appName, size = tokens.sizes.appIcon)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = source.appName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
                        color = tokens.colors.textPrimary,
                    )
                    source.title?.takeIf { it.isNotBlank() }?.let { title ->
                        Text(
                            text = title,
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = formatter.format(Date(source.timestamp)),
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.colors.textMuted,
                    )
                }
            }
        }
    }
}
