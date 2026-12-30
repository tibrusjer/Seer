package com.limadd.seerr.data.repository

import com.limadd.seerr.data.model.MediaRequest
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

/**
 * Fills in title and artwork. Seerr's request list only has TMDB ids, so each title is looked up.
 * Requests whose lookup fails are returned unchanged.
 */
suspend fun SeerrRepository.withMediaDetails(requests: List<MediaRequest>): List<MediaRequest> =
    coroutineScope {
        requests.map { async { withMediaDetails(it) } }.awaitAll()
    }

suspend fun SeerrRepository.withMediaDetails(request: MediaRequest): MediaRequest {
    val media = request.effectiveMedia ?: return request
    if (media.title != null || media.name != null) return request
    val tmdbId = media.tmdbId ?: return request

    val details = (if (request.type == "tv") getTvDetails(tmdbId) else getMovieDetails(tmdbId))
        .getOrElse { return request }
    return request.copy(
        media = media.copy(
            title = details.title,
            name = details.name,
            posterPath = details.posterPath,
            backdropPath = details.backdropPath,
            overview = details.overview,
            releaseDate = details.releaseDate,
            firstAirDate = details.firstAirDate
        )
    )
}
