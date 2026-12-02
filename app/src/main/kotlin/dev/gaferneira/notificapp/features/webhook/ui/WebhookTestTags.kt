package dev.gaferneira.notificapp.features.webhook.ui

/** Stable `Modifier.testTag` values for the webhook screens, shared with UI tests. */
internal object WebhookTestTags {
    // List
    const val LIST = "webhook_list"
    const val ADD = "webhook_add"

    fun row(id: String) = "webhook_row_$id"

    fun delete(id: String) = "webhook_delete_$id"

    // Editor
    const val EDITOR = "webhook_editor"
    const val SAVE = "webhook_save"
    const val SEND_TEST = "webhook_send_test"
    const val TEST_RESULT = "webhook_test_result"
    const val CHOICE_SHEET = "webhook_choice_sheet"
}
