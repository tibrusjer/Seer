package com.limadd.seerr.ui.state

import com.limadd.seerr.data.model.AppRelease

sealed interface UpdateStatus {
    data object Idle : UpdateStatus
    data object Checking : UpdateStatus
    data object UpToDate : UpdateStatus
    data object CheckFailed : UpdateStatus

    /** There is a newer version. */
    sealed interface Found : UpdateStatus {
        val release: AppRelease
    }

    data class Available(override val release: AppRelease) : Found
    data class PermissionNeeded(override val release: AppRelease) : Found
    data class Downloading(override val release: AppRelease, val progress: Float?) : Found
    data class InstallFailed(override val release: AppRelease, val message: String) : Found
}

data class UpdateUiState(
    val status: UpdateStatus = UpdateStatus.Idle,
    val showDialog: Boolean = false
) {
    val release: AppRelease? get() = (status as? UpdateStatus.Found)?.release
    val isBusy: Boolean get() = status is UpdateStatus.Checking || status is UpdateStatus.Downloading
}
