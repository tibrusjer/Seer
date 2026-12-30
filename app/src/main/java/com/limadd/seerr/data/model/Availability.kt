package com.limadd.seerr.data.model

/** What the user can expect of a title or season. Only [REQUESTABLE] can be requested. */
enum class Availability(val label: String) {
    REQUESTABLE("Not requested"),
    PENDING("Pending approval"),
    PROCESSING("Processing"),
    PARTIALLY_AVAILABLE("Partially available"),
    AVAILABLE("Available"),
    BLOCKLISTED("Blocklisted"),
    DECLINED("Declined")
}

/** Seerr's codes for the status of a title or season. */
object MediaStatus {
    const val PENDING = 2
    const val PROCESSING = 3
    const val PARTIALLY_AVAILABLE = 4
    const val AVAILABLE = 5
    const val BLOCKLISTED = 6

    /** Not from Seerr. In Ombi, a declined title can't be requested again. */
    const val DECLINED = 100
}

/** Seerr's media status. Unknown (1) and deleted (7) titles can be requested, so they are null. */
private fun availabilityOf(mediaStatus: Int?): Availability? = when (mediaStatus) {
    MediaStatus.PENDING -> Availability.PENDING
    MediaStatus.PROCESSING -> Availability.PROCESSING
    MediaStatus.PARTIALLY_AVAILABLE -> Availability.PARTIALLY_AVAILABLE
    MediaStatus.AVAILABLE -> Availability.AVAILABLE
    MediaStatus.BLOCKLISTED -> Availability.BLOCKLISTED
    MediaStatus.DECLINED -> Availability.DECLINED
    else -> null
}

/** Declined and completed requests don't stop anyone from requesting again. */
private fun MediaInfo.activeRequests(is4k: Boolean): List<MediaRequest> = requests.orEmpty().filter {
    (it.is4k == true) == is4k &&
        it.statusEnum != RequestStatus.DECLINED &&
        it.statusEnum != RequestStatus.COMPLETED
}

private fun List<MediaRequest>.availability(): Availability = when {
    isEmpty() -> Availability.REQUESTABLE
    any { it.statusEnum == RequestStatus.PENDING } -> Availability.PENDING
    else -> Availability.PROCESSING
}

fun MediaInfo?.movieAvailability(is4k: Boolean): Availability {
    if (this == null) return Availability.REQUESTABLE
    return availabilityOf(if (is4k) status4k else status) ?: activeRequests(is4k).availability()
}

fun MediaInfo?.seasonAvailability(seasonNumber: Int, is4k: Boolean): Availability {
    if (this == null) return Availability.REQUESTABLE
    if (availabilityOf(status) == Availability.BLOCKLISTED) return Availability.BLOCKLISTED
    val season = seasons.orEmpty().find { it.seasonNumber == seasonNumber }
    return availabilityOf(if (is4k) season?.status4k else season?.status)
        ?: activeRequests(is4k)
            .filter { request -> request.seasons.orEmpty().any { it.seasonNumber == seasonNumber } }
            .availability()
}

/** Sums up the seasons of a show: requestable as long as one season is. */
fun List<Availability>.combined(): Availability = when {
    any { it == Availability.REQUESTABLE } -> Availability.REQUESTABLE
    any { it == Availability.BLOCKLISTED } -> Availability.BLOCKLISTED
    all { it == Availability.AVAILABLE } -> Availability.AVAILABLE
    any { it == Availability.PENDING } -> Availability.PENDING
    any { it == Availability.PROCESSING } -> Availability.PROCESSING
    any { it == Availability.DECLINED } -> Availability.DECLINED
    else -> Availability.PARTIALLY_AVAILABLE
}
