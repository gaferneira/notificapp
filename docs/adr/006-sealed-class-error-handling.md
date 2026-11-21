# ADR 006 – Sealed Class Error Handling with Failure Hierarchy

## Status
Accepted

## Context
Layers must not mix thrown exceptions, nulls and ad-hoc error values. Errors need one typed representation that crosses layers and maps cleanly to user-facing text.

## Decision
1. **`Failure` sealed class** (`core/common/Failure.kt`) with subtypes `ApplicationException`, `UnknownException`, `NetworkConnection`, `ServerError(code)` and the abstract `FeatureFailure` for feature-specific failures (for example `BackupFailure`, `RuleImportFailure`).
2. **Mapping**: `Failure.analyzeCause(Throwable)` maps arbitrary throwables to a `Failure`; `Throwable.toFailureResult()` and `Failure.asResult()` wrap them in `Result.failure`. Repositories catch through `dbCatching` (`core/data/repository/RepositoryResult.kt`), which always lets `CancellationException` propagate.
3. **`Result<T>`** is the return type of repository and use-case operations; failures are never thrown to ViewModels. `Resource<T>` (`core/ui/Resource.kt`) carries a `Failure` into UI state.
4. **User-facing text**: ViewModels convert failures to `UiText` (string resources), never raw exception messages.
5. **Enforcement**: `architectureCheck` rule 6 blocks new call sites that return a raw exception through `Result.failure(...)` from repositories and data sources (existing ones are grandfathered in the baseline).

## Consequences

**Positive:**
- Exhaustive `when` over failures; typed propagation across layers.
- Technical and feature failures are clearly separated.
- User messages stay translatable.

**Negative:**
- Discipline is needed to map every caught exception.
- New failure kinds require extending the hierarchy.
- Mapping can get intricate for edge cases.
