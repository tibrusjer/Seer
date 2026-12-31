package com.limadd.seerr.ui.state

import com.limadd.seerr.data.model.Availability
import com.limadd.seerr.data.model.MediaDetails
import com.limadd.seerr.data.model.MediaRequestCreateResponse
import com.limadd.seerr.data.model.MediaResult
import com.limadd.seerr.data.model.PublicSettings
import com.limadd.seerr.data.model.ServerType
import com.limadd.seerr.data.model.ServiceServerDetails
import com.limadd.seerr.data.model.User
import com.limadd.seerr.data.model.combined
import com.limadd.seerr.data.model.movieAvailability
import com.limadd.seerr.data.model.seasonAvailability

data class MediaDetailsUiState(
    val isLoadingDetails: Boolean = false,
    val mediaDetails: MediaDetails? = null,
    val detailsError: String? = null,
    val mediaId: Int = 0,
    val mediaType: String = "movie",
    val serverType: ServerType = ServerType.SEERR,
    val recommendations: List<MediaResult> = emptyList(),
    val serviceServers: List<ServiceServerDetails> = emptyList(),
    val selectedServerId: Int? = null,
    val selectedProfileId: Int? = null,
    val selectedRootFolder: String? = null,
    val selectedSeasons: Set<Int> = emptySet(),
    val is4k: Boolean = false,
    val isSubmittingRequest: Boolean = false,
    val requestSubmissionSuccess: Boolean = false,
    val requestSubmissionError: String? = null,
    val createdRequest: MediaRequestCreateResponse? = null,
    val isReportingIssue: Boolean = false,
    val issueReportSuccess: Boolean = false,
    val issueReportError: String? = null,
    /** Null when it couldn't be loaded. The server then decides what is allowed. */
    val currentUser: User? = null,
    val serverSettings: PublicSettings? = null
) {
    val isTv: Boolean
        get() = mediaType == "tv"

    val selectedServer: ServiceServerDetails?
        get() = serviceServers.firstOrNull { it.server.id == selectedServerId } ?: serviceServers.firstOrNull()

    val hasAdvancedOptions: Boolean
        get() {
            if (currentUser?.canRequestAdvanced != true || serviceServers.isEmpty()) return false
            val server = selectedServer ?: return false
            return serviceServers.size > 1 || server.profiles.size > 1 || server.rootFolders.size > 1
        }

    val canReportIssue: Boolean
        get() = serverType == ServerType.SEERR &&
            mediaDetails?.mediaInfo?.id != null &&
            availability in setOf(Availability.AVAILABLE, Availability.PARTIALLY_AVAILABLE)

    val seasonOptions: List<SeasonOption>
        get() {
            if (!isTv) return emptyList()
            val firstSeason = if (serverSettings?.enableSpecialEpisodes == true) 0 else 1
            return mediaDetails?.seasons.orEmpty().mapNotNull { season ->
                val number = season.seasonNumber
                // Seerr drops seasons without episodes from a request
                if (number == null || number < firstSeason || season.episodeCount == 0) return@mapNotNull null
                SeasonOption(
                    number = number,
                    name = season.name ?: "Season $number",
                    availability = mediaDetails?.mediaInfo.seasonAvailability(number, is4k)
                )
            }
        }

    /** What "select all" covers. Specials have to be picked by hand. */
    val requestableSeasons: Set<Int>
        get() = seasonOptions
            .filter { it.availability == Availability.REQUESTABLE && it.number > 0 }
            .map { it.number }
            .toSet()

    val isSelectAllSeasons: Boolean
        get() = requestableSeasons.let { it.isNotEmpty() && selectedSeasons.containsAll(it) }

    /** Some servers only take requests for a whole show. */
    val canChooseSeasons: Boolean
        get() = serverSettings?.partialRequestsEnabled != false

    val availability: Availability
        get() {
            val seasons = seasonOptions
            return if (seasons.isEmpty()) {
                mediaDetails?.mediaInfo.movieAvailability(is4k)
            } else {
                seasons.map { it.availability }.combined()
            }
        }

    /** Offered only when both the server and the account support it. */
    val canRequest4k: Boolean
        get() {
            val isEnabled = if (isTv) serverSettings?.series4kEnabled else serverSettings?.movie4kEnabled
            return isEnabled == true && currentUser?.canRequest(mediaType, is4k = true) == true
        }

    val isAllowedToRequest: Boolean
        get() = currentUser?.canRequest(mediaType, is4k) != false

    val canSubmit: Boolean
        get() = mediaDetails != null &&
            !isSubmittingRequest &&
            isAllowedToRequest &&
            availability == Availability.REQUESTABLE &&
            if (isTv) selectedSeasons.isNotEmpty() else !requestSubmissionSuccess
}

data class SeasonOption(
    val number: Int,
    val name: String,
    val availability: Availability
)
