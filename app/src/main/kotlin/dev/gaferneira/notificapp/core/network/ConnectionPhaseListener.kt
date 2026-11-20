package dev.gaferneira.notificapp.core.network

import okhttp3.Call
import okhttp3.Connection
import okhttp3.EventListener

/**
 * Per-call flag, attached to the request as a typed tag, recording whether OkHttp got a connection
 * (new or pooled) for the call. Lets [WebhookDeliveryClient] tell "target unreachable" (failure
 * before connecting) from "target slow" (failure after connecting) without parsing exception messages.
 */
internal class ConnectionState {
    @Volatile
    var established: Boolean = false
}

/**
 * Marks the call's [ConnectionState] once a connection has been acquired. Calls without the tag
 * (e.g. the webhook test flow) are ignored. Stateless, so one instance-per-call factory is cheap and
 * the shared client keeps its connection pool.
 */
internal class ConnectionPhaseListener : EventListener() {

    override fun connectionAcquired(call: Call, connection: Connection) {
        call.request().tag(ConnectionState::class.java)?.established = true
    }

    companion object {
        val FACTORY = Factory { ConnectionPhaseListener() }
    }
}
