package dev.gaferneira.notificapp.core.common

import dev.gaferneira.notificapp.BuildConfig
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/**
 * Unit tests run against the debug variant (`testDebugUnitTest`), so [BuildConfig.DEBUG] is true
 * here; the release behavior (always false) follows from the same expression.
 */
class DebugNotificationSourcesTest {

    @Test
    fun `adb shell package is a debug notification source in debug builds`() {
        isDebugNotificationSource("com.android.shell") shouldBe BuildConfig.DEBUG
    }

    @Test
    fun `other system packages are never debug notification sources`() {
        isDebugNotificationSource("com.android.systemui") shouldBe false
    }
}
