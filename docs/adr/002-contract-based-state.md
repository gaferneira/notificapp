# ADR 002 – Contract-Based State Definition

## Status
Accepted

## Context
Each screen has three things to define: the state it shows, the events it receives and the effects it emits. Scattered definitions make screens harder to find, review and test.

## Decision
Every screen or flow declares its state, events and effects in a dedicated `contract/` package inside its feature (`features/[name]/contract/`), separate from `viewmodel/` and `ui/`:

1. **UiState**: an immutable data class with all screen properties (loading flags, data, errors).
2. **UiEvent**: a sealed hierarchy; each member is a user action or system trigger.
3. **UiEffect**: a sealed hierarchy for one-off effects (navigation, snackbars, dialogs).

The types are either nested in a `[Feature]Contract` object (for example `SettingsContract`) or declared at top level with feature-prefixed names (for example `InboxUiState`, `InboxEvent`, `InboxEffect` in `features/inbox/contract/`). The ViewModel in `viewmodel/` consumes them. A contract must not import `core.extraction` internals; the ViewModel maps to a feature-owned model (enforced by `architectureCheck`).

## Consequences

**Positive:**
- State, events and effects are discoverable in one place.
- Sealed hierarchies give exhaustive `when` checks.
- ViewModels and UI are testable against a clear contract.

**Negative:**
- Extra boilerplate for simple screens (see ADR 011 for the bounded exception).
- Contracts grow large on complex screens.
- Events must be kept granular and focused.
