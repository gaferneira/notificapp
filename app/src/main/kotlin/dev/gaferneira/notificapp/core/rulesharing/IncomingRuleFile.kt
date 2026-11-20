package dev.gaferneira.notificapp.core.rulesharing

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Pure mapping from an incoming intent to the document to import, kept free of Android types so it
 * is unit-testable: `VIEW` carries the document in the intent data, `SEND` in `EXTRA_STREAM`.
 * Anything else (including a launcher `MAIN` intent) yields null.
 */
object IncomingRuleFile {
    const val ACTION_VIEW = "android.intent.action.VIEW"
    const val ACTION_SEND = "android.intent.action.SEND"

    fun uriFrom(action: String?, data: String?, stream: String?): String? {
        val uri = when (action) {
            ACTION_VIEW -> data
            ACTION_SEND -> stream
            else -> null
        }
        return uri?.takeIf { it.isNotBlank() }
    }
}

/**
 * Hand-off of a document opened from outside the app (Files app, share sheet) to the Rules screen,
 * which feeds it into the same import flow as the in-app file picker. Buffered, so a uri posted before
 * the Rules screen exists is delivered once it starts collecting.
 */
@Singleton
class ExternalRuleFileInbox @Inject constructor() {
    private val channel = Channel<String>(Channel.BUFFERED)

    val uris: Flow<String> = channel.receiveAsFlow()

    fun offer(uri: String) {
        channel.trySend(uri)
    }
}
