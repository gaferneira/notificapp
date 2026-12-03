package dev.gaferneira.notificapp.testutil.fakes

import dev.gaferneira.notificapp.core.backup.BackupFileStore
import dev.gaferneira.notificapp.domain.model.BackupEnvelope
import dev.gaferneira.notificapp.domain.model.BackupHistoryEstimate
import dev.gaferneira.notificapp.domain.model.BackupManifest
import dev.gaferneira.notificapp.domain.model.BackupProgress
import dev.gaferneira.notificapp.domain.model.BackupProtection
import dev.gaferneira.notificapp.domain.repository.BackupRepository
import kotlinx.coroutines.CompletableDeferred
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

/** Scriptable [BackupRepository] recording the arguments it was called with. */
class FakeBackupRepository : BackupRepository {
    var estimate: Result<BackupHistoryEstimate> = Result.success(BackupHistoryEstimate(10, 5, 8, 12_000))
    var createResult: Result<BackupManifest>? = null
    var envelopeResult: Result<BackupEnvelope> = Result.success(BackupEnvelope(isEncrypted = true))
    var inspectResult: Result<BackupManifest> = Result.success(MANIFEST)
    var restoreResult: Result<BackupManifest> = Result.success(MANIFEST)

    /** When set, create/restore suspend until it completes, so tests can observe the busy state. */
    var gate: CompletableDeferred<Unit>? = null

    var createCalls = mutableListOf<CreateCall>()
    var inspectPasswords = mutableListOf<String?>()
    var restoreCalls = mutableListOf<RestoreCall>()

    data class CreateCall(val protection: BackupProtection, val includeHistory: Boolean)
    data class RestoreCall(val password: String?, val restoreHistory: Boolean)

    override suspend fun estimateHistory() = estimate

    override suspend fun createBackup(output: OutputStream, protection: BackupProtection, includeHistory: Boolean, onProgress: (BackupProgress) -> Unit): Result<BackupManifest> {
        createCalls += CreateCall(protection, includeHistory)
        onProgress(BackupProgress(1, 4))
        gate?.await()
        output.write("backup-bytes".toByteArray())
        output.close()
        return createResult ?: Result.success(MANIFEST.copy(includesHistory = includeHistory))
    }

    override suspend fun readEnvelope(input: InputStream) = envelopeResult

    override suspend fun inspectBackup(input: InputStream, password: String?): Result<BackupManifest> {
        inspectPasswords += password
        return inspectResult
    }

    override suspend fun restoreBackup(input: InputStream, password: String?, restoreHistory: Boolean, onProgress: (BackupProgress) -> Unit): Result<BackupManifest> {
        restoreCalls += RestoreCall(password, restoreHistory)
        onProgress(BackupProgress(2, 4))
        gate?.await()
        return restoreResult
    }

    companion object {
        val MANIFEST = BackupManifest(
            formatVersion = 1,
            appVersion = "1.0.0",
            dbSchemaVersion = 3,
            createdAt = 1_000L,
            includesHistory = true,
            counts = mapOf("rules" to 2, "webhooks" to 1),
        )
    }
}

/** In-memory [BackupFileStore]; a uri not registered in [documents] fails to open. */
class FakeBackupFileStore : BackupFileStore {
    val outputs = mutableMapOf<String, ByteArrayOutputStream>()
    val documents = mutableMapOf<String, ByteArray>()
    val deleted = mutableListOf<String>()
    var failOutput = false

    override fun openOutput(uri: String): Result<OutputStream> {
        if (failOutput) return Result.failure(IOException("read-only"))
        return Result.success(ByteArrayOutputStream().also { outputs[uri] = it })
    }

    override fun openInput(uri: String): Result<InputStream> = documents[uri]?.let { Result.success(ByteArrayInputStream(it) as InputStream) }
        ?: Result.failure(IOException("missing $uri"))

    override fun delete(uri: String) {
        deleted += uri
    }
}
