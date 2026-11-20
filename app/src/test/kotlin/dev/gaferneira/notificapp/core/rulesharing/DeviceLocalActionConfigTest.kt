package dev.gaferneira.notificapp.core.rulesharing

import dev.gaferneira.notificapp.domain.model.ALARM_BACKGROUND_IMAGE_URI_KEY
import dev.gaferneira.notificapp.domain.model.ALARM_BACKGROUND_TYPE_KEY
import dev.gaferneira.notificapp.domain.model.ALARM_SOUND_URI_KEY
import dev.gaferneira.notificapp.domain.model.ALARM_VIBRATION_ENABLED_KEY
import dev.gaferneira.notificapp.domain.model.ActionType
import dev.gaferneira.notificapp.domain.model.AlarmBackgroundType
import dev.gaferneira.notificapp.domain.model.WEBHOOK_ID_KEY
import dev.gaferneira.notificapp.domain.model.WEBHOOK_REF_KEY
import dev.gaferneira.notificapp.domain.model.Webhook
import dev.gaferneira.notificapp.domain.model.WebhookAuth
import dev.gaferneira.notificapp.domain.model.getAlarmBackgroundType
import dev.gaferneira.notificapp.testutil.createTestAction
import dev.gaferneira.notificapp.testutil.createTestRule
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import org.junit.jupiter.api.Test

class DeviceLocalActionConfigTest {

    private val webhook = Webhook(id = "db-1", name = "Ops", url = "https://example.com/hook", auth = WebhookAuth.None)

    private val alarmRule = createTestRule(
        id = "r1",
        name = "Alarm",
        actions = listOf(
            createTestAction(
                id = "a1",
                type = ActionType.CREATE_ALARM,
                config = mapOf(
                    ALARM_SOUND_URI_KEY to "content://media/alarm/1",
                    ALARM_BACKGROUND_TYPE_KEY to "IMAGE",
                    ALARM_BACKGROUND_IMAGE_URI_KEY to "content://photos/9",
                    ALARM_VIBRATION_ENABLED_KEY to "true",
                ),
            ),
        ),
    )

    @Test
    fun `export strips alarm sound and background image uris`() {
        // When: exporting an alarm with a custom sound and image background
        val output = RuleJsonCodec.encode(alarmRule)

        // Then: no device-local key or content uri is written
        output shouldNotContain ALARM_SOUND_URI_KEY
        output shouldNotContain ALARM_BACKGROUND_IMAGE_URI_KEY
        output shouldNotContain "content://"
        // And the portable settings survive; the dangling IMAGE type falls back to the default
        val config = RuleJsonCodec.decode(output).getOrThrow().single().rule.actions.single()
        config.config[ALARM_VIBRATION_ENABLED_KEY] shouldBe "true"
        config.getAlarmBackgroundType() shouldBe AlarmBackgroundType.NONE
    }

    @Test
    fun `export never writes a webhook database id`() {
        // Given: webhook actions, one exported with its webhook and one without
        val action = createTestAction(type = ActionType.SEND_WEBHOOK, config = mapOf(WEBHOOK_ID_KEY to "db-1"))
        val rule = createTestRule(actions = listOf(action))

        // When / Then
        RuleJsonCodec.encode(listOf(rule), listOf(webhook)) shouldNotContain WEBHOOK_ID_KEY
        RuleJsonCodec.encode(listOf(rule), emptyList()) shouldNotContain WEBHOOK_ID_KEY
    }

    @Test
    fun `import disables a webhook action that has no webhook reference and reports it`() {
        // Given: an exported rule whose webhook was not supplied
        val action = createTestAction(type = ActionType.SEND_WEBHOOK, isEnabled = true, config = mapOf(WEBHOOK_ID_KEY to "db-1"))
        val text = RuleJsonCodec.encode(listOf(createTestRule(actions = listOf(action))), emptyList())

        // When
        val result = RuleJsonCodec.decode(text).getOrThrow().single()

        // Then
        result.rule.actions.single().isEnabled shouldBe false
        result.needsSetupActions shouldBe listOf("send_webhook")
    }

    @Test
    fun `import keeps a webhook action with a reference enabled and not reported`() {
        // Given
        val action = createTestAction(type = ActionType.SEND_WEBHOOK, isEnabled = true, config = mapOf(WEBHOOK_ID_KEY to "db-1"))
        val text = RuleJsonCodec.encode(listOf(createTestRule(actions = listOf(action))), listOf(webhook))

        // When
        val result = RuleJsonCodec.decode(text).getOrThrow().single()

        // Then
        result.rule.actions.single().config.containsKey(WEBHOOK_REF_KEY) shouldBe true
        result.rule.actions.single().isEnabled shouldBe true
        result.needsSetupActions shouldBe emptyList()
    }
}
