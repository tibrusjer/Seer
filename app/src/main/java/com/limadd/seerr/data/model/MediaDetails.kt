package com.limadd.seerr.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class Genre(
    @param:Json(name = "id") val id: Int? = null,
    @param:Json(name = "name") val name: String? = null
)

@JsonClass(generateAdapter = true)
data class Season(
    @param:Json(name = "id") val id: Int? = null,
    @param:Json(name = "seasonNumber") val seasonNumber: Int? = null,
    @param:Json(name = "name") val name: String? = null,
    @param:Json(name = "episodeCount") val episodeCount: Int? = null,
    @param:Json(name = "overview") val overview: String? = null,
    @param:Json(name = "posterPath") val posterPath: String? = null
)

@JsonClass(generateAdapter = true)
data class Cast(
    @param:Json(name = "id") val id: Int? = null,
    @param:Json(name = "name") val name: String? = null,
    @param:Json(name = "character") val character: String? = null,
    @param:Json(name = "profilePath") val profilePath: String? = null
) {
    fun getFullProfileUrl(serverBaseUrl: String? = null): String? {
        val path = profilePath ?: return null
        return when {
            path.startsWith("http://") || path.startsWith("https://") -> path
            path.startsWith("/") -> "https://image.tmdb.org/t/p/w185$path"
            else -> path
        }
    }
}

@JsonClass(generateAdapter = true)
data class Credits(
    @param:Json(name = "cast") val cast: List<Cast>? = emptyList()
)

@JsonClass(generateAdapter = true)
data class RelatedVideo(
    val url: String? = null,
    val key: String? = null,
    val name: String? = null,
    val site: String? = null,
    val type: String? = null
)

@JsonClass(generateAdapter = true)
data class ExternalIds(
    val imdbId: String? = null,
    val tvdbId: Int? = null
)

@JsonClass(generateAdapter = true)
data class MediaDetails(
    @param:Json(name = "id") val id: Int? = null,
    @param:Json(name = "title") val title: String? = null,
    @param:Json(name = "name") val name: String? = null,
    @param:Json(name = "originalTitle") val originalTitle: String? = null,
    @param:Json(name = "overview") val overview: String? = null,
    @param:Json(name = "posterPath") val posterPath: String? = null,
    @param:Json(name = "backdropPath") val backdropPath: String? = null,
    @param:Json(name = "releaseDate") val releaseDate: String? = null,
    @param:Json(name = "firstAirDate") val firstAirDate: String? = null,
    @param:Json(name = "runtime") val runtime: Int? = null,
    @param:Json(name = "voteAverage") val voteAverage: Double? = null,
    @param:Json(name = "voteCount") val voteCount: Int? = null,
    @param:Json(name = "genres") val genres: List<Genre>? = emptyList(),
    @param:Json(name = "tagline") val tagline: String? = null,
    @param:Json(name = "status") val status: String? = null,
    @param:Json(name = "seasons") val seasons: List<Season>? = emptyList(),
    @param:Json(name = "numberOfSeasons") val numberOfSeasons: Int? = null,
    @param:Json(name = "numberOfEpisodes") val numberOfEpisodes: Int? = null,
    @param:Json(name = "mediaInfo") val mediaInfo: MediaInfo? = null,
    @param:Json(name = "credits") val credits: Credits? = null,
    @param:Json(name = "relatedVideos") val relatedVideos: List<RelatedVideo>? = null,
    @param:Json(name = "externalIds") val externalIds: ExternalIds? = null
) {
    val displayTitle: String
        get() = title ?: name ?: "Unknown Media"

    val releaseYear: String
        get() {
            val dateStr = releaseDate ?: firstAirDate
            return if (!dateStr.isNullOrBlank() && dateStr.length >= 4) {
                dateStr.substring(0, 4)
            } else {
                "N/A"
            }
        }

    val formattedRuntime: String
        get() {
            val rt = runtime ?: return ""
            val hours = rt / 60
            val mins = rt % 60
            return when {
                hours > 0 && mins > 0 -> "${hours}h ${mins}m"
                hours > 0 -> "${hours}h"
                else -> "${mins}m"
            }
        }

    val trailerUrl: String?
        get() {
            val videos = relatedVideos.orEmpty()
            val pick = videos.firstOrNull {
                it.type.equals("Trailer", ignoreCase = true) && it.site.equals("YouTube", ignoreCase = true)
            } ?: videos.firstOrNull {
                it.site.equals("YouTube", ignoreCase = true) && (!it.url.isNullOrBlank() || !it.key.isNullOrBlank())
            } ?: return null
            return pick.url?.takeIf { it.isNotBlank() }
                ?: pick.key?.takeIf { it.isNotBlank() }?.let { "https://www.youtube.com/watch?v=$it" }
        }

    val imdbUrl: String?
        get() = externalIds?.imdbId?.takeIf { it.isNotBlank() }?.let { "https://www.imdb.com/title/$it" }

    fun tmdbUrl(mediaType: String): String? =
        id?.takeIf { it > 0 }?.let { "https://www.themoviedb.org/${if (mediaType == "tv") "tv" else "movie"}/$it" }

    fun getFullPosterUrl(serverBaseUrl: String? = null): String? {
        val path = posterPath ?: return null
        return when {
            path.startsWith("http://") || path.startsWith("https://") -> path
            path.startsWith("/") && serverBaseUrl != null -> {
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

    fun getFullBackdropUrl(serverBaseUrl: String? = null): String? {
        val path = backdropPath ?: return null
        return when {
            path.startsWith("http://") || path.startsWith("https://") -> path
            path.startsWith("/") && serverBaseUrl != null -> {
                if (path.length > 1 && (path.endsWith(".jpg") || path.endsWith(".png"))) {
                    "https://image.tmdb.org/t/p/w1280$path"
                } else {
                    val cleanBase = serverBaseUrl.trimEnd('/')
                    "$cleanBase$path"
                }
            }
            path.startsWith("/") -> "https://image.tmdb.org/t/p/w1280$path"
            else -> path
        }
    }
}
