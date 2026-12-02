package dev.gaferneira.notificapp.features.appselection.contract

import dev.gaferneira.notificapp.core.ui.UiText
import dev.gaferneira.notificapp.domain.model.AppInfo
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/**
 * Contract for the App Selection screen.
 *
 * Shows installed apps and allows user to select which ones to monitor.
 * Opt-in: initial setup starts with no app selected, and nothing is monitored until the user picks some.
 */
object AppSelectionContract {

    /**
     * UI State for the app selection screen.
     */
    data class UiState(
        /** List of all installed apps that can send notifications */
        val availableApps: ImmutableList<AppInfo> = persistentListOf(),
        /** Set of package names that are currently selected */
        val selectedPackageNames: Set<String> = emptySet(),
        /** Current search query */
        val searchQuery: String = "",
        /** Quick filter applied on top of the search query */
        val filter: AppFilter = AppFilter.All,
        /** Whether data is loading */
        val isLoading: Boolean = true,
        /** Error message if loading failed */
        val error: UiText? = null,
        /** Whether this is the initial setup (no back button) or accessed from settings; null until the screen reports it */
        val isInitialSetup: Boolean? = null,
    ) {
        /**
         * Apps matching the quick [filter] and the search query, in stable display order. Lazy so the
         * filtering runs at most once per state instance rather than on every read during composition.
         */
        val filteredApps: ImmutableList<AppInfo> by lazy(LazyThreadSafetyMode.NONE) {
            if (searchQuery.isBlank() && filter == AppFilter.All) {
                availableApps
            } else {
                availableApps.filter { app ->
                    matchesFilter(app) && matchesSearch(app)
                }.toImmutableList()
            }
        }

        /** How many installed apps each category holds, in first-seen order; apps without a category are not listed. */
        val categoryCounts: ImmutableList<CategoryCount> by lazy(LazyThreadSafetyMode.NONE) {
            availableApps.mapNotNull { it.category }
                .groupingBy { it }.eachCount()
                .map { (key, count) -> CategoryCount(key, count) }
                .toImmutableList()
        }

        /** Whether a search or quick filter is narrowing the list (so an empty list means "no match", not "no apps"). */
        val isFilteredOrSearching: Boolean
            get() = filter != AppFilter.All || searchQuery.isNotBlank()

        private fun matchesFilter(app: AppInfo): Boolean = when (filter) {
            AppFilter.All -> true
            AppFilter.Selected -> app.packageName in selectedPackageNames
            is AppFilter.Category -> app.category == filter.key
        }

        private fun matchesSearch(app: AppInfo): Boolean = searchQuery.isBlank() ||
            app.name.contains(searchQuery, ignoreCase = true) ||
            app.packageName.contains(searchQuery, ignoreCase = true)

        /** Whether at least one app is selected */
        val hasSelection: Boolean
            get() = selectedPackageNames.isNotEmpty()

        /** Count of selected apps */
        val selectedCount: Int
            get() = selectedPackageNames.size

        /** Whether every app currently visible (post-search) is selected */
        val areAllFilteredSelected: Boolean by lazy(LazyThreadSafetyMode.NONE) {
            filteredApps.isNotEmpty() && filteredApps.all { selectedPackageNames.contains(it.packageName) }
        }
    }

    /** Quick filter over the installed apps. */
    sealed interface AppFilter {
        /** Every app. */
        data object All : AppFilter

        /** Only the apps currently selected. */
        data object Selected : AppFilter

        /** Only the apps of one category (an `AppCategoryKey`). */
        data class Category(val key: String) : AppFilter
    }

    /** An app category and how many installed apps belong to it. */
    data class CategoryCount(val key: String, val count: Int)

    /**
     * UI Events from user interactions.
     */
    sealed class UiEvent {
        /** Screen opened with the route's [isInitialSetup] flag; triggers the first load (once). */
        data class OnScreenOpened(val isInitialSetup: Boolean) : UiEvent()

        /** User toggled an app's selection */
        data class OnAppToggled(val packageName: String, val isSelected: Boolean) : UiEvent()

        /** User clicked Select All / Deselect All (applies to currently filtered apps) */
        data object OnSelectAllToggled : UiEvent()

        /** User typed in search field */
        data class OnSearchQueryChanged(val query: String) : UiEvent()

        /** User picked a quick filter chip */
        data class OnFilterSelected(val filter: AppFilter) : UiEvent()

        /** User clicked Continue/Save button */
        data object OnContinueClicked : UiEvent()

        /** User clicked Back button (only available when accessed from settings) */
        data object OnBackClicked : UiEvent()

        /** User dismissed error */
        data object OnDismissError : UiEvent()

        /** Refresh the installed-app list silently, preserving the selection and list order */
        data object OnRefresh : UiEvent()
    }

    /**
     * One-time effects (navigation, actions).
     */
    sealed class UiEffect {
        /** Show error message */
        data class ShowError(val message: UiText) : UiEffect()
    }
}
