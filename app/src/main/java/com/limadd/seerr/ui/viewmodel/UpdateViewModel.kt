package com.limadd.seerr.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.limadd.seerr.data.local.UserPreferencesRepository
import com.limadd.seerr.data.model.AppRelease
import com.limadd.seerr.data.repository.AppUpdater
import com.limadd.seerr.notification.InstallResultReceiver
import com.limadd.seerr.ui.state.UpdateStatus
import com.limadd.seerr.ui.state.UpdateUiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class UpdateViewModel(
    private val updater: AppUpdater,
    private val getPostponedVersion: suspend () -> String?,
    private val savePostponedVersion: suspend (String) -> Unit,
    private val installFailures: Flow<Unit> = InstallResultReceiver.failures
) : ViewModel() {

    constructor(
        updateRepository: AppUpdater,
        userPreferencesRepository: UserPreferencesRepository
    ) : this(
        updater = updateRepository,
        getPostponedVersion = userPreferencesRepository::getPostponedVersionOnce,
        savePostponedVersion = userPreferencesRepository::savePostponedVersion
    )

    private val _uiState = MutableStateFlow(UpdateUiState())
    val uiState: StateFlow<UpdateUiState> = _uiState.asStateFlow()

    init {
        check(announce = true)
        viewModelScope.launch {
            installFailures.collect {
                val state = _uiState.value
                val release = state.release
                if (release != null && !state.isBusy) {
                    setStatus(UpdateStatus.InstallFailed(release, "Android couldn't install the update."))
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
                val release = updater.findUpdate()
                val isNews = announce && release != null && release.version != getPostponedVersion()
                _uiState.update {
                    it.copy(
                        status = release?.let(UpdateStatus::Available) ?: UpdateStatus.UpToDate,
                        showDialog = isNews
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                runCatching { Log.w("UpdateViewModel", "Update check failed", e) }
                // Nobody asked for the check at start, so it isn't worth an error
                setStatus(if (announce) UpdateStatus.Idle else UpdateStatus.CheckFailed)
            }
        }
    }

    fun postpone() {
        val version = _uiState.value.release?.version
        _uiState.update { it.copy(showDialog = false) }
        if (version != null) viewModelScope.launch { savePostponedVersion(version) }
    }

    fun install() {
        val state = _uiState.value
        val release: AppRelease = state.release ?: return
        if (state.isBusy) return
        if (!updater.canRequestPackageInstalls()) {
            setStatus(UpdateStatus.PermissionNeeded(release))
            return
        }
        setStatus(UpdateStatus.Downloading(release, null))
        viewModelScope.launch {
            try {
                updater.install(release) { progress ->
                    setStatus(UpdateStatus.Downloading(release, progress))
                }
                // Not busy: if the user left the app, Android's question never appeared
                setStatus(UpdateStatus.Available(release))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                runCatching { Log.w("UpdateViewModel", "Update failed", e) }
                setStatus(UpdateStatus.InstallFailed(release, "Couldn't download the update. Check your internet connection."))
            }
        }
    }

    fun onInstallPermissionResult() {
        if (_uiState.value.status is UpdateStatus.PermissionNeeded && updater.canRequestPackageInstalls()) {
            install()
        }
    }

    private fun setStatus(status: UpdateStatus) = _uiState.update { it.copy(status = status) }
}

class UpdateViewModelFactory(
    private val updateRepository: AppUpdater,
    private val userPreferencesRepository: UserPreferencesRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T =
        UpdateViewModel(updateRepository, userPreferencesRepository) as T
}
