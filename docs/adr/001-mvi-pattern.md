# ADR 001 – MVI Pattern for UI State Management

## Status
Accepted

## Context
The UI needs a predictable state model with unidirectional data flow and one consistent way to handle user actions, state updates and one-off side effects across every feature.

## Decision
Use Model-View-Intent through a shared `MviViewModel<UiState, UiEvent, UiEffect>` base class (`core/ui/mvi/MviViewModel.kt`) that enforces:

1. **StateFlow for UI state**: a single `StateFlow<UiState>` (`uiState`) that the UI observes.
2. **Channel for effects**: one-off effects (snackbars, navigation, sheets) go through `sendEffect()` into a buffered `Channel<UiEffect>` exposed as a `Flow` and collected with `CollectOneOffEffects`.
3. **Single event entry point**: every user action goes through the abstract `onEvent(UiEvent)`.
4. **Reducer-style updates**: state changes only through the protected `setState { copy(...) }`.

Feature ViewModels extend this base class. The only exceptions are the bounded cases in ADR 011.

## Consequences

**Positive:**
- Unidirectional flow and immutable state make UI behavior predictable and testable.
- Effects are isolated from state, so one-off signals do not replay on recomposition.
- The base class keeps every screen consistent.

**Negative:**
- Boilerplate compared with plain MVVM.
- Contributors need to know the pattern.
- Effects need care with lifecycle so they are not lost across configuration changes.
