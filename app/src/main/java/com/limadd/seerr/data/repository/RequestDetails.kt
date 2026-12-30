package com.limadd.seerr.data.repository

import com.limadd.seerr.data.model.MediaDetails
import com.limadd.seerr.data.model.MediaRequest
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

private const val MAX_CONCURRENT_LOOKUPS = 6

/**
 * Fills in title and artwork. Seerr's request list only has TMDB ids, so each unique title is
 * looked up once with bounded concurrency. Requests whose lookup fails are returned unchanged.
 */
suspend fun SeerrRepository.withMediaDetails(requests: List<MediaRequest>): List<MediaRequest> =
    coroutineScope {
        val keys = requests.mapNotNull { it.lookupKey() }.distinct()
        if (keys.isEmpty()) return@coroutineScope requests

        val semaphore = Semaphore(MAX_CONCURRENT_LOOKUPS)
        val fetched: Map<Pair<String, Int>, MediaDetails> = keys.map { key ->
            async {
                val (type, tmdbId) = key
                val details = semaphore.withPermit {
                    (if (type == "tv") getTvDetails(tmdbId) else getMovieDetails(tmdbId)).getOrNull()
                }
                details?.let { key to it }
            }
        }.awaitAll().filterNotNull().toMap()

        requests.map { request ->
            val key = request.lookupKey() ?: return@map request
            val details = fetched[key] ?: return@map request
            request.applyDetails(details)
        }
    }

suspend fun SeerrRepository.withMediaDetails(request: MediaRequest): MediaRequest {
    val (_, tmdbId) = request.lookupKey() ?: return request
    val details = (if (request.type == "tv") getTvDetails(tmdbId) else getMovieDetails(tmdbId))
        .getOrElse { return request }
    return request.applyDetails(details)
}

private fun MediaRequest.lookupKey(): Pair<String, Int>? {
    val media = effectiveMedia ?: return null
    if (media.title != null || media.name != null) return null
    val tmdbId = media.tmdbId ?: return null
    return type to tmdbId
}

private fun MediaRequest.applyDetails(details: MediaDetails): MediaRequest {
    val media = effectiveMedia ?: return this
    return copy(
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
