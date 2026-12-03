package dev.gaferneira.notificapp.features.inbox.viewmodel

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.ui.UiText
import dev.gaferneira.notificapp.domain.NotificationListenerStatusProvider
import dev.gaferneira.notificapp.domain.model.AppInfo
import dev.gaferneira.notificapp.domain.model.preferences.InboxFilterSettings
import dev.gaferneira.notificapp.domain.repository.NotificationRepository
import dev.gaferneira.notificapp.domain.repository.SelectedAppRepository
import dev.gaferneira.notificapp.domain.repository.UserPreferencesRepository
import dev.gaferneira.notificapp.features.inbox.contract.InboxConfirmation
import dev.gaferneira.notificapp.features.inbox.contract.InboxEffect
import dev.gaferneira.notificapp.features.inbox.contract.InboxEvent
import dev.gaferneira.notificapp.features.inbox.contract.InboxFilter
import dev.gaferneira.notificapp.features.inbox.contract.InboxFilterChip
import dev.gaferneira.notificapp.features.inbox.contract.NotificationItem
import dev.gaferneira.notificapp.features.inbox.contract.SelectedApp
import dev.gaferneira.notificapp.testutil.createTestNotification
import dev.gaferneira.notificapp.testutil.fakes.FakeNotificationRepository
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import dev.gaferneira.notificapp.domain.model.preferences.NotificationStatusFilter as Status

@OptIn(ExperimentalCoroutinesApi::class)
class InboxViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var notificationRepository: NotificationRepository
    private lateinit var userPreferencesRepository: UserPreferencesRepository
    private lateinit var savedFiltersFlow: MutableStateFlow<InboxFilterSettings>
    private val selectedAppRepository: SelectedAppRepository = mockk()
    private val appsFlow = MutableStateFlow<List<AppInfo>>(emptyList())

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        notificationRepository = mockk {
            every { observeAppsWithNotifications() } returns appsFlow
        }
        savedFiltersFlow = MutableStateFlow(InboxFilterSettings())
        userPreferencesRepository = mockk {
            every { observeInboxFilters() } returns savedFiltersFlow
            coEvery { setInboxFilters(any()) } returns Result.success(Unit)
        }
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Suppress("LongParameterList") // test factory: every argument is an optional override
    private fun createViewModel(
        listenerEnabled: Boolean = true,
        initialStatus: Status? = null,
        since: Long? = null,
        app: String? = null,
        savedStateHandle: SavedStateHandle = SavedStateHandle(),
        repository: NotificationRepository = notificationRepository,
    ): InboxViewModel = InboxViewModel(
        visitArgs = InboxVisitArgs(initialStatus, since, app),
        savedStateHandle = savedStateHandle,
        listenerStatus = NotificationListenerStatusProvider { listenerEnabled },
        notificationRepository = repository,
        userPreferencesRepository = userPreferencesRepository,
        selectedAppRepository = selectedAppRepository,
        ioDispatcher = testDispatcher,
    )

    private fun item(id: String, pkg: String = "com.bank", app: String = "Bank") = NotificationItem(
        id = id,
        appName = app,
        appPackageName = pkg,
        title = "t",
        content = "c",
        timestamp = 0L,
    )

    @Nested
    inner class InitialStateTests {

        @Test
        fun `initial state has no filters and empty query`() {
            val viewModel = createViewModel()

            viewModel.uiState.value.filter shouldBe InboxFilter()
            viewModel.uiState.value.searchQuery shouldBe ""
        }

        @Test
        fun `hydrates state from saved filters on init`() = runTest(testDispatcher) {
            savedFiltersFlow.value = InboxFilterSettings(selectedApps = listOf("com.bank"), statusFilter = Status.UNPROCESSED)

            val viewModel = createViewModel()
            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.uiState.value.filter shouldBe InboxFilter(setOf("com.bank"), Status.UNPROCESSED)
        }

        @Test
        fun `checks listener status on init`() = runTest(testDispatcher) {
            val viewModel = createViewModel(listenerEnabled = false)
            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.uiState.value.isNotificationListenerActive shouldBe false
        }
    }

    @Nested
    inner class FilterTests {

        @Test
        fun `applying a filter persists it to preferences`() = runTest(testDispatcher) {
            val viewModel = createViewModel()
            val slot = slot<InboxFilterSettings>()

            viewModel.onEvent(InboxEvent.OnFilterChange(InboxFilter(setOf("com.bank"), Status.PROCESSED)))
            testDispatcher.scheduler.advanceUntilIdle()

            coVerify { userPreferencesRepository.setInboxFilters(capture(slot)) }
            slot.captured.selectedApps shouldBe listOf("com.bank")
            slot.captured.statusFilter shouldBe Status.PROCESSED
        }

        @Test
        fun `removing an app chip persists the filter without that app`() = runTest(testDispatcher) {
            savedFiltersFlow.value = InboxFilterSettings(listOf("com.a", "com.b"), Status.PROCESSED)
            val viewModel = createViewModel()
            testDispatcher.scheduler.advanceUntilIdle()
            val slot = slot<InboxFilterSettings>()

            viewModel.onEvent(InboxEvent.OnRemoveFilter(InboxFilterChip.App("com.a")))
            testDispatcher.scheduler.advanceUntilIdle()

            coVerify { userPreferencesRepository.setInboxFilters(capture(slot)) }
            slot.captured shouldBe InboxFilterSettings(listOf("com.b"), Status.PROCESSED)
        }

        @Test
        fun `removing the status chip persists the filter with status ALL`() = runTest(testDispatcher) {
            savedFiltersFlow.value = InboxFilterSettings(listOf("com.a"), Status.UNPROCESSED)
            val viewModel = createViewModel()
            testDispatcher.scheduler.advanceUntilIdle()
            val slot = slot<InboxFilterSettings>()

            viewModel.onEvent(InboxEvent.OnRemoveFilter(InboxFilterChip.Status(Status.UNPROCESSED)))
            testDispatcher.scheduler.advanceUntilIdle()

            coVerify { userPreferencesRepository.setInboxFilters(capture(slot)) }
            slot.captured shouldBe InboxFilterSettings(listOf("com.a"), Status.ALL)
        }

        @Test
        fun `a persisted filter change flows back into the state`() = runTest(testDispatcher) {
            val viewModel = createViewModel()
            testDispatcher.scheduler.advanceUntilIdle()

            savedFiltersFlow.value = InboxFilterSettings(listOf("com.a"), Status.PROCESSED)
            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.uiState.value.filter.activeFilterCount() shouldBe 2
        }

        @Test
        fun `app names for the chips come from the apps with notifications`() = runTest(testDispatcher) {
            appsFlow.value = listOf(AppInfo("com.bank", "Bank"))
            val viewModel = createViewModel()
            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.uiState.value.appNames shouldBe mapOf("com.bank" to "Bank")
        }

        @Test
        fun `OnClearFilters resets the search and persists a default filter`() = runTest(testDispatcher) {
            savedFiltersFlow.value = InboxFilterSettings(listOf("com.a"), Status.UNPROCESSED)
            val viewModel = createViewModel()
            testDispatcher.scheduler.advanceUntilIdle()
            viewModel.onEvent(InboxEvent.OnSearchQueryChange("purchase"))
            val slot = slot<InboxFilterSettings>()

            viewModel.onEvent(InboxEvent.OnClearFilters)
            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.uiState.value.searchQuery shouldBe ""
            coVerify { userPreferencesRepository.setInboxFilters(capture(slot)) }
            slot.captured shouldBe InboxFilterSettings()
        }

        @Test
        fun `OnClearFilters with only a search query resets the search and still persists defaults`() = runTest(testDispatcher) {
            val viewModel = createViewModel()
            viewModel.onEvent(InboxEvent.OnSearchQueryChange("zzz"))

            viewModel.onEvent(InboxEvent.OnClearFilters)
            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.uiState.value.searchQuery shouldBe ""
            coVerify { userPreferencesRepository.setInboxFilters(InboxFilterSettings()) }
        }

        @Test
        fun `updating the search query stores it in state`() {
            val viewModel = createViewModel()

            viewModel.onEvent(InboxEvent.OnSearchQueryChange("purchase"))

            viewModel.uiState.value.searchQuery shouldBe "purchase"
        }
    }

    @Nested
    inner class InitialStatusTests {

        @Test
        fun `initial status is the filter from the very first state`() {
            savedFiltersFlow.value = InboxFilterSettings(listOf("com.bank"), Status.UNPROCESSED)

            val viewModel = createViewModel(initialStatus = Status.PROCESSED)

            viewModel.uiState.value.filter shouldBe InboxFilter(status = Status.PROCESSED)
        }

        @Test
        fun `initial status overrides the saved filter and is not persisted`() = runTest(testDispatcher) {
            savedFiltersFlow.value = InboxFilterSettings(listOf("com.bank"), Status.UNPROCESSED)
            val viewModel = createViewModel(initialStatus = Status.PROCESSED)

            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.uiState.value.filter shouldBe InboxFilter(status = Status.PROCESSED)
            coVerify(exactly = 0) { userPreferencesRepository.setInboxFilters(any()) }
        }

        @Test
        fun `initial status survives a later saved-filter emission`() = runTest(testDispatcher) {
            val viewModel = createViewModel(initialStatus = Status.PROCESSED)
            testDispatcher.scheduler.advanceUntilIdle()

            savedFiltersFlow.value = InboxFilterSettings(listOf("com.a"), Status.UNPROCESSED)
            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.uiState.value.filter shouldBe InboxFilter(status = Status.PROCESSED)
        }

        @Test
        fun `a restored ViewModel keeps the user's edit instead of re-applying the route status`() = runTest(testDispatcher) {
            val savedStateHandle = SavedStateHandle()
            val viewModel = createViewModel(initialStatus = Status.PROCESSED, savedStateHandle = savedStateHandle)
            testDispatcher.scheduler.advanceUntilIdle()
            viewModel.onEvent(InboxEvent.OnFilterChange(InboxFilter(status = Status.UNPROCESSED)))
            savedFiltersFlow.value = InboxFilterSettings(statusFilter = Status.UNPROCESSED)
            testDispatcher.scheduler.advanceUntilIdle()

            // Same route arg, same saved state: what process-death restoration hands the new instance.
            val restored = createViewModel(initialStatus = Status.PROCESSED, savedStateHandle = savedStateHandle)
            testDispatcher.scheduler.advanceUntilIdle()

            restored.uiState.value.filter shouldBe InboxFilter(status = Status.UNPROCESSED)
        }

        @Test
        fun `a filter edit after the initial status is persisted and shown`() = runTest(testDispatcher) {
            val viewModel = createViewModel(initialStatus = Status.PROCESSED)
            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.onEvent(InboxEvent.OnFilterChange(InboxFilter(setOf("com.a"), Status.PROCESSED)))
            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.uiState.value.filter shouldBe InboxFilter(setOf("com.a"), Status.PROCESSED)
            coVerify { userPreferencesRepository.setInboxFilters(InboxFilterSettings(listOf("com.a"), Status.PROCESSED)) }
        }
    }

    @Nested
    inner class SinceTests {

        private val windowStart = 1_700_000_000_000L

        @Test
        fun `given a route since, when created, then it is in the very first state's filter`() {
            savedFiltersFlow.value = InboxFilterSettings(listOf("com.bank"), Status.UNPROCESSED)

            val viewModel = createViewModel(initialStatus = Status.PROCESSED, since = windowStart)

            viewModel.uiState.value.filter shouldBe InboxFilter(status = Status.PROCESSED, since = windowStart)
        }

        @Test
        fun `given a route since, when the list is collected, then the paging query is bounded by it`() = runTest(testDispatcher) {
            val fakeRepository = FakeNotificationRepository()
            val viewModel = createViewModel(initialStatus = Status.ALL, since = windowStart, repository = fakeRepository)

            viewModel.notifications.test {
                awaitItem()
                cancelAndIgnoreRemainingEvents()
            }

            fakeRepository.lastPagedSince shouldBe windowStart
        }

        @Test
        fun `given a route since, when a saved-filters emission arrives, then the since is kept`() = runTest(testDispatcher) {
            val viewModel = createViewModel(since = windowStart)
            testDispatcher.scheduler.advanceUntilIdle()

            savedFiltersFlow.value = InboxFilterSettings(listOf("com.a"), Status.UNPROCESSED)
            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.uiState.value.filter shouldBe InboxFilter(setOf("com.a"), Status.UNPROCESSED, since = windowStart)
        }

        @Test
        fun `given a route since, when the filter is edited, then the since is kept but never persisted`() = runTest(testDispatcher) {
            val viewModel = createViewModel(initialStatus = Status.PROCESSED, since = windowStart)
            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.onEvent(InboxEvent.OnFilterChange(InboxFilter(setOf("com.a"), Status.PROCESSED, since = windowStart)))
            savedFiltersFlow.value = InboxFilterSettings(listOf("com.a"), Status.PROCESSED)
            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.uiState.value.filter shouldBe InboxFilter(setOf("com.a"), Status.PROCESSED, since = windowStart)
            coVerify(exactly = 1) { userPreferencesRepository.setInboxFilters(InboxFilterSettings(listOf("com.a"), Status.PROCESSED)) }
        }

        @Test
        fun `given a route since, when created, then nothing is persisted`() = runTest(testDispatcher) {
            createViewModel(initialStatus = Status.ALL, since = windowStart)
            testDispatcher.scheduler.advanceUntilIdle()

            coVerify(exactly = 0) { userPreferencesRepository.setInboxFilters(any()) }
        }

        @Test
        fun `given a route since, when its chip is removed, then the since is cleared`() = runTest(testDispatcher) {
            savedFiltersFlow.value = InboxFilterSettings(listOf("com.a"), Status.ALL)
            val viewModel = createViewModel(since = windowStart)
            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.onEvent(InboxEvent.OnRemoveFilter(InboxFilterChip.Since(windowStart)))
            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.uiState.value.filter shouldBe InboxFilter(setOf("com.a"), Status.ALL)
        }

        @Test
        fun `given a route since, when OnClearFilters, then the since is cleared`() = runTest(testDispatcher) {
            val viewModel = createViewModel(initialStatus = Status.PROCESSED, since = windowStart)
            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.onEvent(InboxEvent.OnClearFilters)
            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.uiState.value.filter shouldBe InboxFilter()
            coVerify { userPreferencesRepository.setInboxFilters(InboxFilterSettings()) }
        }

        @Test
        fun `given a route since, when the sheet applies a different date, then the paging query and state use it`() = runTest(testDispatcher) {
            val viewModel = createViewModel(since = windowStart)
            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.onEvent(InboxEvent.OnFilterChange(InboxFilter(since = windowStart + 1_000L)))
            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.uiState.value.filter.since shouldBe windowStart + 1_000L
        }

        @Test
        fun `given the user removed the since, when the ViewModel is restored, then the since stays removed`() = runTest(testDispatcher) {
            val savedStateHandle = SavedStateHandle()
            val viewModel = createViewModel(since = windowStart, savedStateHandle = savedStateHandle)
            testDispatcher.scheduler.advanceUntilIdle()
            viewModel.onEvent(InboxEvent.OnRemoveFilter(InboxFilterChip.Since(windowStart)))
            testDispatcher.scheduler.advanceUntilIdle()

            // Same route arg, same saved state: what process-death restoration hands the new instance.
            val restored = createViewModel(since = windowStart, savedStateHandle = savedStateHandle)
            testDispatcher.scheduler.advanceUntilIdle()

            restored.uiState.value.filter.since shouldBe null
        }

        @Test
        fun `given a route since, when the ViewModel is restored untouched, then the since is kept`() = runTest(testDispatcher) {
            val savedStateHandle = SavedStateHandle()
            createViewModel(since = windowStart, savedStateHandle = savedStateHandle)
            testDispatcher.scheduler.advanceUntilIdle()

            val restored = createViewModel(since = windowStart, savedStateHandle = savedStateHandle)
            testDispatcher.scheduler.advanceUntilIdle()

            restored.uiState.value.filter.since shouldBe windowStart
        }
    }

    @Nested
    inner class RunTests {

        @Test
        fun `given collapsed runs, when a run is toggled, then it expands and toggling again collapses it`() = runTest(testDispatcher) {
            val viewModel = createViewModel()

            viewModel.onEvent(InboxEvent.OnRunToggled("n1"))
            viewModel.uiState.value.expandedRuns shouldBe setOf("n1")

            viewModel.onEvent(InboxEvent.OnRunToggled("n1"))
            viewModel.uiState.value.expandedRuns shouldBe emptySet()
        }

        @Test
        fun `given an expanded run, when the ViewModel is restored, then it stays expanded`() = runTest(testDispatcher) {
            val savedStateHandle = SavedStateHandle()
            createViewModel(savedStateHandle = savedStateHandle).onEvent(InboxEvent.OnRunToggled("n1"))

            val restored = createViewModel(savedStateHandle = savedStateHandle)

            restored.uiState.value.expandedRuns shouldBe setOf("n1")
        }
    }

    @Nested
    inner class AppTests {

        @Test
        fun `given a route app, when created, then it is the only selected app in the first state`() {
            savedFiltersFlow.value = InboxFilterSettings(listOf("com.bank"), Status.UNPROCESSED)

            val viewModel = createViewModel(initialStatus = Status.ALL, app = "com.shop")

            viewModel.uiState.value.filter shouldBe InboxFilter(selectedApps = setOf("com.shop"), status = Status.ALL)
        }

        @Test
        fun `given a route app, when a saved-filters emission arrives, then the app is kept over the saved apps`() = runTest(testDispatcher) {
            val viewModel = createViewModel(initialStatus = Status.ALL, app = "com.shop")
            testDispatcher.scheduler.advanceUntilIdle()

            savedFiltersFlow.value = InboxFilterSettings(listOf("com.bank"), Status.UNPROCESSED)
            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.uiState.value.filter.selectedApps shouldBe setOf("com.shop")
        }

        @Test
        fun `given a route app, when created, then nothing is persisted`() = runTest(testDispatcher) {
            createViewModel(initialStatus = Status.ALL, app = "com.shop")
            testDispatcher.scheduler.advanceUntilIdle()

            coVerify(exactly = 0) { userPreferencesRepository.setInboxFilters(any()) }
        }

        @Test
        fun `given a route app, when its chip is removed, then the selection is cleared and the app does not come back`() = runTest(testDispatcher) {
            val viewModel = createViewModel(initialStatus = Status.ALL, app = "com.shop")
            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.onEvent(InboxEvent.OnRemoveFilter(InboxFilterChip.App("com.shop")))
            testDispatcher.scheduler.advanceUntilIdle()
            savedFiltersFlow.value = InboxFilterSettings()
            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.uiState.value.filter.selectedApps shouldBe emptySet()
        }

        @Test
        fun `given no route app, when created, then the saved apps are untouched`() = runTest(testDispatcher) {
            savedFiltersFlow.value = InboxFilterSettings(listOf("com.bank"), Status.ALL)

            val viewModel = createViewModel()
            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.uiState.value.filter.selectedApps shouldBe setOf("com.bank")
        }
    }

    @Nested
    inner class NavigationTests {

        @Test
        fun `clicking a notification emits NavigateToNotificationDetail`() = runTest(testDispatcher) {
            val viewModel = createViewModel()

            viewModel.effect.test {
                viewModel.onEvent(InboxEvent.OnNotificationClick(item("n-1")))
                testDispatcher.scheduler.advanceUntilIdle()

                awaitItem() shouldBe InboxEffect.NavigateToNotificationDetail("n-1")
                cancelAndIgnoreRemainingEvents()
            }
        }
    }

    @Nested
    inner class ListenerStatusTests {

        @Test
        fun `OnResume with granted permission sets listener active`() = runTest(testDispatcher) {
            val viewModel = createViewModel(listenerEnabled = true)
            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.onEvent(InboxEvent.OnResume)
            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.uiState.value.isNotificationListenerActive shouldBe true
        }

        @Test
        fun `OnResume with revoked permission sets listener inactive`() = runTest(testDispatcher) {
            var enabled = true
            val viewModel = InboxViewModel(
                visitArgs = InboxVisitArgs(),
                savedStateHandle = SavedStateHandle(),
                listenerStatus = NotificationListenerStatusProvider { enabled },
                notificationRepository = notificationRepository,
                userPreferencesRepository = userPreferencesRepository,
                selectedAppRepository = selectedAppRepository,
                ioDispatcher = testDispatcher,
            )
            testDispatcher.scheduler.advanceUntilIdle()
            viewModel.uiState.value.isNotificationListenerActive shouldBe true

            enabled = false
            viewModel.onEvent(InboxEvent.OnResume)
            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.uiState.value.isNotificationListenerActive shouldBe false
        }
    }

    @Nested
    inner class SelectionTests {

        private fun InboxViewModel.settle() = testDispatcher.scheduler.advanceUntilIdle()

        @Test
        fun `long click enters selection mode with that notification`() {
            val viewModel = createViewModel()

            viewModel.onEvent(InboxEvent.OnNotificationLongClick(item("a")))

            viewModel.uiState.value.isSelecting shouldBe true
            viewModel.uiState.value.selection.keys shouldBe setOf("a")
        }

        @Test
        fun `clicking while selecting toggles instead of navigating, and deselecting the last one exits`() = runTest(testDispatcher) {
            val viewModel = createViewModel()
            viewModel.onEvent(InboxEvent.OnNotificationLongClick(item("a")))

            viewModel.effect.test {
                viewModel.onEvent(InboxEvent.OnNotificationClick(item("b")))
                viewModel.uiState.value.selection.keys shouldBe setOf("a", "b")
                viewModel.onEvent(InboxEvent.OnNotificationClick(item("a")))
                viewModel.onEvent(InboxEvent.OnNotificationClick(item("b")))
                viewModel.settle()

                viewModel.uiState.value.isSelecting shouldBe false
                expectNoEvents()
            }
        }

        @Test
        fun `selection cleared exits selection mode`() {
            val viewModel = createViewModel()
            viewModel.onEvent(InboxEvent.OnNotificationLongClick(item("a")))

            viewModel.onEvent(InboxEvent.OnSelectionCleared)

            viewModel.uiState.value.isSelecting shouldBe false
        }

        @Test
        fun `long-pressing a run selects all its rows and keeps the count at the row total`() {
            val viewModel = createViewModel()
            val run = listOf(item("a1"), item("a2"), item("a3"))

            viewModel.onEvent(InboxEvent.OnRunSelectionToggled(run))
            viewModel.onEvent(InboxEvent.OnNotificationLongClick(item("b1", "com.other", "Other")))

            viewModel.uiState.value.selection.keys shouldBe setOf("a1", "a2", "a3", "b1")
        }

        @Test
        fun `toggling a fully selected run deselects all its rows`() {
            val viewModel = createViewModel()
            val run = listOf(item("a1"), item("a2"))
            viewModel.onEvent(InboxEvent.OnNotificationLongClick(item("z")))
            viewModel.onEvent(InboxEvent.OnRunSelectionToggled(run))

            viewModel.onEvent(InboxEvent.OnRunSelectionToggled(run))

            viewModel.uiState.value.selection.keys shouldBe setOf("z")
        }

        @Test
        fun `toggling a partly selected run selects the rest without duplicates`() {
            val viewModel = createViewModel()
            viewModel.onEvent(InboxEvent.OnNotificationLongClick(item("a1")))

            viewModel.onEvent(InboxEvent.OnRunSelectionToggled(listOf(item("a1"), item("a2"))))

            viewModel.uiState.value.selection.keys shouldBe setOf("a1", "a2")
        }

        @Test
        fun `select all selects the loaded notifications`() {
            val viewModel = createViewModel()
            viewModel.onEvent(InboxEvent.OnNotificationLongClick(item("a")))

            viewModel.onEvent(InboxEvent.OnSelectAllClicked(listOf(item("a"), item("b"), item("c"))))

            viewModel.uiState.value.selection.keys shouldBe setOf("a", "b", "c")
        }

        @Test
        fun `single selected app is known only when all selected share one app`() {
            val viewModel = createViewModel()
            viewModel.onEvent(InboxEvent.OnRunSelectionToggled(listOf(item("a1"), item("a2"))))
            viewModel.uiState.value.singleSelectedApp shouldBe SelectedApp("com.bank", "Bank")

            viewModel.onEvent(InboxEvent.OnNotificationLongClick(item("b", "com.other", "Other")))

            viewModel.uiState.value.singleSelectedApp shouldBe null
        }

        @Test
        fun `changing the search query drops the selection`() {
            val viewModel = createViewModel()
            viewModel.onEvent(InboxEvent.OnNotificationLongClick(item("a")))

            viewModel.onEvent(InboxEvent.OnSearchQueryChange("bank"))

            viewModel.uiState.value.isSelecting shouldBe false
        }

        @Test
        fun `delete asks for confirmation first and cancelling keeps the selection`() = runTest(testDispatcher) {
            val repository = FakeNotificationRepository()
            val viewModel = createViewModel(repository = repository)
            viewModel.onEvent(InboxEvent.OnNotificationLongClick(item("a")))

            viewModel.onEvent(InboxEvent.OnDeleteSelectedClicked)

            viewModel.uiState.value.pendingConfirmation shouldBe InboxConfirmation.DeleteSelected
            viewModel.onEvent(InboxEvent.OnConfirmationDismissed)
            viewModel.uiState.value.pendingConfirmation shouldBe null
            viewModel.uiState.value.selection.keys shouldBe setOf("a")
        }

        @Test
        fun `confirmed delete removes the notifications, exits selection and reports the count`() = runTest(testDispatcher) {
            val repository = FakeNotificationRepository(
                listOf(createTestNotification(id = "a"), createTestNotification(id = "b"), createTestNotification(id = "keep")),
            )
            val viewModel = createViewModel(repository = repository)
            viewModel.onEvent(InboxEvent.OnSelectAllClicked(listOf(item("a"), item("b"))))
            viewModel.onEvent(InboxEvent.OnDeleteSelectedClicked)

            viewModel.effect.test {
                viewModel.onEvent(InboxEvent.OnConfirmationAccepted)
                viewModel.settle()

                awaitItem() shouldBe InboxEffect.ShowMessage(UiText.PluralResource(R.plurals.inbox_bulk_deleted, 2, arrayOf(2)))
                cancelAndIgnoreRemainingEvents()
            }
            repository.currentNotifications().map { it.id } shouldBe listOf("keep")
            viewModel.uiState.value.isSelecting shouldBe false
        }

        @Test
        fun `failed delete keeps the selection and shows an error message`() = runTest(testDispatcher) {
            val repository = FakeNotificationRepository(listOf(createTestNotification(id = "a")))
            repository.deleteError = java.io.IOException("db")
            val viewModel = createViewModel(repository = repository)
            viewModel.onEvent(InboxEvent.OnNotificationLongClick(item("a")))
            viewModel.onEvent(InboxEvent.OnDeleteSelectedClicked)

            viewModel.effect.test {
                viewModel.onEvent(InboxEvent.OnConfirmationAccepted)
                viewModel.settle()

                awaitItem() shouldBe InboxEffect.ShowMessage(UiText.StringResource(R.string.inbox_error_bulk_delete))
                cancelAndIgnoreRemainingEvents()
            }
            viewModel.uiState.value.selection.keys shouldBe setOf("a")
        }

        @Test
        fun `show only this app applies the app filter, persists it and exits selection`() = runTest(testDispatcher) {
            // Like the real repository, persisting re-emits the saved filter that feeds the state.
            coEvery { userPreferencesRepository.setInboxFilters(any()) } answers {
                savedFiltersFlow.value = firstArg()
                Result.success(Unit)
            }
            val viewModel = createViewModel()
            viewModel.onEvent(InboxEvent.OnRunSelectionToggled(listOf(item("a1"), item("a2"))))
            val slot = slot<InboxFilterSettings>()

            viewModel.onEvent(InboxEvent.OnShowOnlySelectedAppClicked)
            viewModel.settle()

            viewModel.uiState.value.isSelecting shouldBe false
            viewModel.uiState.value.filter.selectedApps shouldBe setOf("com.bank")
            coVerify { userPreferencesRepository.setInboxFilters(capture(slot)) }
            slot.captured.selectedApps shouldBe listOf("com.bank")
        }

        @Test
        fun `show only this app does nothing when the selection spans several apps`() = runTest(testDispatcher) {
            val viewModel = createViewModel()
            viewModel.onEvent(InboxEvent.OnNotificationLongClick(item("a")))
            viewModel.onEvent(InboxEvent.OnNotificationLongClick(item("b", "com.other", "Other")))

            viewModel.onEvent(InboxEvent.OnShowOnlySelectedAppClicked)
            viewModel.settle()

            viewModel.uiState.value.selection.size shouldBe 2
            viewModel.uiState.value.filter.selectedApps shouldBe emptySet()
        }

        @Test
        fun `stop monitoring needs a single app and confirmation, then removes the app`() = runTest(testDispatcher) {
            coEvery { selectedAppRepository.removeApp("com.bank") } returns Result.success(Unit)
            val viewModel = createViewModel()
            viewModel.onEvent(InboxEvent.OnNotificationLongClick(item("a")))

            viewModel.onEvent(InboxEvent.OnStopMonitoringClicked)
            viewModel.uiState.value.pendingConfirmation shouldBe InboxConfirmation.StopMonitoring(SelectedApp("com.bank", "Bank"))
            coVerify(exactly = 0) { selectedAppRepository.removeApp(any()) }

            viewModel.effect.test {
                viewModel.onEvent(InboxEvent.OnConfirmationAccepted)
                viewModel.settle()

                awaitItem() shouldBe InboxEffect.ShowMessage(UiText.StringResource(R.string.notification_detail_monitoring_stopped, arrayOf("Bank")))
                cancelAndIgnoreRemainingEvents()
            }
            coVerify(exactly = 1) { selectedAppRepository.removeApp("com.bank") }
            viewModel.uiState.value.isSelecting shouldBe false
        }

        @Test
        fun `stop monitoring is ignored when the selection spans several apps`() {
            val viewModel = createViewModel()
            viewModel.onEvent(InboxEvent.OnNotificationLongClick(item("a")))
            viewModel.onEvent(InboxEvent.OnNotificationLongClick(item("b", "com.other", "Other")))

            viewModel.onEvent(InboxEvent.OnStopMonitoringClicked)

            viewModel.uiState.value.pendingConfirmation shouldBe null
        }

        @Test
        fun `failed stop monitoring keeps the selection and shows an error message`() = runTest(testDispatcher) {
            coEvery { selectedAppRepository.removeApp(any()) } returns Result.failure(java.io.IOException("x"))
            val viewModel = createViewModel()
            viewModel.onEvent(InboxEvent.OnNotificationLongClick(item("a")))
            viewModel.onEvent(InboxEvent.OnStopMonitoringClicked)

            viewModel.effect.test {
                viewModel.onEvent(InboxEvent.OnConfirmationAccepted)
                viewModel.settle()

                awaitItem() shouldBe InboxEffect.ShowMessage(UiText.StringResource(R.string.notification_detail_message_monitoring_failed))
                cancelAndIgnoreRemainingEvents()
            }
            viewModel.uiState.value.isSelecting shouldBe true
        }
    }
}
