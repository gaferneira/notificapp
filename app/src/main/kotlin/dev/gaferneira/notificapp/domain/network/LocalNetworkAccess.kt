package dev.gaferneira.notificapp.domain.network

/**
 * Detects whether a request to a URL would be blocked by Android 17's local-network (LAN) access
 * restriction for apps targeting SDK 37. Pure Kotlin so features and clients can depend on it.
 */
interface LocalNetworkAccess {

    /**
     * True only when the platform enforces the restriction, the app lacks the local-network
     * permission, and the [url]'s host resolves to a local address. An unparseable URL or an
     * unresolvable host is NOT blocked - the real request reports those failures itself.
     */
    suspend fun isBlocked(url: String): Boolean
}
