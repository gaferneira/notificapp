package dev.gaferneira.notificapp.core.network

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.gaferneira.notificapp.core.di.Dispatcher
import dev.gaferneira.notificapp.core.di.DispatcherType
import dev.gaferneira.notificapp.domain.network.LocalNetworkAccess
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.net.InetAddress
import java.net.UnknownHostException
import javax.inject.Inject

/** First byte mask/value identifying IPv6 unique-local addresses (fc00::/7). */
private const val ULA_MASK = 0xFE
private const val ULA_PREFIX = 0xFC

/**
 * True for addresses Android 17 treats as local network: RFC1918 site-local, link-local and IPv6
 * ULA (fc00::/7). Loopback, public and CGNAT (100.64.0.0/10, e.g. Tailscale) are not local.
 */
internal fun isLocalAddress(address: InetAddress): Boolean {
    val bytes = address.address
    val isUla = bytes.size == IPV6_LENGTH && (bytes[0].toInt() and ULA_MASK) == ULA_PREFIX
    return !address.isLoopbackAddress && (address.isSiteLocalAddress || address.isLinkLocalAddress || isUla)
}

private const val IPV6_LENGTH = 16

/**
 * Decision core of [AndroidLocalNetworkAccess], split out so it is testable without a device on
 * Android 17: blocked only on API [Build.VERSION_CODES.CINNAMON_BUN]+ with the permission missing
 * and a host that resolves to a local address. [resolve] must not throw for unknown hosts.
 */
internal suspend fun isLocalNetworkBlocked(
    sdkInt: Int,
    permissionGranted: Boolean,
    host: String?,
    resolve: suspend (String) -> Boolean,
): Boolean = host != null &&
    sdkInt >= Build.VERSION_CODES.CINNAMON_BUN &&
    !permissionGranted &&
    resolve(host)

/** Android implementation of [LocalNetworkAccess]: permission check plus DNS resolution on IO. */
internal class AndroidLocalNetworkAccess @Inject constructor(
    @ApplicationContext private val context: Context,
    @Dispatcher(DispatcherType.IO) private val io: CoroutineDispatcher,
) : LocalNetworkAccess {

    override suspend fun isBlocked(url: String): Boolean = isLocalNetworkBlocked(
        sdkInt = Build.VERSION.SDK_INT,
        permissionGranted = permissionGranted(),
        host = url.toHttpUrlOrNull()?.host,
        resolve = ::resolvesToLocalAddress,
    )

    private fun permissionGranted(): Boolean = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_LOCAL_NETWORK) ==
        PackageManager.PERMISSION_GRANTED

    private suspend fun resolvesToLocalAddress(host: String): Boolean = withContext(io) {
        try {
            InetAddress.getAllByName(host).any(::isLocalAddress)
        } catch (expected: UnknownHostException) {
            false
        } catch (expected: SecurityException) {
            false
        }
    }
}
