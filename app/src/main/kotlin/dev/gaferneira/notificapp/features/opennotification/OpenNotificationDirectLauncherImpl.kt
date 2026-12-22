package dev.gaferneira.notificapp.features.opennotification

import android.content.Context
import android.content.Intent
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.gaferneira.notificapp.core.notification.action.opennotification.OpenNotificationDirectLauncher
import dev.gaferneira.notificapp.core.notification.action.quickactions.AndroidOriginalContentIntent
import dev.gaferneira.notificapp.core.notification.action.quickactions.OriginalContentIntent
import dev.gaferneira.notificapp.features.opennotification.ui.OpenNotificationActivity
import javax.inject.Inject

internal const val EXTRA_OPEN_TARGET = "open_notification_target"
internal const val EXTRA_OPEN_APP_NAME = "open_notification_app_name"

internal class OpenNotificationDirectLauncherImpl @Inject constructor(
    @ApplicationContext private val context: Context,
) : OpenNotificationDirectLauncher {
    override fun launch(target: OriginalContentIntent, appName: String) {
        context.startActivity(
            Intent(context, OpenNotificationActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra(EXTRA_OPEN_TARGET, (target as AndroidOriginalContentIntent).pendingIntent)
                .putExtra(EXTRA_OPEN_APP_NAME, appName),
        )
    }
}
