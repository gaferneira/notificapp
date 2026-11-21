package dev.gaferneira.notificapp.core.common

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class BlockedPackagesTest {

    @Test
    fun `emergency alert and system ui packages are blocked`() {
        isBlockedPackage("com.google.android.cellbroadcastreceiver", "dev.own") shouldBe true
        isBlockedPackage("com.android.cellbroadcastreceiver", "dev.own") shouldBe true
        isBlockedPackage("com.android.systemui", "dev.own") shouldBe true
    }

    @Test
    fun `the apps own package is blocked`() {
        isBlockedPackage("dev.own", "dev.own") shouldBe true
    }

    @Test
    fun `ordinary apps and the debug shell source are not blocked`() {
        isBlockedPackage("com.whatsapp", "dev.own") shouldBe false
        isBlockedPackage(ADB_SHELL_PACKAGE, "dev.own") shouldBe false
    }
}
