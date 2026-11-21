package dev.gaferneira.notificapp.core.common

import dev.gaferneira.notificapp.BuildConfig

/**
 * Packages that can never be monitored or acted on, no matter what the user (or an imported rule /
 * restored backup) selected. Single source of truth: the installed-apps source hides them from both
 * pickers and the capture path ignores them defensively.
 *
 * - `com.google.android.cellbroadcastreceiver` / `com.android.cellbroadcastreceiver`: emergency and
 *   government alerts (AOSP and Google variants). A dismiss/snooze rule must never be able to
 *   swallow a safety-critical alert.
 * - `com.android.systemui`: system UI notifications (connectivity, USB, battery, ...); dismissing
 *   them can break device state indicators and they are never useful to extract from.
 * - The app's own package: acting on our own notifications (listener status, alarms) would create
 *   feedback loops and could dismiss the very alerts the app raised.
 */
val BLOCKED_PACKAGES: Set<String> = setOf(
    "com.google.android.cellbroadcastreceiver",
    "com.android.cellbroadcastreceiver",
    "com.android.systemui",
)

/** True when [packageName] is on the hard block list or is [ownPackageName] (the app itself). */
fun isBlockedPackage(packageName: String, ownPackageName: String = BuildConfig.APPLICATION_ID): Boolean = packageName in BLOCKED_PACKAGES || packageName == ownPackageName
