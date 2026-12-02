package dev.gaferneira.notificapp.features.inbox.ui

import android.content.res.Configuration
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.paging.PagingData
import androidx.paging.compose.collectAsLazyPagingItems
import dev.gaferneira.notificapp.core.designsystem.component.FilterEmptyState
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.features.inbox.contract.InboxFilter
import dev.gaferneira.notificapp.features.inbox.contract.InboxFilterContract
import dev.gaferneira.notificapp.features.inbox.contract.InboxFilterContract.AppOption
import dev.gaferneira.notificapp.features.inbox.contract.InboxListItem
import dev.gaferneira.notificapp.features.inbox.contract.InboxOutcome
import dev.gaferneira.notificapp.features.inbox.contract.InboxUiState
import dev.gaferneira.notificapp.features.inbox.contract.NotificationItem
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.flowOf
import java.time.Instant
import java.time.ZoneId
import dev.gaferneira.notificapp.domain.model.preferences.NotificationStatusFilter as Status

private const val HOUR_MS = 60 * 60 * 1000L
private const val DAY_MS = 24 * HOUR_MS

private fun notification(
    app: String,
    title: String,
    content: String,
    ageMs: Long,
    outcome: InboxOutcome = InboxOutcome.NotHandled,
) = NotificationItem(
    id = title,
    appName = app,
    appPackageName = "com.example.${app.lowercase()}",
    title = title,
    content = content,
    timestamp = System.currentTimeMillis() - ageMs,
    outcome = outcome,
)

private fun dayOf(ageMs: Long): InboxListItem.DayHeader = InboxListItem.DayHeader(
    Instant.ofEpochMilli(System.currentTimeMillis() - ageMs).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay(),
)

private fun row(item: NotificationItem) = InboxListItem.NotificationRow(item)

/** Today, yesterday and an older day, with every outcome: handled, dry run only, failed, not handled and a very long title. */
private val sampleItems = listOf(
    dayOf(0),
    row(notification("Bank", "Card purchase 42.50", "You spent 42.50 at Corner Cafe on card ending 1234", HOUR_MS / 4, InboxOutcome.Handled(2))),
    row(notification("Courier", "Out for delivery", "Your parcel arrives today between 14:00 and 16:00", HOUR_MS, InboxOutcome.Failed)),
    row(notification("Chat", "Alex", "Are we still meeting at 8?", 2 * HOUR_MS)),
    dayOf(DAY_MS),
    row(notification("Calendar", "Meeting reminder", "Your meeting starts in 15 minutes", DAY_MS, InboxOutcome.DryRunOnly)),
    row(
        notification(
            "Newsletter",
            "A very long notification title that cannot possibly fit on a single line of the compact row",
            "Preview text that is also far too long to be displayed in full on one line",
            DAY_MS + HOUR_MS,
            InboxOutcome.Handled(1),
        ),
    ),
    dayOf(5 * DAY_MS),
    row(notification("Shop", "Order shipped", "Order #1234 is on its way", 5 * DAY_MS)),
)

@Composable
private fun ListPreviewContent(uiState: InboxUiState = InboxUiState(), items: List<InboxListItem> = sampleItems) {
    NotificappTheme {
        InboxScreenContent(
            uiState = uiState,
            notifications = flowOf(PagingData.from(items)).collectAsLazyPagingItems(),
            onEvent = {},
            navigateTo = { _, _ -> },
            navigateBack = {},
        )
    }
}

/** The header above a state, as the screen shows it. */
@Composable
private fun StatePreviewContent(uiState: InboxUiState = InboxUiState(), state: @Composable () -> Unit) {
    NotificappTheme {
        val tokens = NotificappTheme.tokens
        Column(modifier = Modifier.fillMaxSize().padding(tokens.spacing.gutter)) {
            InboxHeader(uiState = uiState, onEvent = {}, onEnableAccessClick = {})
            state()
        }
    }
}

@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Large font", showBackground = true, fontScale = 1.6f)
@Composable
private fun InboxListPreview() = ListPreviewContent()

@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun InboxFilteredListPreview() = ListPreviewContent(
    uiState = InboxUiState(
        filter = InboxFilter(selectedApps = setOf("com.example.bank"), status = Status.PROCESSED, since = System.currentTimeMillis() - 7 * DAY_MS),
        appNames = mapOf("com.example.bank" to "Bank"),
    ),
    items = sampleItems.take(2),
)

@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Large font", showBackground = true, fontScale = 1.6f)
@Composable
private fun InboxLoadingPreview() = StatePreviewContent { LoadingState() }

@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Large font", showBackground = true, fontScale = 1.6f)
@Composable
private fun InboxErrorPreview() = StatePreviewContent { ErrorState(onRetry = {}) }

@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Large font", showBackground = true, fontScale = 1.6f)
@Composable
internal fun InboxEmptyPreview() = StatePreviewContent {
    EmptyState(isNotificationListenerActive = true, onEnableAccessClick = {})
}

@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Large font", showBackground = true, fontScale = 1.6f)
@Composable
private fun InboxNoResultsPreview() = StatePreviewContent(
    uiState = InboxUiState(searchQuery = "parcel", filter = InboxFilter(status = Status.UNPROCESSED)),
) { FilterEmptyState(onClearFilters = {}) }

@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Large font", showBackground = true, fontScale = 1.6f)
@Composable
private fun InboxPermissionPreview() = StatePreviewContent(
    uiState = InboxUiState(isNotificationListenerActive = false),
) { EmptyState(isNotificationListenerActive = false, onEnableAccessClick = {}) }

@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun InboxAppendStatesPreview() = StatePreviewContent {
    AppendLoading()
    AppendError(onRetry = {})
}

// region Filter sheet

private val previewApps = persistentListOf(
    AppOption("com.ica", "ICA", 42),
    AppOption("com.klarna.app", "Klarna", 7),
    AppOption("se.postnord.mobile", "PostNord", 1),
)

@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Large font", showBackground = true, fontScale = 1.6f, heightDp = 720)
@Composable
private fun InboxFilterSheetPreview() {
    NotificappTheme {
        InboxFilterSheetContent(
            uiState = InboxFilterContract.UiState(
                draft = InboxFilter(selectedApps = setOf("com.ica"), status = Status.UNPROCESSED),
                withNotificationsApps = previewApps,
                selectedApps = persistentListOf(previewApps.first()),
                hasAppOptions = true,
                matchCount = 12,
            ),
            onEvent = {},
        )
    }
}

@Preview(name = "Many apps, long names", showBackground = true)
@Composable
private fun InboxFilterSheetManyAppsPreview() {
    val many = List(12) { AppOption("com.app$it", "A rather long application display name number $it", it) }
    NotificappTheme {
        InboxFilterSheetContent(
            uiState = InboxFilterContract.UiState(
                draft = InboxFilter(selectedApps = many.map { it.packageName }.toSet()),
                withNotificationsApps = many.filter { it.notificationCount > 0 }.toImmutableList(),
                selectedApps = many.toImmutableList(),
                hasAppOptions = true,
                matchCount = 66,
            ),
            onEvent = {},
        )
    }
}

@Preview(name = "Empty", showBackground = true)
@Composable
private fun InboxFilterSheetEmptyPreview() {
    NotificappTheme {
        InboxFilterSheetContent(uiState = InboxFilterContract.UiState(), onEvent = {})
    }
}

// endregion
