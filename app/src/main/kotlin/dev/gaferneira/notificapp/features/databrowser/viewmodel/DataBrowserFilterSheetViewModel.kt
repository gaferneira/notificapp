package dev.gaferneira.notificapp.features.databrowser.viewmodel

import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.gaferneira.notificapp.core.common.DecimalInput
import dev.gaferneira.notificapp.core.common.formatDecimalInput
import dev.gaferneira.notificapp.core.common.parseDecimalInput
import dev.gaferneira.notificapp.core.ui.mvi.MviViewModel
import dev.gaferneira.notificapp.domain.model.DataBrowserFilter
import dev.gaferneira.notificapp.domain.repository.DataBrowserRepository
import dev.gaferneira.notificapp.features.databrowser.contract.DataBrowserFilterSheetContract.UiEffect
import dev.gaferneira.notificapp.features.databrowser.contract.DataBrowserFilterSheetContract.UiEvent
import dev.gaferneira.notificapp.features.databrowser.contract.DataBrowserFilterSheetContract.UiState
import dev.gaferneira.notificapp.features.databrowser.contract.DataBrowserFilterSheetContract.ValueRangeError
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import timber.log.Timber
import java.util.Locale
import javax.inject.Inject

/**
 * ViewModel for the Data filter bottom sheet. Holds the unapplied draft (mirrors
 * `InboxFilterBottomSheetViewModel`): hydrated once per opening, emitted on Apply, discarded on
 * dismiss. After hydration and every draft edit it recomputes the number of records the draft
 * matches ([UiState.matchCount]) through the repository, cancelling a stale in-flight count.
 */
@HiltViewModel
class DataBrowserFilterSheetViewModel @Inject constructor(
    private val dataBrowserRepository: DataBrowserRepository,
) : MviViewModel<UiState, UiEvent, UiEffect>(UiState()) {

    private var hydrated = false
    private var countJob: Job? = null

    override fun onEvent(event: UiEvent) {
        when (event) {
            is UiEvent.Init -> initialize(event.currentFilter, event.locale)
            is UiEvent.OnRuleToggle -> editDraft { copy(ruleIds = ruleIds.toggled(event.ruleId)) }
            is UiEvent.OnAppToggle -> editDraft { copy(packageNames = packageNames.toggled(event.packageName)) }
            is UiEvent.OnFieldTypeToggle -> editDraft { copy(fieldTypes = fieldTypes.toggled(event.type)) }
            is UiEvent.OnDatePresetSelect -> {
                val bounds = DataDateRange.forPreset(event.preset, event.nowMillis, event.zone)
                editDraft { copy(dateFrom = bounds.dateFrom, dateTo = bounds.dateTo) }
            }
            is UiEvent.OnDateRangeChange -> editDraft { copy(dateFrom = event.dateFrom, dateTo = event.dateTo) }
            UiEvent.OnDateRangeClear -> editDraft { copy(dateFrom = null, dateTo = null) }
            is UiEvent.OnValueMinChange -> editValueRange(event.text, uiState.value.valueMaxInput)
            is UiEvent.OnValueMaxChange -> editValueRange(uiState.value.valueMinInput, event.text)
            UiEvent.OnClearAll -> {
                setState { copy(valueMinInput = "", valueMaxInput = "", rangeError = null) }
                editDraft {
                    copy(
                        ruleIds = emptyList(),
                        packageNames = emptyList(),
                        fieldTypes = emptyList(),
                        dateFrom = null,
                        dateTo = null,
                        valueMin = null,
                        valueMax = null,
                    )
                }
            }
            UiEvent.OnApply -> {
                if (uiState.value.rangeError != null) return
                hydrated = false
                sendEffect(UiEffect.ApplyFilter(uiState.value.draft))
            }
            UiEvent.OnDismiss -> {
                hydrated = false
                sendEffect(UiEffect.Dismiss)
            }
        }
    }

    private fun initialize(currentFilter: DataBrowserFilter, locale: Locale) {
        if (hydrated) return
        hydrated = true
        setState {
            copy(
                draft = currentFilter,
                matchCount = null,
                valueMinInput = currentFilter.valueMin?.let { formatDecimalInput(it, locale) }.orEmpty(),
                valueMaxInput = currentFilter.valueMax?.let { formatDecimalInput(it, locale) }.orEmpty(),
                rangeError = null,
            )
        }
        refreshCount()
    }

    /**
     * Re-parses both inputs. Only a usable bound reaches the draft; while any input is unusable the
     * error is set, the stale count is dropped and no count is requested.
     */
    private fun editValueRange(minText: String, maxText: String) {
        val min = parseDecimalInput(minText)
        val max = parseDecimalInput(maxText)
        val minValue = (min as? DecimalInput.Valid)?.value
        val maxValue = (max as? DecimalInput.Valid)?.value
        val error = when {
            min is DecimalInput.Invalid -> ValueRangeError.INVALID_MIN
            max is DecimalInput.Invalid -> ValueRangeError.INVALID_MAX
            minValue != null && maxValue != null && minValue > maxValue -> ValueRangeError.MIN_ABOVE_MAX
            else -> null
        }
        setState {
            copy(
                valueMinInput = minText,
                valueMaxInput = maxText,
                rangeError = error,
                draft = draft.copy(valueMin = minValue, valueMax = maxValue),
            )
        }
        refreshCount()
    }

    private fun editDraft(edit: DataBrowserFilter.() -> DataBrowserFilter) {
        setState { copy(draft = draft.edit()) }
        refreshCount()
    }

    private fun refreshCount() {
        countJob?.cancel()
        if (uiState.value.rangeError != null) {
            setState { copy(matchCount = null) }
            return
        }
        val draft = uiState.value.draft
        countJob = viewModelScope.launch {
            dataBrowserRepository.countRecords(draft)
                .onSuccess { count -> setState { copy(matchCount = count) } }
                .onFailure { e ->
                    Timber.e(e, "Failed to count records for the filter draft")
                    setState { copy(matchCount = null) }
                }
        }
    }

    private fun <T> List<T>.toggled(value: T): List<T> = if (value in this) this - value else this + value
}
