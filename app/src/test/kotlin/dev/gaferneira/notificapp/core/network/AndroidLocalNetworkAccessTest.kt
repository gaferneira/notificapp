package dev.gaferneira.notificapp.core.network

import android.content.Context
import android.os.Build
import androidx.test.core.app.ApplicationProvider
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.InetAddress

/**
 * Robolectric (JUnit 4 runner, Vintage engine) covers the real class below API 37 - the highest
 * SDK this project's Robolectric runs is 36, so the Android 17 branch is covered through the
 * extracted [isLocalNetworkBlocked] decision function instead (IP literals only: no DNS).
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AndroidLocalNetworkAccessTest {

    private val resolveLiterals: suspend (String) -> Boolean = { host -> InetAddress.getAllByName(host).any(::isLocalAddress) }

    @Test
    fun `isBlocked is false below API 37 even for a LAN literal without the permission`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val access = AndroidLocalNetworkAccess(context, UnconfinedTestDispatcher(testScheduler))

        access.isBlocked("http://192.168.1.50/x") shouldBe false
    }

    @Test
    fun `decision is false below API 37`() = runTest {
        isLocalNetworkBlocked(Build.VERSION_CODES.BAKLAVA, false, "192.168.1.50", resolveLiterals) shouldBe false
    }

    @Test
    fun `decision is false when the permission is granted`() = runTest {
        isLocalNetworkBlocked(Build.VERSION_CODES.CINNAMON_BUN, true, "192.168.1.50", resolveLiterals) shouldBe false
    }

    @Test
    fun `decision is true on API 37 without permission for a LAN literal`() = runTest {
        isLocalNetworkBlocked(Build.VERSION_CODES.CINNAMON_BUN, false, "192.168.1.50", resolveLiterals) shouldBe true
    }

    @Test
    fun `decision is false on API 37 without permission for a public literal`() = runTest {
        isLocalNetworkBlocked(Build.VERSION_CODES.CINNAMON_BUN, false, "8.8.8.8", resolveLiterals) shouldBe false
    }

    @Test
    fun `decision is false for an unparseable url host`() = runTest {
        isLocalNetworkBlocked(Build.VERSION_CODES.CINNAMON_BUN, false, null, resolveLiterals) shouldBe false
    }
}
