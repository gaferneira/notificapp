package dev.gaferneira.notificapp.features.ruletrace.viewmodel

import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.gaferneira.notificapp.core.ui.mvi.MviViewModel
import dev.gaferneira.notificapp.core.ui.navigation.NavigationHandler
import dev.gaferneira.notificapp.core.ui.navigation.Routes
import dev.gaferneira.notificapp.domain.repository.NotificationRepository
import dev.gaferneira.notificapp.domain.repository.RuleRepository
import dev.gaferneira.notificapp.features.ruletrace.contract.RuleTraceContract.LoadStatus
import dev.gaferneira.notificapp.features.ruletrace.contract.RuleTraceContract.UiEffect
import dev.gaferneira.notificapp.features.ruletrace.contract.RuleTraceContract.UiEvent
import dev.gaferneira.notificapp.features.ruletrace.contract.RuleTraceContract.UiState
import dev.gaferneira.notificapp.features.ruletrace.domain.RuleTraceFailure
import dev.gaferneira.notificapp.features.ruletrace.domain.RuleTraceReport
import dev.gaferneira.notificapp.features.ruletrace.domain.TraceRuleUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

/**
 * ViewModel of the Rule trace screen. Replays one rule against one stored notification through
 * [TraceRuleUseCase] and maps the report to feature-owned UI models ([RuleTraceUiMapper]).
 */
@HiltViewModel
class RuleTraceViewModel @Inject constructor(
    private val traceRule: TraceRuleUseCase,
    private val ruleRepository: RuleRepository,
    private val notificationRepository: NotificationRepository,
    private val navigationHandler: NavigationHandler,
) : MviViewModel<UiState, UiEvent, UiEffect>(UiState()) {

    private var ruleId: String? = null
    private var notificationId: String? = null
    private var loadJob: Job? = null

    /** Set which rule to replay against which notification, and load the trace. */
    fun setArguments(ruleId: String, notificationId: String) {
        if (this.ruleId == ruleId && this.notificationId == notificationId) return
        this.ruleId = ruleId
        this.notificationId = notificationId
        load()
    }

    override fun onEvent(event: UiEvent) {
        when (event) {
            UiEvent.OnBackClicked -> viewModelScope.launch { navigationHandler.goBack() }
            UiEvent.OnRetryClicked -> if (uiState.value.loadStatus == LoadStatus.ERROR) load()
            is UiEvent.OnStepToggled -> setState {
                copy(expanded = if (event.kind in expanded) expanded - event.kind else expanded + event.kind)
            }
            UiEvent.OnEditRuleClicked -> ruleId?.let { id ->
                viewModelScope.launch { navigationHandler.navigate(Routes.ruleEditor(ruleId = id)) }
            }
            is UiEvent.OnShareClicked -> if (uiState.value.isLoaded) sendEffect(UiEffect.ShareText(event.text))
        }
    }

    private fun load() {
        val rule = ruleId ?: return
        val notification = notificationId ?: return
        loadJob?.cancel()
        setState { UiState() }
        loadJob = viewModelScope.launch {
            traceRule(rule, notification)
                .onSuccess { report -> showReport(rule, notification, report) }
                .onFailure { e ->
                    val status = when (e) {
                        is RuleTraceFailure.RuleNotFound -> LoadStatus.RULE_NOT_FOUND
                        is RuleTraceFailure.NotificationNotFound -> LoadStatus.NOTIFICATION_NOT_FOUND
                        else -> LoadStatus.ERROR.also { Timber.e(e, "Failed to trace rule $rule for notification $notification") }
                    }
                    setState { UiState(loadStatus = status) }
                }
        }
    }

    private suspend fun showReport(ruleId: String, notificationId: String, report: RuleTraceReport) {
        // The report carries ids and outcomes; the rule and notification supply names, field names and the source card.
        val rule = ruleRepository.getRule(ruleId).getOrNull()
        val notification = notificationRepository.getNotification(notificationId).getOrNull()
        if (rule == null || notification == null) {
            setState { UiState(loadStatus = LoadStatus.ERROR) }
            return
        }
        setState { RuleTraceUiMapper.toUiState(report, rule, notification) }
    }
}
