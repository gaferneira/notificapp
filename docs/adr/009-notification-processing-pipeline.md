# ADR 009 – Notification Processing Pipeline as a Use Case

## Status
Accepted

## Context
Capture, extraction and action execution are the core of the product. Orchestrating them inside an OS-bound `NotificationListenerService` would make them hard to test, and mixing rule evaluation with persistence would keep the engine from being pure and reusable.

## Decision
The pipeline has three separated responsibilities:

1. **`NotificappListenerService` is a thin Android adapter** (`features/notification/`). It filters raw `StatusBarNotification`s (monitored app enabled, not a skipped system or own notification), normalizes them with `NotificationNormalizer` (reading Android data through `RawNotificationReader`), registers the `SystemNotificationController` (ADR 010) while connected, and hands off to the use case.
2. **`ProcessNotificationUseCase`** (`core/notification/`) is a plain injectable class with no Android imports. It orchestrates: ignore blocked packages and honor the monitoring-paused switch, deduplicate, persist the notification, load the app's active rules, evaluate, execute actions (ADR 010), persist executions with per-action results, and optionally redact raw content after extraction. It runs end to end on the JVM with fakes.
3. **`RuleEngine` is pure evaluation** (`core/extraction/`): `evaluate(notification, rules, arrival, zone)` returns `RuleMatch`es with no I/O, DAOs, coroutines or dispatchers. Persistence goes through `RuleExecutionRepository` (interface in `domain/repository`, implementation in `core/data`), which writes the execution, field values and notification counter in one Room transaction.

Evaluation uses the notification's arrival wall clock (timestamp plus the stored UTC offset), so re-evaluating a stored notification is deterministic.

## Consequences

**Positive:**
- Matching and extraction are unit-testable without Room or an emulator.
- The same pure `evaluate()` serves live processing and previews in the rule editor.
- New pipeline stages are added to one plain class instead of an OS service.
- `core/extraction` depends only on domain models, so it can be extracted as a library.

**Negative:**
- One more layer between the service and the database.
- `RuleMatch` (evaluation result) and `RuleExecution` (persisted record) are distinct concepts to keep apart.
