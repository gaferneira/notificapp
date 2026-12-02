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

### Requirement: Chronological app runs

Inside each day the system SHALL group only consecutive notifications of the same app: a header (small app icon and name) opens each run, and the run's rows are drawn as one card. When another app's notification sits between two notifications of an app, the second one starts a new run (A, A, B, A shows three runs; A, A, A shows one). Runs are computed over the time-ordered paged stream, so they MUST NOT split at a page boundary, and a new day always opens a new run.

#### Scenario: Interleaved apps
- **GIVEN** today's notifications, newest first, from apps A, A, B, A
- **WHEN** the Inbox is shown
- **THEN** three app headers (A, B, A) open three cards of 2, 1 and 1 rows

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

The system SHALL show a search field and a chip row: All / Handled / Not handled (single-select, applying and persisting the same filter as the filter sheet), followed by a dismissible chip for an active "Since" date and for each selected app. Each dismissible chip MUST describe itself as "Remove filter <label>" and remove only that filter. The top bar MUST show "Inbox", a back arrow and a filter button badged with the number of active filter dimensions.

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

### Requirement: Editable Since date

The filter sheet SHALL include a "Since" section showing the current lower date bound (or "Any date") with a date picker to change it (the start of the picked day, device time zone) and a control to remove it. The bound is seeded by the route (e.g. Home's "Last 7 days" tiles), applies with the rest of the sheet's draft, and is never persisted with the saved filter. Clear all in the sheet MUST reset it together with status and apps, and the sheet's live count MUST honor the drafted date.

#### Scenario: Changing the date
- **GIVEN** the Inbox opened from "Last 7 days"
- **WHEN** the user picks another date in the filter sheet and applies
- **THEN** the Since chip shows the new date and the list only has notifications from that day on

#### Scenario: Clearing the date
- **GIVEN** an active Since date
- **WHEN** the user taps Clear all in the sheet, or the chip's remove control
- **THEN** the date bound is gone and no Since chip is shown
