package dev.gaferneira.notificapp.core.data.local.mapper

import dev.gaferneira.notificapp.domain.model.ConditionCombinator
import dev.gaferneira.notificapp.domain.model.MatchingCondition
import dev.gaferneira.notificapp.domain.model.MatchingOperator
import dev.gaferneira.notificapp.domain.model.RuleCondition
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import kotlinx.collections.immutable.persistentListOf
import org.junit.jupiter.api.Test
import java.time.DayOfWeek
import java.time.LocalTime

/**
 * Verifies every [RuleCondition] subtype round-trips through the JSON polymorphic `payload`
 * column without data loss - maps to rule-storage spec's "round-trips through storage" scenarios.
 */
class RuleConditionMapperTest {

    private val ruleId = "rule-1"

    @Test
    fun `content condition round-trips through storage`() {
        // Given: a rule with a ContentMatchCondition
        val condition = RuleCondition.ContentMatchCondition(
            id = "c1",
            condition = MatchingCondition.TEXT_CONTENT,
            operator = MatchingOperator.CONTAINS,
            values = listOf("Total"),
        )

        // When: mapping to entity and back
        val entity = RuleConditionMapper.toEntity(condition, ruleId)
        val loaded = RuleConditionMapper.toDomain(entity)

        // Then: the loaded condition has the same field, operator, and value as before saving
        loaded shouldBe condition
        entity.ruleId shouldBe ruleId
    }

    @Test
    fun `case-sensitive content condition round-trips and a legacy payload without ignoreCase loads as true`() {
        val condition = RuleCondition.ContentMatchCondition(
            id = "c1",
            condition = MatchingCondition.TEXT_CONTENT,
            operator = MatchingOperator.CONTAINS,
            values = listOf("Total"),
            ignoreCase = false,
        )
        RuleConditionMapper.toDomain(RuleConditionMapper.toEntity(condition, ruleId)) shouldBe condition

        val legacy = RuleConditionMapper.toEntity(condition, ruleId).copy(
            payload = """{"type":"content_match","id":"c1","condition":"TEXT_CONTENT","operator":"CONTAINS","value":"Total"}""",
        )
        RuleConditionMapper.toDomain(legacy) shouldBe condition.copy(ignoreCase = true)
    }

    @Test
    fun `negated condition round-trips and a legacy NOT_CONTAINS payload loads as negated CONTAINS`() {
        val condition = RuleCondition.ContentMatchCondition(
            id = "c1",
            condition = MatchingCondition.TEXT_CONTENT,
            operator = MatchingOperator.EQUALS,
            values = listOf("spam"),
            negate = true,
        )
        RuleConditionMapper.toDomain(RuleConditionMapper.toEntity(condition, ruleId)) shouldBe condition

        val legacy = RuleConditionMapper.toEntity(condition, ruleId).copy(
            payload = """{"type":"content_match","id":"c1","condition":"TEXT_CONTENT","operator":"NOT_CONTAINS","value":"spam"}""",
        )
        RuleConditionMapper.toDomain(legacy) shouldBe condition.copy(operator = MatchingOperator.CONTAINS)
    }

    @Test
    fun `a legacy RAW_CONTENT payload loads as TITLE_OR_CONTENT`() {
        val legacy = RuleConditionMapper.toEntity(
            RuleCondition.ContentMatchCondition("c1", MatchingCondition.TITLE, MatchingOperator.CONTAINS, listOf("otp")),
            ruleId,
        ).copy(payload = """{"type":"content_match","id":"c1","condition":"RAW_CONTENT","operator":"CONTAINS","value":"otp"}""")

        RuleConditionMapper.toDomain(legacy) shouldBe
            RuleCondition.ContentMatchCondition("c1", MatchingCondition.TITLE_OR_CONTENT, MatchingOperator.CONTAINS, listOf("otp"))
    }

    @Test
    fun `several values round-trip and are stored as a values array`() {
        val condition = RuleCondition.ContentMatchCondition(
            "c1",
            MatchingCondition.TEXT_CONTENT,
            MatchingOperator.CONTAINS,
            listOf("shipped", "out for delivery"),
        )

        val entity = RuleConditionMapper.toEntity(condition, ruleId)

        RuleConditionMapper.toDomain(entity) shouldBe condition
        entity.payload shouldContain """"values":["shipped","out for delivery"]"""
        entity.payload shouldNotContain """"value":"""
    }

    @Test
    fun `a legacy single value payload loads as a one-element list`() {
        val legacy = RuleConditionMapper.toEntity(
            RuleCondition.ContentMatchCondition("c1", MatchingCondition.TITLE, MatchingOperator.CONTAINS, listOf("otp")),
            ruleId,
        ).copy(payload = """{"type":"content_match","id":"c1","condition":"TITLE","operator":"CONTAINS","value":"otp"}""")

        RuleConditionMapper.toDomain(legacy) shouldBe
            RuleCondition.ContentMatchCondition("c1", MatchingCondition.TITLE, MatchingOperator.CONTAINS, listOf("otp"))
    }

    @Test
    fun `day-of-week condition round-trips through storage`() {
        // Given: a rule with a DayOfWeekCondition
        val condition = RuleCondition.DayOfWeekCondition(id = "c2", days = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY))

        // When: mapping to entity and back
        val entity = RuleConditionMapper.toEntity(condition, ruleId)
        val loaded = RuleConditionMapper.toDomain(entity)

        // Then: the loaded condition has the same days set as before saving
        loaded shouldBe condition
    }

    @Test
    fun `time-range condition round-trips through storage`() {
        // Given: a rule with a TimeRangeCondition
        val condition = RuleCondition.TimeRangeCondition(id = "c3", start = LocalTime.of(22, 0), end = LocalTime.of(6, 0))

        // When: mapping to entity and back
        val entity = RuleConditionMapper.toEntity(condition, ruleId)
        val loaded = RuleConditionMapper.toDomain(entity)

        // Then: the loaded condition has the same start and end values as before saving
        loaded shouldBe condition
    }

    @Test
    fun `mixed-family condition list round-trips in order`() {
        // Given: a rule with a DayOfWeekCondition, a TimeRangeCondition, and a ContentMatchCondition
        val dayCondition = RuleCondition.DayOfWeekCondition(id = "c1", days = setOf(DayOfWeek.MONDAY))
        val timeCondition = RuleCondition.TimeRangeCondition(id = "c2", start = LocalTime.of(9, 0), end = LocalTime.of(17, 0))
        val contentCondition = RuleCondition.ContentMatchCondition(
            id = "c3",
            condition = MatchingCondition.TITLE,
            operator = MatchingOperator.EQUALS,
            values = listOf("Payment received"),
        )
        val conditions = listOf(dayCondition, timeCondition, contentCondition)

        // When: mapping the list to entities and back
        val entities = RuleConditionMapper.toEntityList(conditions, ruleId)
        val loaded = RuleConditionMapper.toDomainList(entities)

        // Then: all three conditions are present after loading, with their original types, values, and order preserved
        loaded shouldBe conditions
    }

    @Test
    fun `nested group round-trips through storage unchanged`() {
        // Given: a Group with nested children, including a group nested inside the group
        val innerGroup = RuleCondition.Group(
            id = "g2",
            combinator = ConditionCombinator.ANY,
            children = persistentListOf(
                RuleCondition.DayOfWeekCondition(id = "c-day", days = setOf(DayOfWeek.SATURDAY)),
                RuleCondition.TimeRangeCondition(id = "c-time", start = LocalTime.of(22, 0), end = LocalTime.of(6, 0)),
            ),
        )
        val outerGroup = RuleCondition.Group(
            id = "g1",
            combinator = ConditionCombinator.ALL,
            children = persistentListOf(
                RuleCondition.ContentMatchCondition(
                    id = "c-content",
                    condition = MatchingCondition.TEXT_CONTENT,
                    operator = MatchingOperator.CONTAINS,
                    values = listOf("Total"),
                ),
                innerGroup,
            ),
        )

        // When: mapping to entity and back
        val entity = RuleConditionMapper.toEntity(outerGroup, ruleId)
        val loaded = RuleConditionMapper.toDomain(entity)

        // Then: the loaded condition tree is identical to the original, at every nesting level
        loaded shouldBe outerGroup
    }
}
