package com.limadd.seerr.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.limadd.seerr.data.model.MediaRequestCreateRequest
import com.limadd.seerr.data.repository.SeerrRepository
import com.limadd.seerr.ui.state.MediaDetailsUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class MediaDetailsViewModel(
    private val repository: SeerrRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(MediaDetailsUiState())
    val uiState: StateFlow<MediaDetailsUiState> = _uiState.asStateFlow()

    fun loadMediaDetails(mediaId: Int, mediaType: String) {
        val type = if (mediaType.lowercase() == "tv") "tv" else "movie"
        _uiState.update {
            it.copy(
                isLoadingDetails = true,
                detailsError = null,
                mediaId = mediaId,
                mediaType = type,
                selectedSeasons = emptySet(),
                isSelectAllSeasons = false,
                requestSubmissionSuccess = false,
                requestSubmissionError = null
            )
        }

        viewModelScope.launch {
            val result = if (type == "tv") {
                repository.getTvDetails(mediaId)
            } else {
                repository.getMovieDetails(mediaId)
            }

            result.fold(
                onSuccess = { details ->
                    _uiState.update {
                        it.copy(
                            isLoadingDetails = false,
                            mediaDetails = details,
                            detailsError = null
                        )
                    }
                },
                onFailure = { throwable ->
                    _uiState.update {
                        it.copy(
                            isLoadingDetails = false,
                            detailsError = throwable.message ?: "Failed to load media details"
                        )
                    }
                }
            )
        }
    }

    fun toggleSeasonSelection(seasonNumber: Int) {
        _uiState.update { currentState ->
            val updatedSeasons = if (currentState.selectedSeasons.contains(seasonNumber)) {
                currentState.selectedSeasons - seasonNumber
            } else {
                currentState.selectedSeasons + seasonNumber
            }
            val totalSeasons = currentState.mediaDetails?.seasons?.mapNotNull { s -> s.seasonNumber } ?: emptyList()
            val allSelected = totalSeasons.isNotEmpty() && updatedSeasons.containsAll(totalSeasons)
            currentState.copy(
                selectedSeasons = updatedSeasons,
                isSelectAllSeasons = allSelected
            )
        }
    }

    fun selectAllSeasons(allSeasonNumbers: List<Int>) {
        _uiState.update { currentState ->
            val newSelection = if (currentState.isSelectAllSeasons) {
                emptySet()
            } else {
                allSeasonNumbers.toSet()
            }
            currentState.copy(
                selectedSeasons = newSelection,
                isSelectAllSeasons = !currentState.isSelectAllSeasons
            )
        }
    }

    fun toggleIs4k() {
        _uiState.update { it.copy(is4k = !it.is4k) }
    }

    fun submitRequest() {
        val state = _uiState.value
        val mediaId = state.mediaId
        val mediaType = state.mediaType

        if (mediaId <= 0) {
            _uiState.update { it.copy(requestSubmissionError = "Invalid media ID") }
            return
        }

        val seasonList = if (mediaType == "tv") {
            state.selectedSeasons.asSequence().sorted().toList()
        } else {
            null
        }

        _uiState.update {
            it.copy(
                isSubmittingRequest = true,
                requestSubmissionError = null,
                requestSubmissionSuccess = false
            )
        }

        viewModelScope.launch {
            val request = MediaRequestCreateRequest(
                mediaType = mediaType,
                mediaId = mediaId,
                seasons = seasonList,
                is4k = state.is4k
            )

            val result = repository.createRequest(request)
            result.fold(
                onSuccess = { response ->
                    _uiState.update {
                        it.copy(
                            isSubmittingRequest = false,
                            requestSubmissionSuccess = true,
                            createdRequest = response,
                            requestSubmissionError = null
                        )
                    }
                },
                onFailure = { throwable ->
                    _uiState.update {
                        it.copy(
                            isSubmittingRequest = false,
                            requestSubmissionSuccess = false,
                            requestSubmissionError = throwable.message ?: "Failed to submit request"
                        )
                    }
                }
            )
        }
    }

    fun resetRequestSubmissionState() {
        _uiState.update {
            it.copy(
                isSubmittingRequest = false,
                requestSubmissionSuccess = false,
                requestSubmissionError = null,
                createdRequest = null
            )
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
