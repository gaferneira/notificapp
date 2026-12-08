package dev.gaferneira.notificapp.features.ruleeditor.domain

import dev.gaferneira.notificapp.domain.model.RuleField
import dev.gaferneira.notificapp.domain.model.RuleField.ExtractionMethod
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class ClipboardSourceTest {

    private val fields = listOf(
        RuleField(id = "code", name = "Code", method = ExtractionMethod.RegexPattern("\\d{6}")),
        RuleField(id = "sender", name = "Sender", method = ExtractionMethod.LineExtraction(10)),
    )

    @Test
    fun `lone field token opens as that field`() {
        ClipboardSource.fromTemplate("{{field.sender}}", fields) shouldBe ClipboardSource.Field("sender")
    }

    @Test
    fun `lone built-in token opens as that built-in`() {
        ClipboardSource.fromTemplate("{{title}}", fields) shouldBe ClipboardSource.Builtin("title")
    }

    @Test
    fun `lone token of a deleted field opens as custom with the raw template`() {
        ClipboardSource.fromTemplate("{{field.gone}}", fields) shouldBe ClipboardSource.Custom("{{field.gone}}")
    }

    @Test
    fun `unknown token opens as custom`() {
        ClipboardSource.fromTemplate("{{nope}}", fields) shouldBe ClipboardSource.Custom("{{nope}}")
    }

    @Test
    fun `token surrounded by text opens as custom`() {
        ClipboardSource.fromTemplate("Code: {{field.code}}", fields) shouldBe ClipboardSource.Custom("Code: {{field.code}}")
    }

    @Test
    fun `two tokens open as custom`() {
        ClipboardSource.fromTemplate("{{field.code}}{{title}}", fields) shouldBe ClipboardSource.Custom("{{field.code}}{{title}}")
    }

    @Test
    fun `blank template defaults to the first field`() {
        ClipboardSource.fromTemplate("", fields) shouldBe ClipboardSource.Field("code")
    }

    @Test
    fun `blank template without fields defaults to empty custom`() {
        ClipboardSource.fromTemplate("  ", emptyList()) shouldBe ClipboardSource.Custom("")
    }

    @Test
    fun `toTemplate round trips field, built-in and custom`() {
        ClipboardSource.Field("code").toTemplate() shouldBe "{{field.code}}"
        ClipboardSource.Builtin("content").toTemplate() shouldBe "{{content}}"
        ClipboardSource.Custom("hi {{title}}").toTemplate() shouldBe "hi {{title}}"
        ClipboardSource.fromTemplate(ClipboardSource.Field("sender").toTemplate(), fields) shouldBe ClipboardSource.Field("sender")
    }
}
