package dev.gaferneira.notificapp.features.onboarding.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.gaferneira.notificapp.core.ui.mvi.MviViewModel
import dev.gaferneira.notificapp.domain.NotificationListenerStatusProvider
import dev.gaferneira.notificapp.domain.model.preferences.RetentionPeriod
import dev.gaferneira.notificapp.domain.repository.UserPreferencesRepository
import dev.gaferneira.notificapp.features.onboarding.contract.OnboardingContract
import dev.gaferneira.notificapp.features.onboarding.contract.OnboardingContract.OnboardingStep
import dev.gaferneira.notificapp.features.onboarding.contract.OnboardingContract.UiEffect
import dev.gaferneira.notificapp.features.onboarding.contract.OnboardingContract.UiEvent
import dev.gaferneira.notificapp.features.onboarding.contract.OnboardingContract.UiState
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ViewModel for the Onboarding screen (Value Statement and Permission Explanation steps).
 *
 * It does NOT navigate: once notification access is granted, `MainViewModel` re-derives the app
 * flow state and swaps the start route to App Selection - the single owner of that transition.
 * This ViewModel only drives the step UI and the "access not enabled yet" hint.
 *
 * The current step and the "user opened system settings" flag live in [SavedStateHandle] so they
 * survive process death (the user is sent to system settings, where the OS may kill the app).
 *
 * The retention choice is the only place a new install gets a non-default retention. It is
 * preselected to 90 days only when no preferences were ever stored; a returning user (stored
 * preferences exist) sees their current value. "Grant access" writes it only when no preferences
 * exist or the selection differs from the stored value, so returning users are never changed
 * silently (ADR 015).
 *
 * @param listenerStatus Seam for checking notification-listener permission status
 * @param userPreferences Where the chosen retention period is saved
 * @param savedStateHandle Persists the step and the settings-requested flag across process death
 */
@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val listenerStatus: NotificationListenerStatusProvider,
    private val userPreferences: UserPreferencesRepository,
    private val savedStateHandle: SavedStateHandle,
) : MviViewModel<UiState, UiEvent, UiEffect>(
    UiState(currentStep = savedStateHandle.restoreStep(), retentionPeriod = savedStateHandle.restoreRetention()),
) {

    init {
        preselectStoredRetention()
    }

    private var hasRequestedNotificationAccess: Boolean
        get() = savedStateHandle[KEY_REQUESTED_ACCESS] ?: false
        set(value) {
            savedStateHandle[KEY_REQUESTED_ACCESS] = value
        }

    override fun onEvent(event: UiEvent) {
        when (event) {
            is UiEvent.OnGetStartedClicked -> showStep(OnboardingStep.PERMISSION_EXPLANATION)
            is UiEvent.OnRetentionSelected -> selectRetention(event.period)
            is UiEvent.OnBackClicked -> showStep(OnboardingStep.VALUE_STATEMENT)
            is UiEvent.OnGrantAccessClicked -> openNotificationSettings()
            is UiEvent.CheckPermission -> checkPermissionStatus()
        }
    }

    private fun showStep(step: OnboardingStep) {
        savedStateHandle[KEY_STEP] = step.name
        setState { copy(currentStep = step) }
    }

    /** Returning user: show the stored retention unless the user (or a restored state) already chose. */
    private fun preselectStoredRetention() {
        if (savedStateHandle.contains(KEY_RETENTION)) return
        viewModelScope.launch {
            val stored = userPreferences.getUserPreferences().getOrNull() ?: return@launch
            val hasBlob = userPreferences.hasStoredPreferences().getOrDefault(false)
            if (hasBlob && !savedStateHandle.contains(KEY_RETENTION)) {
                setState { copy(retentionPeriod = stored.retentionPeriod) }
            }
        }
    }

    private suspend fun saveRetentionIfNeeded() {
        val selected = uiState.value.retentionPeriod
        val stored = userPreferences.getUserPreferences().getOrNull() ?: return
        val hasBlob = userPreferences.hasStoredPreferences().getOrDefault(false)
        if (!hasBlob || stored.retentionPeriod != selected) {
            userPreferences.setRetentionPeriod(selected)
        }
    }

    private fun selectRetention(period: RetentionPeriod) {
        savedStateHandle[KEY_RETENTION] = period.name
        setState { copy(retentionPeriod = period) }
    }

    private fun openNotificationSettings() {
        hasRequestedNotificationAccess = true
        // A failure keeps the stored default (NEVER); there is nothing useful to tell the user mid-setup.
        viewModelScope.launch { saveRetentionIfNeeded() }
        sendEffect(UiEffect.OpenNotificationSettings)
    }

    /**
     * Refresh the denied hint. Called once per resume (the only trigger), so returning from system
     * settings without granting access shows the hint; if access WAS granted, `MainViewModel`'s
     * own resume re-check swaps the route and this screen leaves composition.
     */
    private fun checkPermissionStatus() {
        val hasPermission = listenerStatus.isEnabled()
        setState { copy(showPermissionDeniedHint = hasRequestedNotificationAccess && !hasPermission) }
    }

    private companion object {
        const val KEY_STEP = "onboarding_step"
        const val KEY_RETENTION = "onboarding_retention"
        const val KEY_REQUESTED_ACCESS = "onboarding_requested_access"

        fun SavedStateHandle.restoreRetention(): RetentionPeriod = get<String>(KEY_RETENTION)
            ?.let { name -> RetentionPeriod.entries.firstOrNull { it.name == name } }
            ?: OnboardingContract.DEFAULT_RETENTION

        fun SavedStateHandle.restoreStep(): OnboardingStep = get<String>(KEY_STEP)
            ?.let { name -> OnboardingStep.entries.firstOrNull { it.name == name } }
            ?: OnboardingStep.VALUE_STATEMENT
    }
}
