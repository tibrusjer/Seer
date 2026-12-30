package com.limadd.seerr.ui.state

import com.limadd.seerr.data.model.MediaResult

data class DiscoverUiState(
    val trending: List<MediaResult> = emptyList(),
    val popularMovies: List<MediaResult> = emptyList(),
    val popularTv: List<MediaResult> = emptyList(),
    val recentlyRequested: List<MediaResult> = emptyList(),
    val recentlyRequestedError: String? = null,
    val isDiscoverLoading: Boolean = false,
    val discoverError: String? = null,
    val moviesPage: Int = 1,
    val moviesTotalPages: Int = 1,
    val isLoadingMoreMovies: Boolean = false,
    val tvPage: Int = 1,
    val tvTotalPages: Int = 1,
    val isLoadingMoreTv: Boolean = false,
    val searchQuery: String = "",
    val searchResults: List<MediaResult> = emptyList(),
    val searchPage: Int = 1,
    val searchTotalPages: Int = 1,
    val isLoadingMoreSearch: Boolean = false,
    val isSearchLoading: Boolean = false,
    /** True once results for a search have arrived, so "no results" isn't shown while typing. */
    val hasSearched: Boolean = false,
    val searchError: String? = null
) {
    /** Trending titles with artwork, shown large at the top. */
    val featured: List<MediaResult>
        get() = trending
            .filter { it.backdropPath != null && it.effectiveMediaType in setOf("movie", "tv") }
            .take(5)

    val canLoadMoreMovies: Boolean
        get() = moviesPage < moviesTotalPages && !isDiscoverLoading && !isLoadingMoreMovies

    val canLoadMoreTv: Boolean
        get() = tvPage < tvTotalPages && !isDiscoverLoading && !isLoadingMoreTv

    val canLoadMoreSearch: Boolean
        get() = hasSearched && searchPage < searchTotalPages && !isSearchLoading && !isLoadingMoreSearch
}
