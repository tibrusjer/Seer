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
    val searchQuery: String = "",
    val searchResults: List<MediaResult> = emptyList(),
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
}
