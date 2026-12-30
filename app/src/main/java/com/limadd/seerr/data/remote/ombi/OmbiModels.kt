package com.limadd.seerr.data.remote.ombi

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class OmbiLogin(
    @param:Json(name = "username") val username: String,
    @param:Json(name = "password") val password: String,
    @param:Json(name = "rememberMe") val rememberMe: Boolean = true
)

@JsonClass(generateAdapter = true)
data class OmbiPlexLogin(
    @param:Json(name = "plexToken") val plexToken: String
)

@JsonClass(generateAdapter = true)
data class OmbiToken(
    @param:Json(name = "access_token") val accessToken: String? = null
)

@JsonClass(generateAdapter = true)
data class OmbiUser(
    @param:Json(name = "id") val id: String? = null,
    @param:Json(name = "userName") val userName: String? = null,
    @param:Json(name = "alias") val alias: String? = null,
    /** Every role that exists, with whether this user has it. */
    @param:Json(name = "claims") val claims: List<OmbiClaim>? = null
)

@JsonClass(generateAdapter = true)
data class OmbiClaim(
    @param:Json(name = "value") val value: String? = null,
    @param:Json(name = "enabled") val enabled: Boolean? = null
)

@JsonClass(generateAdapter = true)
data class OmbiFeature(
    @param:Json(name = "name") val name: String? = null,
    @param:Json(name = "enabled") val enabled: Boolean? = null
)

/**
 * A movie from a list or with all its details. A movie that was only requested in 4K has
 * [approved] set, but not [requested].
 */
@JsonClass(generateAdapter = true)
data class OmbiMovie(
    @param:Json(name = "id") val id: Int? = null,
    @param:Json(name = "title") val title: String? = null,
    @param:Json(name = "originalTitle") val originalTitle: String? = null,
    @param:Json(name = "overview") val overview: String? = null,
    @param:Json(name = "posterPath") val posterPath: String? = null,
    @param:Json(name = "backdropPath") val backdropPath: String? = null,
    @param:Json(name = "releaseDate") val releaseDate: String? = null,
    @param:Json(name = "runtime") val runtime: Int? = null,
    @param:Json(name = "tagline") val tagline: String? = null,
    @param:Json(name = "status") val status: String? = null,
    @param:Json(name = "voteAverage") val voteAverage: Double? = null,
    @param:Json(name = "voteCount") val voteCount: Int? = null,
    @param:Json(name = "genres") val genres: List<OmbiGenre>? = null,
    @param:Json(name = "credits") val credits: OmbiCredits? = null,
    @param:Json(name = "requested") val requested: Boolean? = null,
    @param:Json(name = "approved") val approved: Boolean? = null,
    @param:Json(name = "available") val available: Boolean? = null,
    @param:Json(name = "denied") val denied: Boolean? = null,
    @param:Json(name = "requestedDate4k") val requestedDate4k: String? = null,
    @param:Json(name = "has4KRequest") val has4kRequest: Boolean? = null,
    @param:Json(name = "approved4K") val approved4k: Boolean? = null,
    @param:Json(name = "available4K") val available4k: Boolean? = null,
    @param:Json(name = "denied4K") val denied4k: Boolean? = null
)

@JsonClass(generateAdapter = true)
data class OmbiGenre(
    @param:Json(name = "id") val id: Int? = null,
    @param:Json(name = "name") val name: String? = null
)

@JsonClass(generateAdapter = true)
data class OmbiCredits(
    @param:Json(name = "cast") val cast: List<OmbiMovieCast>? = null
)

@JsonClass(generateAdapter = true)
data class OmbiMovieCast(
    @param:Json(name = "id") val id: Int? = null,
    @param:Json(name = "name") val name: String? = null,
    @param:Json(name = "character") val character: String? = null,
    @param:Json(name = "profile_path") val profilePath: String? = null
)

/** A show from a list or with all its details. Lists leave out the seasons and most dates. */
@JsonClass(generateAdapter = true)
data class OmbiShow(
    @param:Json(name = "id") val id: Int? = null,
    @param:Json(name = "title") val title: String? = null,
    @param:Json(name = "overview") val overview: String? = null,
    @param:Json(name = "firstAired") val firstAired: String? = null,
    @param:Json(name = "status") val status: String? = null,
    @param:Json(name = "tagline") val tagline: String? = null,
    @param:Json(name = "runtime") val runtime: String? = null,
    @param:Json(name = "rating") val rating: String? = null,
    @param:Json(name = "posterPath") val posterPath: String? = null,
    @param:Json(name = "backdropPath") val backdropPath: String? = null,
    @param:Json(name = "banner") val banner: String? = null,
    @param:Json(name = "images") val images: OmbiImages? = null,
    @param:Json(name = "genres") val genres: List<OmbiGenre>? = null,
    @param:Json(name = "cast") val cast: List<OmbiShowCast>? = null,
    @param:Json(name = "seasonRequests") val seasons: List<OmbiSeason>? = null,
    @param:Json(name = "requested") val requested: Boolean? = null,
    @param:Json(name = "approved") val approved: Boolean? = null,
    @param:Json(name = "available") val available: Boolean? = null,
    @param:Json(name = "denied") val denied: Boolean? = null,
    @param:Json(name = "partlyAvailable") val partlyAvailable: Boolean? = null
)

@JsonClass(generateAdapter = true)
data class OmbiImages(
    @param:Json(name = "original") val original: String? = null,
    @param:Json(name = "medium") val medium: String? = null
)

@JsonClass(generateAdapter = true)
data class OmbiShowCast(
    @param:Json(name = "id") val id: Int? = null,
    @param:Json(name = "person") val person: String? = null,
    @param:Json(name = "character") val character: String? = null,
    @param:Json(name = "image") val image: String? = null
)

@JsonClass(generateAdapter = true)
data class OmbiSeason(
    @param:Json(name = "seasonNumber") val seasonNumber: Int? = null,
    @param:Json(name = "overview") val overview: String? = null,
    @param:Json(name = "episodes") val episodes: List<OmbiEpisode>? = null
)

@JsonClass(generateAdapter = true)
data class OmbiEpisode(
    @param:Json(name = "episodeNumber") val episodeNumber: Int? = null,
    @param:Json(name = "requested") val requested: Boolean? = null,
    @param:Json(name = "approved") val approved: Boolean? = null,
    @param:Json(name = "available") val available: Boolean? = null,
    @param:Json(name = "denied") val denied: Boolean? = null
)

@JsonClass(generateAdapter = true)
data class OmbiSearchFilter(
    @param:Json(name = "movies") val movies: Boolean = true,
    @param:Json(name = "tvShows") val tvShows: Boolean = true,
    @param:Json(name = "music") val music: Boolean = false,
    @param:Json(name = "people") val people: Boolean = false
)

@JsonClass(generateAdapter = true)
data class OmbiSearchResult(
    @param:Json(name = "id") val id: String? = null,
    @param:Json(name = "mediaType") val mediaType: String? = null,
    /** Movies have the year added, e.g. "Dune (2021)". */
    @param:Json(name = "title") val title: String? = null,
    @param:Json(name = "poster") val poster: String? = null,
    @param:Json(name = "overview") val overview: String? = null
)

@JsonClass(generateAdapter = true)
data class OmbiPage<T>(
    @param:Json(name = "collection") val collection: List<T>? = null,
    @param:Json(name = "total") val total: Int? = null
)

/** One movie can carry a normal request, a 4K request or both. The date of a missing one is in year 1. */
@JsonClass(generateAdapter = true)
data class OmbiMovieRequest(
    @param:Json(name = "id") val id: Int,
    @param:Json(name = "theMovieDbId") val tmdbId: Int? = null,
    @param:Json(name = "title") val title: String? = null,
    @param:Json(name = "overview") val overview: String? = null,
    @param:Json(name = "posterPath") val posterPath: String? = null,
    @param:Json(name = "background") val background: String? = null,
    @param:Json(name = "releaseDate") val releaseDate: String? = null,
    @param:Json(name = "requestedUserId") val requestedUserId: String? = null,
    @param:Json(name = "requestedUser") val requestedUser: OmbiUser? = null,
    @param:Json(name = "requestedByAlias") val requestedByAlias: String? = null,
    @param:Json(name = "requestedDate") val requestedDate: String? = null,
    @param:Json(name = "approved") val approved: Boolean? = null,
    @param:Json(name = "available") val available: Boolean? = null,
    @param:Json(name = "denied") val denied: Boolean? = null,
    @param:Json(name = "requestedDate4k") val requestedDate4k: String? = null,
    @param:Json(name = "approved4K") val approved4k: Boolean? = null,
    @param:Json(name = "available4K") val available4k: Boolean? = null,
    @param:Json(name = "denied4K") val denied4k: Boolean? = null
)

/** What one user requested of a show. [show] is shared by everyone who requested it. */
@JsonClass(generateAdapter = true)
data class OmbiShowRequest(
    @param:Json(name = "id") val id: Int,
    @param:Json(name = "parentRequestId") val showId: Int? = null,
    @param:Json(name = "parentRequest") val show: OmbiRequestedShow? = null,
    @param:Json(name = "title") val title: String? = null,
    @param:Json(name = "requestedUserId") val requestedUserId: String? = null,
    @param:Json(name = "requestedUser") val requestedUser: OmbiUser? = null,
    @param:Json(name = "requestedByAlias") val requestedByAlias: String? = null,
    @param:Json(name = "requestedDate") val requestedDate: String? = null,
    @param:Json(name = "approved") val approved: Boolean? = null,
    @param:Json(name = "available") val available: Boolean? = null,
    @param:Json(name = "denied") val denied: Boolean? = null,
    @param:Json(name = "seasonRequests") val seasons: List<OmbiSeason>? = null
)

@JsonClass(generateAdapter = true)
data class OmbiRequestedShow(
    /** Ombi's own id, not the one from TMDB. */
    @param:Json(name = "id") val id: Int? = null,
    @param:Json(name = "externalProviderId") val tmdbId: Int? = null,
    @param:Json(name = "title") val title: String? = null,
    @param:Json(name = "overview") val overview: String? = null,
    @param:Json(name = "posterPath") val posterPath: String? = null,
    @param:Json(name = "background") val background: String? = null,
    @param:Json(name = "releaseDate") val releaseDate: String? = null,
    @param:Json(name = "childRequests") val requests: List<OmbiShowRequest>? = null
)

@JsonClass(generateAdapter = true)
data class OmbiRequestCount(
    @param:Json(name = "pending") val pending: Int? = null,
    @param:Json(name = "approved") val approved: Int? = null,
    @param:Json(name = "available") val available: Int? = null,
    @param:Json(name = "denied") val denied: Int? = null
)

@JsonClass(generateAdapter = true)
data class OmbiNewMovieRequest(
    @param:Json(name = "theMovieDbId") val tmdbId: Int,
    @param:Json(name = "is4kRequest") val is4k: Boolean,
    @param:Json(name = "languageCode") val languageCode: String = "en"
)

@JsonClass(generateAdapter = true)
data class OmbiNewShowRequest(
    @param:Json(name = "theMovieDbId") val tmdbId: Int,
    @param:Json(name = "requestAll") val requestAll: Boolean,
    @param:Json(name = "seasons") val seasons: List<OmbiNewSeason>,
    @param:Json(name = "languageCode") val languageCode: String = "en"
)

@JsonClass(generateAdapter = true)
data class OmbiNewSeason(
    @param:Json(name = "seasonNumber") val seasonNumber: Int,
    @param:Json(name = "episodes") val episodes: List<OmbiNewEpisode>
)

@JsonClass(generateAdapter = true)
data class OmbiNewEpisode(
    @param:Json(name = "episodeNumber") val episodeNumber: Int
)

@JsonClass(generateAdapter = true)
data class OmbiDecision(
    @param:Json(name = "id") val id: Int,
    @param:Json(name = "is4K") val is4k: Boolean = false,
    /** Only read when a request is denied. */
    @param:Json(name = "reason") val reason: String = ""
)

/** Ombi answers 200 to everything it understood. Whether it worked is in here. */
@JsonClass(generateAdapter = true)
data class OmbiResult(
    @param:Json(name = "result") val result: Boolean? = null,
    @param:Json(name = "message") val message: String? = null,
    @param:Json(name = "isError") val isError: Boolean? = null,
    @param:Json(name = "errorMessage") val errorMessage: String? = null,
    @param:Json(name = "requestId") val requestId: Int? = null
)
