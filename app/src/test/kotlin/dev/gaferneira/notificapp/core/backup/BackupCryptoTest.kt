package dev.gaferneira.notificapp.core.backup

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
}
