# ADR 014 – Internationalization Strategy: String Resources + In-App Locale Switch

## Status
Accepted

## Context
The app ships in English and Spanish and lets users choose the app language independently of the device language. `minSdk = 26` is well below Android 13 (API 33), which introduced native per-app language settings (`LocaleConfig` and the system "App languages" screen), so a `LocaleConfig`-only approach would leave users below API 33 with no way to override the device language for this app alone.

## Decision

1. **All user-facing text goes through `strings.xml` / `stringResource(...)`.** No literal `Text("...")` or `contentDescription = "..."` in composables. `architectureCheck` rule 9 enforces this in the `ui/` packages of `ruleeditor`, `settings`, `appselection`, `onboarding`, `notificationdetail`, `insights` and `databrowser` (files named `*Previews.kt` and `@Preview` functions are exempt; a line may opt out with `// i18n-ignore: reason`). The checklist is in `docs/guides/common-patterns.md`.
   - Exception: brand wordmarks and values meant to look like literal identifiers (for example an illustrative package name like `com.bank.app`) are not prose and stay as literals.
   - Data classes holding UI copy outside a composable store `@StringRes Int` (for example `OnboardingHighlight`) and resolve it with `stringResource(...)` where rendered. Text produced outside composables uses `UiText`.

2. **Locale switching uses `AppCompatDelegate.setApplicationLocales()`**, not `LocaleConfig` alone. This API backports per-app language switching below API 33, so every supported device gets the in-app picker.
   - Below API 33 the backport only works for Activities with an active `AppCompatDelegate`. Every Activity that renders localized text (`MainActivity`, `AlarmActivity`) must extend `AppCompatActivity`, and its theme must derive from an AppCompat parent (`Theme.AppCompat.*`; see `res/values/themes.xml` and `values-night/themes.xml`). A plain `ComponentActivity` silently ignores the switch on API 26-32.
   - `LocaleController` (`core/ui/locale/`) applies the preference on the main thread and is re-applied whenever the preference changes, not only at cold start. `res/xml/locales_config.xml` declares the shipped locales so Android 13+ lists the app in Settings > Apps > App languages.

3. **The selected language is persisted in the `UserPreferences` DataStore blob** as `AppLanguage` (`SYSTEM | EN | ES`), with the same enum shape and repository `observe*()` / `set*()` pair as `ThemePreference`. No separate storage mechanism.

4. **English is the source of truth; Spanish is the second locale** (`values-es/strings.xml`). Every added or changed string updates both languages in the same PR.

5. **Format strings use positional specifiers** (`%1$s`, `%1$d`), never concatenation, since word order differs between English and Spanish. **Plurals use `<plurals>` / `quantityString`** instead of manual singular/plural branching.

## Consequences

**Positive:**
- A single, mechanically checked convention for every screen.
- The in-app picker works across the whole supported range (API 26+).
- The language preference reuses the existing preferences plumbing.
- Adding a language is additive: a new `values-XX/strings.xml`, one `AppLanguage` entry and one `locales_config.xml` line.

**Negative:**
- Rule 9 covers a listed set of feature packages; other UI relies on review.
- `@StringRes Int` in data classes moves string resolution into the composable layer.
- `setApplicationLocales()` must run on the main thread and be re-applied on every preference change; any new entry point that shows UI needs the `LocaleController` wiring.
- Every localized Activity must extend `AppCompatActivity` with an AppCompat theme; a new Activity on plain `ComponentActivity` builds and runs but ignores the switch below API 33.
