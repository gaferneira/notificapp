package dev.gaferneira.notificapp.qafixture

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat

/**
 * Posts synthetic QA notifications on channel [CHANNEL_ID] (IMPORTANCE_DEFAULT). Synthetic content only.
 *
 * Exact text formats (E2E tests parse/match these; `<marker>` is the run marker):
 * - Bank alert:    title `QA Bank`, text `Card purchase of <currency> <amount> at <merchant>. Ref <marker>`
 *   (defaults: currency `USD`, amount `42.50`, merchant `Corner Cafe`), id [BANK_ID].
 * - Control:       title `QA Weather`, text `Sunny tomorrow <marker>`, id [CONTROL_ID].
 * - Chat alerts:   five notifications, title `QA Chat`, text `Message <n> of 5 <marker>` (n = 1..5),
 *   ids [CHAT_ID_BASE] + n.
 * - Template:     title and text from [QaTemplates] (one per bundled rule template; a `{code}` placeholder becomes a
 *   fresh random 6-digit code per post), sub text `<marker>`,
 *   id [TEMPLATE_ID_BASE] + index in [QaTemplates.all]; status `Posted template <key> (<marker>)`.
 * - Clear:         cancels every notification this app has posted; status `Cleared all test alerts (<marker>)`.
 * - If POST_NOTIFICATIONS is not granted nothing is posted and the status is [NOT_POSTED] (it never contains the marker).
 */
class QaNotifier(private val context: Context) {
    private val manager = context.getSystemService(NotificationManager::class.java)

    fun ensureChannel() {
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, context.getString(R.string.channel_name), NotificationManager.IMPORTANCE_DEFAULT),
        )
    }

    fun postBank(
        marker: String,
        amount: String = DEFAULT_AMOUNT,
        currency: String = DEFAULT_CURRENCY,
        merchant: String = DEFAULT_MERCHANT,
    ): String {
        val text = "Card purchase of $currency $amount at $merchant. Ref $marker"
        if (!post(BANK_ID, "QA Bank", text)) return NOT_POSTED
        return "Posted bank alert: $text"
    }

    fun postControl(marker: String): String {
        val text = "Sunny tomorrow $marker"
        if (!post(CONTROL_ID, "QA Weather", text)) return NOT_POSTED
        return "Posted control alert: $text"
    }

    fun postChats(marker: String): String {
        for (n in 1..CHAT_COUNT) {
            if (!post(CHAT_ID_BASE + n, "QA Chat", "Message $n of $CHAT_COUNT $marker")) return NOT_POSTED
        }
        return "Posted $CHAT_COUNT chat alerts ($marker)"
    }

    fun postTemplate(
        key: String,
        marker: String,
    ): String {
        val sample = QaTemplates.find(key) ?: return "Unknown template: $key"
        val id = TEMPLATE_ID_BASE + QaTemplates.all.indexOf(sample)
        if (!post(id, sample.title, QaTemplates.render(sample), subText = marker)) return NOT_POSTED
        return "Posted template ${sample.key} ($marker)"
    }

    fun clear(marker: String): String {
        manager.cancelAll()
        return "Cleared all test alerts ($marker)"
    }

    @SuppressLint("MissingPermission") // Checked via hasPermission() below.
    private fun post(
        id: Int,
        title: String,
        text: String,
        subText: String? = null,
    ): Boolean {
        ensureChannel()
        if (!hasPermission()) return false
        val notification =
            NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(title)
                .setContentText(text)
                .setAutoCancel(true)
                .apply { subText?.let { setSubText(it) } }
                .build()
        manager.notify(id, notification)
        return true
    }

    private fun hasPermission(): Boolean = android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED

    companion object {
        const val NOT_POSTED = "Not posted: POST_NOTIFICATIONS not granted"
        const val CHANNEL_ID = "qa_fixture_alerts"
        const val BANK_ID = 1001
        const val CONTROL_ID = 1002
        const val CHAT_ID_BASE = 2000
        const val TEMPLATE_ID_BASE = 3000
        const val CHAT_COUNT = 5
        const val DEFAULT_AMOUNT = "42.50"
        const val DEFAULT_CURRENCY = "USD"
        const val DEFAULT_MERCHANT = "Corner Cafe"
    }
}
