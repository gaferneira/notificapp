package dev.gaferneira.notificapp.features.settings.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mikepenz.aboutlibraries.Libs
import com.mikepenz.aboutlibraries.entity.Library
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.di.Dispatcher
import dev.gaferneira.notificapp.core.di.DispatcherType
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import javax.inject.Inject

/** State of the open-source licenses screen. */
data class LicensesUiState(
    val libraries: List<Library> = emptyList(),
    val isLoading: Boolean = true,
    val hasError: Boolean = false,
)

/**
 * Loads the dependency list that AboutLibraries' Gradle plugin bundles as `R.raw.aboutlibraries`.
 * Parsing happens on the IO dispatcher; libraries are sorted by name.
 */
@HiltViewModel
class LicensesViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    @Dispatcher(DispatcherType.IO) private val ioDispatcher: CoroutineDispatcher,
) : ViewModel() {

    private val _uiState = MutableStateFlow(LicensesUiState())
    val uiState: StateFlow<LicensesUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun load() {
        _uiState.value = LicensesUiState()
        viewModelScope.launch {
            runCatching {
                withContext(ioDispatcher) {
                    val json = context.resources.openRawResource(R.raw.aboutlibraries).bufferedReader().use { it.readText() }
                    Libs.Builder().withJson(json).build().libraries.sortedBy { it.name.lowercase() }
                }
            }.onSuccess { libs ->
                _uiState.value = LicensesUiState(libraries = libs, isLoading = false)
            }.onFailure { e ->
                Timber.e(e, "Failed to load open-source licenses")
                _uiState.value = LicensesUiState(isLoading = false, hasError = true)
            }
        }
    }
}
