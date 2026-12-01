package dev.gaferneira.notificapp.features.insights.ui

import androidx.annotation.StringRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.component.DropdownPill
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.core.ui.mvi.CollectOneOffEffects
import dev.gaferneira.notificapp.core.ui.navigation.AppDestinations
import dev.gaferneira.notificapp.core.ui.navigation.MainBottomNav
import dev.gaferneira.notificapp.core.ui.navigation.NavOptions
import dev.gaferneira.notificapp.core.ui.navigation.Routes
import dev.gaferneira.notificapp.core.ui.navigation.Screen
import dev.gaferneira.notificapp.domain.model.InsightsPeriod
import dev.gaferneira.notificapp.domain.model.InsightsSummary
import dev.gaferneira.notificapp.features.insights.contract.InsightsEffect
import dev.gaferneira.notificapp.features.insights.contract.InsightsEvent
import dev.gaferneira.notificapp.features.insights.contract.InsightsUiState
import dev.gaferneira.notificapp.features.insights.viewmodel.InsightsViewModel

/** Opacity of the dashboard while a period switch or retry reloads it. */
private const val REFRESHING_ALPHA = 0.5f

@Composable
fun InsightsScreen(
    navigateTo: (Screen, NavOptions?) -> Unit,
    viewModel: InsightsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    CollectOneOffEffects(viewModel.effect) { effect ->
        when (effect) {
            is InsightsEffect.NavigateToInbox -> navigateTo(Routes.inbox(initialStatus = effect.initialStatus, since = effect.since, app = effect.app), null)
            is InsightsEffect.NavigateToDataBrowser -> navigateTo(Routes.dataBrowser(ruleId = effect.ruleId, since = effect.since), null)
            is InsightsEffect.NavigateToRuleDetails -> navigateTo(Routes.ruleDetails(effect.ruleId), null)
            InsightsEffect.NavigateToWebhooks -> navigateTo(Routes.webhookList(), null)
            is InsightsEffect.ShowError -> snackbarHostState.showSnackbar(effect.message.asString(context))
        }
    }

    InsightsScreenContent(
        uiState = uiState,
        onEvent = viewModel::onEvent,
        navigateTo = navigateTo,
        snackbarHostState = snackbarHostState,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun InsightsScreenContent(
    uiState: InsightsUiState,
    onEvent: (InsightsEvent) -> Unit,
    navigateTo: (Screen, NavOptions?) -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = NotificappTheme.tokens.colors.canvas,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            InsightsTopBar(
                period = uiState.period,
                showPeriod = !(uiState.summary == null && uiState.error != null),
                // A switch or retry refreshes data that is already on screen: spin inside the pill.
                refreshing = uiState.isLoading && uiState.summary != null,
                onPeriodChange = { onEvent(InsightsEvent.OnPeriodChange(it)) },
            )
        },
        bottomBar = { MainBottomNav(selectedDestination = AppDestinations.DATA, navigateTo = navigateTo) },
    ) { innerPadding ->
        val contentModifier = Modifier.fillMaxSize().padding(innerPadding)
        val summary = uiState.summary
        when {
            // A failure after a successful load keeps the dashboard (it is reported through a snackbar instead).
            summary == null && uiState.error != null -> InsightsErrorState(
                onRetry = { onEvent(InsightsEvent.OnRetry) },
                isRetrying = uiState.isLoading,
                modifier = contentModifier,
            )
            summary == null -> InsightsLoadingState(modifier = contentModifier)
            else -> InsightsLoaded(uiState = uiState, summary = summary, onEvent = onEvent, modifier = contentModifier)
        }
    }
}

/** Title plus the period dropdown; the dropdown is hidden in the full-screen error state, where it would do nothing. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InsightsTopBar(
    period: InsightsPeriod,
    showPeriod: Boolean,
    refreshing: Boolean,
    onPeriodChange: (InsightsPeriod) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = NotificappTheme.tokens
    TopAppBar(
        title = { Text(text = stringResource(R.string.insights_title), color = tokens.colors.textPrimary) },
        modifier = modifier,
        actions = {
            if (showPeriod) {
                DropdownPill(
                    selected = period,
                    options = InsightsPeriod.entries,
                    optionLabel = { stringResource(it.labelRes()) },
                    onSelect = onPeriodChange,
                    modifier = Modifier.padding(end = tokens.spacing.sm),
                    loading = refreshing,
                )
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = tokens.colors.canvas),
    )
}

@StringRes
private fun InsightsPeriod.labelRes(): Int = when (this) {
    InsightsPeriod.DAYS_7 -> R.string.insights_period_7_days
    InsightsPeriod.DAYS_30 -> R.string.insights_period_30_days
}

@Composable
private fun InsightsLoaded(
    uiState: InsightsUiState,
    summary: InsightsSummary,
    onEvent: (InsightsEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = NotificappTheme.tokens
    Column(modifier = modifier) {
        uiState.actionBreakdown?.let { breakdown ->
            ActionBreakdownSheet(
                state = breakdown,
                onRuleClick = { onEvent(InsightsEvent.OnActionBreakdownRuleClick(it)) },
                onDismiss = { onEvent(InsightsEvent.OnActionBreakdownDismiss) },
            )
        }
        uiState.fullListSheet?.let { InsightsFullListSheet(tab = it, summary = summary, onEvent = onEvent) }
        if (uiState.isAttentionSheetOpen) InsightsAttentionSheet(attention = uiState.attention, onEvent = onEvent)
        // While a period switch or retry refreshes data already on screen, keep it and fade it (nothing is disabled).
        val contentAlpha by animateFloatAsState(if (uiState.isLoading) REFRESHING_ALPHA else 1f, label = "insightsRefreshAlpha")
        if (uiState.isGlobalEmpty) {
            InsightsEmptyState(modifier = Modifier.weight(1f).fillMaxWidth())
        } else {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .graphicsLayer { alpha = contentAlpha }
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = tokens.spacing.gutter, vertical = tokens.spacing.sm),
                verticalArrangement = Arrangement.spacedBy(tokens.spacing.cardGap),
            ) {
                InsightsContent(uiState = uiState, summary = summary, onEvent = onEvent)
            }
        }
    }
}

/** The dashboard in display order: stats, attention (only with issues), activity chart, breakdown. */
@Composable
private fun InsightsContent(uiState: InsightsUiState, summary: InsightsSummary, onEvent: (InsightsEvent) -> Unit) {
    InsightsStatStrip(summary = summary, onEvent = onEvent)
    InsightsAttentionRow(attention = uiState.attention, onClick = { onEvent(InsightsEvent.OnAttentionClick) })
    InsightsActivityCard(
        summary = summary,
        metric = uiState.chartMetric,
        onMetricChange = { onEvent(InsightsEvent.OnChartMetricChange(it)) },
    )
    InsightsBreakdownCard(tab = uiState.selectedBreakdownTab, summary = summary, onEvent = onEvent)
}
