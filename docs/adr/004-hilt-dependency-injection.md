# ADR 004 – Hilt Dependency Injection with Custom Qualifiers

## Status
Accepted

## Context
Manual dependency wiring couples classes and hampers testing. The app needs one DI framework that integrates with Android components (ViewModels, WorkManager, services) and supports test doubles.

## Decision
Use Hilt with these conventions:

1. **Modules by concern** in `core/di` (for example `DatabaseModule`, `RepositoryModule`, `DispatchersModule`, `ActionModule`, `NetworkModule`, `ExtractionModule`, `BackupModule`, `CrashModule`, `CoilModule`).
2. **Interface binding**: repository interfaces are bound to implementations with `@Binds` in `RepositoryModule`.
3. **Custom qualifier**: `@Dispatcher(DispatcherType.X)` selects a dispatcher (ADR 008).
4. **Scoping**: `@Singleton` for application-wide state; unscoped otherwise.
5. **Constructor injection** by default. Exceptions where Android instantiates the class: `NotificappListenerService`, `AlarmService` and `AlarmActivity` use field injection with `@AndroidEntryPoint`; workers use `@HiltWorker` with `HiltWorkerFactory`.

## Consequences

**Positive:**
- Compile-time generated graph, no runtime reflection.
- `hiltViewModel()` integration.
- Easy substitution of fakes in tests.

**Negative:**
- Requires KSP and Hilt plugin setup.
- Generated code adds a little APK size.
- Debugging DI errors means reading generated components.
