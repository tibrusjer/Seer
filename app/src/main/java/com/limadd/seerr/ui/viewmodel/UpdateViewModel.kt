package com.limadd.seerr.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.limadd.seerr.data.local.UserPreferencesRepository
import com.limadd.seerr.data.model.AppRelease
import com.limadd.seerr.data.repository.UpdateRepository
import com.limadd.seerr.notification.InstallResultReceiver
import com.limadd.seerr.ui.state.UpdateStatus
import com.limadd.seerr.ui.state.UpdateUiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class UpdateViewModel(
    private val updateRepository: UpdateRepository,
    private val userPreferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(UpdateUiState())
    val uiState: StateFlow<UpdateUiState> = _uiState.asStateFlow()

    init {
        check(announce = true)
        viewModelScope.launch {
            InstallResultReceiver.failures.collect {
                val state = _uiState.value
                if (state.release != null && !state.isBusy) {
                    setStatus(UpdateStatus.InstallFailed(state.release!!, "Android couldn't install the update."))
                }
            }
        }
    }

    fun checkForUpdate() = check(announce = false)

    /** With [announce], an update the user hasn't said "Later" to is shown in a dialog. */
    private fun check(announce: Boolean) {
        if (_uiState.value.isBusy) return
        setStatus(UpdateStatus.Checking)
        viewModelScope.launch {
            try {
                val release = updateRepository.findUpdate()
                val isNews = announce && release != null &&
                    release.version != userPreferencesRepository.getPostponedVersionOnce()
                _uiState.update {
                    it.copy(
                        status = release?.let(UpdateStatus::Available) ?: UpdateStatus.UpToDate,
                        showDialog = isNews
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("UpdateViewModel", "Update check failed", e)
                // Nobody asked for the check at start, so it isn't worth an error
                setStatus(if (announce) UpdateStatus.Idle else UpdateStatus.CheckFailed)
            }
        }
    }

    fun postpone() {
        val version = _uiState.value.release?.version
        _uiState.update { it.copy(showDialog = false) }
        if (version != null) viewModelScope.launch { userPreferencesRepository.savePostponedVersion(version) }
    }

    fun install() {
        val state = _uiState.value
        val release: AppRelease = state.release ?: return
        if (state.isBusy) return
        setStatus(UpdateStatus.Downloading(release, 0f))
        viewModelScope.launch {
            try {
                updateRepository.install(release) { progress ->
                    setStatus(UpdateStatus.Downloading(release, progress))
                }
                // Not busy: if the user left the app, Android's question never appeared
                setStatus(UpdateStatus.Available(release))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("UpdateViewModel", "Update failed", e)
                setStatus(UpdateStatus.InstallFailed(release, "Couldn't download the update. Check your internet connection."))
            }
        }
    }

    private fun setStatus(status: UpdateStatus) = _uiState.update { it.copy(status = status) }
}

class UpdateViewModelFactory(
    private val updateRepository: UpdateRepository,
    private val userPreferencesRepository: UserPreferencesRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T =
        UpdateViewModel(updateRepository, userPreferencesRepository) as T
}
