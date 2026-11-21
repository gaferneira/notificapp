# ADR 011 – Lightweight ViewModel Pattern for Flat Screens and Components

## Status
Accepted

## Context
[ADR 001](001-mvi-pattern.md) and [ADR 002](002-contract-based-state.md) mandate full MVI for screens: a contract with a `UiState`, a sealed event hierarchy and a sealed effect hierarchy. That earns its cost when a screen has real logic: validation, derived state, multiple flows in and out (for example `RuleEditorViewModel`, `AddFieldViewModel` with its live extraction preview).

It does not earn its cost for small, flat, single-purpose components, such as the type-scoped action sheets in `features/ruleeditor/ui/`. They hold a few primitive fields with 1:1 setters and no branching, so a sealed event per setter adds boilerplate without protecting any logic.

## Decision
**Full Contract MVI remains the default for every screen.** The lightweight pattern is a bounded exception, used only when a component meets **all** of these:

- **Up to about five state values**: a flat data class of primitives or enums. Below two or three, a ViewModel may not be needed at all: `FlashBottomSheet` and `SnoozeBottomSheet` use local `remember` state.
- **Direct 1:1 setters**, one per field, not a growing set of near-identical setters.
- **No side effects**: no one-shot signals (navigation, snackbars, I/O mid-flow); the only output is the final state read on confirm.
- **No derived or branching state**: no validation, no value computed from several fields.

If any criterion fails, use full Contract MVI. When in doubt, use MVI.

A component under this ADR uses:

1. A plain `ViewModel` (`@HiltViewModel ... : ViewModel()`), not `MviViewModel`.
2. A flat `XxxUiState` declared in the ViewModel's own file, exposed as `StateFlow` over a private `MutableStateFlow`, with no `contract/` file.
3. One update method per field (`_uiState.update { it.copy(...) }`), with no `onEvent` dispatcher.
4. An `initialize(...)` method that seeds state once.

Each such ViewModel references this ADR in its KDoc. `MainViewModel` (activity-level app-flow state) is also a plain `ViewModel` with flat state and no event hierarchy.

**Promotion rule:** when a lightweight component grows branching logic, derived state, more than a couple of one-shot signals, or enough setters that the UI needs a grouped-callback value class just to satisfy detekt's `LongParameterList`, convert it to full Contract MVI instead of adding special cases. `AlarmViewModel` and `AddFieldBottomSheet` are full Contract MVI for this reason.

## Consequences

**Positive:**
- Keeps the real benefits of a ViewModel (survives configuration changes, unit-testable, DI-friendly) without the contract ceremony. Process death is not handled by either pattern, since no ViewModel uses `SavedStateHandle`.
- ADR 001/002 stay the default; the exception is documented and bounded.

**Negative:**
- Two ViewModel shapes exist, so the boundary is a judgment call; the criteria above are the tiebreaker.
- It does not scale if the component's logic grows; promotion requires discipline.
