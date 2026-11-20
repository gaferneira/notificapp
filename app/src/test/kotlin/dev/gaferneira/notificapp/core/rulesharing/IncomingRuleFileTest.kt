package dev.gaferneira.notificapp.core.rulesharing

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class IncomingRuleFileTest {

    @Test
    fun `VIEW uses the intent data`() {
        IncomingRuleFile.uriFrom("android.intent.action.VIEW", data = "content://a/1", stream = "content://b/2") shouldBe "content://a/1"
    }

    @Test
    fun `SEND uses the stream extra`() {
        IncomingRuleFile.uriFrom("android.intent.action.SEND", data = null, stream = "content://b/2") shouldBe "content://b/2"
    }

    @Test
    fun `VIEW without data and SEND without stream give nothing`() {
        IncomingRuleFile.uriFrom("android.intent.action.VIEW", data = null, stream = "content://b/2") shouldBe null
        IncomingRuleFile.uriFrom("android.intent.action.SEND", data = "content://a/1", stream = null) shouldBe null
        IncomingRuleFile.uriFrom("android.intent.action.VIEW", data = "  ", stream = null) shouldBe null
    }

    @Test
    fun `other actions such as the launcher MAIN are ignored`() {
        IncomingRuleFile.uriFrom("android.intent.action.MAIN", data = "content://a/1", stream = "content://b/2") shouldBe null
        IncomingRuleFile.uriFrom(null, data = "content://a/1", stream = null) shouldBe null
    }
}
