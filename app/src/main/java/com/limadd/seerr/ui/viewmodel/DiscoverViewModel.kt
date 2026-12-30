package com.limadd.seerr.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.limadd.seerr.data.model.MediaRequest
import com.limadd.seerr.data.model.MediaResult
import com.limadd.seerr.data.repository.SeerrRepository
import com.limadd.seerr.data.repository.withMediaDetails
import com.limadd.seerr.ui.state.DiscoverUiState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

class DiscoverViewModel(
    private val repository: SeerrRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(DiscoverUiState())
    val uiState: StateFlow<DiscoverUiState> = _uiState.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private var searchJob: Job? = null
    private var recentRequestsJob: Job? = null

    init {
        reloadWhenServerChanges()
        viewModelScope.launch {
            repository.requestChanges.collect {
                loadMedia()
                _searchQuery.value.takeIf { it.isNotBlank() }?.let { searchMedia(it) }
            }
        }
    }

    private fun reloadWhenServerChanges() {
        viewModelScope.launch {
            repository.serverConfig
                .distinctUntilChangedBy { Triple(it.serverUrl, it.apiKey, it.plexToken) }
                .collect {
                    // Drop media from the previous server or account
                    _uiState.value = DiscoverUiState()
                    _searchQuery.value = ""
                    loadDiscoverMedia()
                }
        }
    }

    fun loadDiscoverMedia() {
        _uiState.update { it.copy(isDiscoverLoading = true, discoverError = null) }
        loadMedia()
    }

    private fun loadMedia() {
        loadRecentlyRequested()
        viewModelScope.launch {
            val trendingRes = repository.getTrending()
            val moviesRes = repository.getDiscoverMovies()
            val tvRes = repository.getDiscoverTv()

            var trendingList = _uiState.value.trending
            var moviesList = _uiState.value.popularMovies
            var tvList = _uiState.value.popularTv
            var errorMsg: String? = null

            trendingRes.fold(
                onSuccess = { resp -> trendingList = resp.results },
                onFailure = { err -> errorMsg = err.message }
            )

            moviesRes.onSuccess { resp -> moviesList = resp.results }
            tvRes.onSuccess { resp -> tvList = resp.results }

            _uiState.update { currentState ->
                currentState.copy(
                    isDiscoverLoading = false,
                    trending = trendingList,
                    popularMovies = moviesList,
                    popularTv = tvList,
                    discoverError = errorMsg
                )
            }
        }
    }

    private fun loadRecentlyRequested() {
        recentRequestsJob?.cancel()
        recentRequestsJob = viewModelScope.launch {
            repository.getAllRequests(filter = "all").fold(
                onSuccess = { requests ->
                    // The same title can be requested more than once, e.g. season by season
                    val newest = requests
                        .filter { it.effectiveMedia?.tmdbId != null }
                        .distinctBy { it.type to it.effectiveMedia?.tmdbId }
                        .take(MAX_RECENT_REQUESTS)
                    val media = repository.withMediaDetails(newest).mapNotNull { it.toMediaResult() }
                    _uiState.update { it.copy(recentlyRequested = media, recentlyRequestedError = null) }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(recentlyRequestedError = error.message ?: "Failed to load requests")
                    }
                }
            )
        }
    }

    private fun MediaRequest.toMediaResult(): MediaResult? = effectiveMedia?.let { media ->
        MediaResult(
            id = media.tmdbId,
            mediaType = type,
            title = media.title,
            name = media.name,
            overview = media.overview,
            posterPath = media.posterPath,
            backdropPath = media.backdropPath,
            releaseDate = media.releaseDate,
            firstAirDate = media.firstAirDate,
            mediaInfo = media
        )
    }

    fun onSearchQueryChanged(query: String) {
        _searchQuery.value = query
        _uiState.update { it.copy(searchQuery = query) }

        searchJob?.cancel()
        if (query.isBlank()) {
            _uiState.update {
                it.copy(
                    searchResults = emptyList(),
                    hasSearched = false,
                    isSearchLoading = false,
                    searchError = null
                )
            }
        } else {
            searchJob = viewModelScope.launch {
                delay(300.milliseconds) // Debounce typing
                searchMedia(query)
            }
        }
    }

    fun searchMedia(query: String) {
        if (query.isBlank()) {
            _uiState.update {
                it.copy(
                    searchQuery = "",
                    searchResults = emptyList(),
                    hasSearched = false,
                    isSearchLoading = false,
                    searchError = null
                )
            }
            return
        }

        _uiState.update { it.copy(isSearchLoading = true, searchError = null) }
        viewModelScope.launch {
            val result = repository.searchMedia(query)
            result.fold(
                onSuccess = { response ->
                    _uiState.update {
                        it.copy(
                            isSearchLoading = false,
                            searchResults = response.results,
                            hasSearched = true,
                            searchError = null
                        )
                    }
                },
                onFailure = { throwable ->
                    _uiState.update {
                        it.copy(
                            isSearchLoading = false,
                            searchError = throwable.message ?: "Failed to search media"
                        )
                    }
                }
            )
        }
    }

    fun clearSearch() {
        _searchQuery.value = ""
        _uiState.update {
            it.copy(
                searchQuery = "",
                searchResults = emptyList(),
                hasSearched = false,
                isSearchLoading = false,
                searchError = null
            )
        }
    }

    private companion object {
        const val MAX_RECENT_REQUESTS = 10
    }
}

class DiscoverViewModelFactory(
    private val repository: SeerrRepository,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(DiscoverViewModel::class.java)) {
            return DiscoverViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
