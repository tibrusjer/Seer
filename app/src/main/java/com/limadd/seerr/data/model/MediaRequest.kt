package com.limadd.seerr.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

@JsonClass(generateAdapter = true)
data class MediaRequest(
    @param:Json(name = "id") val id: Int,
    @param:Json(name = "status") val status: Int = 1,
    @param:Json(name = "type") val type: String = "movie",
    @param:Json(name = "createdAt") val createdAt: String? = null,
    @param:Json(name = "updatedAt") val updatedAt: String? = null,
    @param:Json(name = "requestedBy") val requestedBy: User? = null,
    @param:Json(name = "media") val media: MediaInfo? = null,
    @param:Json(name = "movie") val movie: MediaInfo? = null,
    @param:Json(name = "tv") val tv: MediaInfo? = null,
    @param:Json(name = "seasonCount") val seasonCount: Int? = null,
    @param:Json(name = "is4k") val is4k: Boolean? = false
) {
    val statusEnum: RequestStatus
        get() = RequestStatus.fromCode(status)

    val effectiveMedia: MediaInfo?
        get() = media ?: movie ?: tv

    val title: String
        get() = effectiveMedia?.displayTitle
            ?: if (type.lowercase() == "movie") "Movie Request #$id" else "TV Request #$id"

    val requestedByName: String
        get() = requestedBy?.displayName ?: "Unknown User"

    val formattedDate: String
        get() {
            val dateStr = createdAt ?: return "Recently"
            return try {
                val inputFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                val date = inputFormat.parse(dateStr) ?: return dateStr
                val outputFormat = SimpleDateFormat("MMM d", Locale.getDefault())
                outputFormat.format(date)
            } catch (e: Exception) {
                try {
                    val fallbackFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
                        timeZone = TimeZone.getTimeZone("UTC")
                    }
                    val date = fallbackFormat.parse(dateStr) ?: return dateStr
                    val outputFormat = SimpleDateFormat("MMM d", Locale.getDefault())
                    outputFormat.format(date)
                } catch (e2: Exception) {
                    "Recently"
                }
            }
        }

    fun getPosterUrl(baseUrl: String? = null): String? {
        return effectiveMedia?.getFullPosterUrl(baseUrl)
    }
}
