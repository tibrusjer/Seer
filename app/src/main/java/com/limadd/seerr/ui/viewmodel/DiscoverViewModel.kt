package com.limadd.seerr.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.limadd.seerr.data.model.CardSize
import com.limadd.seerr.data.model.MediaRequest
import com.limadd.seerr.data.model.MediaResult
import com.limadd.seerr.data.repository.SeerrRepository
import com.limadd.seerr.data.repository.withMediaDetails
import com.limadd.seerr.ui.state.DiscoverUiState
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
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

    private var loadMediaJob: Job? = null
    private var recentRequestsJob: Job? = null
    private var searchJob: Job? = null
    private var activeSearchJob: Job? = null
    private var loadMoreMoviesJob: Job? = null
    private var loadMoreTvJob: Job? = null
    private var loadMoreSearchJob: Job? = null

    init {
        reloadWhenServerChanges()
        viewModelScope.launch {
            val saved = repository.cardSize.first()
            _uiState.update { it.copy(cardSize = saved) }
        }
        viewModelScope.launch {
            repository.recentSearches.collect { recent ->
                _uiState.update { it.copy(recentSearches = recent) }
            }
        }
        viewModelScope.launch {
            repository.requestChanges.collect {
                if (!repository.getServerConfigOnce().isValid) return@collect
                loadMedia()
                _searchQuery.value.takeIf { it.isNotBlank() }?.let { searchMedia(it) }
            }
        }
    }

    private fun reloadWhenServerChanges() {
        viewModelScope.launch {
            repository.serverConfig
                .distinctUntilChanged()
                .collect { config ->
                    cancelAllJobs()
                    // Drop media from the previous server or account
                    _uiState.update {
                        DiscoverUiState(
                            recentSearches = it.recentSearches,
                            openSearchSignal = it.openSearchSignal,
                            cardSize = it.cardSize
                        )
                    }
                    _searchQuery.value = ""
                    if (config.isValid) {
                        loadDiscoverMedia()
                    }
                }
        }
    }

    private fun cancelAllJobs() {
        loadMediaJob?.cancel()
        recentRequestsJob?.cancel()
        searchJob?.cancel()
        activeSearchJob?.cancel()
        loadMoreMoviesJob?.cancel()
        loadMoreTvJob?.cancel()
        loadMoreSearchJob?.cancel()
    }

    fun loadDiscoverMedia() {
        _uiState.update { it.copy(isDiscoverLoading = true, discoverError = null) }
        loadMedia()
    }

    private fun loadMedia() {
        loadMediaJob?.cancel()
        loadMoreMoviesJob?.cancel()
        loadMoreTvJob?.cancel()
        loadRecentlyRequested()
        val movieGenre = _uiState.value.selectedMovieGenreId
        val tvGenre = _uiState.value.selectedTvGenreId

        loadMediaJob = viewModelScope.launch {
            val loaded = coroutineScope {
                val trendingDeferred = async { repository.getTrending(page = 1) }
                val moviesDeferred = async {
                    if (movieGenre == null) repository.getDiscoverMovies(page = 1)
                    else repository.discoverByGenre("movie", movieGenre, page = 1)
                }
                val upcomingDeferred = async { repository.getUpcomingMovies(page = 1) }
                val tvDeferred = async {
                    if (tvGenre == null) repository.getDiscoverTv(page = 1)
                    else repository.discoverByGenre("tv", tvGenre, page = 1)
                }
                val movieGenresDeferred = async { repository.getGenres("movie") }
                val tvGenresDeferred = async { repository.getGenres("tv") }
                DiscoverBatch(
                    trending = trendingDeferred.await(),
                    movies = moviesDeferred.await(),
                    upcoming = upcomingDeferred.await(),
                    tv = tvDeferred.await(),
                    movieGenres = movieGenresDeferred.await(),
                    tvGenres = tvGenresDeferred.await()
                )
            }

            _uiState.update { currentState ->
                val trending = loaded.trending.getOrNull()?.results?.distinctByMediaKey() ?: currentState.trending
                val moviesResp = loaded.movies.getOrNull()
                val tvResp = loaded.tv.getOrNull()
                val movies = moviesResp?.results?.distinctByMediaKey() ?: currentState.popularMovies
                val tv = tvResp?.results?.distinctByMediaKey() ?: currentState.popularTv
                val upcoming = loaded.upcoming.getOrNull()?.results?.distinctByMediaKey() ?: currentState.upcomingMovies
                val errorMsg = loaded.trending.exceptionOrNull()?.message
                    ?: loaded.movies.exceptionOrNull()?.message
                    ?: loaded.tv.exceptionOrNull()?.message

                currentState.copy(
                    isDiscoverLoading = false,
                    trending = trending,
                    popularMovies = movies,
                    upcomingMovies = upcoming,
                    popularTv = tv,
                    movieGenres = loaded.movieGenres.getOrNull() ?: currentState.movieGenres,
                    tvGenres = loaded.tvGenres.getOrNull() ?: currentState.tvGenres,
                    moviesPage = moviesResp?.page ?: currentState.moviesPage,
                    moviesTotalPages = moviesResp?.totalPages ?: currentState.moviesTotalPages,
                    isLoadingMoreMovies = false,
                    tvPage = tvResp?.page ?: currentState.tvPage,
                    tvTotalPages = tvResp?.totalPages ?: currentState.tvTotalPages,
                    isLoadingMoreTv = false,
                    discoverError = errorMsg
                )
            }
        }
    }

    fun selectMovieGenre(genreId: Int?) {
        if (genreId == _uiState.value.selectedMovieGenreId) return
        loadMoreMoviesJob?.cancel()
        _uiState.update {
            it.copy(
                selectedMovieGenreId = genreId,
                popularMovies = emptyList(),
                moviesPage = 1,
                moviesTotalPages = 1,
                isLoadingMoreMovies = false,
                isDiscoverLoading = true,
                discoverError = null
            )
        }
        viewModelScope.launch {
            val result = if (genreId == null) {
                repository.getDiscoverMovies(page = 1)
            } else {
                repository.discoverByGenre("movie", genreId, page = 1)
            }
            result.fold(
                onSuccess = { response ->
                    _uiState.update { current ->
                        if (current.selectedMovieGenreId != genreId) return@update current
                        current.copy(
                            isDiscoverLoading = false,
                            popularMovies = response.results.distinctByMediaKey(),
                            moviesPage = response.page ?: 1,
                            moviesTotalPages = response.totalPages ?: 1
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update { current ->
                        if (current.selectedMovieGenreId != genreId) return@update current
                        current.copy(isDiscoverLoading = false, discoverError = error.message)
                    }
                }
            )
        }
    }

    fun selectTvGenre(genreId: Int?) {
        if (genreId == _uiState.value.selectedTvGenreId) return
        loadMoreTvJob?.cancel()
        _uiState.update {
            it.copy(
                selectedTvGenreId = genreId,
                popularTv = emptyList(),
                tvPage = 1,
                tvTotalPages = 1,
                isLoadingMoreTv = false,
                isDiscoverLoading = true,
                discoverError = null
            )
        }
        viewModelScope.launch {
            val result = if (genreId == null) {
                repository.getDiscoverTv(page = 1)
            } else {
                repository.discoverByGenre("tv", genreId, page = 1)
            }
            result.fold(
                onSuccess = { response ->
                    _uiState.update { current ->
                        if (current.selectedTvGenreId != genreId) return@update current
                        current.copy(
                            isDiscoverLoading = false,
                            popularTv = response.results.distinctByMediaKey(),
                            tvPage = response.page ?: 1,
                            tvTotalPages = response.totalPages ?: 1
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update { current ->
                        if (current.selectedTvGenreId != genreId) return@update current
                        current.copy(isDiscoverLoading = false, discoverError = error.message)
                    }
                }
            )
        }
    }

    fun loadNextMoviesPage() {
        val state = _uiState.value
        if (!state.canLoadMoreMovies) return
        val nextPage = state.moviesPage + 1
        val genreId = state.selectedMovieGenreId
        _uiState.update { it.copy(isLoadingMoreMovies = true) }
        loadMoreMoviesJob?.cancel()
        loadMoreMoviesJob = viewModelScope.launch {
            val result = if (genreId == null) {
                repository.getDiscoverMovies(page = nextPage)
            } else {
                repository.discoverByGenre("movie", genreId, page = nextPage)
            }
            result.fold(
                onSuccess = { response ->
                    _uiState.update { current ->
                        if (current.selectedMovieGenreId != genreId) return@update current
                        current.copy(
                            popularMovies = (current.popularMovies + response.results).distinctByMediaKey(),
                            moviesPage = response.page ?: nextPage,
                            moviesTotalPages = response.totalPages ?: current.moviesTotalPages,
                            isLoadingMoreMovies = false
                        )
                    }
                },
                onFailure = {
                    _uiState.update { it.copy(isLoadingMoreMovies = false) }
                }
            )
        }
    }

    fun loadNextTvPage() {
        val state = _uiState.value
        if (!state.canLoadMoreTv) return
        val nextPage = state.tvPage + 1
        val genreId = state.selectedTvGenreId
        _uiState.update { it.copy(isLoadingMoreTv = true) }
        loadMoreTvJob?.cancel()
        loadMoreTvJob = viewModelScope.launch {
            val result = if (genreId == null) {
                repository.getDiscoverTv(page = nextPage)
            } else {
                repository.discoverByGenre("tv", genreId, page = nextPage)
            }
            result.fold(
                onSuccess = { response ->
                    _uiState.update { current ->
                        if (current.selectedTvGenreId != genreId) return@update current
                        current.copy(
                            popularTv = (current.popularTv + response.results).distinctByMediaKey(),
                            tvPage = response.page ?: nextPage,
                            tvTotalPages = response.totalPages ?: current.tvTotalPages,
                            isLoadingMoreTv = false
                        )
                    }
                },
                onFailure = {
                    _uiState.update { it.copy(isLoadingMoreTv = false) }
                }
            )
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
        activeSearchJob?.cancel()
        loadMoreSearchJob?.cancel()
        if (query.isBlank()) {
            resetSearchState()
        } else {
            searchJob = viewModelScope.launch {
                delay(300.milliseconds) // Debounce typing
                searchMedia(query)
            }
        }
    }

    fun searchMedia(query: String, saveToHistory: Boolean = false) {
        searchJob?.cancel()
        activeSearchJob?.cancel()
        loadMoreSearchJob?.cancel()
        if (query.isBlank()) {
            resetSearchState()
            return
        }

        _searchQuery.value = query
        if (saveToHistory) {
            viewModelScope.launch { repository.addRecentSearch(query) }
        }
        _uiState.update {
            it.copy(
                searchQuery = query,
                isSearchLoading = true,
                isLoadingMoreSearch = false,
                searchError = null,
                searchPage = 1,
                searchTotalPages = 1
            )
        }
        activeSearchJob = viewModelScope.launch {
            val result = repository.searchMedia(query, page = 1)
            result.fold(
                onSuccess = { response ->
                    _uiState.update {
                        it.copy(
                            isSearchLoading = false,
                            searchResults = response.results.distinctByMediaKey(),
                            searchPage = response.page ?: 1,
                            searchTotalPages = response.totalPages ?: 1,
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

    fun clearRecentSearches() {
        viewModelScope.launch { repository.clearRecentSearches() }
    }

    fun setCardSize(size: CardSize) {
        _uiState.update { it.copy(cardSize = size) }
        viewModelScope.launch { repository.saveCardSize(size) }
    }

    fun requestOpenSearch() {
        _uiState.update { it.copy(openSearchSignal = it.openSearchSignal + 1) }
    }

    fun loadNextSearchPage() {
        val state = _uiState.value
        val query = _searchQuery.value
        if (!state.canLoadMoreSearch || query.isBlank()) return
        val nextPage = state.searchPage + 1
        _uiState.update { it.copy(isLoadingMoreSearch = true) }
        loadMoreSearchJob?.cancel()
        loadMoreSearchJob = viewModelScope.launch {
            val result = repository.searchMedia(query, page = nextPage)
            result.fold(
                onSuccess = { response ->
                    _uiState.update { current ->
                        current.copy(
                            searchResults = (current.searchResults + response.results).distinctByMediaKey(),
                            searchPage = response.page ?: nextPage,
                            searchTotalPages = response.totalPages ?: current.searchTotalPages,
                            isLoadingMoreSearch = false
                        )
                    }
                },
                onFailure = {
                    _uiState.update { it.copy(isLoadingMoreSearch = false) }
                }
            )
        }
    }

    fun clearSearch() {
        searchJob?.cancel()
        activeSearchJob?.cancel()
        loadMoreSearchJob?.cancel()
        _searchQuery.value = ""
        resetSearchState()
    }

    private fun resetSearchState() {
        _uiState.update {
            it.copy(
                searchQuery = "",
                searchResults = emptyList(),
                searchPage = 1,
                searchTotalPages = 1,
                isLoadingMoreSearch = false,
                hasSearched = false,
                isSearchLoading = false,
                searchError = null
            )
        }
    }

    private fun List<MediaResult>.distinctByMediaKey(): List<MediaResult> =
        distinctBy { it.effectiveMediaType to it.id }

    private data class DiscoverBatch(
        val trending: Result<com.limadd.seerr.data.model.MediaSearchResponse>,
        val movies: Result<com.limadd.seerr.data.model.MediaSearchResponse>,
        val upcoming: Result<com.limadd.seerr.data.model.MediaSearchResponse>,
        val tv: Result<com.limadd.seerr.data.model.MediaSearchResponse>,
        val movieGenres: Result<List<com.limadd.seerr.data.model.Genre>>,
        val tvGenres: Result<List<com.limadd.seerr.data.model.Genre>>
    )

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
