# Android QA automation plan

**Status: first slice implemented.** The notification fixture ([`qa-fixture/`](../../qa-fixture/README.md)) and the four end-to-end checks below run on a local emulator. The Gradle-managed emulator and CI job are not set up yet. See [manual QA](manual-qa.md) for the current release checklist.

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

## Run the end-to-end checks

The checks live in `app/src/androidTest/kotlin/dev/gaferneira/notificapp/e2e/`. Run them against an emulator, not a personal phone:

```bash
ANDROID_SERIAL=emulator-5554 scripts/qa-e2e.sh                                # all checks
ANDROID_SERIAL=emulator-5554 scripts/qa-e2e.sh DismissWithEvidenceE2ETest     # one class
```

The script installs the debug app, its test APK and the fixture, then runs the tests with `am instrument`. It avoids `connectedAndroidTest`, which uninstalls the app and its data afterwards. The tests grant notification access and posting permission through shell commands, select the fixture in the app picker, and only create or delete rules whose names start with `QA E2E`. Before and after each test they also delete, through the Inbox and each notification's detail screen, every fixture notification carrying a `QA-XXXXXX` marker. Clearing the Inbox filters removes the dismissible "Since" and app chips and then selects the "All" status chip. The app removes a notification together with its rule executions and extracted values, so a run leaves no `QA E2E` history in Insights or the Data browser. Notifications from other apps are never deleted. On failure they save a screenshot and UI dump to the app's external files directory under `e2e-failures/`.

Other rules on the device that match the fixture's alerts still run. The assertions are isolated by unique rule names and markers, but an "all apps" rule with an audible action will fire during the run.

## End-to-end checks

1. **Bank notification to typed record.** Post a synthetic alert and find it in Inbox. Create an extraction rule from that notification. Post a second alert with a unique marker and assert that the Data tab shows its typed amount, currency, and merchant. The currency is part of the typed amount value (for example `EUR 17.25`), not a separate field.
2. **Dismiss with evidence.** Post a matching alert and a non-matching control with distinct markers. Verify that only the matching alert is absent from the shade, and that Notificapp records its dismiss outcome: the notification detail's summary shows the merged `Dismiss, Succeeded` chip, and the QA rule's "Rules that ran" row opens a trace whose Actions step shows what was recorded. Check the control remains visible so a notification-permission or posting failure can't make the test pass.

3. **Settings navigation.** Open the Settings hub and assert the status card, General and More cards, with the About row visible without scrolling. Open Data & storage (loaded stats and the Backup row), then About, Open-source licenses (a known library listed, its license sheet opens) and back to the hub. Switch the theme through its sheet, check the row value follows, and restore the original theme so the device is left as found.

4. **Rule check (rule debugger).** Create a `QA E2E` rule from a bank alert (its seeded title condition is scoped to the fixture app), then post a non-matching control alert and open it in the Inbox. Open the QA rule from its row under "Rules that didn't run" on the notification detail (the rule covers the fixture app, so it is listed there with its reason). Assert the rule check screen says it stopped at Conditions, names the rule and app in the subtitle, and that the failing condition shows what the notification had (`Saw: "QA Weather"`).

Wait for observable state with a bounded timeout rather than fixed sleeps. Clear fixture notifications and isolate test rules and data between runs. On failures, keep screenshots or targeted logs from the synthetic-only environment. Use the same fixture for the synthetic notifications in the [manual release checklist](manual-qa.md).
