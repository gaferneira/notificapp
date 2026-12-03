package dev.gaferneira.notificapp.features.inbox.contract

import androidx.compose.runtime.Immutable
import dev.gaferneira.notificapp.core.ui.UiText
import dev.gaferneira.notificapp.domain.model.preferences.NotificationStatusFilter
import dev.gaferneira.notificapp.domain.model.preferences.NotificationStatusFilter as Status

/**
 * Data class representing the state of the Inbox screen.
 *
 * Note: The notification data itself is exposed as a separate Flow<PagingData<NotificationItem>>
 * from the ViewModel, not stored in this state class. This state only holds filter configuration.
 */
data class InboxUiState(
    /** The applied filter (status + source apps) */
    val filter: InboxFilter = InboxFilter(),
    /** Display names by package name, for the active-filter chips */
    val appNames: Map<String, String> = emptyMap(),
    val searchQuery: String = "",
    /** Whether notification listener access is currently granted */
    val isNotificationListenerActive: Boolean = true,
    /** Anchor ids (latest notification id) of the same-app runs the user expanded; all others stay collapsed */
    val expandedRuns: Set<String> = emptySet(),
    /**
     * Multi-select: the selected notifications by id, with their app. Selection mode is on exactly
     * while this is non-empty; deselecting the last one leaves it. Cleared when the filter or search changes.
     */
    val selection: Map<String, SelectedNotification> = emptyMap(),
    /** A bulk action waiting for the user's confirmation, if any */
    val pendingConfirmation: InboxConfirmation? = null,
) {
    val isSelecting: Boolean get() = selection.isNotEmpty()

    /** The one app all selected notifications come from; null when they span several apps (or none selected). */
    val singleSelectedApp: SelectedApp?
        get() = selection.values.map { SelectedApp(it.packageName, it.appName) }.distinct().singleOrNull()
}

/** A selected notification: just what bulk actions need to know about it. */
data class SelectedNotification(val packageName: String, val appName: String)

/** The app every selected notification comes from (see [InboxUiState.singleSelectedApp]). */
data class SelectedApp(val packageName: String, val appName: String)

/** A bulk action the user must confirm. */
sealed interface InboxConfirmation {
    /** Delete the selected notifications (the count comes from the selection). */
    data object DeleteSelected : InboxConfirmation

    /** Stop monitoring [app] (all selected notifications are from it). */
    data class StopMonitoring(val app: SelectedApp) : InboxConfirmation
}

/**
 * The Inbox filter: notifications of a given processing [status] coming from any of the
 * [selectedApps] (OR across apps; empty selection = every app), optionally logged at or after
 * [since]. There is no sort option, so every field counts as a filter.
 *
 * [since] is a per-visit date window (epoch millis, inclusive) seeded by the route (e.g. Home's
 * "Last 7 days" tiles) and editable from the filter sheet; it is never persisted with the saved filter.
 */
data class InboxFilter(
    val selectedApps: Set<String> = emptySet(),
    val status: Status = Status.ALL,
    val since: Long? = null,
) {
    /** Count of active filter dimensions (status, apps, date window), each counted once. */
    fun activeFilterCount(): Int = (if (status != Status.ALL) 1 else 0) +
        (if (selectedApps.isNotEmpty()) 1 else 0) +
        (if (since != null) 1 else 0)

    /** True when any filter dimension is active. */
    fun isActive(): Boolean = activeFilterCount() > 0

    /** The individual active filters, in display order, for the dismissible chips row. */
    fun activeChips(): List<InboxFilterChip> = buildList {
        since?.let { add(InboxFilterChip.Since(it)) }
        if (status != Status.ALL) add(InboxFilterChip.Status(status))
        selectedApps.sorted().forEach { add(InboxFilterChip.App(it)) }
    }

    /** This filter without the dimension entry represented by [chip]. */
    fun without(chip: InboxFilterChip): InboxFilter = when (chip) {
        is InboxFilterChip.Status -> copy(status = Status.ALL)
        is InboxFilterChip.App -> copy(selectedApps = selectedApps - chip.packageName)
        is InboxFilterChip.Since -> copy(since = null)
    }
}

/** One dismissible entry of the active-filter chips row. */
sealed interface InboxFilterChip {
    data class Status(val status: NotificationStatusFilter) : InboxFilterChip
    data class App(val packageName: String) : InboxFilterChip

    /** The per-visit date window: notifications at or after [since] (epoch millis). */
    data class Since(val since: Long) : InboxFilterChip
}

/**
 * UI representation of a notification item.
 *
 * @property outcome What the rules did with it, for the row's trailing indicator
 */
@Immutable
data class NotificationItem(
    val id: String,
    val appName: String,
    val appPackageName: String,
    val title: String?,
    val content: String?,
    val timestamp: Long,
    val outcome: InboxOutcome = InboxOutcome.NotHandled,
)

/**
 * What the rules did with a notification, summarised for the inbox row. Precedence when several
 * apply: [Failed] over [Handled] over [DryRunOnly] over [NotHandled].
 */
sealed interface InboxOutcome {
    /** No rule ran on it. */
    data object NotHandled : InboxOutcome

    /** At least one rule ran its actions; [ruleCount] rules were applied. */
    data class Handled(val ruleCount: Int) : InboxOutcome

    /** Rules matched but only in dry-run (test) mode, so no action ran. */
    data object DryRunOnly : InboxOutcome

    /** At least one action of a rule that ran failed. */
    data object Failed : InboxOutcome
}

/**
 * Sealed class representing items in the paginated inbox list.
 * Used with PagingData.insertSeparators() to add day headers.
 */
sealed class InboxListItem {
    /**
     * Header opening a calendar day (device time zone). The UI turns [epochDay] into
     * "Today", "Yesterday" or a locale-aware date.
     */
    data class DayHeader(val epochDay: Long) : InboxListItem()

    /**
     * A notification row in the list.
     */
    data class NotificationRow(
        val notification: NotificationItem,
    ) : InboxListItem()
}

/**
 * UI Events for InboxScreen.
 */
sealed interface InboxEvent {
    data class OnSearchQueryChange(val query: String) : InboxEvent

    /** Apply (and persist) a new filter from the filter sheet */
    data class OnFilterChange(val filter: InboxFilter) : InboxEvent

    /** Remove a single active filter (chip) */
    data class OnRemoveFilter(val chip: InboxFilterChip) : InboxEvent

    /** Reset the search query and every filter dimension (the filtered-empty state action) */
    data object OnClearFilters : InboxEvent

    /** Tap on a row: opens it, or toggles it while selecting */
    data class OnNotificationClick(val notification: NotificationItem) : InboxEvent

    /** Long-press on a row: starts multi-select with it, or toggles it while selecting */
    data class OnNotificationLongClick(val notification: NotificationItem) : InboxEvent

    /**
     * Long-press on a collapsed run summary (or a tap while selecting): selects every row of the run,
     * or deselects them all when they were already all selected.
     */
    data class OnRunSelectionToggled(val notifications: List<NotificationItem>) : InboxEvent

    /** Select every notification currently loaded in the list (respecting filters and search) */
    data class OnSelectAllClicked(val loaded: List<NotificationItem>) : InboxEvent

    /** Leave selection mode */
    data object OnSelectionCleared : InboxEvent

    data object OnDeleteSelectedClicked : InboxEvent

    /** Limit the Inbox to the selected notifications' app (only when they share one) and leave selection mode */
    data object OnShowOnlySelectedAppClicked : InboxEvent

    data object OnStopMonitoringClicked : InboxEvent

    /** The user confirmed the pending [InboxConfirmation] */
    data object OnConfirmationAccepted : InboxEvent

    data object OnConfirmationDismissed : InboxEvent

    /** Expand or collapse the same-app run anchored at [anchorId] */
    data class OnRunToggled(val anchorId: String) : InboxEvent

    /** Re-check notification listener status (called on resume) */
    data object OnResume : InboxEvent
}

/**
 * UI Effects (one-time events) for InboxScreen.
 */
sealed interface InboxEffect {
    data class NavigateToNotificationDetail(val notificationId: String) : InboxEffect
    data class ShowError(val message: String) : InboxEffect

    /** Snackbar message for a bulk action result */
    data class ShowMessage(val message: UiText) : InboxEffect
}
