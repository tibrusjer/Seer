package com.limadd.seerr.ui.state

import com.limadd.seerr.data.model.MediaResult

data class DiscoverUiState(
    val trending: List<MediaResult> = emptyList(),
    val popularMovies: List<MediaResult> = emptyList(),
    val popularTv: List<MediaResult> = emptyList(),
    val isDiscoverLoading: Boolean = false,
    val discoverError: String? = null,
    val searchQuery: String = "",
    val searchResults: List<MediaResult> = emptyList(),
    val isSearchLoading: Boolean = false,
    val searchError: String? = null
) {
    val isSearching: Boolean
        get() = searchQuery.isNotBlank()
}
