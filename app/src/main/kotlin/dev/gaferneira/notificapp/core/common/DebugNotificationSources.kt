package dev.gaferneira.notificapp.core.common

import dev.gaferneira.notificapp.BuildConfig

/**
 * Package that owns notifications posted with `adb shell cmd notification post`. It is a system
 * app without a launcher icon, so the app pickers hide it by default.
 */
const val ADB_SHELL_PACKAGE = "com.android.shell"

/**
 * True when [packageName] must be selectable (monitored apps + rule app picker) even though the
 * normal filters would hide it - **debug builds only**, so rules can be tested end to end with
 * adb-posted notifications. Always false in release builds. The package is made visible to
 * PackageManager by `app/src/debug/AndroidManifest.xml`.
 */
fun isDebugNotificationSource(packageName: String, isDebugBuild: Boolean = BuildConfig.DEBUG): Boolean = isDebugBuild && packageName == ADB_SHELL_PACKAGE
