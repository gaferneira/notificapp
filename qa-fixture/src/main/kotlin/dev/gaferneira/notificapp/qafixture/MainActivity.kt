package dev.gaferneira.notificapp.qafixture

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import java.util.Random

/**
 * QA fixture screen. Intent extras (all optional Strings) let tests drive it without typing:
 * `marker` (overrides the field), `action` (`post_bank` | `post_chat` | `post_template` | `clear`),
 * for `post_template`: `template` (an asset file name without `.json`, e.g. `bank-payment-tracker`; see [QaTemplates],
 * the list screen has one button per template),
 * and for `post_bank`: `amount`, `currency`, `merchant`, `variant` (`control` posts a non-bank
 * "QA Weather" notification instead). Handled in onCreate (first creation only, not on recreation) and onNewIntent (singleTop).
 * `clear` reports `Cleared all test alerts (<marker>)`, so callers can wait on a fresh marker nonce.
 */
class MainActivity : Activity() {
    private lateinit var markerInput: EditText
    private lateinit var statusText: TextView
    private lateinit var notifier: QaNotifier

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        notifier = QaNotifier(this)
        notifier.ensureChannel()
        markerInput = findViewById(R.id.marker_input)
        statusText = findViewById(R.id.status_text)
        markerInput.setText(randomMarker())

        findViewById<android.view.View>(R.id.post_bank_alert).setOnClickListener {
            show(notifier.postBank(marker()))
        }
        findViewById<android.view.View>(R.id.send_chat_alerts).setOnClickListener {
            show(notifier.postChats(marker()))
        }
        val templateList = findViewById<LinearLayout>(R.id.template_list)
        QaTemplates.all.forEach { sample ->
            templateList.addView(
                Button(this).apply {
                    text = sample.key
                    tag = "template_${sample.key}"
                    isAllCaps = false
                    setOnClickListener { show(notifier.postTemplate(sample.key, marker())) }
                },
            )
        }
        findViewById<android.view.View>(R.id.clear_test_alerts).setOnClickListener {
            show(notifier.clear(marker()))
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQUEST_POST_NOTIFICATIONS)
        }
        if (savedInstanceState == null) handle(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handle(intent)
    }

    private fun handle(intent: Intent?) {
        intent ?: return
        intent.getStringExtra(EXTRA_MARKER)?.takeIf { it.isNotBlank() }?.let { markerInput.setText(it) }
        when (intent.getStringExtra(EXTRA_ACTION)) {
            ACTION_POST_BANK ->
                if (intent.getStringExtra(EXTRA_VARIANT) == VARIANT_CONTROL) {
                    show(notifier.postControl(marker()))
                } else {
                    show(
                        notifier.postBank(
                            marker = marker(),
                            amount = intent.getStringExtra(EXTRA_AMOUNT) ?: QaNotifier.DEFAULT_AMOUNT,
                            currency = intent.getStringExtra(EXTRA_CURRENCY) ?: QaNotifier.DEFAULT_CURRENCY,
                            merchant = intent.getStringExtra(EXTRA_MERCHANT) ?: QaNotifier.DEFAULT_MERCHANT,
                        ),
                    )
                }
            ACTION_POST_CHAT -> show(notifier.postChats(marker()))
            ACTION_POST_TEMPLATE ->
                show(notifier.postTemplate(intent.getStringExtra(EXTRA_TEMPLATE).orEmpty(), marker()))
            ACTION_CLEAR -> show(notifier.clear(marker()))
        }
    }

    private fun marker(): String = markerInput.text.toString().trim().ifEmpty { randomMarker() }

    private fun show(message: String) {
        statusText.text = message
    }

    private fun randomMarker(): String {
        val random = Random()
        return "QA-" + (1..MARKER_LENGTH).map { MARKER_CHARS[random.nextInt(MARKER_CHARS.length)] }.joinToString("")
    }

    companion object {
        const val EXTRA_MARKER = "marker"
        const val EXTRA_ACTION = "action"
        const val EXTRA_AMOUNT = "amount"
        const val EXTRA_CURRENCY = "currency"
        const val EXTRA_MERCHANT = "merchant"
        const val EXTRA_VARIANT = "variant"
        const val EXTRA_TEMPLATE = "template"
        const val ACTION_POST_BANK = "post_bank"
        const val ACTION_POST_CHAT = "post_chat"
        const val ACTION_POST_TEMPLATE = "post_template"
        const val ACTION_CLEAR = "clear"
        const val VARIANT_CONTROL = "control"
        private const val REQUEST_POST_NOTIFICATIONS = 1
        private const val MARKER_LENGTH = 4
        private const val MARKER_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    }
}
