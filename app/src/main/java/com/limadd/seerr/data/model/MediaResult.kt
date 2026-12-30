package com.limadd.seerr.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class MediaResult(
    @param:Json(name = "id") val id: Int? = null,
    @param:Json(name = "mediaType") val mediaType: String? = null,
    @param:Json(name = "title") val title: String? = null,
    @param:Json(name = "name") val name: String? = null,
    @param:Json(name = "originalTitle") val originalTitle: String? = null,
    @param:Json(name = "overview") val overview: String? = null,
    @param:Json(name = "posterPath") val posterPath: String? = null,
    @param:Json(name = "backdropPath") val backdropPath: String? = null,
    @param:Json(name = "releaseDate") val releaseDate: String? = null,
    @param:Json(name = "firstAirDate") val firstAirDate: String? = null,
    @param:Json(name = "voteAverage") val voteAverage: Double? = null,
    @param:Json(name = "voteCount") val voteCount: Int? = null,
    @param:Json(name = "popularity") val popularity: Double? = null,
    @param:Json(name = "mediaInfo") val mediaInfo: MediaInfo? = null
) {
    val displayTitle: String
        get() = title ?: name ?: "Unknown Media"

    val effectiveMediaType: String
        get() = mediaType ?: if (title != null) "movie" else "tv"

    val releaseYear: String?
        get() = (releaseDate ?: firstAirDate)?.take(4)?.takeIf { it.isNotBlank() }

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
