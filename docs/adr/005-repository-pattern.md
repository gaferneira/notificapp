# ADR 005 – Repository Pattern with Interface/Implementation Separation

## Status
Accepted

## Context
The presentation layer needs a clean API over the data sources. Direct DAO or client access from ViewModels creates tight coupling and makes testing hard.

## Decision
1. **Interface** in `domain/repository/` (for example `NotificationRepository`, `RuleRepository`, `SelectedAppRepository`, `UserPreferencesRepository`, `WebhookRepository`).
2. **Implementation** in `core/data/repository/`, `internal`, coordinating the data sources.
3. **Data sources**: Room DAOs and DataStore for storage. The only remote sink is the user-configured webhook endpoint: `WebhookRepositoryImpl` uses `core/network/WebhookTestClient` for the explicit "Send test payload" action (ADR 012).
4. **Hilt binding** with `@Binds` in `core/di/RepositoryModule`.
5. **`Result<T>`** return type for explicit error handling (ADR 006).
6. **Mapping** between entities and domain models stays in the data layer (`core/data/local/mapper/`); reactive data is exposed as `Flow` or Paging3.

Only repositories touch DAOs and entities; features never import `core/data`.

## Consequences

**Positive:**
- ViewModels and use cases are testable with fakes, with no database.
- Storage details can change without touching presentation.
- One consistent API shape across data domains.

**Negative:**
- Interface plus implementation adds boilerplate.
- Implementations can grow large if their scope is not kept tight.
