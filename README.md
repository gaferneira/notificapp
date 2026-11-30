# Notificapp

**Take control of your Android notifications.**

[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue.svg)](LICENSE)
[![Platform](https://img.shields.io/badge/Platform-Android-3DDC84.svg)](https://developer.android.com)
[![Release](https://img.shields.io/github/v/release/gaferneira/notificapp)](https://github.com/gaferneira/notificapp/releases/latest)

Rules that act on your notifications automatically: dismiss the noise, snooze things until later, get alerted for what matters. And unlike other notification tools, Notificapp can also **read** them: it extracts the data inside (amounts, tracking numbers, dates) into a structured dataset you own. **If this notification, then that.** All on your device.

| Home | Insights | Rule templates | Settings |
|:---:|:---:|:---:|:---:|
| <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1_home.jpg" width="200" alt="Home: monitoring status, weekly stats and recent rule activity"> | <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/2_insights.jpg" width="200" alt="Insights: captured notifications, actions and extracted values over time"> | <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/3_rule_templates.jpg" width="200" alt="Rule templates for finance, reminders and deliveries"> | <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/4_settings.jpg" width="200" alt="Settings: monitoring, webhooks and appearance"> |

## What you can do

- **Track spending from your bank's notifications**: every *"You paid €12.50 at…"* becomes a row (amount, merchant, date). No bank API, no third-party finance app.
- **Keep every tracking number**: carrier, code and status from delivery notifications, in one searchable place.
- **Silence the noise**: auto-dismiss promo spam, snooze the group chat until after work.
- **Bridge notifications to your smart home**: send extracted data to Home Assistant or any server via webhooks.
- **Never miss a critical alert**: flash the camera light or ring an alarm, even on silent.
- **Own your data**: browse, filter and export it as CSV or JSON anytime.

## How it works

1. **Select apps to monitor**: only notifications from apps you enable are captured.
2. **Create a rule from a real notification**: match on app, text, or a detected amount (e.g. "amount > 500"), or start from a template.
3. **Choose what happens**: dismiss, snooze, alarm, flash, read aloud, copy to clipboard, webhook, or extract data fields.
4. **Rules run automatically** as notifications arrive. Test them against past notifications or in dry-run mode first.

## Privacy

Notification access is one of Android's most sensitive permissions: it can see private messages and one-time codes. Notificapp's answer:

- **Everything stays on your device**: an encrypted local database, no cloud, no account, no sync
- Only apps you explicitly select are captured
- No analytics, no telemetry, no third-party SDKs
- Network use is opt-in: webhooks to *your* servers, configured per rule ([ADR 012](docs/adr/012-local-first-network-policy.md))
- Fully open source under GPL-3.0, so all of the above is auditable

Details in [PRIVACY.md](PRIVACY.md).

## Install

- **GitHub Releases**: download the signed APK from the [latest release](https://github.com/gaferneira/notificapp/releases/latest).
- **F-Droid**: submitted, coming soon. F-Droid ships the same developer-signed APK (reproducible build), so you can switch between the two without reinstalling.

After installing, grant Notification Access when prompted.

## Building from source

Requirements: Android Studio (latest stable), JDK 17+ (release builds use JDK 21, see [RELEASING.md](docs/RELEASING.md)).

```bash
git clone https://github.com/gaferneira/notificapp.git
cd notificapp
./gradlew assembleDebug
```

The APK is in `app/build/outputs/apk/debug/`.

## Contributing

Contributions are welcome, **including from non-programmers**:

- 📖 Start with [CONTRIBUTING.md](CONTRIBUTING.md)
- 🧩 **Know an app worth automating or extracting data from?** Open a [rule request](../../issues/new?template=rule_request.yml). Community rules are the heart of this project.
- 🐛 [Report bugs](../../issues/new?template=bug_report.yml) · 💡 [Suggest features](../../issues/new?template=feature_request.yml)
- 🔒 Security issues: see [SECURITY.md](SECURITY.md) (never public issues)

## Documentation

| Doc | Contents |
|-----|----------|
| [Capabilities](docs/capabilities.md) | Every shipped feature: conditions, extraction methods, actions, screens |
| [Roadmap](docs/roadmap.md) | Product direction, what's next, what's out of scope |
| [Architecture](docs/ARCHITECTURE.md) | MVI + feature-first structure, rule pipeline, coding standards |
| [ADRs](docs/adr/) | Architecture decision records |
| [Releasing](docs/RELEASING.md) | Versioning, release script, F-Droid reproducible builds |
| [Privacy](PRIVACY.md) | What the app can see, stores, and (never) sends |

## Tech stack

Kotlin · Jetpack Compose + Material 3 · MVI · Hilt · Room + SQLCipher · Navigation3 · Paging3 · Coroutines/Flow · JUnit 5 + Kotest + MockK

## License

[GPL-3.0](LICENSE): free to use, study, modify, and share; forks stay open source.
