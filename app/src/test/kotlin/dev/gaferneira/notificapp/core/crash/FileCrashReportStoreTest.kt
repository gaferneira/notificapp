package dev.gaferneira.notificapp.core.crash

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class FileCrashReportStoreTest {

    @TempDir
    lateinit var dir: File

    @Test
    fun `read returns null when no report exists`() {
        FileCrashReportStore(File(dir, "last.txt")).read() shouldBe null
    }

    @Test
    fun `write then read returns the report`() {
        val store = FileCrashReportStore(File(dir, "sub/last.txt"))

        store.write("report") shouldBe true

        store.read() shouldBe "report"
    }

    @Test
    fun `delete removes the report`() {
        val store = FileCrashReportStore(File(dir, "last.txt"))
        store.write("report")

        store.delete()

        store.read() shouldBe null
    }

    @Test
    fun `blank report reads as absent`() {
        val file = File(dir, "last.txt").apply { writeText("  \n") }

        FileCrashReportStore(file).read() shouldBe null
    }
}
