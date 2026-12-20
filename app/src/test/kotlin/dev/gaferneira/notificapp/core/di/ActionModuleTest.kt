package dev.gaferneira.notificapp.core.di

import dev.gaferneira.notificapp.domain.model.ActionType
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/**
 * Per ADR 010 a missing executor binding degrades to SKIPPED at runtime, which would silently
 * disable a whole action type. This guards that every implemented [ActionType] is bound exactly once.
 */
class ActionModuleTest {

    @Test
    fun `every implemented ActionType is bound to exactly one executor`() {
        val boundTypes = ActionModule::class.java.declaredMethods
            .mapNotNull { it.getAnnotation(ActionTypeKey::class.java)?.value }

        // Tap actions use the dispatcher's missing-executor outcome until execution is implemented.
        boundTypes shouldContainExactlyInAnyOrder (ActionType.entries - ActionType.TAP_NOTIFICATION_ACTION)
        boundTypes.size shouldBe boundTypes.toSet().size
    }
}
