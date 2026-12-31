package com.limadd.seerr.data.repository

import com.limadd.seerr.data.model.Cast
import com.limadd.seerr.data.model.Credits
import com.limadd.seerr.data.model.Genre
import com.limadd.seerr.data.model.MediaDetails
import com.limadd.seerr.data.model.MediaInfo
import com.limadd.seerr.data.model.MediaRequest
import com.limadd.seerr.data.model.MediaResult
import com.limadd.seerr.data.model.MediaStatus
import com.limadd.seerr.data.model.RequestProgress
import com.limadd.seerr.data.model.RequestStatus
import com.limadd.seerr.data.model.Season
import com.limadd.seerr.data.model.SeasonStatus
import com.limadd.seerr.data.model.User
import com.limadd.seerr.data.remote.ombi.OmbiGenre
import com.limadd.seerr.data.remote.ombi.OmbiMovie
import com.limadd.seerr.data.remote.ombi.OmbiMovieRequest
import com.limadd.seerr.data.remote.ombi.OmbiNewEpisode
import com.limadd.seerr.data.remote.ombi.OmbiNewSeason
import com.limadd.seerr.data.remote.ombi.OmbiNewShowRequest
import com.limadd.seerr.data.remote.ombi.OmbiSearchResult
import com.limadd.seerr.data.remote.ombi.OmbiSeason
import com.limadd.seerr.data.remote.ombi.OmbiShow
import com.limadd.seerr.data.remote.ombi.OmbiShowRequest
import com.limadd.seerr.data.remote.ombi.OmbiUser

// Translates Ombi's answers into the app's models, which follow Seerr's API.

/**
 * Ombi numbers movie and show requests separately and keeps a movie's 4K request in the same
 * record. The app needs one id per request, so the kind goes into the last two bits.
 */
data class OmbiRequestId(val id: Int, val kind: Kind) {

    enum class Kind { MOVIE, SHOW, MOVIE_4K }

    val appId: Int
        get() = (id shl 2) or kind.ordinal

    companion object {
        fun fromAppId(appId: Int): OmbiRequestId? =
            Kind.entries.getOrNull(appId and 3)?.let { OmbiRequestId(appId shr 2, it) }
    }
}

/** Null when nothing was requested, which makes the title requestable. */
private fun mediaStatus(
    requested: Boolean,
    approved: Boolean?,
    available: Boolean?,
    denied: Boolean?
): Int? = when {
    available == true -> MediaStatus.AVAILABLE
    !requested -> null
    denied == true -> MediaStatus.DECLINED
    approved == true -> MediaStatus.PROCESSING
    else -> MediaStatus.PENDING
}

private fun OmbiMovie.mediaInfo() = MediaInfo(
    tmdbId = id,
    mediaType = "movie",
    status = mediaStatus(requested == true, approved, available, denied),
    status4k = mediaStatus(
        requested = has4kRequest == true || requestedDate4k.isRealDate(),
        approved = approved4k,
        available = available4k,
        denied = denied4k
    )
)

fun OmbiMovie.toMediaResult() = MediaResult(
    id = id,
    mediaType = "movie",
    title = title,
    originalTitle = originalTitle,
    overview = overview,
    posterPath = posterPath,
    backdropPath = backdropPath,
    releaseDate = releaseDate.toDay(),
    voteAverage = voteAverage,
    voteCount = voteCount,
    mediaInfo = mediaInfo()
)

fun OmbiMovie.toMediaDetails() = MediaDetails(
    id = id,
    title = title,
    originalTitle = originalTitle,
    overview = overview,
    posterPath = posterPath,
    backdropPath = backdropPath,
    releaseDate = releaseDate.toDay(),
    runtime = runtime?.takeIf { it > 0 },
    voteAverage = voteAverage,
    voteCount = voteCount,
    genres = genres.toGenres(),
    tagline = tagline,
    status = status,
    mediaInfo = mediaInfo(),
    credits = Credits(
        cast = credits?.cast.orEmpty().map {
            Cast(id = it.id, name = it.name, character = it.character, profilePath = it.profilePath)
        }
    )
)

private fun OmbiShow.mediaInfo() = MediaInfo(
    tmdbId = id,
    mediaType = "tv",
    status = if (partlyAvailable == true && available != true) {
        MediaStatus.PARTIALLY_AVAILABLE
    } else {
        mediaStatus(requested == true, approved, available, denied)
    },
    seasons = seasons.orEmpty().map { SeasonStatus(seasonNumber = it.seasonNumber, status = it.mediaStatus()) }
)

/** A season stays requestable until every episode is in the library or requested. */
private fun OmbiSeason.mediaStatus(): Int? {
    val episodes = episodes.orEmpty()
    val requested = episodes.filter { it.available != true }
    return when {
        episodes.isEmpty() -> null
        requested.isEmpty() -> MediaStatus.AVAILABLE
        requested.any { it.requested != true } -> null
        requested.any { it.approved == true } -> MediaStatus.PROCESSING
        requested.all { it.denied == true } -> MediaStatus.DECLINED
        else -> MediaStatus.PENDING
    }
}

fun OmbiShow.toMediaResult() = MediaResult(
    id = id,
    mediaType = "tv",
    name = title,
    overview = overview,
    posterPath = posterPath ?: images?.original ?: images?.medium,
    backdropPath = backdropPath ?: banner,
    firstAirDate = firstAired.toDay(),
    voteAverage = rating.toRating(),
    mediaInfo = mediaInfo()
)

fun OmbiShow.toMediaDetails() = MediaDetails(
    id = id,
    name = title,
    overview = overview,
    posterPath = posterPath ?: images?.original ?: images?.medium,
    backdropPath = backdropPath ?: banner,
    firstAirDate = firstAired.toDay(),
    runtime = runtime?.toIntOrNull()?.takeIf { it > 0 },
    voteAverage = rating.toRating(),
    genres = genres.toGenres(),
    tagline = tagline,
    status = status,
    seasons = seasons.orEmpty().map {
        Season(
            seasonNumber = it.seasonNumber,
            name = "Season ${it.seasonNumber}",
            episodeCount = it.episodes.orEmpty().size,
            overview = it.overview
        )
    },
    numberOfSeasons = seasons.orEmpty().count { (it.seasonNumber ?: 0) > 0 },
    numberOfEpisodes = seasons.orEmpty().filter { (it.seasonNumber ?: 0) > 0 }.sumOf { it.episodes.orEmpty().size },
    mediaInfo = mediaInfo(),
    credits = Credits(
        cast = cast.orEmpty().map {
            Cast(id = it.id, name = it.person, character = it.character, profilePath = it.image)
        }
    )
)

private fun List<OmbiGenre>?.toGenres() = orEmpty().map { Genre(id = it.id, name = it.name) }

private val TITLE_WITH_YEAR = Regex("""(.+) \((\d{4})\)""")

/** Search results come without a status. Null for anything but movies and shows. */
fun OmbiSearchResult.toMediaResult(): MediaResult? {
    val tmdbId = id?.toIntOrNull() ?: return null
    val (name, year) = title?.let { TITLE_WITH_YEAR.matchEntire(it) }?.destructured ?: return withTitle(tmdbId, title, null)
    return withTitle(tmdbId, name, year)
}

private fun OmbiSearchResult.withTitle(tmdbId: Int, title: String?, year: String?): MediaResult? = when (mediaType) {
    "movie" -> MediaResult(
        id = tmdbId, mediaType = "movie", title = title, overview = overview, posterPath = poster, releaseDate = year
    )
    "tv" -> MediaResult(
        id = tmdbId, mediaType = "tv", name = title, overview = overview, posterPath = poster, firstAirDate = year
    )
    else -> null
}

private fun requestStatus(approved: Boolean?, available: Boolean?, denied: Boolean?): RequestStatus = when {
    available == true -> RequestStatus.COMPLETED
    denied == true -> RequestStatus.DECLINED
    approved == true -> RequestStatus.APPROVED
    else -> RequestStatus.PENDING
}

/** One app request for the normal version and one for 4K, as far as they were requested. */
fun OmbiMovieRequest.toMediaRequests(): List<MediaRequest> {
    val media = MediaInfo(
        tmdbId = tmdbId,
        mediaType = "movie",
        title = title,
        overview = overview,
        posterPath = posterPath,
        backdropPath = background,
        releaseDate = releaseDate.toDay(),
        status = mediaStatus(requestedDate.isRealDate(), approved, available, denied),
        status4k = mediaStatus(requestedDate4k.isRealDate(), approved4k, available4k, denied4k)
    )
    val user = requester(requestedUserId, requestedUser, requestedByAlias)
    return listOfNotNull(
        MediaRequest(
            id = OmbiRequestId(id, OmbiRequestId.Kind.MOVIE).appId,
            status = requestStatus(approved, available, denied).code,
            type = "movie",
            createdAt = requestedDate.toTimestamp(),
            requestedBy = user,
            media = media
        ).takeIf { requestedDate.isRealDate() },
        MediaRequest(
            id = OmbiRequestId(id, OmbiRequestId.Kind.MOVIE_4K).appId,
            status = requestStatus(approved4k, available4k, denied4k).code,
            type = "movie",
            createdAt = requestedDate4k.toTimestamp(),
            requestedBy = user,
            media = media,
            is4k = true
        ).takeIf { requestedDate4k.isRealDate() }
    )
}

fun OmbiShowRequest.toMediaRequest() = MediaRequest(
    id = OmbiRequestId(id, OmbiRequestId.Kind.SHOW).appId,
    status = requestStatus(approved, available, denied).code,
    type = "tv",
    createdAt = requestedDate.toTimestamp(),
    requestedBy = requester(requestedUserId, requestedUser, requestedByAlias),
    media = MediaInfo(
        tmdbId = show?.tmdbId,
        mediaType = "tv",
        name = show?.title ?: title,
        overview = show?.overview,
        posterPath = show?.posterPath,
        backdropPath = show?.background,
        firstAirDate = show?.releaseDate.toDay(),
        status = mediaStatus(requested = true, approved, available, denied)
    ),
    seasons = seasons.orEmpty().map { SeasonStatus(seasonNumber = it.seasonNumber) }
)

fun MediaRequest.matches(filter: String?): Boolean = when (filter) {
    "pending" -> progress == RequestProgress.PENDING
    "processing" -> progress == RequestProgress.APPROVED
    "available" -> progress == RequestProgress.AVAILABLE
    "declined" -> progress == RequestProgress.DECLINED
    else -> true
}

/** Ombi may leave out who made a request, but not their id. */
private fun requester(userId: String?, user: OmbiUser?, alias: String?): User? {
    val id = userId ?: user?.id ?: return null
    return User(id = id.toAppUserId(), username = alias.ifNullOrBlank { user?.name } ?: "Someone else")
}

private val OmbiUser.name: String?
    get() = alias.ifNullOrBlank { userName }

private inline fun String?.ifNullOrBlank(other: () -> String?): String? = if (isNullOrBlank()) other() else this

/** Ombi's user ids are texts. The hash of a text is the same on every device and app version. */
private fun String.toAppUserId(): Int = hashCode()

private val OmbiUser.roles: Set<String>
    get() = claims.orEmpty().filter { it.enabled == true }.mapNotNull { it.value }.toSet()

/** Whether this user's requests skip the approval. */
fun OmbiUser.isAutoApproved(kind: OmbiRequestId.Kind): Boolean = "Admin" in roles || when (kind) {
    OmbiRequestId.Kind.MOVIE -> "AutoApproveMovie"
    OmbiRequestId.Kind.SHOW -> "AutoApproveTv"
    OmbiRequestId.Kind.MOVIE_4K -> "AutoApprove4KMovie"
} in roles

fun OmbiUser.toUser(): User {
    val roles = roles
    var permissions = 0
    if ("Admin" in roles) permissions = permissions or User.ADMIN
    if ("PowerUser" in roles) permissions = permissions or User.MANAGE_REQUESTS
    if ("RequestMovie" in roles || "AutoApproveMovie" in roles) permissions = permissions or User.REQUEST_MOVIE
    if ("RequestTv" in roles || "AutoApproveTv" in roles) permissions = permissions or User.REQUEST_TV
    if ("Request4KMovie" in roles || "AutoApprove4KMovie" in roles) permissions = permissions or User.REQUEST_4K_MOVIE
    return User(id = id.orEmpty().toAppUserId(), username = name, permissions = permissions)
}

/**
 * The request for [seasons], or for everything when null. Ombi wants every episode spelled out, and
 * refuses a request in which it finds nothing new.
 */
fun OmbiShow.toNewRequest(tmdbId: Int, seasons: List<Int>?): OmbiNewShowRequest = OmbiNewShowRequest(
    tmdbId = tmdbId,
    requestAll = seasons == null,
    seasons = this.seasons.orEmpty()
        .filter { seasons != null && it.seasonNumber in seasons }
        .map { season ->
            OmbiNewSeason(
                seasonNumber = season.seasonNumber ?: 0,
                episodes = season.episodes.orEmpty()
                    .filter { it.requested != true && it.available != true }
                    .mapNotNull { it.episodeNumber }
                    .map { OmbiNewEpisode(it) }
            )
        }
)

private fun String?.isRealDate(): Boolean = !isNullOrBlank() && !startsWith("0001")

private fun String?.toDay(): String? = this?.takeIf { it.isRealDate() }?.take(10)

/** Seerr's format, which also sorts correctly as text. Ombi has up to 7 decimals and may lack the Z. */
private fun String?.toTimestamp(): String? {
    if (this == null || !isRealDate() || length < 19) return null
    val decimals = if (getOrNull(19) == '.') drop(20).takeWhile { it.isDigit() } else ""
    return "${take(19)}.${decimals.take(3).padEnd(3, '0')}Z"
}

/** Depending on the server's language, the decimal sign is a comma. */
private fun String?.toRating(): Double? = this?.replace(',', '.')?.toDoubleOrNull()
