package dev.gaferneira.notificapp.core.crash

import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

class CrashReportFormatterTest {

    private val buildInfo = CrashBuildInfo(
        versionName = "1.0",
        versionCode = 7,
        sdkInt = 34,
        manufacturer = "Google",
        model = "Pixel 8",
    )
    private val clock = Clock.fixed(Instant.parse("2026-11-20T10:15:30Z"), ZoneOffset.UTC)
    private val formatter = CrashReportFormatter(buildInfo, clock)

    @Test
    fun `report contains timestamp, build info, device, thread and stack trace`() {
        val report = formatter.format(Thread("worker-1"), IllegalStateException("boom"))

        report shouldContain "Time: 2026-11-20T10:15:30Z"
        report shouldContain "App version: 1.0 (7)"
        report shouldContain "Android SDK: 34"
        report shouldContain "Device: Google Pixel 8"
        report shouldContain "Thread: worker-1"
        report shouldContain "java.lang.IllegalStateException: boom"
        report shouldContain "CrashReportFormatterTest"
    }

    @Test
    fun `report includes the cause chain`() {
        val report = formatter.format(Thread("t"), RuntimeException("outer", IllegalArgumentException("inner")))

        report shouldContain "Caused by: java.lang.IllegalArgumentException: inner"
    }

    @Test
    fun `report carries no data beyond the fixed fields and the throwable`() {
        val report = formatter.format(Thread("t"), RuntimeException("x"))

        report.lines().first() shouldBe "Notificapp crash report"
        report shouldNotContain "rule"
    }
}
