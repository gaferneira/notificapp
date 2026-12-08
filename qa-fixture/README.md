# qa-fixture

A tiny, separately installable QA app (`dev.gaferneira.notificapp.qafixture`, "Notificapp QA Fixture")
that posts **synthetic** notifications so Notificapp's real listener path can be exercised end to end.
It is not a dependency of `:app`.

**Never ship it** with Notificapp, and never connect it to real accounts. It has no INTERNET permission.

## Install

```bash
./gradlew :qa-fixture:installDebug
adb shell pm grant dev.gaferneira.notificapp.qafixture android.permission.POST_NOTIFICATIONS
```

## UI

Editable **Run marker** (random `QA-XXXX` per launch), buttons **Post bank alert**, **Send five chat alerts**,
**Clear test alerts** (res ids `marker_input`, `post_bank_alert`, `send_chat_alerts`, `clear_test_alerts`,
status in `status_text`).

## Intent extras

All String extras on the launcher activity (handled in `onCreate` and `onNewIntent`):

| Extra | Meaning |
| --- | --- |
| `marker` | Overrides the run marker |
| `action` | `post_bank`, `post_chat`, `post_template`, or `clear` |
| `template` | With `post_template`: a bundled template asset name without `.json` (`bank-payment-tracker`, `package-delivery-tracker`, ...; all 15 listed in `QaTemplates.kt`) |
| `amount`, `currency`, `merchant` | Bank alert fields (defaults `42.50`, `USD`, `Corner Cafe`) |
| `variant` | With `post_bank`: `control` posts a non-bank notification instead |

```bash
adb shell am start -n dev.gaferneira.notificapp.qafixture/.MainActivity \
  --es action post_bank --es marker QA-TEST1 --es amount 42.50 --es currency USD --es merchant "Corner Cafe"
```

## Notification formats

- Bank: title `QA Bank`, text `Card purchase of <currency> <amount> at <merchant>. Ref <marker>`
- Control (`variant=control`): title `QA Weather`, text `Sunny tomorrow <marker>`
- Template (`post_template`): title and text from `QaTemplates` (same as the golden samples in `RuleTemplateGoldenSamplesTest`), run marker in the sub text. Verification-code samples get a fresh random 6-digit code on every post, so repeated posts aren't dropped by Notificapp's duplicate detection. The screen shows one button per template.
- Chat: five notifications, title `QA Chat`, text `Message <n> of 5 <marker>`
- `clear` cancels all of the fixture's notifications and reports `Cleared all test alerts (<marker>)` (pass a fresh `marker` nonce to wait on).
- If POST_NOTIFICATIONS is not granted, post actions report `Not posted: POST_NOTIFICATIONS not granted` (no marker in the status).
