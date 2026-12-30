package com.limadd.seerr.ui.state

import com.limadd.seerr.data.model.MediaDetails
import com.limadd.seerr.data.model.MediaRequestCreateResponse

data class MediaDetailsUiState(
    val isLoadingDetails: Boolean = false,
    val mediaDetails: MediaDetails? = null,
    val detailsError: String? = null,
    val mediaId: Int = 0,
    val mediaType: String = "movie",
    val selectedSeasons: Set<Int> = emptySet(),
    val isSelectAllSeasons: Boolean = false,
    val is4k: Boolean = false,
    val isSubmittingRequest: Boolean = false,
    val requestSubmissionSuccess: Boolean = false,
    val requestSubmissionError: String? = null,
    val createdRequest: MediaRequestCreateResponse? = null
)
