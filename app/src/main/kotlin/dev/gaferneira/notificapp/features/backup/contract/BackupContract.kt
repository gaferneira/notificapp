package dev.gaferneira.notificapp.features.backup.contract

import dev.gaferneira.notificapp.core.ui.UiText
import dev.gaferneira.notificapp.domain.model.BackupHistoryEstimate
import dev.gaferneira.notificapp.domain.model.BackupManifest

/** Contract for the "Backup & restore" screen. */
object BackupContract {

    const val MIN_PASSWORD_LENGTH = 8

    /** What the screen is busy with; long operations block the other actions and show progress. */
    enum class Operation { IDLE, CREATING, INSPECTING, RESTORING }

    data class UiState(
        // --- create ---
        val includeHistory: Boolean = false,
        val historyEstimate: BackupHistoryEstimate? = null,
        val password: String = "",
        val confirmPassword: String = "",
        // --- restore ---
        /** Document chosen to restore from (picker or opened from outside); null until one is chosen */
        val restoreFileUri: String? = null,
        val restorePassword: String = "",
        /** Manifest of the unlocked backup, shown as a preview before the user confirms */
        val preview: BackupManifest? = null,
        val restoreHistory: Boolean = true,
        val showRestoreConfirmation: Boolean = false,
        /** Inline error under the restore controls (wrong password, not a backup, newer version, ...) */
        val restoreError: UiText? = null,
        // --- shared ---
        val operation: Operation = Operation.IDLE,
        /** 0..1 while an operation reports progress; null when indeterminate */
        val progress: Float? = null,
    ) {
        val isBusy: Boolean get() = operation != Operation.IDLE

        val passwordTooShort: Boolean get() = password.isNotEmpty() && password.length < MIN_PASSWORD_LENGTH

        val passwordsMismatch: Boolean get() = confirmPassword.isNotEmpty() && confirmPassword != password

        val canCreate: Boolean
            get() = !isBusy && password.length >= MIN_PASSWORD_LENGTH && password == confirmPassword

        val canUnlock: Boolean get() = !isBusy && restoreFileUri != null && preview == null && restorePassword.isNotEmpty()

        val canRestore: Boolean get() = !isBusy && preview != null
    }

    sealed class UiEvent {
        data class OnIncludeHistoryChanged(val include: Boolean) : UiEvent()
        data class OnPasswordChanged(val value: String) : UiEvent()
        data class OnConfirmPasswordChanged(val value: String) : UiEvent()

        /** User asked to create a backup; the screen opens the document picker */
        data object OnCreateClicked : UiEvent()

        /** Result of the create-document picker; null when the user cancelled */
        data class OnCreateDestinationChosen(val uri: String?) : UiEvent()

        /** User asked to pick a backup file */
        data object OnChooseRestoreFileClicked : UiEvent()

        /** Result of the open-document picker; null when the user cancelled */
        data class OnRestoreFileChosen(val uri: String?) : UiEvent()

        data class OnRestorePasswordChanged(val value: String) : UiEvent()

        /** User entered the password and wants to see what the backup contains */
        data object OnUnlockClicked : UiEvent()
        data class OnRestoreHistoryChanged(val restore: Boolean) : UiEvent()

        /** User tapped Restore; asks for confirmation that current data will be replaced */
        data object OnRestoreClicked : UiEvent()
        data object OnRestoreConfirmed : UiEvent()
        data object OnRestoreDismissed : UiEvent()

        /** User wants to drop the chosen file and pick another */
        data object OnRestoreFileCleared : UiEvent()
        data object OnBackClicked : UiEvent()
    }

    sealed class UiEffect {
        /** Open the create-document picker suggesting [fileName] */
        data class LaunchCreateDocument(val fileName: String) : UiEffect()

        /** Open the open-document picker */
        data object LaunchOpenDocument : UiEffect()
    }
}
