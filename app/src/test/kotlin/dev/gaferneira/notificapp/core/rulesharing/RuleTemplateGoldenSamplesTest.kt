package dev.gaferneira.notificapp.core.rulesharing

import dev.gaferneira.notificapp.core.extraction.RuleEngine
import dev.gaferneira.notificapp.core.rulesharing.RuleJsonCodec.withFreshIdentityForImport
import dev.gaferneira.notificapp.domain.model.saveDataFields
import dev.gaferneira.notificapp.testutil.createTestNotification
import io.kotest.matchers.collections.shouldContainAll
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import java.time.LocalDateTime

/**
 * Golden samples for every bundled rule template: realistic synthetic notifications that must
 * match (with exact extracted values) and near-misses that must not, all run through [RuleEngine]
 * exactly as the editor loads a template (fresh ids). A guard test fails when a template ships
 * without at least one matching and one non-matching sample.
 *
 * Inputs are deterministic: [THURSDAY_MORNING] is the reference clock (2026-11-19, a Thursday),
 * and no bundled template targets specific apps, so the package name is irrelevant.
 */
class RuleTemplateGoldenSamplesTest {

    /** [expected] is the extracted values by field name when the rule must match, or null when it must not. */
    data class Sample(
        val template: String,
        val label: String,
        val title: String,
        val content: String,
        val expected: Map<String, String>?,
        val now: LocalDateTime = THURSDAY_MORNING,
    ) {
        override fun toString() = "$template: $label"
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("samples")
    fun `template behaves as the golden sample expects`(sample: Sample) {
        val rule = RuleJsonCodec.decode(readTemplateAsset(sample.template)).getOrThrow().single().rule.withFreshIdentityForImport()
        val notification = createTestNotification(title = sample.title, content = sample.content)

        val match = RuleEngine().evaluate(notification, listOf(rule), sample.now).singleOrNull()
        val extracted = match?.let { m -> rule.saveDataFields().mapNotNull { f -> m.extractedData[f.id]?.let { f.name to it } }.toMap() }

        extracted shouldBe sample.expected
    }

    @Test
    fun `every bundled template has at least one matching and one non-matching sample`() {
        RuleTemplates.all.forEach { template ->
            val own = samples.filter { it.template == template.assetFileName }

            (own.any { it.expected != null }) shouldBe true
            if (template.assetFileName !in MATCH_ALL_TEMPLATES) (own.any { it.expected == null }) shouldBe true
        }
    }

    @Test
    fun `no sample references a template that does not exist`() {
        val known = RuleTemplates.all.map { it.assetFileName }

        known shouldContainAll samples.map { it.template }.distinct()
    }

    private fun readTemplateAsset(assetFileName: String): String {
        val resource = checkNotNull(javaClass.classLoader?.getResourceAsStream("rules/$assetFileName")) {
            "Template asset not found on classpath: rules/$assetFileName"
        }
        return resource.bufferedReader().use { it.readText() }
    }

    companion object {
        private val THURSDAY_MORNING = LocalDateTime.of(2026, 11, 19, 10, 0)
        private val THURSDAY_NIGHT = LocalDateTime.of(2026, 11, 19, 22, 30)
        private val SATURDAY_MORNING = LocalDateTime.of(2026, 11, 21, 10, 0)

        /** Templates with no conditions: they apply to every notification of the chosen apps, so no near-miss exists. */
        private val MATCH_ALL_TEMPLATES = setOf("batch-news-every-2h.json")

        private val none = emptyMap<String, String>()

        private val samples: List<Sample> = listOf(
            // bank-payment-tracker
            Sample("bank-payment-tracker.json", "card payment", "Payment received", "Your payment of \$54.20 to Coffee House was paid on Nov 18", mapOf("Amount" to "\$54.20", "Date" to "Nov 18")),
            Sample("bank-payment-tracker.json", "purchase", "Card purchase", "Purchase of \$12.99 at Corner Market", mapOf("Amount" to "\$12.99")),
            Sample("bank-payment-tracker.json", "balance alert is not a payment", "Account balance", "Your balance is \$1,204.55", null),
            Sample("bank-payment-tracker.json", "download size is not a payment", "Downloading update", "42 MB of 120 MB", null),
            Sample("bank-payment-tracker.json", "paid in dollars", "Card alert", "You paid \$42.00 at Store", mapOf("Amount" to "\$42.00")),
            Sample("bank-payment-tracker.json", "compra in CLP", "Banco", "Compra por CLP 42.000", mapOf("Amount" to "CLP 42.000")),
            // large-purchase-alert
            Sample("large-purchase-alert.json", "purchase above limit", "Card alert", "Purchase of \$250.00 at Electro Store", mapOf("Amount" to "\$250.00")),
            Sample("large-purchase-alert.json", "purchase below limit", "Card alert", "Purchase of \$45.00 at Coffee Bar", null),
            Sample("large-purchase-alert.json", "download size is not a purchase", "Downloading update", "250 MB of 900 MB", null),
            Sample("large-purchase-alert.json", "large amount but not a purchase", "Account balance", "Your balance is \$1,500.00", null),
            // bill-due-today
            Sample("bill-due-today.json", "bill due today", "Billing reminder", "Your electricity bill of \$80.00 is due today", mapOf("Amount" to "\$80.00", "Due date" to "today")),
            Sample("bill-due-today.json", "bill due later", "Billing reminder", "Your electricity bill of \$80.00 is due Nov 30", null),
            Sample("bill-due-today.json", "due today but not a bill", "Library", "Your library book is due today", null),
            // appointment-tracker
            Sample("appointment-tracker.json", "appointment with time", "Clinic", "Your appointment with Dr. Lee is on Nov 21 at 3:30 PM", mapOf("Date" to "Nov 21", "Time" to "3:30 PM")),
            Sample("appointment-tracker.json", "booking without time", "Restaurant", "Your booking is confirmed for Nov 22", mapOf("Date" to "Nov 22")),
            Sample("appointment-tracker.json", "unrelated reminder", "Gym", "Time to stretch and drink some water", null),
            // package-delivery-tracker
            Sample("package-delivery-tracker.json", "delivered with tracking number", "Order 1Z999AA10123456784", "Your package was delivered to the front door", mapOf("Tracking number" to "1Z999AA10123456784", "Delivered" to "true")),
            Sample("package-delivery-tracker.json", "shipped with expected date", "Order shipped", "Your order has shipped and is on its way, arriving Nov 24", mapOf("Expected date" to "Nov 24", "Delivered" to "false")),
            Sample("package-delivery-tracker.json", "unrelated order promo", "Store", "Your cart is waiting, check out now", null),
            // data-usage-tracker
            Sample("data-usage-tracker.json", "usage alert", "Data usage", "You have used 4.5 GB of your 10 GB data plan", mapOf("Used" to "4.5 GB", "Plan" to "10 GB")),
            Sample("data-usage-tracker.json", "mentions data without size", "Carrier", "Your data plan renews tomorrow", null),
            // mute-promotions
            Sample("mute-promotions.json", "percent off", "Weekend offer", "Get 40% off everything today only", none),
            Sample("mute-promotions.json", "sale keyword", "Big sale", "Shop the sale before it ends", none),
            Sample("mute-promotions.json", "regular message", "Anna", "Are we still on for dinner tonight?", null),
            Sample("mute-promotions.json", "sale inside another word", "Wholesaler", "Your wholesaler order is ready", null),
            // snooze-digests
            Sample("snooze-digests.json", "newsletter", "Tech Weekly", "Your weekly newsletter is here", none),
            Sample("snooze-digests.json", "daily digest", "Daily digest", "5 stories you may have missed", none),
            Sample("snooze-digests.json", "regular message", "Anna", "Dinner at 8?", null),
            // flash-verification-codes
            Sample("flash-verification-codes.json", "verification code", "Acme", "Your verification code is 482913", none),
            Sample("flash-verification-codes.json", "otp word", "Bank", "Use OTP 771204 to confirm your login", none),
            Sample("flash-verification-codes.json", "regular message", "Anna", "Code review is done, thanks", null),
            // copy-otp-and-dismiss
            Sample("copy-otp-and-dismiss.json", "verification code", "Acme", "Your verification code is 482913", mapOf("Code" to "482913")),
            Sample("copy-otp-and-dismiss.json", "otp word", "Bank", "OTP 771204 for your transfer. Do not share it", mapOf("Code" to "771204")),
            Sample("copy-otp-and-dismiss.json", "regular message", "Anna", "Meet me at 5, the code is in the shared doc", null),
            // wake-for-urgent-alerts
            Sample("wake-for-urgent-alerts.json", "urgent", "Monitoring", "URGENT: server cpu above 95%", none),
            Sample("wake-for-urgent-alerts.json", "emergency", "City alerts", "Emergency: severe storm warning in your area", none),
            Sample("wake-for-urgent-alerts.json", "explicitly not urgent", "Reports", "Not urgent: weekly report is ready", null),
            Sample("wake-for-urgent-alerts.json", "urgency inside another word", "Shop", "Urgently needed items are back in stock", null),
            // batch-news-every-2h (no conditions: matches everything it is applied to)
            Sample("batch-news-every-2h.json", "any news notification", "Morning Brief", "Markets open higher after earnings", none),
            // throttle-chatty-group
            Sample("throttle-chatty-group.json", "sample group name", "Group name", "Mia: who's bringing snacks?", none),
            Sample("throttle-chatty-group.json", "other chat", "Family", "Mia: who's bringing snacks?", null),
            // device-alert-sound-vibration
            Sample("device-alert-sound-vibration.json", "fully charged", "Battery", "Your device is fully charged", none),
            Sample("device-alert-sound-vibration.json", "still charging", "Battery", "Your device is charging, 80% full", null),
            // partner-priority-reminder
            Sample("partner-priority-reminder.json", "weekday daytime", "Name", "Can you call me when you're free?", none),
            Sample("partner-priority-reminder.json", "weekday after hours", "Name", "Can you call me when you're free?", null, THURSDAY_NIGHT),
            Sample("partner-priority-reminder.json", "weekend", "Name", "Can you call me when you're free?", null, SATURDAY_MORNING),
            Sample("partner-priority-reminder.json", "other sender", "Sam", "Can you call me when you're free?", null),
        )

        @JvmStatic
        fun samples(): List<Sample> = Companion.samples
    }
}
