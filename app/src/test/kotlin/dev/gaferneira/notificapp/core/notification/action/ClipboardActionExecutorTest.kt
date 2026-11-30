package dev.gaferneira.notificapp.core.notification.action

import dev.gaferneira.notificapp.domain.model.ActionOutcome
import dev.gaferneira.notificapp.domain.model.ActionType
import dev.gaferneira.notificapp.domain.model.COPY_TO_CLIPBOARD_TEMPLATE_KEY
import dev.gaferneira.notificapp.domain.model.ExtractedField
import dev.gaferneira.notificapp.domain.model.ExtractedFields
import dev.gaferneira.notificapp.testutil.createTestAction
import dev.gaferneira.notificapp.testutil.createTestNotification
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

class ClipboardActionExecutorTest {

    private val clipboardController: ClipboardController = mockk()
    private val executor = ClipboardActionExecutor(clipboardController)

    private fun action(config: Map<String, String>) = createTestAction(type = ActionType.COPY_TO_CLIPBOARD, config = config)

    @Test
    fun `resolved template is copied, yielding SUCCESS`() = runTest {
        // Given
        val fields = ExtractedFields(listOf(ExtractedField("code-id", "Code", "123456")))
        val action = action(mapOf(COPY_TO_CLIPBOARD_TEMPLATE_KEY to "{{field.code-id}}"))
        coEvery { clipboardController.copy(any()) } returns Unit

        // When
        val outcome = executor.execute(createTestNotification(), action, fields)

        // Then
        outcome shouldBe ActionOutcome.SUCCESS
        coVerify(exactly = 1) { clipboardController.copy("123456") }
    }

    @Test
    fun `unset template yields SKIPPED and never copies`() = runTest {
        val outcome = executor.execute(createTestNotification(), action(emptyMap()), ExtractedFields.EMPTY)

        outcome shouldBe ActionOutcome.SKIPPED
        coVerify(exactly = 0) { clipboardController.copy(any()) }
    }

    @Test
    fun `blank template yields SKIPPED and never copies`() = runTest {
        val outcome = executor.execute(createTestNotification(), action(mapOf(COPY_TO_CLIPBOARD_TEMPLATE_KEY to "  ")), ExtractedFields.EMPTY)

        outcome shouldBe ActionOutcome.SKIPPED
        coVerify(exactly = 0) { clipboardController.copy(any()) }
    }

    @Test
    fun `template resolving to blank yields SKIPPED and never copies`() = runTest {
        val action = action(mapOf(COPY_TO_CLIPBOARD_TEMPLATE_KEY to "{{field.missing}}"))

        val outcome = executor.execute(createTestNotification(), action, ExtractedFields.EMPTY)

        outcome shouldBe ActionOutcome.SKIPPED
        coVerify(exactly = 0) { clipboardController.copy(any()) }
    }

    @Test
    fun `controller throwing yields FAILED`() = runTest {
        val action = action(mapOf(COPY_TO_CLIPBOARD_TEMPLATE_KEY to "hello"))
        coEvery { clipboardController.copy(any()) } throws IllegalStateException("clipboard unavailable")

        val outcome = executor.execute(createTestNotification(), action, ExtractedFields.EMPTY)

        outcome shouldBe ActionOutcome.FAILED
    }
}
