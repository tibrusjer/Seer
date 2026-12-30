package com.limadd.seerr.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.limadd.seerr.data.model.Availability
import com.limadd.seerr.data.model.MediaDetails
import com.limadd.seerr.data.model.MediaRequestCreateRequest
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

    fun loadMediaDetails(mediaId: Int, mediaType: String) {
        val type = if (mediaType.lowercase() == "tv") "tv" else "movie"
        _uiState.value = MediaDetailsUiState(isLoadingDetails = true, mediaId = mediaId, mediaType = type)

        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val user = async { repository.getCurrentUser().getOrNull() }
            val settings = async { repository.getServerSettings().getOrNull() }
            val details = fetchDetails(mediaId, type)

            val currentUser = user.await()
            val serverSettings = settings.await()
            _uiState.update {
                it.copy(
                    isLoadingDetails = false,
                    mediaDetails = details.getOrNull(),
                    detailsError = details.exceptionOrNull()?.let { error ->
                        error.message ?: "Failed to load media details"
                    },
                    currentUser = currentUser,
                    serverSettings = serverSettings
                ).withDefaultSelection()
            }
        }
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
        _uiState.update { state ->
            if (!state.canRequest4k) return@update state
            // Each quality has its own requests and availability
            state.copy(
                is4k = !state.is4k,
                requestSubmissionSuccess = false,
                requestSubmissionError = null
            ).withDefaultSelection()
        }
    }

    fun submitRequest() {
        val state = _uiState.value
        if (!state.canSubmit) return

        val request = MediaRequestCreateRequest(
            mediaType = state.mediaType,
            mediaId = state.mediaId,
            seasons = if (state.isTv) state.selectedSeasons.sorted() else null,
            is4k = state.is4k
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
