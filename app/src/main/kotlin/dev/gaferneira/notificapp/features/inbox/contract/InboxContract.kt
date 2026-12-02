package dev.gaferneira.notificapp.features.inbox.contract

import androidx.compose.runtime.Immutable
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
)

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
 * Used with PagingData.insertSeparators() to add day and app-run headers.
 */
sealed class InboxListItem {
    /**
     * Header opening a calendar day (device time zone). The UI turns [epochDay] into
     * "Today", "Yesterday" or a locale-aware date.
     */
    data class DayHeader(val epochDay: Long) : InboxListItem()

    /**
     * Header opening a run of consecutive notifications from the same app: a new run starts whenever
     * another app's notification (or a day header) sits in between. [anchorId] is the id of the run's
     * first notification, which keeps the header's list key stable.
     */
    data class AppRunHeader(val packageName: String, val appName: String, val anchorId: String) : InboxListItem()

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
    data class OnNotificationClick(val notificationId: String) : InboxEvent

    /** Re-check notification listener status (called on resume) */
    data object OnResume : InboxEvent
}

/**
 * UI Effects (one-time events) for InboxScreen.
 */
sealed interface InboxEffect {
    data class NavigateToNotificationDetail(val notificationId: String) : InboxEffect
    data class ShowError(val message: String) : InboxEffect
}
