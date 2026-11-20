package dev.gaferneira.notificapp.testutil.fakes

import dev.gaferneira.notificapp.domain.network.LocalNetworkAccess

/** [LocalNetworkAccess] fake whose answer is controlled by [blocked]; not blocked by default. */
class FakeLocalNetworkAccess(var blocked: Boolean = false) : LocalNetworkAccess {
    override suspend fun isBlocked(url: String): Boolean = blocked
}
