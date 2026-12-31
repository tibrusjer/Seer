package com.limadd.seerr.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.limadd.seerr.data.model.Availability
import com.limadd.seerr.data.model.IssueType
import com.limadd.seerr.data.model.MediaDetails
import com.limadd.seerr.data.model.MediaRequestCreateRequest
import com.limadd.seerr.data.model.ServiceServerDetails
import com.limadd.seerr.data.repository.SeerrRepository
import com.limadd.seerr.ui.state.MediaDetailsUiState
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Loads a title and requests it. Shared by the details screen and the quick request sheet. */
class MediaDetailsViewModel(
    private val repository: SeerrRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(MediaDetailsUiState())
    val uiState: StateFlow<MediaDetailsUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null
    private var serversJob: Job? = null

    fun loadMediaDetails(mediaId: Int, mediaType: String) {
        val type = if (mediaType.lowercase() == "tv") "tv" else "movie"
        _uiState.value = MediaDetailsUiState(isLoadingDetails = true, mediaId = mediaId, mediaType = type)

        loadJob?.cancel()
        serversJob?.cancel()
        loadJob = viewModelScope.launch {
            val serverTypeDeferred = async { repository.getServerConfigOnce().serverType }
            val userDeferred = async { repository.getCurrentUser().getOrNull() }
            val settingsDeferred = async { repository.getServerSettings().getOrNull() }
            val detailsDeferred = async { fetchDetails(mediaId, type) }
            val recsDeferred = async { repository.getRecommendations(mediaId, type).getOrDefault(emptyList()) }

            val serverType = serverTypeDeferred.await()
            val currentUser = userDeferred.await()
            val serverSettings = settingsDeferred.await()
            val details = detailsDeferred.await()
            val recommendations = recsDeferred.await()

            _uiState.update {
                it.copy(
                    isLoadingDetails = false,
                    mediaDetails = details.getOrNull(),
                    detailsError = details.exceptionOrNull()?.let { error ->
                        error.message ?: "Failed to load media details"
                    },
                    serverType = serverType,
                    recommendations = recommendations,
                    currentUser = currentUser,
                    serverSettings = serverSettings
                ).withDefaultSelection()
            }

            if (currentUser?.canRequestAdvanced == true) {
                loadServiceServers(mediaId, type, is4k = false)
            }
        }
    }

    private fun loadServiceServers(mediaId: Int, mediaType: String, is4k: Boolean) {
        serversJob?.cancel()
        serversJob = viewModelScope.launch {
            val servers = repository.getServiceServers(mediaType, is4k).getOrDefault(emptyList())
            _uiState.update { current ->
                if (current.mediaId == mediaId && current.mediaType == mediaType && current.is4k == is4k) {
                    current.withServers(servers)
                } else {
                    current
                }
            }
        }
    }

    private fun MediaDetailsUiState.withServers(servers: List<ServiceServerDetails>): MediaDetailsUiState {
        val chosen = servers.firstOrNull { it.server.isDefault } ?: servers.firstOrNull()
        return copy(
            serviceServers = servers,
            selectedServerId = chosen?.server?.id,
            selectedProfileId = chosen?.profiles?.firstOrNull()?.id,
            selectedRootFolder = chosen?.rootFolders?.firstOrNull()?.path?.takeIf { it.isNotBlank() }
        )
    }

    private suspend fun fetchDetails(mediaId: Int, type: String): Result<MediaDetails> =
        if (type == "tv") repository.getTvDetails(mediaId) else repository.getMovieDetails(mediaId)

    /** Saves a tap when there is nothing to choose. */
    private fun MediaDetailsUiState.withDefaultSelection(): MediaDetailsUiState = copy(
        selectedSeasons = requestableSeasons.takeIf { it.size == 1 || !canChooseSeasons }.orEmpty()
    )

    fun toggleSeasonSelection(seasonNumber: Int) {
        _uiState.update { state ->
            val isRequestable = state.seasonOptions.any {
                it.number == seasonNumber && it.availability == Availability.REQUESTABLE
            }
            if (!isRequestable || !state.canChooseSeasons) return@update state
            state.copy(
                selectedSeasons = if (seasonNumber in state.selectedSeasons) {
                    state.selectedSeasons - seasonNumber
                } else {
                    state.selectedSeasons + seasonNumber
                }
            )
        }
    }

    fun toggleAllSeasons() {
        _uiState.update { state ->
            if (!state.canChooseSeasons) return@update state
            state.copy(
                selectedSeasons = if (state.isSelectAllSeasons) emptySet() else state.requestableSeasons
            )
        }
    }

    fun toggleIs4k() {
        var nextState: MediaDetailsUiState? = null
        _uiState.update { state ->
            if (!state.canRequest4k) return@update state
            // Each quality has its own requests and availability
            state.copy(
                is4k = !state.is4k,
                serviceServers = emptyList(),
                selectedServerId = null,
                selectedProfileId = null,
                selectedRootFolder = null,
                requestSubmissionSuccess = false,
                requestSubmissionError = null
            ).withDefaultSelection().also { nextState = it }
        }
        nextState?.let { updated ->
            if (updated.currentUser?.canRequestAdvanced == true) {
                loadServiceServers(updated.mediaId, updated.mediaType, updated.is4k)
            }
        }
    }

    fun selectServer(serverId: Int) {
        _uiState.update { state ->
            val server = state.serviceServers.firstOrNull { it.server.id == serverId } ?: return@update state
            state.copy(
                selectedServerId = server.server.id,
                selectedProfileId = server.profiles.firstOrNull()?.id,
                selectedRootFolder = server.rootFolders.firstOrNull()?.path?.takeIf { it.isNotBlank() }
            )
        }
    }

    fun selectProfile(profileId: Int) {
        _uiState.update { it.copy(selectedProfileId = profileId) }
    }

    fun selectRootFolder(path: String) {
        _uiState.update { it.copy(selectedRootFolder = path) }
    }

    fun submitRequest() {
        val state = _uiState.value
        if (!state.canSubmit) return

        val includeAdvanced = state.hasAdvancedOptions
        val request = MediaRequestCreateRequest(
            mediaType = state.mediaType,
            mediaId = state.mediaId,
            seasons = if (state.isTv) state.selectedSeasons.sorted() else null,
            is4k = state.is4k,
            serverId = if (includeAdvanced) state.selectedServerId else null,
            profileId = if (includeAdvanced) state.selectedProfileId else null,
            rootFolder = if (includeAdvanced) state.selectedRootFolder else null
        )
        _uiState.update {
            it.copy(
                isSubmittingRequest = true,
                requestSubmissionError = null,
                requestSubmissionSuccess = false
            )
        }

        viewModelScope.launch {
            val result = repository.createRequest(request)
            updateIfShowing(request) {
                it.copy(
                    isSubmittingRequest = false,
                    requestSubmissionSuccess = result.isSuccess,
                    createdRequest = result.getOrNull(),
                    requestSubmissionError = result.exceptionOrNull()?.let { error ->
                        error.message ?: "Failed to submit request"
                    },
                    selectedSeasons = if (result.isSuccess) emptySet() else it.selectedSeasons
                )
            }

            // Also after a failure: someone else may have requested it in the meantime
            fetchDetails(request.mediaId, request.mediaType).onSuccess { details ->
                updateIfShowing(request) { current ->
                    val updated = current.copy(mediaDetails = details)
                    updated.copy(
                        selectedSeasons = updated.selectedSeasons.filter { number ->
                            updated.seasonOptions.any {
                                it.number == number && it.availability == Availability.REQUESTABLE
                            }
                        }.toSet()
                    )
                }
            }
        }
    }

    fun reportIssue(issueType: IssueType, message: String) {
        val state = _uiState.value
        val mediaInfoId = state.mediaDetails?.mediaInfo?.id ?: return
        if (state.isReportingIssue || message.isBlank()) return

        _uiState.update { it.copy(isReportingIssue = true, issueReportSuccess = false, issueReportError = null) }
        viewModelScope.launch {
            val result = repository.reportIssue(mediaInfoId, issueType.code, message)
            _uiState.update { current ->
                if (current.mediaId == state.mediaId && current.mediaType == state.mediaType) {
                    current.copy(
                        isReportingIssue = false,
                        issueReportSuccess = result.isSuccess,
                        issueReportError = result.exceptionOrNull()?.let { it.message ?: "Failed to report issue" }
                    )
                } else {
                    current
                }
            }
        }
    }

    fun clearIssueStatus() {
        _uiState.update { it.copy(issueReportSuccess = false, issueReportError = null) }
    }

    /** The user may have opened another title while the request was on its way. */
    private fun updateIfShowing(
        request: MediaRequestCreateRequest,
        transform: (MediaDetailsUiState) -> MediaDetailsUiState
    ) {
        _uiState.update {
            if (it.mediaId == request.mediaId && it.mediaType == request.mediaType) transform(it) else it
        }
    }
}

class MediaDetailsViewModelFactory(
    private val repository: SeerrRepository,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(MediaDetailsViewModel::class.java)) {
            return MediaDetailsViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
