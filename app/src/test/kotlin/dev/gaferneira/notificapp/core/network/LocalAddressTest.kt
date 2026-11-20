package dev.gaferneira.notificapp.core.network

import io.kotest.matchers.shouldBe
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import java.net.InetAddress

class LocalAddressTest {

    @ParameterizedTest
    @ValueSource(strings = ["192.168.1.50", "10.0.0.1", "172.16.0.1", "169.254.1.1", "fd00::1", "fe80::1"])
    fun `local addresses are classified as local`(literal: String) {
        isLocalAddress(InetAddress.getByName(literal)) shouldBe true
    }

    @ParameterizedTest
    @ValueSource(strings = ["8.8.8.8", "127.0.0.1", "::1", "100.64.0.1"])
    fun `public, loopback and CGNAT addresses are not local`(literal: String) {
        isLocalAddress(InetAddress.getByName(literal)) shouldBe false
    }
}
