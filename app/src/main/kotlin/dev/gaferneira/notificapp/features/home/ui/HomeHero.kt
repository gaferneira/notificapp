package dev.gaferneira.notificapp.features.home.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.component.BrandHeroContainer
import dev.gaferneira.notificapp.core.designsystem.component.StatTile
import dev.gaferneira.notificapp.core.designsystem.component.StatTileVariant
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.core.ui.text.formatCount
import dev.gaferneira.notificapp.core.ui.text.rememberIntegerFormat
import dev.gaferneira.notificapp.features.home.contract.MonitoringStatus
import dev.gaferneira.notificapp.features.home.contract.WeekStats

/** Above this font scale the two stat tiles stack instead of sitting side by side. */
private const val STACK_STATS_FONT_SCALE = 1.5f

/** Callbacks the hero can trigger; grouped to keep the composable signatures short. */
internal class HomeHeroActions(
    val onResumeMonitoring: () -> Unit,
    val onManageApps: () -> Unit,
    val onEnableAccess: () -> Unit,
    val onCapturedClick: () -> Unit,
    val onHandledClick: () -> Unit,
)

/** Monitoring problems that take over the hero, in priority order. */
private enum class HeroProblem { Paused, AccessOff, NoApps }

private fun MonitoringStatus.problem(): HeroProblem? = when {
    isPaused -> HeroProblem.Paused
    !isListenerEnabled -> HeroProblem.AccessOff
    monitoredAppCount == 0 -> HeroProblem.NoApps
    else -> null
}

/**
 * Home's single headline: the icon's indigo gradient holding the monitoring status and the
 * last-7-days stats. A monitoring problem replaces the status row with its message and a coral
 * "act here" button; the stats stay, since they still describe what was captured.
 */
@Composable
internal fun HomeHero(
    monitoring: MonitoringStatus,
    weekStats: WeekStats,
    showStats: Boolean,
    actions: HomeHeroActions,
    modifier: Modifier = Modifier,
) {
    BrandHeroContainer(modifier = modifier) {
        when (val problem = monitoring.problem()) {
            null -> HeroHealthyStatus(monitoring = monitoring, onManageApps = actions.onManageApps)
            else -> HeroProblemStatus(problem = problem, actions = actions)
        }
        if (showStats) {
            HeroStats(weekStats = weekStats, actions = actions)
        }
    }
}

@Composable
private fun HeroHealthyStatus(monitoring: MonitoringStatus, onManageApps: () -> Unit) {
    val tokens = NotificappTheme.tokens
    // One tappable row, merged into one TalkBack sentence ("Monitoring active, 3 apps monitored · 2 rules").
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(tokens.radius.tile))
            .clickable(role = Role.Button, onClickLabel = stringResource(R.string.home_banner_manage_apps), onClick = onManageApps)
            .heightIn(min = tokens.sizes.minTouchTarget),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(tokens.spacing.md),
    ) {
        Icon(
            imageVector = Icons.Filled.CheckCircle,
            contentDescription = null,
            tint = tokens.colors.onBrand,
            modifier = Modifier.size(tokens.sizes.iconBadgeSmall),
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(tokens.spacing.xxs)) {
            Text(
                text = stringResource(R.string.home_banner_monitoring_active),
                style = MaterialTheme.typography.titleLarge,
                color = tokens.colors.onBrand,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = monitoringSummary(monitoring),
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.colors.onBrandSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = tokens.colors.onBrandSecondary,
        )
    }
}

@Composable
private fun HeroProblemStatus(problem: HeroProblem, actions: HomeHeroActions) {
    val tokens = NotificappTheme.tokens
    val copy = problem.copy()
    Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.md)) {
        Row(
            modifier = Modifier.clearAndSetSemantics { contentDescription = copy.description },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(tokens.spacing.md),
        ) {
            Icon(imageVector = Icons.Filled.Warning, contentDescription = null, tint = tokens.colors.accent)
            Text(
                text = copy.message,
                style = MaterialTheme.typography.titleMedium,
                color = tokens.colors.onBrand,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
        Button(
            onClick = when (problem) {
                HeroProblem.Paused -> actions.onResumeMonitoring
                HeroProblem.AccessOff -> actions.onEnableAccess
                HeroProblem.NoApps -> actions.onManageApps
            },
            modifier = Modifier.heightIn(min = tokens.sizes.minTouchTarget),
            colors = ButtonDefaults.buttonColors(containerColor = tokens.colors.accent, contentColor = tokens.colors.onAccent),
        ) {
            Text(copy.buttonText, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

private class HeroProblemCopy(val message: String, val description: String, val buttonText: String)

@Composable
private fun HeroProblem.copy(): HeroProblemCopy = when (this) {
    HeroProblem.Paused -> stringResource(R.string.home_banner_monitoring_paused).let { message ->
        HeroProblemCopy(message, message, stringResource(R.string.home_banner_monitoring_paused_resume))
    }

    HeroProblem.AccessOff -> HeroProblemCopy(
        message = stringResource(R.string.home_banner_access_off_message),
        description = stringResource(R.string.home_banner_access_off_description),
        buttonText = stringResource(R.string.home_banner_enable_access_button),
    )

    HeroProblem.NoApps -> HeroProblemCopy(
        message = stringResource(R.string.home_banner_no_apps_message),
        description = stringResource(R.string.home_banner_no_apps_description),
        buttonText = stringResource(R.string.home_banner_no_apps_button),
    )
}

@Composable
private fun HeroStats(weekStats: WeekStats, actions: HomeHeroActions) {
    val tokens = NotificappTheme.tokens
    Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.sm)) {
        Text(
            text = stringResource(R.string.home_last_7_days_title),
            style = MaterialTheme.typography.labelMedium,
            color = tokens.colors.onBrandSecondary,
        )
        WeekStatTiles(weekStats = weekStats, variant = StatTileVariant.OnBrand, actions = actions)
        if (weekStats.handled > 0) {
            Text(
                text = pluralStringResource(R.plurals.home_week_summary, weekStats.handled, weekStats.handled),
                style = MaterialTheme.typography.bodySmall,
                color = tokens.colors.onBrandSecondary,
            )
        }
    }
}

/**
 * The Captured / Handled tiles, side by side (equal height) or stacked at large font scales.
 * Each opens the Inbox list whose size equals its count.
 */
@Composable
internal fun WeekStatTiles(weekStats: WeekStats, variant: StatTileVariant, actions: HomeHeroActions) {
    val tokens = NotificappTheme.tokens
    val countFormat = rememberIntegerFormat()
    val stacked = LocalDensity.current.fontScale >= STACK_STATS_FONT_SCALE
    val captured: @Composable (Modifier) -> Unit = { tileModifier ->
        StatTile(
            icon = Icons.Outlined.Inbox,
            label = stringResource(R.string.home_stat_captured),
            value = formatCount(weekStats.captured, countFormat),
            onClickLabel = stringResource(R.string.home_stat_captured_open),
            onClick = actions.onCapturedClick,
            variant = variant,
            modifier = tileModifier,
        )
    }
    val handled: @Composable (Modifier) -> Unit = { tileModifier ->
        StatTile(
            icon = Icons.Outlined.Bolt,
            label = stringResource(R.string.home_stat_handled),
            value = formatCount(weekStats.handled, countFormat),
            onClickLabel = stringResource(R.string.home_stat_handled_open),
            onClick = actions.onHandledClick,
            variant = variant,
            modifier = tileModifier,
        )
    }
    if (stacked) {
        Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.sm)) {
            captured(Modifier.fillMaxWidth())
            handled(Modifier.fillMaxWidth())
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(tokens.spacing.sm),
        ) {
            captured(Modifier.weight(1f).fillMaxHeight())
            handled(Modifier.weight(1f).fillMaxHeight())
        }
    }
}

/** "3 apps monitored · 2 rules"; the rules part is omitted until a rule exists (the starter section covers that). */
@Composable
private fun monitoringSummary(monitoring: MonitoringStatus): String {
    val apps = pluralStringResource(R.plurals.home_banner_apps_monitored, monitoring.monitoredAppCount, monitoring.monitoredAppCount)
    if (monitoring.ruleCount == 0) return apps
    val rules = pluralStringResource(R.plurals.home_banner_rules, monitoring.ruleCount, monitoring.ruleCount)
    return "$apps · $rules"
}
