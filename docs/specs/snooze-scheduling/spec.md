## Purpose

Defines how snooze modes work and how the Android OS-native snoozing mechanism is configured for different use cases: fixed-duration snoops (the shipped behavior) and scheduled checkpoints (single daily or recurring digest windows).

## Requirements

### Requirement: Duration-mode snoozing uses the native OS snooze
The system SHALL snooze notifications using `NotificationListenerService.snoozeNotification(sbnKey, durationMs)`. In `DURATION` mode this is the only scheduling mechanism involved — the OS owns hiding and re-posting the notification after the given duration; the app does not track or reschedule it.

#### Scenario: Notification hidden and reappears after the OS-managed duration
- **WHEN** a notification is snoozed for a duration in `DURATION` mode
- **THEN** the notification disappears from the shade
- **AND** it reappears automatically once the OS's snooze duration elapses, with no app-side scheduling involved

### Requirement: Scheduled mode — single daily checkpoint
The system SHALL support configuring a `SCHEDULED` snooze with a start time (hour and minute) and no interval, meaning exactly one checkpoint per day. A match before that time on a given day SHALL be snoozed until that time; a match at or after that time SHALL be snoozed until the same time on the next day.

#### Scenario: Match before today's start time
- **WHEN** a notification matches a `SCHEDULED`-mode snooze configured with start time 09:00 and no interval
- **AND** the current time is before 09:00
- **THEN** the notification is snoozed until 09:00 today

#### Scenario: Match after today's start time rolls to tomorrow
- **WHEN** a notification matches a `SCHEDULED`-mode snooze configured with start time 09:00 and no interval
- **AND** the current time is at or after 09:00
- **THEN** the notification is snoozed until 09:00 tomorrow

### Requirement: Scheduled mode — recurring checkpoints within a window
The system SHALL support configuring a `SCHEDULED` snooze with a start time, a repeat interval (in minutes), and a window end time. A match at or after the start time and before the window end SHALL be snoozed until the next `start + k × interval` checkpoint. A match at or after the window end SHALL NOT be snoozed — it passes through immediately, unmodified.

#### Scenario: Match inside the recurrence window
- **WHEN** a notification matches a `SCHEDULED`-mode snooze configured with start 09:00, interval 60 minutes, window end 18:00
- **AND** the current time is 09:30
- **THEN** the notification is snoozed until 10:00

#### Scenario: Match at or after the window end
- **WHEN** a notification matches a `SCHEDULED`-mode snooze configured with start 09:00, interval 60 minutes, window end 18:00
- **AND** the current time is 18:15
- **THEN** the notification is not snoozed and passes through immediately

### Requirement: Scheduled checkpoint release is not immediately re-batched
Because a re-posted (checkpoint-released) notification re-enters rule evaluation like any other post, the system SHALL track which notifications are expected to reappear from a scheduled release and SHALL NOT re-snooze that specific reappearance to the next checkpoint. The tracking SHALL be keyed by the notification's system key (`sbnKey`) and consumed (cleared) on the first post event observed for that key after a schedule was set.

#### Scenario: Checkpoint release shows the notification
- **WHEN** a `SCHEDULED`-mode snooze reaches its checkpoint and the OS reposts the notification
- **THEN** the reappearance is recognized as the expected release
- **AND** the notification is left visible, not re-snoozed to the next checkpoint

#### Scenario: A genuinely new match after a release is batched normally
- **WHEN** a new notification for the same app arrives after a previous scheduled release was already consumed
- **THEN** it is treated as a fresh match and snoozed until the next applicable checkpoint per the configured schedule

### Requirement: Throttle mode delivers the first match and opens a window
The system SHALL support a `THROTTLE` snooze mode configured with a window duration (5m / 10m / 30m / 1h / custom). When a rule with an enabled `THROTTLE`-mode action matches and no prior delivery is recorded for that rule+app scope within the window, the match SHALL deliver (post normally) and start a new window timed from that delivery.

#### Scenario: First-ever match always delivers
- **WHEN** a `THROTTLE`-mode rule+app scope has no prior recorded delivery
- **THEN** the match delivers immediately
- **AND** a new window opens starting at that delivery time

#### Scenario: Match after the window has elapsed delivers and reopens
- **WHEN** a match arrives for a rule+app scope whose last delivery was strictly before `now - window`
- **THEN** the match delivers
- **AND** a fresh window opens from this new delivery

### Requirement: Throttle mode drops matches within an open window
Every match for the same rule+app scope arriving after the first delivery and before the window elapses SHALL be dropped (via `cancel()`) and SHALL NOT extend, reschedule, or queue the window; the original window's end time SHALL NOT change until the next delivered match reopens it.

#### Scenario: Match strictly inside the window is dropped
- **WHEN** a match arrives for a rule+app scope whose last delivery was less than `window` ago
- **THEN** the match is dropped
- **AND** the window's end time is unchanged

#### Scenario: Match exactly at the window boundary delivers
- **WHEN** a match arrives at exactly `lastDelivery + window`
- **THEN** the window is treated as elapsed
- **AND** the match delivers and opens a fresh window

### Requirement: Throttle scope is per rule and source app
Throttle state SHALL be scoped to the combination of rule ID and source app package, so each app a rule targets keeps an independent window/timer. A burst of matches from one app SHALL NOT suppress matches from a different app under the same rule.

#### Scenario: Independent windows per targeted app
- **WHEN** a `THROTTLE`-mode rule targets apps A and B
- **AND** app A delivers and opens its window
- **THEN** a concurrent match from app B still delivers, unaffected by app A's window

#### Scenario: Unresolvable source package falls back to rule-only scope
- **WHEN** a notification's source package cannot be resolved
- **THEN** the system SHALL use a rule-only scope key (no app component) for that match's throttle check
- **AND** throttling still functions deterministically for that fallback scope

### Requirement: Throttle check-and-set is atomic under concurrent matches
When two or more matches for the same rule+app scope arrive near-simultaneously while no window is open, the system SHALL guarantee that exactly one match wins the check-and-set and delivers; all others SHALL observe the newly-opened window and be dropped.

#### Scenario: Concurrent near-simultaneous matches
- **WHEN** two matches for the same rule+app scope with no open window are evaluated concurrently
- **THEN** exactly one of them delivers and opens the window
- **AND** the other is dropped as if it arrived inside that window

### Requirement: Throttle state persists across restart
Throttle state SHALL be durable across app/process restart using the hybrid in-memory-plus-database-lookback tracker: the in-memory map is the fast path, and a DB lookback (last delivered execution for the rule+app scope) backs it after a restart clears memory. A window open before restart SHALL still suppress matches after restart, for its remaining duration.

#### Scenario: Restart mid-window still suppresses
- **WHEN** the process restarts while a throttle window is open for a rule+app scope
- **AND** a match for that scope arrives before the window would have elapsed
- **THEN** the DB lookback recovers the last delivery time
- **AND** the match is dropped

### Requirement: Editing throttle config resets the timer
Editing the throttle window duration, or disabling and then re-enabling the `THROTTLE` action, SHALL reset that rule+app scope's timer so the next match after the edit always delivers, regardless of any window that was in flight at the time of the edit.

#### Scenario: Changing the window duration resets the timer
- **WHEN** a user edits the window duration of an enabled `THROTTLE` action while a window is open
- **AND** a new match arrives for that rule+app scope after the edit
- **THEN** the match delivers
- **AND** a fresh window opens under the new duration

#### Scenario: Disable then re-enable resets the timer
- **WHEN** a user disables a `THROTTLE` action and re-enables it while a window would otherwise still be open
- **AND** a new match arrives for that rule+app scope after re-enabling
- **THEN** the match delivers
- **AND** a fresh window opens
