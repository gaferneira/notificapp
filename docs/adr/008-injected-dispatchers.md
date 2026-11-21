# ADR 008 – Injected Coroutine Dispatchers

## Status
Accepted

## Context
Hard-coded `Dispatchers.IO`/`Default`/`Main` make coroutine code hard to test, because tests cannot substitute test dispatchers, and hide the concurrency model.

## Decision
Inject dispatchers with Hilt and a custom qualifier:

1. **`DispatcherType`** enum (`IO`, `Default`, `Main`) in `core/di/Dispatchers.kt`.
2. **`@Dispatcher(DispatcherType.X)`** qualifier annotation.
3. **`DispatchersModule`** provides `Dispatchers.IO`, `Dispatchers.Default` and `Dispatchers.Main.immediate` under those qualifiers.
4. **Constructor injection** into repositories, use cases, workers and ViewModels:
   ```kotlin
   class MyRepositoryImpl @Inject constructor(
       @Dispatcher(DispatcherType.IO) private val ioDispatcher: CoroutineDispatcher,
   )
   ```
5. **`MviViewModel`** takes an `effectDispatcher` constructor parameter defaulting to `Dispatchers.Main.immediate`; tests pass a test dispatcher or rely on `Dispatchers.setMain()`.
6. **UI boundary**: composables that need an IO dispatcher read `LocalIoDispatcher`, a `CompositionLocal` tests can override.

Direct use of `Dispatchers.IO`/`Default`/`Main` outside `core/di/DispatchersModule.kt` is blocked by `architectureCheck` rule 2.

## Consequences

**Positive:**
- Tests inject `StandardTestDispatcher` or `UnconfinedTestDispatcher`.
- Dispatcher intent is explicit and reviewable.
- The rule is mechanically enforced.

**Negative:**
- Extra constructor parameters.
- Contributors must remember to inject instead of referencing `Dispatchers`.
