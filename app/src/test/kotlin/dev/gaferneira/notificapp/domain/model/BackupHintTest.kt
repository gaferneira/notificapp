package dev.gaferneira.notificapp.domain.model

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class BackupHintTest {

    @Test
    fun `no or blank hint is fine`() {
        BackupHint.validate(null, "password-1") shouldBe null
        BackupHint.validate("   ", "password-1") shouldBe null
        BackupHint.normalize("  ") shouldBe null
        BackupHint.normalize(" a hint ") shouldBe "a hint"
    }

    @Test
    fun `a hint equal to the password is rejected`() {
        BackupHint.validate("password-1", "password-1") shouldBe BackupHint.Problem.CONTAINS_PASSWORD
    }

    @Test
    fun `a hint containing the password is rejected ignoring case and surrounding text`() {
        BackupHint.validate("It is PASSWORD-1, ok", "password-1") shouldBe BackupHint.Problem.CONTAINS_PASSWORD
    }

    @Test
    fun `a hint over the limit is rejected and at the limit is accepted`() {
        BackupHint.validate("x".repeat(BackupHint.MAX_LENGTH), "password-1") shouldBe null
        BackupHint.validate("x".repeat(BackupHint.MAX_LENGTH + 1), "password-1") shouldBe BackupHint.Problem.TOO_LONG
    }
}
