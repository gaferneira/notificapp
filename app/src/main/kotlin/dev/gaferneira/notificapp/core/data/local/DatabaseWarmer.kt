package dev.gaferneira.notificapp.core.data.local

import dev.gaferneira.notificapp.core.di.Dispatcher
import dev.gaferneira.notificapp.core.di.DispatcherType
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Provider
import javax.inject.Singleton

/**
 * Builds the encrypted [AppDatabase] singleton off the main thread at process start.
 *
 * Constructing it touches disk (SharedPreferences for the passphrase, native library lookup,
 * KeyStore, possible rekey). Without a warm-up, the first consumer — often
 * `NotificappListenerService.onCreate()` on the main thread — pays that cost and trips StrictMode.
 * Dagger's singleton lock makes any early main-thread consumer wait for this build instead of
 * duplicating it.
 */
@Singleton
class DatabaseWarmer @Inject internal constructor(
    private val database: Provider<AppDatabase>,
    @Dispatcher(DispatcherType.IO) ioDispatcher: CoroutineDispatcher,
) {

    private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)

    fun warmUp() {
        scope.launch {
            runCatching { database.get() }
                .onFailure { Timber.e(it, "Database warm-up failed; first consumer will retry") }
        }
    }
}
