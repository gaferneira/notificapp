package dev.gaferneira.notificapp.features.databrowser.contract

import dev.gaferneira.notificapp.domain.model.DataBrowserFilter
import dev.gaferneira.notificapp.domain.model.RuleField
import java.time.ZoneId
import java.util.Locale

/** Quick date ranges offered next to the custom range picker; resolved by `DataDateRange.forPreset`. */
enum class DataDatePreset { TODAY, LAST_7_DAYS, LAST_30_DAYS, THIS_MONTH }

/**
 * MVI Contract for the Data filter bottom sheet.
 *
 * The sheet edits an unapplied [UiState.draft]; nothing reaches the Data screen until
 * [UiEvent.OnApply]. Rule and app options are owned by `DataBrowserViewModel` and passed to the
 * sheet as parameters, so this contract only carries the draft and the live count of records it matches.
 */
object DataBrowserFilterSheetContract {

    /** Why the typed value range cannot be applied; the sheet shows it inline under the inputs. */
    enum class ValueRangeError { INVALID_MIN, INVALID_MAX, MIN_ABOVE_MAX }

    data class UiState(
        /** The unapplied filter being edited. Search and sort ride along untouched. */
        val draft: DataBrowserFilter = DataBrowserFilter(),
        /** Records matching [draft] (search included); null until the first count arrives or if counting failed. */
        val matchCount: Int? = null,
        /** Raw text of the minimum-value input (what the user typed). */
        val valueMinInput: String = "",
        /** Raw text of the maximum-value input. */
        val valueMaxInput: String = "",
        /** Set while the typed range is unusable: the draft ignores it, the count is hidden and Apply is blocked. */
        val rangeError: ValueRangeError? = null,
    )

    sealed class UiEvent {
        /**
         * Provide the applied filter. The draft is hydrated once per sheet opening; later Init
         * events never discard unapplied edits.
         */
        data class Init(val currentFilter: DataBrowserFilter, val locale: Locale = Locale.getDefault()) : UiEvent()

        /** Minimum numeric value (inclusive); `.` or `,` as decimal separator, blank clears the bound. */
        data class OnValueMinChange(val text: String) : UiEvent()

        /** Maximum numeric value (inclusive), same semantics as [OnValueMinChange]. */
        data class OnValueMaxChange(val text: String) : UiEvent()

        data class OnRuleToggle(val ruleId: String) : UiEvent()

        data class OnAppToggle(val packageName: String) : UiEvent()

        data class OnFieldTypeToggle(val type: RuleField.FieldType) : UiEvent()

        /** Quick date range; [nowMillis]/[zone] default to the device clock and are injectable for tests. */
        data class OnDatePresetSelect(
            val preset: DataDatePreset,
            val nowMillis: Long = System.currentTimeMillis(),
            val zone: ZoneId = ZoneId.systemDefault(),
        ) : UiEvent()

        /** Inclusive epoch-millis bounds, already mapped from the picker via `DataDateRange`. */
        data class OnDateRangeChange(val dateFrom: Long, val dateTo: Long) : UiEvent()

        data object OnDateRangeClear : UiEvent()

        /** Clears rule, app, field type, date and value-range selections of the draft. */
        data object OnClearAll : UiEvent()

        data object OnApply : UiEvent()

        /** Dismiss without applying. */
        data object OnDismiss : UiEvent()
    }

    sealed class UiEffect {
        data object Dismiss : UiEffect()

        data class ApplyFilter(val filter: DataBrowserFilter) : UiEffect()
    }
}
