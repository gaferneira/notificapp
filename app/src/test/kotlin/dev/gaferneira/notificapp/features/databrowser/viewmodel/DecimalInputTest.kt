package dev.gaferneira.notificapp.features.databrowser.viewmodel

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import java.util.Locale

class DecimalInputTest {

    private val us = Locale.US
    private val spanish = Locale.forLanguageTag("es-ES")

    @Test
    fun `blank text means no bound`() {
        parseDecimalInput("") shouldBe DecimalInput.Blank
        parseDecimalInput("   ") shouldBe DecimalInput.Blank
    }

    @Test
    fun `parses integers, decimals and negatives`() {
        parseDecimalInput("12") shouldBe DecimalInput.Valid(12.0)
        parseDecimalInput("12.5") shouldBe DecimalInput.Valid(12.5)
        parseDecimalInput("-3.25") shouldBe DecimalInput.Valid(-3.25)
        parseDecimalInput(" 7 ") shouldBe DecimalInput.Valid(7.0)
    }

    @Test
    fun `both dot and comma are decimal separators, whatever the locale`() {
        parseDecimalInput("12,5") shouldBe DecimalInput.Valid(12.5)
        parseDecimalInput("12.5") shouldBe DecimalInput.Valid(12.5)
        parseDecimalInput(",5") shouldBe DecimalInput.Valid(0.5)
        parseDecimalInput("12.") shouldBe DecimalInput.Valid(12.0)
    }

    @Test
    fun `digit grouping is rejected instead of silently changing the value`() {
        parseDecimalInput("1,234.5") shouldBe DecimalInput.Invalid
        parseDecimalInput("1.234,5") shouldBe DecimalInput.Invalid
        parseDecimalInput("1 234") shouldBe DecimalInput.Invalid
    }

    @Test
    fun `text that is not entirely a number is invalid`() {
        parseDecimalInput("abc") shouldBe DecimalInput.Invalid
        parseDecimalInput("12abc") shouldBe DecimalInput.Invalid
        parseDecimalInput("1.2.3") shouldBe DecimalInput.Invalid
        parseDecimalInput("-") shouldBe DecimalInput.Invalid
        parseDecimalInput("NaN") shouldBe DecimalInput.Invalid
    }

    @Test
    fun `formatting uses the locale separator without grouping`() {
        formatDecimalInput(1234.5, us) shouldBe "1234.5"
        formatDecimalInput(1234.5, spanish) shouldBe "1234,5"
        formatDecimalInput(80.0, us) shouldBe "80"
    }

    @Test
    fun `a formatted value parses back to itself`() {
        parseDecimalInput(formatDecimalInput(0.125, spanish)) shouldBe DecimalInput.Valid(0.125)
    }
}
