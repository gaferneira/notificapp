package dev.gaferneira.notificapp.core.crash

/** App/device facts included in a crash report; injected so the formatter stays pure. */
data class CrashBuildInfo(
    val versionName: String,
    val versionCode: Long,
    val sdkInt: Int,
    val manufacturer: String,
    val model: String,
)
