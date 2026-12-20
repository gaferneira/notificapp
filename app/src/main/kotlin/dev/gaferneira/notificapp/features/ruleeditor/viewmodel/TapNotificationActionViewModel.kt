package dev.gaferneira.notificapp.features.ruleeditor.viewmodel

import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.gaferneira.notificapp.core.ui.mvi.MviViewModel
import dev.gaferneira.notificapp.domain.model.MatchingOperator
import dev.gaferneira.notificapp.domain.model.RuleAction
import dev.gaferneira.notificapp.domain.model.TapActionTarget
import dev.gaferneira.notificapp.domain.model.getTapActionTarget
import dev.gaferneira.notificapp.domain.repository.NotificationRepository
import dev.gaferneira.notificapp.features.ruleeditor.contract.TapNotificationActionContract.Mode
import dev.gaferneira.notificapp.features.ruleeditor.contract.TapNotificationActionContract.UiEffect
import dev.gaferneira.notificapp.features.ruleeditor.contract.TapNotificationActionContract.UiEvent
import dev.gaferneira.notificapp.features.ruleeditor.contract.TapNotificationActionContract.UiState
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class TapNotificationActionViewModel @Inject constructor(
    private val notificationRepository: NotificationRepository,
) : MviViewModel<UiState, UiEvent, UiEffect>(UiState()) {

    private var initialAction: RuleAction? = null
    private var labelsJob: Job? = null

    override fun onEvent(event: UiEvent) {
        when (event) {
            is UiEvent.Initialize -> initialize(event)
            is UiEvent.SelectMode -> setState { copy(mode = event.mode) }
            is UiEvent.SelectOperator -> setState { copy(label = label.copy(operator = event.operator)) }
            is UiEvent.ChangeLabelInput -> setState { copy(labelInput = event.value) }
            UiEvent.AddLabelInput -> setState { withLabel(labelInput.trim()).copy(labelInput = "") }
            is UiEvent.AddPreset -> setState { withLabel(event.value) }
            is UiEvent.PickSeenLabel -> setState { withLabel(event.value, fromRecent = true) }
            is UiEvent.RemoveLabel -> setState { copy(label = label.copy(values = label.values.filterIndexed { index, _ -> index != event.index })) }
            is UiEvent.ChangeIgnoreCase -> setState { copy(label = label.copy(ignoreCase = event.ignoreCase)) }
            is UiEvent.SelectType -> setState { copy(type = type.copy(type = event.type)) }
            is UiEvent.ChangeFallback -> changeFallback(event.value)
            is UiEvent.SelectPosition -> setState { copy(position = event.position) }
            UiEvent.Confirm -> confirm()
        }
    }

    private fun initialize(event: UiEvent.Initialize) {
        labelsJob?.cancel()
        initialAction = event.initial
        val defaults = UiState(showSeenLabels = event.targetPackages.isNotEmpty())
        val state = when (val target = event.initial?.getTapActionTarget()) {
            is TapActionTarget.Label -> defaults.copy(mode = Mode.LABEL, label = target)
            is TapActionTarget.Type -> defaults.copy(mode = Mode.TYPE, type = target)
            is TapActionTarget.Position -> defaults.copy(mode = Mode.POSITION, position = target.index)
            null -> defaults
        }
        setState { state }
        labelsJob = if (state.showSeenLabels) {
            viewModelScope.launch {
                val labels = notificationRepository.recentButtonLabels(event.targetPackages, SEEN_LABEL_LIMIT)
                    .getOrDefault(emptyList()).filter { it.isNotBlank() }.distinct().toImmutableList()
                ensureActive()
                setState { copy(seenLabels = labels) }
            }
        } else {
            null
        }
    }

    private fun UiState.withLabel(value: String, fromRecent: Boolean = false): UiState {
        if (value.isBlank() || value in label.values) return this
        val operator = if (fromRecent && label.values.isEmpty()) MatchingOperator.EQUALS else label.operator
        return copy(label = label.copy(values = label.values + value, operator = operator))
    }

    private fun changeFallback(value: String) {
        val fallback = TapActionTarget.Label(listOf(value), MatchingOperator.CONTAINS, ignoreCase = true)
        setState { copy(type = type.copy(fallback = fallback)) }
    }

    private fun confirm() {
        val target = uiState.value.targetOrNull() ?: return
        sendEffect(
            UiEffect.Save(
                RuleAction.createTapNotificationAction(
                    id = initialAction?.id ?: UUID.randomUUID().toString(),
                    target = target,
                    isEnabled = initialAction?.isEnabled ?: true,
                ),
            ),
        )
    }

    private companion object {
        const val SEEN_LABEL_LIMIT = 20
    }
}
