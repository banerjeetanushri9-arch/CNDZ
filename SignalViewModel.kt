package com.signaldetector.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.signaldetector.data.TelephonyDataSource
import com.signaldetector.model.SignalData
import com.signaldetector.repository.SignalRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

/**
 * Represents the full UI state at any given moment.
 * Using a sealed class ensures the UI handles every possible state explicitly.
 */
sealed class SignalUiState {
    /** Initial state before the first data read. */
    object Loading : SignalUiState()

    /** Permissions have not been granted yet. */
    object NoPermission : SignalUiState()

    /** Successful data read — carries a fresh [SignalData] snapshot. */
    data class Success(val data: SignalData) : SignalUiState()

    /**
     * An error occurred (e.g. no SIM, airplane mode).
     * [message] is a user-facing description of the issue.
     */
    data class Error(val message: String) : SignalUiState()
}

/**
 * ViewModel for the main screen.
 *
 * Bridges [SignalRepository] (data layer) and [MainActivity] (UI layer).
 *
 * Responsibilities:
 *  - Expose [uiState] LiveData for the UI to observe
 *  - Start / stop the periodic signal polling coroutine
 *  - Handle permission checks before starting data collection
 *  - Survive configuration changes (screen rotation)
 *
 * Extends [AndroidViewModel] so it can access [Application] context for
 * TelephonyManager initialisation without holding a reference to an Activity.
 */
class SignalViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: SignalRepository by lazy {
        SignalRepository(TelephonyDataSource(application))
    }

    private val _uiState = MutableLiveData<SignalUiState>(SignalUiState.Loading)
    /** Observed by [MainActivity] to update the UI. */
    val uiState: LiveData<SignalUiState> = _uiState

    private var pollingJob: Job? = null

    /**
     * Starts the periodic data-collection loop.
     *
     * Call this from [MainActivity.onStart] / after permissions are granted.
     * Safe to call multiple times — duplicate calls are ignored.
     */
    fun startPolling() {
        if (pollingJob?.isActive == true) return   // already running

        pollingJob = viewModelScope.launch {
            repository.getSignalStream()
                .catch { e ->
                    // Emit an error state without crashing if the flow throws
                    _uiState.postValue(
                        SignalUiState.Error("Error reading signal: ${e.localizedMessage}")
                    )
                }
                .collect { signalData ->
                    _uiState.postValue(SignalUiState.Success(signalData))
                }
        }
    }

    /**
     * Stops the polling loop.
     * Call from [MainActivity.onStop] to conserve battery when app is backgrounded.
     */
    fun stopPolling() {
        pollingJob?.cancel()
        pollingJob = null
    }

    /**
     * Transitions the UI to the NoPermission state.
     * Called by [MainActivity] when it determines that required permissions are missing.
     */
    fun onPermissionDenied() {
        stopPolling()
        _uiState.value = SignalUiState.NoPermission
    }

    override fun onCleared() {
        super.onCleared()
        stopPolling()
    }
}
