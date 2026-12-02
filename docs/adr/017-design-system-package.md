# ADR 017 – Design System Package and Icon-Derived Brand Theme

## Status
Accepted

## Context
The UI reads as flat. The root cause is in the theme, not in missing shadows: `core/ui/theme/Color.kt` gives `background` and `surface` the same value (`#FAFAFC` light, `#121212` dark), so cards don't separate from the screen behind them. On top of that, `NotificappTheme` enables Android 12+ dynamic color by default, so on most devices the wallpaper decides the palette and the brand never shows up.

A partial design system already exists, mixed in with domain-aware code:

- `core/ui/theme/` holds `AppTokens` (spacing, derived alpha colors), `NotificappStyles` (Compose Styles API) and an M3 color scheme ("Deep Tech" indigo/teal/amber).
- `core/ui/components/` mixes generic primitives (`TonalCard`, `StatTile`, `StatusPill`, `IconBadge`, `SectionHeader`) with domain-aware pieces (`RuleSummaryText`, `RuleTemplateCard`, `AppPickerSheet`, `DryRunBadge`).

Without a boundary, every redesign either adds a second set of tokens or pulls domain types into visual primitives.

## Decision

### 1. `core/designsystem` is a package, not a Gradle module
In line with ADR 003, it is a module-shaped package inside `:app`:

```
core/designsystem/
├── theme/       # the only place raw hex colors, dp sizes and sp sizes may appear
│   ├── Palette.kt          # raw brand/neutral swatches (private to the package where possible)
│   ├── NotificappColors.kt # M3 ColorScheme mapping + NotificappColors (extended semantic roles)
│   ├── TypeTokens.kt       # type scale, tabular figures for numbers
│   ├── DimensionTokens.kt  # spacing, radius, border, elevation, sizes
│   ├── Styles.kt           # Compose Styles API definitions (moved from core/ui/theme/ComponentStyles.kt)
│   └── NotificappTheme.kt  # root provider: MaterialTheme + LocalNotificappTokens
└── component/   # domain-agnostic atoms and molecules; parameters are primitives, text, icons and lambdas only
```

`core/ui` keeps what is app-aware: MVI base classes, navigation (including the app shell and bottom bar), `UiText`, mappings and text formatting, and **organisms** that know about rules, apps or notifications (for example `RuleTemplateCard`, `AppPickerSheet`, the create-rule sheet). `core/ui` depends on `core/designsystem`, never the reverse. Organisms used by only one screen live in that feature's `ui/` package.

A primitive moves from `core/ui/components` to `core/designsystem/component` only when a migrated screen needs it (anti-bloat). Others stay where they are until their screen migrates.

### 2. Brand theme derived from the app icon; dynamic color removed
The launcher icon (indigo gradient `#6157F5` → `#312A9E`, white bell, coral dot `#FF7A59`) is the single source of brand color:

- **Indigo** is the primary color: main actions, the selected tab, progress, links. The icon's gradient is reserved for the Home hero container.
- **Coral** is a scarce accent meaning "act here", like the dot on the icon: attention states and the center create button. It is never used for decoration. Error is a distinctly deeper red so "act here" and "something broke" never look alike.
- **Neutrals** are tinted with a little indigo, so empty space still feels branded.
- Teal secondary and amber tertiary are removed; green and amber remain only as low-intensity status colors.
- `dynamicColor` is removed from `NotificappTheme`. Light/dark/system selection (`ThemePreference`) is unchanged.

### 3. Depth through tonal steps and hairlines, not shadows
Three tonal levels: **canvas** (tinted background) → **card** (white in light mode, one step lighter in dark mode, 1dp hairline border) → **tile** (one step back inside a card). Inner corner radii nest inside outer ones (`inner = outer − inset`). The center create button is the only element with a shadow.

### 4. Enforced by `architectureCheck`
- **Design-system isolation:** `core/designsystem/**` imports nothing from `domain/**`, `features/**`, `core/ui/**`, `core/data/**` or `core/extraction/**`.
- **No hardcoded visuals in migrated screens:** `Color(0x…)` literals and numeric `.dp`/`.sp` literals are forbidden in the `ui/` packages of screens that have migrated (opt-in path list, starting with `features/home/ui`). `@Preview` functions and `*Previews.kt` files are exempt.

## Consequences

**Positive:**
- One token source; every Material component picks up the brand through the mapped `ColorScheme`.
- Visual primitives can't depend on domain types, so a later `:core:designsystem` Gradle module is a mechanical move.
- The app is recognizable from its icon in both light and dark mode.

**Negative:**
- Users who liked wallpaper-based colors lose them.
- Changing the color scheme restyles every screen at once, including ones that aren't migrated yet; each needs a visual smoke check.
- Moving primitives means import churn (`TonalCard` alone has 19 call sites).
- The center button in the bottom bar is a custom shell component, not the stock Material 3 `NavigationBar`.

## Alternatives considered
- **Keep dynamic color as an opt-in setting:** adds a settings toggle and doubles the visual QA surface for little benefit; it can be revisited if users ask for it.
- **Build a new token set beside `core/ui/theme`:** two systems would coexist indefinitely; rejected in favor of promoting and replacing the existing one.
- **Separate Gradle module now:** contradicts ADR 003; the package boundary plus `architectureCheck` gives the same guarantees today.

## Update

The `core/ui/components` package has since been dissolved: domain-free primitives live in `core/designsystem/component`, domain-aware shared UI in `core/ui/{app,rule,mapping,text}`, and architecture rule 14 forbids the old path. The text above is kept as the historical record.
