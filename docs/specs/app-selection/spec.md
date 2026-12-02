# app-selection Specification

## Purpose

Defines the monitored-apps picker: how the user finds, filters and selects the installed apps Notificapp monitors, in both onboarding (initial setup) and when reopened from Settings or a rule health check. Opt-in and routing rules live in `onboarding`; which apps may appear lives in `rule-app-scope`.

## Requirements

### Requirement: Two presentations of one screen
In initial setup the screen SHALL show the onboarding step dots (step 3 of 3), the title and subtitle, and a "Continue" action, with no back bar. When opened from Settings or a rule health check it SHALL show a back bar titled "Monitored apps" and a "Save (N selected)" action instead of the setup header. The action SHALL be disabled while nothing is selected, with a muted hint saying at least one app is needed.

#### Scenario: Settings mode
- GIVEN the picker opened from Settings with 2 apps selected
- THEN the back bar and "Save (2 selected)" are shown and the setup header is not

### Requirement: Search and category filter
A search field and a row of single-select chips SHALL stay fixed above the list: "All", "Selected" (with the selection count), and one chip per app category present among the installed apps (Email, Messaging, Financial, Shopping, Transport), each with its count. Search matches app name or package name, case-insensitively, and combines with the chip. When the combination matches nothing the screen SHALL show the shared "nothing matches your filters" state whose action clears both the search and the chip; when no apps are installed at all it SHALL show a plain empty message.

#### Scenario: Category chip narrows the list
- GIVEN apps in Email and Messaging
- WHEN the user selects the Messaging chip
- THEN only Messaging apps are listed and the chip is shown selected

### Requirement: Selecting apps
Each row (icon, name, category) SHALL be one checkbox target that toggles that app. "Select all" in the bottom bar SHALL apply to the apps currently visible (after search and chip) and read "Deselect all" once every visible app is selected; it is disabled when no app is visible. The bottom bar SHALL show the selection count, and a note that data is processed locally on the device.

#### Scenario: Select all applies to visible apps
- GIVEN the Messaging chip is active
- WHEN the user taps "Select all"
- THEN only the visible Messaging apps become selected

### Requirement: Loading and failure
While loading, a layout-matched skeleton SHALL stand in for the list, announced as "Loading apps". If loading fails, an error card with the reason and a Retry action SHALL replace the list. Returning to the screen SHALL silently refresh the installed-app list, preserving the selection.
