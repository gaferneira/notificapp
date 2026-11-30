package dev.gaferneira.notificapp.core.notification.action

import dev.gaferneira.notificapp.core.rulesharing.RuleJsonCodec
import dev.gaferneira.notificapp.domain.model.ALARM_REPEAT_INTERVAL_SECONDS_KEY
import dev.gaferneira.notificapp.domain.model.ActionType
import dev.gaferneira.notificapp.domain.model.AlarmOptionsConfig
import dev.gaferneira.notificapp.domain.model.RuleAction
import dev.gaferneira.notificapp.domain.model.getAlarmRepeatIntervalSeconds
import dev.gaferneira.notificapp.testutil.createTestAction
import dev.gaferneira.notificapp.testutil.createTestRule
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class AlarmRepeatConfigTest {

    private fun alarmWith(value: String?) = createTestAction(
        type = ActionType.CREATE_ALARM,
        config = if (value == null) emptyMap() else mapOf(ALARM_REPEAT_INTERVAL_SECONDS_KEY to value),
    )

    @Test
    fun `missing key resolves to off`() {
        alarmWith(null).getAlarmRepeatIntervalSeconds() shouldBe 0
    }

    @Test
    fun `valid value is read as is`() {
        alarmWith("60").getAlarmRepeatIntervalSeconds() shouldBe 60
    }

    @Test
    fun `values are clamped and malformed input is off`() {
        alarmWith("3").getAlarmRepeatIntervalSeconds() shouldBe 10
        alarmWith("999999").getAlarmRepeatIntervalSeconds() shouldBe 3_600
        alarmWith("-5").getAlarmRepeatIntervalSeconds() shouldBe 0
        alarmWith("abc").getAlarmRepeatIntervalSeconds() shouldBe 0
    }

    @Test
    fun `createAlarm writes the key only when repeating`() {
        val off = RuleAction.createAlarm(id = "a")
        off.config.containsKey(ALARM_REPEAT_INTERVAL_SECONDS_KEY) shouldBe false

        val on = RuleAction.createAlarm(id = "a", options = AlarmOptionsConfig(repeatIntervalSeconds = 90))
        on.config[ALARM_REPEAT_INTERVAL_SECONDS_KEY] shouldBe "90"
        on.getAlarmRepeatIntervalSeconds() shouldBe 90

        val clamped = RuleAction.createAlarm(id = "a", options = AlarmOptionsConfig(repeatIntervalSeconds = 2))
        clamped.getAlarmRepeatIntervalSeconds() shouldBe 10
    }

    @Test
    fun `repeat interval survives a wire export and import round trip`() {
        val rule = createTestRule(
            actions = listOf(RuleAction.createAlarm(id = "a1", options = AlarmOptionsConfig(repeatIntervalSeconds = 120))),
        )

        val imported = RuleJsonCodec.decode(RuleJsonCodec.encode(rule)).getOrThrow().single().rule.actions.single()

        imported.getAlarmRepeatIntervalSeconds() shouldBe 120
    }
}
