package dev.gaferneira.notificapp.core.backup

import dev.gaferneira.notificapp.domain.model.BackupEnvelope
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.api.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlin.random.Random

class BackupCryptoTest {

    // Few iterations keep the suite fast; the default is asserted separately.
    private val crypto = BackupCrypto(iterations = 1_000)
    private val password = "correct horse".toCharArray()

    private fun encrypt(plain: ByteArray, pass: CharArray = password): ByteArray {
        val out = ByteArrayOutputStream()
        crypto.encryptingStream(out, pass).use { it.write(plain) }
        return out.toByteArray()
    }

    private fun decrypt(file: ByteArray, pass: CharArray = password): ByteArray = crypto.decryptingStream(ByteArrayInputStream(file), pass).readBytes()

    @Test
    fun `round trip restores small plaintext`() {
        // Given
        val plain = "hello backup".toByteArray()

        // When
        val result = decrypt(encrypt(plain))

        // Then
        result shouldBe plain
    }

    @Test
    fun `round trip restores empty plaintext`() {
        decrypt(encrypt(ByteArray(0))) shouldBe ByteArray(0)
    }

    @Test
    fun `round trip restores plaintext spanning several chunks and an exact multiple of the chunk size`() {
        val chunk = 64 * 1024
        for (size in listOf(chunk - 1, chunk, chunk + 1, 3 * chunk, 3 * chunk + 17)) {
            val plain = Random(size).nextBytes(size)
            decrypt(encrypt(plain)) shouldBe plain
        }
    }

    @Test
    fun `file starts with the plaintext magic and never contains the plaintext`() {
        val plain = "SECRET-WEBHOOK-TOKEN".toByteArray()

        val file = encrypt(plain)

        BackupCrypto.looksLikeBackup(file) shouldBe true
        String(file, Charsets.ISO_8859_1).contains("SECRET-WEBHOOK-TOKEN") shouldBe false
    }

    @Test
    fun `two encryptions of the same plaintext differ because salt and nonce are random`() {
        val plain = "same".toByteArray()

        encrypt(plain).contentEquals(encrypt(plain)) shouldBe false
    }

    @Test
    fun `wrong password fails with WrongPasswordOrCorrupt`() {
        val file = encrypt("data".toByteArray())

        shouldThrow<BackupFailure.WrongPasswordOrCorrupt> { decrypt(file, "wrong".toCharArray()) }
    }

    @Test
    fun `a flipped byte in the ciphertext fails authentication`() {
        val file = encrypt(Random(1).nextBytes(200_000))
        file[file.size - 40] = (file[file.size - 40].toInt() xor 1).toByte()

        shouldThrow<BackupFailure.WrongPasswordOrCorrupt> { decrypt(file) }
    }

    @Test
    fun `a flipped byte in the header fails authentication or is rejected`() {
        val file = encrypt("data".toByteArray())
        // Byte inside the iteration count (offset 20..23): a different key is derived, so GCM must reject it.
        file[23] = (file[23].toInt() xor 1).toByte()

        shouldThrow<BackupFailure> { decrypt(file) }
    }

    @Test
    fun `truncating the file at a chunk boundary is detected`() {
        val chunkWithTag = 64 * 1024 + 16
        val file = encrypt(Random(2).nextBytes(3 * 64 * 1024 + 5))
        val headerLength = file.size - (3 * chunkWithTag + 5 + 16)

        val truncated = file.copyOf(headerLength + chunkWithTag)

        shouldThrow<BackupFailure.WrongPasswordOrCorrupt> { decrypt(truncated) }
    }

    @Test
    fun `truncating inside the last chunk is detected`() {
        val file = encrypt(Random(3).nextBytes(1000))

        shouldThrow<BackupFailure.WrongPasswordOrCorrupt> { decrypt(file.copyOf(file.size - 3)) }
    }

    @Test
    fun `a file cut inside the header is not a backup`() {
        val file = encrypt("data".toByteArray())

        shouldThrow<BackupFailure.NotABackup> { decrypt(file.copyOf(30)) }
    }

    @Test
    fun `wrong magic is not a backup`() {
        val file = encrypt("data".toByteArray())
        file[0] = 'X'.code.toByte()

        shouldThrow<BackupFailure.NotABackup> { decrypt(file) }
        BackupCrypto.looksLikeBackup(file) shouldBe false
    }

    @Test
    fun `an unrelated file is not a backup`() {
        shouldThrow<BackupFailure.NotABackup> { decrypt("{\"format\":\"notificapp-rules\"}".toByteArray()) }
        shouldThrow<BackupFailure.NotABackup> { decrypt(ByteArray(0)) }
    }

    @Test
    fun `a newer container version is rejected before any key derivation`() {
        val file = encrypt("data".toByteArray())
        file[18] = 9 // low byte of the big-endian version at offset 17..18

        val failure = shouldThrow<BackupFailure.UnsupportedFormatVersion> { decrypt(file) }

        failure.version shouldBe 9
    }

    @Test
    fun `default iteration count meets the minimum`() {
        (BackupCrypto.DEFAULT_ITERATIONS >= 310_000) shouldBe true
        val file = ByteArrayOutputStream().also { BackupCrypto().encryptingStream(it, password).close() }.toByteArray()
        // Iterations are stored big endian at offset 20..23.
        val iterations = java.nio.ByteBuffer.wrap(file, 20, 4).int
        iterations shouldBe BackupCrypto.DEFAULT_ITERATIONS
        decrypt(file).size shouldBe 0
    }

    @Test
    fun `failures are typed backup failures`() {
        val failure = runCatching { decrypt(encrypt("x".toByteArray()), "nope".toCharArray()) }.exceptionOrNull()

        failure.shouldBeInstanceOf<BackupFailure.WrongPasswordOrCorrupt>()
    }

    // region container v2: hint + unencrypted

    private fun encryptWithHint(plain: ByteArray, hint: String?): ByteArray {
        val out = ByteArrayOutputStream()
        crypto.encryptingStream(out, password, hint).use { it.write(plain) }
        return out.toByteArray()
    }

    @Test
    fun `a backup with a hint round trips and shows the hint without the password`() {
        val plain = Random(7).nextBytes(100_000)
        val file = encryptWithHint(plain, "my first dog, \u00e9\u00f1")

        val envelope = crypto.readEnvelope(ByteArrayInputStream(file))

        envelope shouldBe BackupEnvelope(isEncrypted = true, passwordHint = "my first dog, \u00e9\u00f1")
        crypto.openingStream(ByteArrayInputStream(file), password).readBytes() shouldBe plain
        decrypt(file) shouldBe plain
    }

    @Test
    fun `a backup without a hint keeps the original v1 header`() {
        val file = encryptWithHint("x".toByteArray(), hint = null)

        file[18].toInt() shouldBe 1 // version low byte
        crypto.readEnvelope(ByteArrayInputStream(file)) shouldBe BackupEnvelope(isEncrypted = true, passwordHint = null)
    }

    @Test
    fun `a blank hint is not stored`() {
        val file = encryptWithHint("x".toByteArray(), hint = "   ")

        crypto.readEnvelope(ByteArrayInputStream(file)).passwordHint shouldBe null
    }

    @Test
    fun `the hint is plaintext in the file but the content is not`() {
        val file = encryptWithHint("SECRET-TOKEN".toByteArray(), "visible hint")

        String(file, Charsets.ISO_8859_1).contains("visible hint") shouldBe true
        String(file, Charsets.ISO_8859_1).contains("SECRET-TOKEN") shouldBe false
    }

    @Test
    fun `tampering with the hint is detected as authentication failure`() {
        val file = encryptWithHint("data".toByteArray(), "aaaa")
        val at = String(file, Charsets.ISO_8859_1).indexOf("aaaa")
        file[at] = 'b'.code.toByte()

        shouldThrow<BackupFailure.WrongPasswordOrCorrupt> { decrypt(file) }
    }

    @Test
    fun `a hint over the byte limit is refused`() {
        shouldThrow<IllegalArgumentException> { encryptWithHint("x".toByteArray(), "x".repeat(401)) }
    }

    @Test
    fun `an unencrypted backup passes content through and is flagged in the header`() {
        val plain = "PLAIN-CONTENT".toByteArray()
        val out = ByteArrayOutputStream()
        crypto.plainStream(out).use { it.write(plain) }
        val file = out.toByteArray()

        BackupCrypto.looksLikeBackup(file) shouldBe true
        crypto.readEnvelope(ByteArrayInputStream(file)) shouldBe BackupEnvelope(isEncrypted = false)
        crypto.openingStream(ByteArrayInputStream(file), null).readBytes() shouldBe plain
        crypto.openingStream(ByteArrayInputStream(file), "ignored".toCharArray()).readBytes() shouldBe plain
    }

    @Test
    fun `an encrypted file is never opened without a password`() {
        shouldThrow<BackupFailure.WrongPasswordOrCorrupt> { crypto.openingStream(ByteArrayInputStream(encrypt("x".toByteArray())), null) }
    }

    @Test
    fun `a v2 header with an unknown mode is not a backup`() {
        val out = ByteArrayOutputStream()
        crypto.plainStream(out).close()
        val file = out.toByteArray()
        file[19] = 7

        shouldThrow<BackupFailure.NotABackup> { crypto.readEnvelope(ByteArrayInputStream(file)) }
    }

    @Test
    fun `an unencrypted failed decrypt is not confused with a wrong password`() {
        // The mode byte, not a decryption failure, decides: a truncated plain header is simply not a backup.
        val out = ByteArrayOutputStream()
        crypto.plainStream(out).close()

        shouldThrow<BackupFailure.NotABackup> { crypto.readEnvelope(ByteArrayInputStream(out.toByteArray().copyOf(19))) }
    }

    // endregion
}
