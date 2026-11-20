package dev.gaferneira.notificapp.core.extraction

import dev.gaferneira.notificapp.core.rulesharing.RuleJsonCodec
import dev.gaferneira.notificapp.domain.model.MatchingCondition
import dev.gaferneira.notificapp.domain.model.MatchingOperator
import dev.gaferneira.notificapp.domain.model.RuleCondition
import dev.gaferneira.notificapp.testutil.createTestCondition
import dev.gaferneira.notificapp.testutil.createTestNotification
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import java.text.Normalizer
import java.time.LocalDateTime

/**
 * Text-matching semantics of content conditions: case sensitivity, Unicode/whitespace
 * normalization and, below, the starter templates evaluated against realistic notifications.
 */
class RuleMatcherTextMatchingTest {

    private val now = LocalDateTime.of(2026, 7, 6, 12, 0)

    private fun matches(
        content: String?,
        operator: MatchingOperator = MatchingOperator.CONTAINS,
        value: String,
        ignoreCase: Boolean = true,
    ): Boolean = RuleMatcher.matches(
        createTestNotification(content = content),
        listOf(createTestCondition(operator = operator, value = value, ignoreCase = ignoreCase)),
        now,
    )

    // region D1 - ignoreCase

    @Test
    fun `contains ignores case by default`() {
        matches(content = "Paid \$45.00 to Maria", value = "paid") shouldBe true
    }

    @Test
    fun `contains with ignoreCase false is case sensitive`() {
        matches(content = "Paid \$45.00 to Maria", value = "paid", ignoreCase = false) shouldBe false
        matches(content = "Paid \$45.00 to Maria", value = "Paid", ignoreCase = false) shouldBe true
    }

    @Test
    fun `starts with, ends with and equals honor ignoreCase`() {
        matches(content = "FLASH SALE today", operator = MatchingOperator.STARTS_WITH, value = "flash sale") shouldBe true
        matches(content = "FLASH SALE today", operator = MatchingOperator.ENDS_WITH, value = "TODAY") shouldBe true
        matches(content = "FLASH SALE", operator = MatchingOperator.EQUALS, value = "flash sale") shouldBe true
        matches(content = "FLASH SALE", operator = MatchingOperator.EQUALS, value = "flash sale", ignoreCase = false) shouldBe false
    }

    @Test
    fun `regex honors ignoreCase`() {
        matches(content = "Verification CODE: 4821", operator = MatchingOperator.REGEX_MATCH, value = "code: \\d+") shouldBe true
        matches(
            content = "Verification CODE: 4821",
            operator = MatchingOperator.REGEX_MATCH,
            value = "code: \\d+",
            ignoreCase = false,
        ) shouldBe false
    }

    @Test
    fun `ignoreCase handles accented letters`() {
        matches(content = "CÓDIGO de verificación", value = "código") shouldBe true
    }

    // endregion

    // region D5 - normalization

    @Test
    fun `decomposed accents in the notification match a composed condition value`() {
        val nfd = Normalizer.normalize("Tu código es 4821", Normalizer.Form.NFD)
        (nfd == "Tu código es 4821") shouldBe false

        matches(content = nfd, value = "código") shouldBe true
    }

    @Test
    fun `decomposed accents in the condition value match a composed notification`() {
        val nfdValue = Normalizer.normalize("código", Normalizer.Form.NFD)

        matches(content = "Tu código es 4821", value = nfdValue) shouldBe true
    }

    @Test
    fun `non-breaking spaces in the notification match a regular space in the value`() {
        matches(content = "Verification code: 4821", value = "verification code") shouldBe true
        matches(content = "Total: 45 €", value = "45 €") shouldBe true
    }

    @Test
    fun `surrounding whitespace in the condition value is trimmed at match time`() {
        matches(content = "Package delivered at 10:42", value = "  delivered ") shouldBe true
        matches(content = "Package delivered", operator = MatchingOperator.EQUALS, value = " Package delivered\n") shouldBe true
    }

    @Test
    fun `regex patterns are not rewritten by normalization`() {
        // The pattern keeps its literal NBSP escape; the subject text is what gets normalized.
        matches(content = "Code 4821", operator = MatchingOperator.REGEX_MATCH, value = "Code 4821") shouldBe true
    }

    // endregion

    // region D3 - negate

    private fun matchesNegated(
        content: String?,
        title: String? = "Test Title",
        operator: MatchingOperator = MatchingOperator.CONTAINS,
        value: String,
        condition: MatchingCondition = MatchingCondition.TEXT_CONTENT,
    ): Boolean = RuleMatcher.matches(
        createTestNotification(title = title, content = content),
        listOf(createTestCondition(condition = condition, operator = operator, value = value, negate = true)),
        now,
    )

    @Test
    fun `negated contains matches only when the value is absent`() {
        matchesNegated(content = "Weekly digest: 3 new items", value = "urgent") shouldBe true
        matchesNegated(content = "URGENT: server down", value = "urgent") shouldBe false
    }

    @Test
    fun `negation applies to every operator`() {
        matchesNegated(content = "Your order shipped", operator = MatchingOperator.STARTS_WITH, value = "Your") shouldBe false
        matchesNegated(content = "Your order shipped", operator = MatchingOperator.ENDS_WITH, value = "delivered") shouldBe true
        matchesNegated(content = "Your order shipped", operator = MatchingOperator.EQUALS, value = "your order shipped") shouldBe false
        matchesNegated(content = "Your order shipped", operator = MatchingOperator.REGEX_MATCH, value = "\\d{4}") shouldBe true
    }

    @Test
    fun `negated condition on a missing field matches because missing text is empty`() {
        // A title-only notification (no body) has null content.
        matchesNegated(content = null, title = "Missed call", value = "spam") shouldBe true
        matchesNegated(content = "Hello", title = null, condition = MatchingCondition.TITLE, value = "spam") shouldBe true
    }

    @Test
    fun `missing field never satisfies a non-negated condition`() {
        matches(content = null, value = "spam") shouldBe false
    }

    // endregion

    // region D2 - title or content

    private fun matchesTitleOrContent(
        title: String?,
        content: String?,
        operator: MatchingOperator = MatchingOperator.CONTAINS,
        value: String,
        negate: Boolean = false,
    ): Boolean = RuleMatcher.matches(
        createTestNotification(title = title, content = content),
        listOf(createTestCondition(condition = MatchingCondition.TITLE_OR_CONTENT, operator = operator, value = value, negate = negate)),
        now,
    )

    @Test
    fun `title or content matches when only the title satisfies it`() {
        matchesTitleOrContent(title = "Package delivered", content = "Left at the door", value = "delivered") shouldBe true
    }

    @Test
    fun `title or content matches when only the content satisfies it`() {
        matchesTitleOrContent(title = "Amazon", content = "Your package was delivered", value = "delivered") shouldBe true
    }

    @Test
    fun `title or content matches a title-only notification`() {
        matchesTitleOrContent(title = "Missed call from Maria", content = null, value = "missed call") shouldBe true
    }

    @Test
    fun `title or content does not match when neither satisfies it`() {
        matchesTitleOrContent(title = "Amazon", content = "Your order is on its way", value = "delivered") shouldBe false
    }

    @Test
    fun `title or content evaluates title and content separately`() {
        // STARTS_WITH is anchored on each field, not on a title+content concatenation.
        matchesTitleOrContent(title = "Bank", content = "Paid \$45.00", operator = MatchingOperator.STARTS_WITH, value = "paid") shouldBe true
        // A phrase split across the two fields is not a match.
        matchesTitleOrContent(title = "Verification", content = "code: 4821", value = "verification code") shouldBe false
    }

    @Test
    fun `negated title or content means neither title nor content`() {
        matchesTitleOrContent(title = "Weekly digest", content = "3 new items", value = "urgent", negate = true) shouldBe true
        matchesTitleOrContent(title = "URGENT", content = "3 new items", value = "urgent", negate = true) shouldBe false
        matchesTitleOrContent(title = "Weekly digest", content = "this is urgent", value = "urgent", negate = true) shouldBe false
    }

    // endregion

    // region D4 - contains word

    private fun matchesWord(content: String, value: String, ignoreCase: Boolean = true): Boolean = matches(content = content, operator = MatchingOperator.CONTAINS_WORD, value = value, ignoreCase = ignoreCase)

    @Test
    fun `contains word matches a whole word ignoring case`() {
        matchesWord("Your PIN is 1234", "pin") shouldBe true
        matchesWord("Your PIN is 1234", "pin", ignoreCase = false) shouldBe false
    }

    @Test
    fun `contains word does not match inside a longer word`() {
        matchesWord("Your card was pinned", "pin") shouldBe false
        matchesWord("Spinning class at 6pm", "pin") shouldBe false
        matchesWord("Use code PIN123 now", "pin") shouldBe false
    }

    @Test
    fun `contains word matches next to punctuation and at the edges`() {
        matchesWord("PIN: 4821", "pin") shouldBe true
        matchesWord("Reset your (PIN)", "pin") shouldBe true
        matchesWord("pin", "pin") shouldBe true
    }

    @Test
    fun `contains word supports multi-word values`() {
        matchesWord("Your verification code is 4821", "verification code") shouldBe true
        matchesWord("Your verification codes are ready", "verification code") shouldBe false
    }

    @Test
    fun `contains word boundaries understand accented letters`() {
        matchesWord("Tu código es 4821", "código") shouldBe true
        matchesWord("Tu códigos son 4821", "código") shouldBe false
        matchesWord("Descubre el pingüino", "pin") shouldBe false
        matchesWord("Reenviar contraseña ahora", "contraseña") shouldBe true
    }

    @Test
    fun `contains word treats the value literally rather than as a pattern`() {
        matchesWord("Total: 3.50 EUR", "3.50") shouldBe true
        matchesWord("Total: 3x50 EUR", "3.50") shouldBe false
        matchesWord("Price (final) today", "(final)") shouldBe true
    }

    @Test
    fun `negated contains word matches when the word is absent`() {
        RuleMatcher.matches(
            createTestNotification(content = "Your card was pinned"),
            listOf(createTestCondition(operator = MatchingOperator.CONTAINS_WORD, value = "pin", negate = true)),
            now,
        ) shouldBe true
    }

    // endregion

    // region E1 - any-of values

    private fun matchesAny(
        content: String?,
        vararg values: String,
        operator: MatchingOperator = MatchingOperator.CONTAINS,
        negate: Boolean = false,
    ): Boolean = RuleMatcher.matches(
        createTestNotification(content = content),
        listOf(createTestCondition(operator = operator, values = values.toList(), negate = negate)),
        now,
    )

    @Test
    fun `any value matching satisfies the condition`() {
        matchesAny("Your parcel is out for delivery", "delivered", "shipped", "out for delivery") shouldBe true
        matchesAny("Your parcel is delayed", "delivered", "shipped", "out for delivery") shouldBe false
    }

    @Test
    fun `negated any-of matches only when none of the values match`() {
        matchesAny("Weekly digest", "newsletter", "digest", negate = true) shouldBe false
        matchesAny("Your order shipped", "newsletter", "digest", negate = true) shouldBe true
    }

    @Test
    fun `any-of works for every operator`() {
        matchesAny("Verification code: 4821", "otp", "verification", operator = MatchingOperator.STARTS_WITH) shouldBe true
        matchesAny("Your OTP is 4821", "code", "otp", operator = MatchingOperator.CONTAINS_WORD) shouldBe true
        matchesAny("Urgent", "urgent", "emergency", operator = MatchingOperator.EQUALS) shouldBe true
        matchesAny("Meet at noon, thanks", "later", "thanks", operator = MatchingOperator.ENDS_WITH) shouldBe true
    }

    @Test
    fun `any-of regex matches when any pattern matches and an invalid pattern never wins`() {
        matchesAny("Code 4821", "^nomatch$", "\\d{4}", operator = MatchingOperator.REGEX_MATCH) shouldBe true
        matchesAny("Code 4821", "(unclosed", "xyz", operator = MatchingOperator.REGEX_MATCH, negate = true) shouldBe false
        matchesAny("Code 4821", "(unclosed", "\\d{4}", operator = MatchingOperator.REGEX_MATCH) shouldBe true
    }

    // endregion

    // region Starter templates vs realistic notifications

    private fun templateConditions(assetFileName: String): List<RuleCondition> {
        val json = checkNotNull(javaClass.classLoader?.getResourceAsStream("rules/$assetFileName")).bufferedReader().use { it.readText() }
        return RuleJsonCodec.decode(json).getOrThrow().single().rule.conditions
    }

    private fun templateMatches(assetFileName: String, content: String, title: String = "Notification"): Boolean {
        val rule = RuleJsonCodec.decode(
            checkNotNull(javaClass.classLoader?.getResourceAsStream("rules/$assetFileName")).bufferedReader().use { it.readText() },
        ).getOrThrow().single().rule
        return RuleMatcher.matches(
            createTestNotification(title = title, content = content),
            templateConditions(assetFileName),
            now,
            rule.conditionLogic,
        )
    }

    @Test
    fun `bank payment template matches a capitalized payment notification`() {
        templateMatches("bank-payment-tracker.json", "Paid \$45.00 to Maria") shouldBe true
    }

    @Test
    fun `verification code template matches a capitalized code notification`() {
        templateMatches("flash-verification-codes.json", "Verification code: 4821") shouldBe true
    }

    @Test
    fun `mute promotions template matches an all-caps sale notification`() {
        templateMatches("mute-promotions.json", "FLASH SALE: 50% OFF everything today") shouldBe true
    }

    @Test
    fun `package delivery template matches a capitalized delivery notification`() {
        templateMatches("package-delivery-tracker.json", "Delivered: your order #A123 was left at the door") shouldBe true
    }

    @Test
    fun `short template keywords match whole words only`() {
        templateMatches("flash-verification-codes.json", "Your OTP is 4821") shouldBe true
        templateMatches("flash-verification-codes.json", "Hotpot Palace: your table is booked") shouldBe false
        templateMatches("mute-promotions.json", "Salesforce: your report is ready") shouldBe false
        templateMatches("mute-promotions.json", "Summer SALE starts now") shouldBe true
        templateMatches("bank-payment-tracker.json", "Reminder: invoice 118 is unpaid") shouldBe false
        templateMatches("package-delivery-tracker.json", "Your parcel could not be delivered") shouldBe true
        templateMatches("package-delivery-tracker.json", "Order undelivered, contact support") shouldBe false
    }

    @Test
    fun `urgent alerts template matches a capitalized urgent notification`() {
        templateMatches("wake-for-urgent-alerts.json", "URGENT: server cpu above 95%") shouldBe true
    }

    // endregion
}
