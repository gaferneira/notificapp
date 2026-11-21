package dev.gaferneira.notificapp.core.crash

import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

class CrashReportHandlerTest {

    @TempDir
    lateinit var dir: File

    private val formatter = CrashReportFormatter(
        CrashBuildInfo("1.0", 1, 34, "Google", "Pixel"),
        Clock.fixed(Instant.parse("2026-11-20T10:15:30Z"), ZoneOffset.UTC),
    )

    @Test
    fun `writes the report then delegates to the previous handler`() {
        val store = FileCrashReportStore(File(dir, "crash/last.txt"))
        var delegated: Throwable? = null
        val handler = CrashReportHandler(formatter, store) { _, e -> delegated = e }
        val error = IllegalStateException("boom")

        handler.uncaughtException(Thread("main"), error)

        delegated shouldBe error
        store.read()!! shouldContain "boom"
    }

    @Test
    fun `second crash overwrites the first report`() {
        val store = FileCrashReportStore(File(dir, "last.txt"))
        val handler = CrashReportHandler(formatter, store, null)

        handler.uncaughtException(Thread("main"), RuntimeException("alpha-error"))
        handler.uncaughtException(Thread("main"), RuntimeException("beta-error"))

        val report = store.read()!!
        report shouldContain "beta-error"
        (report.contains("alpha-error")) shouldBe false
    }

    @Test
    fun `write failure never throws and still delegates`() {
        val blocker = File(dir, "blocker").apply { writeText("x") }
        val store = FileCrashReportStore(File(blocker, "last.txt")) // parent is a file: cannot write
        var delegated = false
        val handler = CrashReportHandler(formatter, store) { _, _ -> delegated = true }

        handler.uncaughtException(Thread("main"), RuntimeException("boom"))

        delegated shouldBe true
        store.read() shouldBe null
    }

    @Test
    fun `a throwing previous handler does not propagate`() {
        val store = FileCrashReportStore(File(dir, "last.txt"))
        val handler = CrashReportHandler(formatter, store) { _, _ -> error("previous failed") }

        handler.uncaughtException(Thread("main"), RuntimeException("boom"))

        store.read()!! shouldContain "boom"
    }
}
