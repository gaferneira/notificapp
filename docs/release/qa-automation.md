# Android QA automation plan

**Status: proposed.** The notification fixture APK and end-to-end tests described here are not implemented yet. See [manual QA](manual-qa.md) for the current release checklist.

## Use a real notification fixture

Build a small, separately installable Android app for QA with its own package and launcher entry. It should use [Android's normal notification APIs](https://developer.android.com/develop/ui/compose/notifications/create-notification), create a notification channel, and request posting permission where required. Start with three controls: **Post bank alert**, **Send five chat alerts**, and **Clear test alerts**. Use only synthetic text and make it possible to give each run a distinct marker. Do not ship the fixture with Notificapp, connect it to real accounts, or add production test hooks.

Select the fixture from Notificapp's app picker and grant Notificapp notification access on the test device. This exercises the real path from a separate posting app through Android's [notification listener](https://developer.android.com/reference/android/service/notification/NotificationListenerService) to Notificapp's rules and storage. `adb shell cmd notification post` is useful for a quick platform probe, but [AOSP attributes the post to the shell caller's package](https://android.googlesource.com/platform/frameworks/base/+/refs/heads/android14-release/services/core/java/com/android/server/notification/NotificationShellCmd.java). Notificapp's picker only lists launchable apps, so that command isn't the fixture for the normal app-selection flow.

## Use the smallest test layer that proves the behavior

| Layer | What it should prove |
| --- | --- |
| Existing JVM tests | Matching, extraction, action precedence, overnight windows, and DST with a controlled clock. |
| Existing AndroidJUnitRunner + [Compose UI tests](https://developer.android.com/develop/ui/compose/testing) | Rule editing, dry-run, Inbox search, and the display of extracted records. |
| [UI Automator](https://developer.android.com/training/testing/other-components/ui-automator) | Cross-app and system steps: launching the fixture, using Android Settings, or checking the notification shade. |
| [Gradle-managed emulator](https://developer.android.com/studio/test/managed-devices) | Run a small end-to-end suite in CI after it passes reliably on one local emulator. Start with isolated app state and explicitly provision permissions. |
| Signed release on a real Pixel and Samsung | Locked-screen audio, reboot recovery, and background restrictions. Emulator passes don't replace these device checks. |

Prefer the native test stack over adding Maestro as the main suite: the repo already has an instrumentation runner and Compose tests, and UI Automator can cover the system UI those tests can't. Keep broad logic coverage in JVM tests and only a few flows in the cross-app suite.

## First two end-to-end checks

1. **Bank notification to typed record.** Post a synthetic alert and find it in Inbox. Create an extraction rule from that notification. Post a second alert with a unique marker and assert that the Data tab shows its typed amount, currency, and merchant.
2. **Dismiss with evidence.** Post a matching alert and a non-matching control with distinct markers. Verify that only the matching alert is absent from the shade, and that Notificapp records its dismiss outcome. Check the control remains visible so a notification-permission or posting failure can't make the test pass.

Wait for observable state with a bounded timeout rather than fixed sleeps. Clear fixture notifications and isolate test rules and data between runs. On failures, keep screenshots or targeted logs from the synthetic-only environment. Use the same fixture for the [manual release checklist](manual-qa.md) once available.
