package com.limadd.seerr.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class MediaInfo(
    @param:Json(name = "id") val id: Int? = null,
    @param:Json(name = "mediaType") val mediaType: String? = null,
    @param:Json(name = "tmdbId") val tmdbId: Int? = null,
    @param:Json(name = "tvdbId") val tvdbId: Int? = null,
    @param:Json(name = "status") val status: Int? = null,
    @param:Json(name = "status4k") val status4k: Int? = null,
    @param:Json(name = "rating") val rating: Double? = null,
    @param:Json(name = "title") val title: String? = null,
    @param:Json(name = "name") val name: String? = null,
    @param:Json(name = "posterPath") val posterPath: String? = null,
    @param:Json(name = "backdropPath") val backdropPath: String? = null,
    @param:Json(name = "overview") val overview: String? = null,
    @param:Json(name = "releaseDate") val releaseDate: String? = null,
    @param:Json(name = "firstAirDate") val firstAirDate: String? = null,
    @param:Json(name = "seasons") val seasons: List<SeasonStatus>? = null,
    @param:Json(name = "requests") val requests: List<MediaRequest>? = null
) {
    val displayTitle: String
        get() = title ?: name ?: "Unknown Media"

    fun getFullPosterUrl(serverBaseUrl: String? = null): String? {
        val path = posterPath ?: return null
        return when {
            path.startsWith("http://") || path.startsWith("https://") -> path
            path.startsWith("/") && serverBaseUrl != null -> {
                // If it's TMDB image path starting with /
                if (path.length > 1 && (path.endsWith(".jpg") || path.endsWith(".png"))) {
                    "https://image.tmdb.org/t/p/w500$path"
                } else {
                    val cleanBase = serverBaseUrl.trimEnd('/')
                    "$cleanBase$path"
                }
            }
            path.startsWith("/") -> "https://image.tmdb.org/t/p/w500$path"
            else -> path
        }
    }
}
