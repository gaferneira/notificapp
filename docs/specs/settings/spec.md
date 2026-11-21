# settings Specification

## Purpose

Defines the Settings screen: a sectioned surface for monitoring controls, integrations, appearance, data management, and app information.

## Requirements

### Requirement: Sectioned layout

Settings SHALL group its content into the sections Monitoring, Integrations, Appearance, Data, and About, in that order, each with an accessibility heading. All user-visible text SHALL come from string resources (en + es).

### Requirement: Pause monitoring

The Monitoring section SHALL include a "Pause monitoring" switch bound to the persisted global `monitoringPaused` preference, the same state controlled by the Quick Settings tile and the Home banner. While paused, new notifications SHALL NOT be captured, processed, or acted on.

#### Scenario: Pausing from Settings stops capture
- GIVEN monitoring is active
- WHEN the user turns the switch on
- THEN `monitoringPaused` is persisted as true and freshly posted notifications are not saved or processed

#### Scenario: State stays in sync across surfaces
- GIVEN monitoring is paused from the Quick Settings tile
- WHEN Settings or Home is shown
- THEN the switch is on and Home shows the paused banner

### Requirement: Monitoring status rows

The Monitoring section SHALL show notification-access status (with an enable action when revoked), a battery-optimization row (opening the system exemption settings, status refreshed on resume), and the monitored-apps summary linking to app selection.

### Requirement: Appearance

Settings SHALL offer Theme (System / Light / Dark) and Language (System / English / Spanish); both SHALL be persisted and applied live.

### Requirement: Data management

Settings SHALL offer notification retention (30 days / 90 days / Forever), enforced on app start and immediately when the setting changes (retention removes only the raw notifications; rule executions and extracted values stay until the user deletes them, see `data-deletion`); a "Backup & restore" row opening the encrypted backup screen (see `backup`); a storage usage summary; and "Clear all data" (see `data-deletion`).

### Requirement: About

Settings SHALL show the app version, a Privacy Policy link, and an open-source licenses link.

### Requirement: Local crash report

On an uncaught exception the app SHALL overwrite a single app-private file with a crash report (UTC timestamp, app versionName/versionCode, Android SDK, device manufacturer/model, thread name, stack trace) and then let the process die normally; it SHALL NOT include logs, rules, database data or notification content beyond what appears in the exception itself, and writing failures SHALL never throw from the handler. The About section SHALL show a "Last crash report" row only while a report exists, with a caption stating the report stays on the device and is shared only by choice, a "Share" action (system share sheet, `text/plain`, no hardcoded recipient) and a "Delete" action. Nothing is sent automatically; no permission or network code is involved.

#### Scenario: No crash, no row
- GIVEN no crash report exists
- WHEN Settings is shown
- THEN the "Last crash report" row is not displayed

#### Scenario: Sharing a report
- GIVEN a crash report exists
- WHEN the user taps Share
- THEN the system share sheet opens with the report text and nothing is sent unless the user picks a destination

#### Scenario: Deleting a report
- GIVEN a crash report exists
- WHEN the user taps Delete
- THEN the file is removed and the row disappears

#### Scenario: Writing fails
- GIVEN the report file cannot be written
- WHEN the app crashes
- THEN the handler swallows the failure and the previous default handler still runs
