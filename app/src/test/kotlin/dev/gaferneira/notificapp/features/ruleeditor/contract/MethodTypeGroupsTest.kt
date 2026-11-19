package dev.gaferneira.notificapp.features.ruleeditor.contract

import dev.gaferneira.notificapp.features.ruleeditor.contract.AddFieldContract.MethodType
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import org.junit.jupiter.api.Test

class MethodTypeGroupsTest {

    @Test
    fun `automatic methods come first in the documented order`() {
        MethodType.AUTOMATIC.shouldContainExactly(
            MethodType.SMART_AMOUNT,
            MethodType.SMART_DATE,
            MethodType.SMART_TIME,
            MethodType.SMART_NUMBER,
            MethodType.SMART_CODE,
            MethodType.CONTAINS_TEXT,
        )
    }

    @Test
    fun `manual methods are listed in the documented order`() {
        MethodType.MANUAL.shouldContainExactly(
            MethodType.TEXT_BETWEEN_ANCHORS,
            MethodType.TEXT_AFTER_KEYWORD,
            MethodType.TEXT_BEFORE_KEYWORD,
            MethodType.LINE_EXTRACTION,
            MethodType.SPLIT_BY_DELIMITER,
            MethodType.REGEX,
        )
    }

    @Test
    fun `every method belongs to exactly one group`() {
        (MethodType.AUTOMATIC + MethodType.MANUAL).shouldContainExactlyInAnyOrder(MethodType.entries)
    }
}
