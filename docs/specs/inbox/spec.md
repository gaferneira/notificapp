# inbox Specification

## Purpose

Defines the Inbox: the list of captured notifications, newest first, grouped by day, each showing what the rules did with it, plus its search, quick filters and states. It does not cover the filter sheet's draft logic (see `InboxFilterBottomSheetViewModel`), notification detail (`notification-detail`) or the shared filtered-empty component (`filtered-list-empty-state`).

## Requirements

### Requirement: Day-grouped list

The system SHALL list notifications newest first, opening each calendar day (device time zone) with a header reading "Today", "Yesterday" or a locale-aware date ("Mon, 30 Nov", with the year when it is not the current one). Rows of one day MUST be drawn as one bordered card (rounded top and bottom, inset dividers between rows, no gaps or doubled edges). A row MUST show the time (locale short time), never the date.

#### Scenario: Rows under a day header
- **GIVEN** notifications captured today, yesterday and five days ago
- **WHEN** the Inbox is shown
- **THEN** three headers ("Today", "Yesterday", a date) each open their day's card
- **AND** every row shows only its time

### Requirement: Compact row and outcome indicator

Each row SHALL show the app icon, the title (one line) with the time, and "App · content preview" (one line). A trailing indicator MUST show what the rules did, with icon and label together: handled (green check, "N rules"), dry run only (amber flask, "Dry run"), any failed action (red alert, "Failed"). A notification no rule touched MUST show no indicator. Precedence: failed, then handled, then dry run only. Tapping a row opens Notification Detail.

#### Scenario: Failed action wins
- **GIVEN** a notification handled by one rule whose action failed
- **WHEN** the Inbox is shown
- **THEN** its row shows "Failed" and not "1 rule"

#### Scenario: Dry run only
- **GIVEN** a notification matched only by rules in dry-run mode
- **WHEN** the Inbox is shown
- **THEN** its row shows "Dry run" and it counts as not handled for the status filter

### Requirement: Outcome loaded with the page

The outcome summary (applied rule count, any failed action, dry run only) MUST come from the paging query itself, with no per-row lookup and no schema change.

### Requirement: Quick filters

The system SHALL show a search field and a chip row: All / Handled / Not handled (single-select, applying and persisting the same filter as the filter sheet), followed by a dismissible chip for an active "Since" window and for each selected app. Each dismissible chip MUST describe itself as "Remove filter <label>" and remove only that filter. The top bar MUST show "Inbox", a back arrow and a filter button badged with the number of active filter dimensions.

#### Scenario: Choosing Handled
- **GIVEN** the Inbox with no status filter
- **WHEN** the user taps "Handled"
- **THEN** "Handled" is selected and only handled notifications are listed

#### Scenario: Removing the app chip
- **GIVEN** the Inbox filtered to one app
- **WHEN** the user taps the app chip
- **THEN** the app filter is cleared and the other filters stay

### Requirement: States

The Inbox SHALL show a layout-matched skeleton while loading, an error card with Retry when the first page fails (a failed later page shows a tappable retry row under the list), "No notifications yet" when nothing was captured and no filter or search is active, and "Nothing matches your filters" with "Clear filters" otherwise. While notification access is off, an attention row at the top MUST open the system settings to turn it on.

#### Scenario: Access revoked
- **GIVEN** notification access is off
- **WHEN** the Inbox is shown
- **THEN** the attention row "Notification access is off. Tap to turn it on." is visible
