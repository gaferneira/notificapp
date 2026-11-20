package dev.gaferneira.notificapp.testutil.fakes

import dev.gaferneira.notificapp.core.rulesharing.RuleFileStore

/** In-memory [RuleFileStore] recording what would be written; set [fail] to simulate I/O errors. */
class FakeRuleFileStore : RuleFileStore {

    /** Destination uri -> written content (Save to file). */
    val saved = mutableMapOf<String, String>()

    /** File name -> written content (Share cache). */
    val shared = mutableMapOf<String, String>()

    /** Document uri -> content returned by [read]; a uri not listed fails to read. */
    val documents = mutableMapOf<String, String>()

    var fail: Boolean = false

    override fun writeTo(uri: String, content: String): Result<Unit> {
        if (fail) return Result.failure(java.io.IOException("disk full"))
        saved[uri] = content
        return Result.success(Unit)
    }

    override fun writeToShareCache(fileName: String, content: String): Result<String> {
        if (fail) return Result.failure(java.io.IOException("disk full"))
        shared[fileName] = content
        return Result.success("content://fake/$fileName")
    }

    override fun read(uri: String): Result<String> {
        if (fail) return Result.failure(java.io.IOException("unreadable"))
        return documents[uri]?.let { Result.success(it) } ?: Result.failure(java.io.FileNotFoundException(uri))
    }
}
