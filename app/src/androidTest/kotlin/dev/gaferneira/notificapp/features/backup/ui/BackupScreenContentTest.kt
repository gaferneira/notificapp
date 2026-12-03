package dev.gaferneira.notificapp.features.backup.ui

import android.text.format.Formatter
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.platform.app.InstrumentationRegistry
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.core.ui.UiText
import dev.gaferneira.notificapp.domain.model.BackupHistoryEstimate
import dev.gaferneira.notificapp.domain.model.BackupManifest
import dev.gaferneira.notificapp.domain.model.BackupSection
import dev.gaferneira.notificapp.features.backup.contract.BackupContract.MIN_PASSWORD_LENGTH
import dev.gaferneira.notificapp.features.backup.contract.BackupContract.Operation
import dev.gaferneira.notificapp.features.backup.contract.BackupContract.UiEvent
import dev.gaferneira.notificapp.features.backup.contract.BackupContract.UiState
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldContainExactly
import org.junit.Rule
import org.junit.Test

/**
 * Stateless backup & restore content driven by fake [UiState]. Strings come from resources so the tests are
 * locale-independent; `BackupViewModel` logic has its own unit tests.
 */
class BackupScreenContentTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val resources get() = context.resources
    private val events = mutableListOf<UiEvent>()

    private fun str(id: Int, vararg args: Any) = resources.getString(id, *args)

    private val validPassword = "a-long-password"

    private fun manifest(includesHistory: Boolean = true) = BackupManifest(
        formatVersion = 1,
        appVersion = "1.2.3",
        dbSchemaVersion = 1,
        createdAt = 1_700_000_000_000L,
        includesHistory = includesHistory,
        counts = mapOf(
            BackupSection.RULES.key to 3,
            BackupSection.WEBHOOKS.key to 2,
            BackupSection.SELECTED_APPS.key to 5,
            BackupSection.NOTIFICATIONS.key to 12,
            BackupSection.EXECUTIONS.key to 34,
        ),
    )

    private fun setContent(uiState: UiState = UiState()) {
        composeRule.setContent {
            NotificappTheme { BackupScreenContent(uiState = uiState, onEvent = { events += it }) }
        }
    }

    private fun passwordField(label: String) = composeRule.onNode(hasSetTextAction() and hasText(label))

    // region create

    @Test
    fun create_showsHeaderWarningAndFields() {
        setContent()

        composeRule.onNodeWithText(str(R.string.backup_title)).assertIsDisplayed()
        composeRule.onNodeWithText(str(R.string.backup_create_title).uppercase()).assertExists()
        composeRule.onNodeWithText(str(R.string.backup_password_warning)).assertIsDisplayed()
        passwordField(str(R.string.backup_password)).assertIsDisplayed()
        passwordField(str(R.string.backup_password_confirm)).assertIsDisplayed()
    }

    @Test
    fun create_backNavigation_sendsEvent() {
        setContent()

        composeRule.onNodeWithContentDescription(str(R.string.backup_back)).performClick()

        events shouldContainExactly listOf(UiEvent.OnBackClicked)
    }

    @Test
    fun create_includeHistory_toggles_andShowsEstimate() {
        val estimate = BackupHistoryEstimate(notifications = 10, executions = 4, extractedValues = 2, approximateBytes = 2048)
        setContent(UiState(historyEstimate = estimate))

        val size = Formatter.formatShortFileSize(context, 2048)
        composeRule.onNodeWithText(str(R.string.backup_include_history_hint, 10, 4, size)).assertIsDisplayed()
        composeRule.onNode(isToggleable() and hasText(str(R.string.backup_include_history))).assertIsOff().performClick()

        events shouldContainExactly listOf(UiEvent.OnIncludeHistoryChanged(true))
    }

    @Test
    fun create_emptyHistory_showsEmptyHint() {
        setContent(UiState(historyEstimate = BackupHistoryEstimate(0, 0, 0, 0)))

        composeRule.onNodeWithText(str(R.string.backup_include_history_empty)).assertIsDisplayed()
    }

    @Test
    fun create_typingPasswords_sendsEvents() {
        setContent()

        passwordField(str(R.string.backup_password)).performTextInput("secret")
        passwordField(str(R.string.backup_password_confirm)).performTextInput("secret")

        // Controlled fields: focusing the second one resets the first to its (unchanged) state value.
        events shouldContain UiEvent.OnPasswordChanged("secret")
        events shouldContain UiEvent.OnConfirmPasswordChanged("secret")
    }

    @Test
    fun create_shortPassword_showsError() {
        setContent(UiState(password = "abc"))

        composeRule.onNodeWithText(str(R.string.backup_password_too_short, MIN_PASSWORD_LENGTH)).assertIsDisplayed()
    }

    @Test
    fun create_mismatch_showsError() {
        setContent(UiState(password = validPassword, confirmPassword = "other"))

        composeRule.onNodeWithText(str(R.string.backup_password_mismatch)).assertIsDisplayed()
    }

    @Test
    fun create_isDisabledUntilPasswordsAreValidAndEqual() {
        setContent(UiState(password = validPassword, confirmPassword = "other"))

        composeRule.onNodeWithText(str(R.string.backup_create_action)).performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun create_validPasswords_enablesAndSendsEvent() {
        setContent(UiState(password = validPassword, confirmPassword = validPassword))

        composeRule.onNodeWithText(str(R.string.backup_create_action)).performScrollTo().assertIsEnabled().performClick()

        events shouldContainExactly listOf(UiEvent.OnCreateClicked)
    }

    @Test
    fun create_inProgress_showsProgress_andDisablesInputs() {
        setContent(UiState(password = validPassword, confirmPassword = validPassword, operation = Operation.CREATING, progress = 0.4f))

        composeRule.onNodeWithText(str(R.string.backup_creating)).assertIsDisplayed()
        composeRule.onNodeWithText(str(R.string.backup_create_action)).performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun inProgress_disablesBackNavigation() {
        setContent(UiState(operation = Operation.CREATING, progress = 0.4f))

        composeRule.onNodeWithContentDescription(str(R.string.backup_back)).assertIsNotEnabled()
    }

    // endregion

    // region restore

    @Test
    fun restore_initially_offersChooseFile_only() {
        setContent()

        composeRule.onNodeWithText(str(R.string.backup_restore_title).uppercase()).assertExists()
        composeRule.onNodeWithText(str(R.string.backup_choose_file)).performScrollTo().assertIsEnabled().performClick()

        events shouldContainExactly listOf(UiEvent.OnChooseRestoreFileClicked)
        composeRule.onAllNodesWithText(str(R.string.backup_unlock)).assertCountEquals(0)
    }

    @Test
    fun restore_fileChosen_showsUnlock_disabledUntilPassword() {
        setContent(UiState(restoreFileUri = "content://backup"))

        composeRule.onNodeWithText(str(R.string.backup_file_selected)).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(str(R.string.backup_unlock)).performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun restore_unlock_withPassword_sendsEvents() {
        setContent(UiState(restoreFileUri = "content://backup", restorePassword = "pw"))

        composeRule.onNodeWithText(str(R.string.backup_unlock)).performScrollTo().assertIsEnabled().performClick()
        composeRule.onNodeWithText(str(R.string.backup_choose_other_file)).performScrollTo().performClick()

        events shouldContainExactly listOf(UiEvent.OnUnlockClicked, UiEvent.OnRestoreFileCleared)
    }

    @Test
    fun restore_typingPassword_sendsEvent() {
        setContent(UiState(restoreFileUri = "content://backup"))

        // The create card also has a "Password" field; the restore one is the last.
        composeRule.onAllNodesWithText(str(R.string.backup_password))[1].performScrollTo().performTextInput("pw")

        events shouldContainExactly listOf(UiEvent.OnRestorePasswordChanged("pw"))
    }

    @Test
    fun restore_inspecting_showsCheckingProgress() {
        setContent(UiState(restoreFileUri = "content://backup", restorePassword = "pw", operation = Operation.INSPECTING))

        composeRule.onNodeWithText(str(R.string.backup_unlocking)).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(str(R.string.backup_unlock)).performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun restore_error_isShownInline() {
        setContent(UiState(restoreFileUri = "content://backup", restoreError = UiText.StringResource(R.string.backup_error_wrong_password)))

        composeRule.onNodeWithText(str(R.string.backup_error_wrong_password)).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun restore_preview_showsManifestTilesAndDestructiveWarning() {
        setContent(UiState(restoreFileUri = "content://backup", preview = manifest()))

        composeRule.onNodeWithText(str(R.string.backup_preview_version, "1.2.3")).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(str(R.string.backup_stat_rules)).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("3").assertIsDisplayed()
        composeRule.onNodeWithText(str(R.string.backup_stat_webhooks)).assertIsDisplayed()
        composeRule.onNodeWithText("2").assertIsDisplayed()
        composeRule.onNodeWithText(str(R.string.backup_stat_apps)).assertIsDisplayed()
        composeRule.onNodeWithText("5").assertIsDisplayed()
        composeRule.onNodeWithText(str(R.string.backup_preview_history, 12, 34)).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(str(R.string.backup_restore_warning)).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun restore_previewWithoutHistory_hidesHistoryToggle() {
        setContent(UiState(restoreFileUri = "content://backup", preview = manifest(includesHistory = false)))

        composeRule.onNodeWithText(str(R.string.backup_preview_no_history)).performScrollTo().assertIsDisplayed()
        composeRule.onAllNodesWithText(str(R.string.backup_restore_history)).assertCountEquals(0)
    }

    @Test
    fun restore_previewWithHistory_togglesRestoreHistory_andRestoreSendsEvent() {
        setContent(UiState(restoreFileUri = "content://backup", preview = manifest()))

        composeRule.onNode(isToggleable() and hasText(str(R.string.backup_restore_history))).performScrollTo().assertIsOn().performClick()
        composeRule.onNodeWithText(str(R.string.backup_restore_action)).performScrollTo().assertIsEnabled().performClick()

        events shouldContainExactly listOf(UiEvent.OnRestoreHistoryChanged(false), UiEvent.OnRestoreClicked)
    }

    @Test
    fun restore_inProgress_showsProgress_andDisablesRestore() {
        setContent(UiState(restoreFileUri = "content://backup", preview = manifest(), operation = Operation.RESTORING, progress = 0.5f))

        composeRule.onNodeWithText(str(R.string.backup_restoring)).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(str(R.string.backup_restore_action)).performScrollTo().assertIsNotEnabled()
    }

    // endregion

    // region confirm dialog

    @Test
    fun confirmDialog_withHistory_confirmAndCancelSendEvents() {
        setContent(UiState(restoreFileUri = "content://backup", preview = manifest(), showRestoreConfirmation = true))

        composeRule.onNodeWithText(str(R.string.backup_restore_dialog_title)).assertIsDisplayed()
        composeRule.onNodeWithText(str(R.string.backup_restore_dialog_body_history)).assertIsDisplayed()
        composeRule.onNodeWithText(str(R.string.backup_restore_dialog_confirm)).performClick()
        composeRule.onNodeWithText(str(R.string.backup_cancel)).performClick()

        events shouldContainExactly listOf(UiEvent.OnRestoreConfirmed, UiEvent.OnRestoreDismissed)
    }

    @Test
    fun confirmDialog_withoutHistory_showsNoHistoryBody() {
        setContent(
            UiState(
                restoreFileUri = "content://backup",
                preview = manifest(includesHistory = false),
                restoreHistory = false,
                showRestoreConfirmation = true,
            ),
        )

        composeRule.onNodeWithText(str(R.string.backup_restore_dialog_body)).assertIsDisplayed()
    }

    // endregion
}
