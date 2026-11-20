package dev.gaferneira.notificapp.core.backup

import java.io.DataInputStream
import java.io.EOFException
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.security.GeneralSecurityException
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Password-based encryption of the backup container. Pure JVM (`javax.crypto`), so it is unit-testable
 * and works on every supported API level.
 *
 * File layout (all integers big endian):
 * ```
 * magic        17 bytes  "NOTIFICAPP-BACKUP"
 * version       2 bytes  container format version (1)
 * kdf           1 byte   1 = PBKDF2WithHmacSHA256
 * iterations    4 bytes
 * saltLength    1 byte   (16)
 * salt          saltLength bytes
 * nonce        12 bytes  random prefix; each chunk nonce = this XOR chunk counter (last 4 bytes)
 * chunkSize     4 bytes  plaintext bytes per chunk (65536)
 * chunks...     AES-256-GCM, each chunkSize + 16 (tag) bytes, the last one may be shorter
 * ```
 * The plaintext is encrypted in independently authenticated chunks (STREAM construction): the header
 * is bound as additional authenticated data, the chunk index is bound through the nonce, and a "final"
 * flag in the AAD stops truncation at a chunk boundary. Memory stays bounded, and a damaged file fails
 * while being read instead of after buffering everything. Any authentication failure surfaces as
 * [BackupFailure.WrongPasswordOrCorrupt].
 *
 * @param iterations PBKDF2 iterations used when *writing* (reading honours the file's own value)
 */
class BackupCrypto(
    private val iterations: Int = DEFAULT_ITERATIONS,
    private val random: SecureRandom = SecureRandom(),
) {

    /** Returns a stream that encrypts everything written to it into [out]; closing it writes the final chunk (and closes [out]). */
    fun encryptingStream(out: OutputStream, password: CharArray): OutputStream {
        val salt = ByteArray(SALT_LENGTH).also(random::nextBytes)
        val nonce = ByteArray(NONCE_LENGTH).also(random::nextBytes)
        val header = Header(FORMAT_VERSION, KDF_PBKDF2_SHA256, iterations, salt, nonce, CHUNK_SIZE)
        val headerBytes = header.toBytes()
        out.write(headerBytes)
        return EncryptingStream(out, ChunkCiphers(deriveKey(password, salt, iterations), nonce, headerBytes))
    }

    /**
     * Reads and validates the header from [input] and returns a stream of the decrypted plaintext.
     * Throws [BackupFailure.NotABackup], [BackupFailure.UnsupportedFormatVersion] or
     * [BackupFailure.WrongPasswordOrCorrupt] (immediately for the header/first chunk, later for a damaged tail).
     */
    fun decryptingStream(input: InputStream, password: CharArray): InputStream {
        val header = Header.read(input)
        return DecryptingStream(input, ChunkCiphers(deriveKey(password, header.salt, header.iterations), header.nonce, header.toBytes()), header.chunkSize)
    }

    private fun deriveKey(password: CharArray, salt: ByteArray, iterations: Int): SecretKey {
        val spec = PBEKeySpec(password, salt, iterations, KEY_BITS)
        try {
            val bytes = SecretKeyFactory.getInstance(KDF_ALGORITHM).generateSecret(spec).encoded
            return SecretKeySpec(bytes, "AES")
        } finally {
            spec.clearPassword()
        }
    }

    private class Header(
        val version: Int,
        val kdf: Int,
        val iterations: Int,
        val salt: ByteArray,
        val nonce: ByteArray,
        val chunkSize: Int,
    ) {
        fun toBytes(): ByteArray = ByteBuffer.allocate(MAGIC.size + 2 + 1 + 4 + 1 + salt.size + nonce.size + 4)
            .put(MAGIC).putShort(version.toShort()).put(kdf.toByte()).putInt(iterations)
            .put(salt.size.toByte()).put(salt).put(nonce).putInt(chunkSize)
            .array()

        companion object {
            @Suppress("ThrowsCount") // each header check maps to its own typed failure
            fun read(input: InputStream): Header {
                try {
                    val data = DataInputStream(input)
                    val magic = ByteArray(MAGIC.size).also(data::readFully)
                    if (!magic.contentEquals(MAGIC)) throw BackupFailure.NotABackup()
                    val version = data.readUnsignedShort()
                    if (version != FORMAT_VERSION) throw BackupFailure.UnsupportedFormatVersion(version)
                    val kdf = data.readUnsignedByte()
                    val iterations = data.readInt()
                    val saltLength = data.readUnsignedByte()
                    val valid = kdf == KDF_PBKDF2_SHA256 && iterations in 1..MAX_ITERATIONS && saltLength in 1..MAX_SALT_LENGTH
                    if (!valid) throw BackupFailure.NotABackup()
                    val salt = ByteArray(saltLength).also(data::readFully)
                    val nonce = ByteArray(NONCE_LENGTH).also(data::readFully)
                    val chunkSize = data.readInt()
                    if (chunkSize !in 1..MAX_CHUNK_SIZE) throw BackupFailure.NotABackup()
                    return Header(version, kdf, iterations, salt, nonce, chunkSize)
                } catch (e: EOFException) {
                    throw BackupFailure.NotABackup(e)
                }
            }
        }
    }

    /** Builds the AES-GCM cipher of one chunk: counter-derived nonce, header and "final" flag as AAD. */
    private class ChunkCiphers(
        private val key: SecretKey,
        private val baseNonce: ByteArray,
        private val header: ByteArray,
    ) {
        fun create(mode: Int, counter: Int, isFinal: Boolean): Cipher {
            val nonce = baseNonce.copyOf()
            // XOR the chunk counter into the last four nonce bytes so no (key, nonce) pair repeats within a file.
            for (i in 0 until Int.SIZE_BYTES) {
                val shift = 8 * (Int.SIZE_BYTES - 1 - i)
                nonce[NONCE_LENGTH - Int.SIZE_BYTES + i] = (nonce[NONCE_LENGTH - Int.SIZE_BYTES + i].toInt() xor (counter ushr shift)).toByte()
            }
            return Cipher.getInstance("AES/GCM/NoPadding").apply {
                init(mode, key, GCMParameterSpec(TAG_BITS, nonce))
                updateAAD(header)
                updateAAD(byteArrayOf(if (isFinal) 1 else 0))
            }
        }
    }

    private class EncryptingStream(
        private val out: OutputStream,
        private val ciphers: ChunkCiphers,
    ) : OutputStream() {
        private val buffer = ByteArray(CHUNK_SIZE)
        private var filled = 0
        private var counter = 0
        private var closed = false

        override fun write(b: Int) {
            write(byteArrayOf(b.toByte()), 0, 1)
        }

        override fun write(b: ByteArray, off: Int, len: Int) {
            var offset = off
            var remaining = len
            while (remaining > 0) {
                // A full buffer is only flushed once more data arrives, so the last chunk is always held back for close().
                if (filled == CHUNK_SIZE) flushChunk(isFinal = false)
                val n = minOf(remaining, CHUNK_SIZE - filled)
                System.arraycopy(b, offset, buffer, filled, n)
                filled += n
                offset += n
                remaining -= n
            }
        }

        override fun flush() = out.flush()

        override fun close() {
            if (closed) return
            closed = true
            try {
                flushChunk(isFinal = true)
                out.flush()
            } finally {
                out.close()
            }
        }

        private fun flushChunk(isFinal: Boolean) {
            val cipher = ciphers.create(Cipher.ENCRYPT_MODE, counter, isFinal)
            out.write(cipher.doFinal(buffer, 0, filled))
            filled = 0
            counter++
        }
    }

    private class DecryptingStream(
        private val input: InputStream,
        private val ciphers: ChunkCiphers,
        chunkSize: Int,
    ) : InputStream() {
        private val blockSize = chunkSize + TAG_BYTES
        private var current = readBlock(blockSize)
        private var plain = ByteArray(0)
        private var position = 0
        private var counter = 0
        private var finished = false

        override fun read(): Int {
            val one = ByteArray(1)
            return if (read(one, 0, 1) == -1) -1 else one[0].toInt() and 0xFF
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            val hasData = len == 0 || fillPlain()
            return when {
                len == 0 -> 0
                !hasData -> -1
                else -> copyOut(b, off, len)
            }
        }

        /** Decrypts chunks until plaintext is available; false at the end of the stream. */
        private fun fillPlain(): Boolean {
            while (position >= plain.size && !finished) advance()
            return position < plain.size
        }

        private fun copyOut(b: ByteArray, off: Int, len: Int): Int {
            val n = minOf(len, plain.size - position)
            System.arraycopy(plain, position, b, off, n)
            position += n
            return n
        }

        override fun close() = input.close()

        private fun advance() {
            val next = readBlock(blockSize)
            val isFinal = next.isEmpty()
            // A chunk must at least hold its tag; anything shorter means a truncated file.
            if (current.size < TAG_BYTES) throw BackupFailure.WrongPasswordOrCorrupt()
            val cipher = ciphers.create(Cipher.DECRYPT_MODE, counter, isFinal)
            plain = try {
                cipher.doFinal(current)
            } catch (e: GeneralSecurityException) {
                throw BackupFailure.WrongPasswordOrCorrupt(e)
            }
            position = 0
            counter++
            current = next
            finished = isFinal
        }

        private fun readBlock(size: Int): ByteArray {
            val block = ByteArray(size)
            var read = 0
            while (read < size) {
                val n = input.read(block, read, size - read)
                if (n == -1) break
                read += n
            }
            return if (read == size) block else block.copyOf(read)
        }
    }

    companion object {
        const val FORMAT_VERSION = 1
        const val DEFAULT_ITERATIONS = 310_000
        private val MAGIC = "NOTIFICAPP-BACKUP".toByteArray(Charsets.US_ASCII)
        private const val KDF_PBKDF2_SHA256 = 1
        private const val KDF_ALGORITHM = "PBKDF2WithHmacSHA256"
        private const val KEY_BITS = 256
        private const val SALT_LENGTH = 16
        private const val NONCE_LENGTH = 12
        private const val CHUNK_SIZE = 64 * 1024
        private const val TAG_BYTES = 16
        private const val TAG_BITS = TAG_BYTES * 8
        private const val MAX_ITERATIONS = 5_000_000
        private const val MAX_SALT_LENGTH = 64
        private const val MAX_CHUNK_SIZE = 1024 * 1024

        /** Whether [prefix] (the first bytes of a file) starts with the backup magic; used to sniff picked files. */
        fun looksLikeBackup(prefix: ByteArray): Boolean = prefix.size >= MAGIC.size && prefix.copyOf(MAGIC.size).contentEquals(MAGIC)

        /** Number of leading bytes [looksLikeBackup] needs. */
        val MAGIC_LENGTH: Int get() = MAGIC.size
    }
}
