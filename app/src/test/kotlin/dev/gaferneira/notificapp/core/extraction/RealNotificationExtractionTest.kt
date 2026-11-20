package dev.gaferneira.notificapp.core.extraction

import dev.gaferneira.notificapp.core.notification.NotificationNormalizer
import dev.gaferneira.notificapp.core.notification.RawNotificationData
import dev.gaferneira.notificapp.domain.model.ActionType
import dev.gaferneira.notificapp.domain.model.ExtractionSource
import dev.gaferneira.notificapp.domain.model.RuleField.ExtractionMethod
import dev.gaferneira.notificapp.testutil.createTestAction
import dev.gaferneira.notificapp.testutil.createTestField
import dev.gaferneira.notificapp.testutil.createTestRule
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.LocalDateTime

/**
 * End-to-end extraction on realistic notifications: raw Android data -> [NotificationNormalizer]
 * -> [RuleEngine]. Guards that every extraction method yields the same value at runtime as in the
 * rule editor preview (which runs on the title/content text, never on the normalized `rawContent`).
 */
class RealNotificationExtractionTest {

    private val normalizer = NotificationNormalizer()
    private val engine = RuleEngine()
    private val now = LocalDateTime.of(2026, 7, 6, 12, 0)

    private fun raw(title: String?, text: String?, ticker: String? = null) = RawNotificationData(
        packageName = "com.test.app",
        notificationId = 1,
        postTime = 1_000L,
        key = "key",
        title = title,
        text = text,
        bigText = null,
        textLines = emptyList(),
        subText = null,
        tickerText = ticker,
    )

    /** Runs the full normalize -> evaluate pipeline and returns the extracted value of the field. */
    private fun extract(
        raw: RawNotificationData,
        method: ExtractionMethod,
        source: ExtractionSource = ExtractionSource.CONTENT,
    ): String? {
        val notification = normalizer.normalize(raw, "App", java.time.ZoneOffset.UTC)
        val field = createTestField(id = "f", method = method, source = source)
        val rule = createTestRule(actions = listOf(createTestAction(type = ActionType.SAVE_DATA, fields = listOf(field))))
        return engine.evaluate(notification, listOf(rule), now).single().extractedData["f"]
    }

    private val revolut = raw(
        title = "Revolut",
        text = "You spent €12.40 at Lidl. Balance: €1,234.56",
        ticker = "Revolut: You spent €12.40 at Lidl",
    )

    @Nested
    inner class BankNotification {

        @Test
        fun `LineExtraction line 1 returns the full content line`() {
            // Given: a bank notification with title, content and ticker
            // When: extracting line 1 of the content
            val value = extract(revolut, ExtractionMethod.LineExtraction(1))

            // Then: it is the content line, not "Title: Revolut"
            value shouldBe "You spent €12.40 at Lidl. Balance: €1,234.56"
        }

        @Test
        fun `TextBeforeKeyword stops at the keyword without a Title prefix`() {
            val value = extract(revolut, ExtractionMethod.TextBeforeKeyword(" at "))

            value shouldBe "You spent €12.40"
        }

        @Test
        fun `SplitByDelimiter index 0 is the first sentence of the content`() {
            val value = extract(revolut, ExtractionMethod.SplitByDelimiter(". ", 0))

            value shouldBe "You spent €12.40 at Lidl"
        }

        @Test
        fun `TextAfterKeyword does not run into the Ticker line`() {
            val value = extract(revolut, ExtractionMethod.TextAfterKeyword("Balance: "))

            value shouldBe "€1,234.56"
        }

        @Test
        fun `TextBetweenAnchors extracts the merchant`() {
            val value = extract(revolut, ExtractionMethod.TextBetweenAnchors("at ", "."))

            value shouldBe "Lidl"
        }
    }

    @Nested
    inner class CaseInsensitiveNotifications {

        private val shouting = raw("Revolut", "BALANCE: €1,234.56 at LIDL")

        @Test
        fun `keyword matches regardless of case by default`() {
            extract(shouting, ExtractionMethod.TextAfterKeyword("Balance: ", maxLength = 9)) shouldBe "€1,234.56"
            extract(shouting, ExtractionMethod.TextBeforeKeyword(" at ")) shouldBe "BALANCE: €1,234.56"
            extract(shouting, ExtractionMethod.TextBetweenAnchors("balance:", " at")) shouldBe "€1,234.56"
        }

        @Test
        fun `match case keeps exact matching`() {
            extract(shouting, ExtractionMethod.TextAfterKeyword("Balance:", ignoreCase = false)) shouldBe null
        }
    }

    @Nested
    inner class ContainsTextNotifications {

        private fun flag(text: String, vararg terms: String, ignoreCase: Boolean = true) = extract(
            raw("Card", text),
            ExtractionMethod.ContainsText(terms.toList(), ignoreCase),
        )

        @Test
        fun `declined card payment is true`() {
            flag("Your payment of \$12.00 at Uber was declined", "declined", "rejected") shouldBe "true"
        }

        @Test
        fun `successful card payment is false`() {
            flag("Your payment of \$12.00 at Uber was approved", "declined", "rejected") shouldBe "false"
        }

        @Test
        fun `Spanish rejection matches regardless of case`() {
            flag("COMPRA RECHAZADA en Tienda X", "rechazada") shouldBe "true"
            flag("Compra rechazada", "Rechazada", ignoreCase = false) shouldBe "false"
        }
    }

    @Nested
    inner class SmartNumberNotifications {

        private fun number(text: String) = extract(raw("Status", text), ExtractionMethod.SmartNumberDetection())

        @Test
        fun `data usage returns the first used amount`() {
            number("You've used 4.5 GB of 10 GB") shouldBe "4.5 GB"
        }

        @Test
        fun `battery percentage`() {
            number("Battery at 15%") shouldBe "15%"
        }

        @Test
        fun `step count with thousands separator`() {
            number("You walked 8,432 steps today") shouldBe "8,432 steps"
        }

        @Test
        fun `negative temperature`() {
            number("Outside: -4 \u00B0C, feels like -9 \u00B0C") shouldBe "-4 \u00B0C"
        }

        @Test
        fun `ride summary returns the distance`() {
            number("Your ride: 12.3 km, 24 min") shouldBe "12.3 km"
        }

        @Test
        fun `message count is a bare number and not meters`() {
            number("3 new messages") shouldBe "3"
        }
    }

    @Nested
    inner class RelativeDateNotifications {

        private fun date(text: String) = extract(raw("Delivery", text), ExtractionMethod.SmartDateDetection())

        @Test
        fun `English delivery with tomorrow`() {
            date("Your package arrives tomorrow by 9 PM") shouldBe "tomorrow"
        }

        @Test
        fun `Spanish delivery with manana`() {
            date("Tu pedido llega mañana") shouldBe "mañana"
        }

        @Test
        fun `reminder with a morning time returns the weekday and not manana`() {
            date("Recordatorio: cita a las 9 de la mañana el viernes") shouldBe "viernes"
        }

        @Test
        fun `delivered yesterday`() {
            date("Delivered yesterday at 14:02") shouldBe "yesterday"
        }

        @Test
        fun `an absolute date beats a weekday`() {
            date("Arriving Tuesday, Nov 18") shouldBe "Nov 18"
        }

        @Test
        fun `relative words do not disturb code or number detection`() {
            extract(raw("Bank", "Hoy: tu código es 482913"), ExtractionMethod.SmartCodeDetection) shouldBe "482913"
            extract(raw("Plan", "Tomorrow you have 4.5 GB left"), ExtractionMethod.SmartNumberDetection()) shouldBe "4.5 GB"
            extract(raw("Bank", "Ayer pagaste $45.00"), ExtractionMethod.SmartAmountDetection()) shouldBe "$45.00"
        }
    }

    @Nested
    inner class SmartTimeNotifications {

        private fun time(text: String, occurrence: Int? = null) = extract(raw("Alert", text), ExtractionMethod.SmartTimeDetection(occurrence))

        @Test
        fun `ride arrival`() {
            time("Your Uber arrives at 3:42 PM") shouldBe "3:42 PM"
        }

        @Test
        fun `boarding time is not the gate number`() {
            time("Boarding 21:15, gate B12") shouldBe "21:15"
        }

        @Test
        fun `appointment keeps the time and not the date`() {
            time("Dentist on Mar 14 at 3:30 PM") shouldBe "3:30 PM"
        }

        @Test
        fun `opening hours last occurrence is the closing time`() {
            time("Store open 9am\u20139pm", occurrence = -1) shouldBe "9pm"
        }

        @Test
        fun `an amount with a decimal point is not a time`() {
            time("Total 3.30 EUR") shouldBe null
        }

        @Test
        fun `Spanish hour with h`() {
            time("Llegada a las 21h30") shouldBe "21h30"
        }
    }

    @Nested
    inner class OccurrenceNotifications {

        private fun amount(text: String, occurrence: Int?) = extract(raw("Bank", text), ExtractionMethod.SmartAmountDetection(occurrence))

        @Test
        fun `second amount is the cashback`() {
            amount("Paid $45.00, cashback $2.25", 2) shouldBe "$2.25"
        }

        @Test
        fun `last amount is the cashback`() {
            amount("Paid $45.00, cashback $2.25", -1) shouldBe "$2.25"
        }

        @Test
        fun `a missing occurrence extracts nothing`() {
            amount("Paid $45.00, cashback $2.25", 3) shouldBe null
        }

        @Test
        fun `second date is the check-out`() {
            val value = extract(
                raw("Booking", "Check-in Mar 14, check-out Mar 18, 2025"),
                ExtractionMethod.SmartDateDetection(occurrence = 2),
            )

            value shouldBe "Mar 18, 2025"
        }

        @Test
        fun `explicit first occurrence returns the balance and auto skips it`() {
            amount("Balance $2,000.00 after debit of $45.00", 1) shouldBe "$2,000.00"
            amount("Balance $2,000.00 after debit of $45.00", null) shouldBe "$45.00"
        }
    }

    @Test
    fun `extractionText builds the text per source`() {
        extractionText("T", "C", ExtractionSource.TITLE) shouldBe "T"
        extractionText("T", "C", ExtractionSource.CONTENT) shouldBe "C"
        extractionText("T", "C", ExtractionSource.TITLE_AND_CONTENT) shouldBe "T\nC"
        extractionText(null, "C", ExtractionSource.TITLE_AND_CONTENT) shouldBe "C"
        extractionText("T", " ", ExtractionSource.TITLE_AND_CONTENT) shouldBe "T"
        extractionText(null, null, ExtractionSource.CONTENT) shouldBe ""
    }
}
