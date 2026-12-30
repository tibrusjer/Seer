package com.limadd.seerr.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

/**
 * Data model for Plex PIN API v2 response (https://plex.tv/api/v2/pins).
 */
@JsonClass(generateAdapter = true)
data class PlexPinResponse(
    val id: Long = 0,
    val code: String = "",
    val product: String? = null,
    val trusted: Boolean? = false,
    val qr: String? = null,
    val clientIdentifier: String? = null,
    @Json(name = "authToken") val authToken: String? = null,
    @Json(name = "auth_token") val authTokenSnake: String? = null,
    val expiresAt: String? = null
) {
    /**
     * Retrieves valid non-blank auth token regardless of JSON key notation.
     */
    val validAuthToken: String?
        get() = authToken?.takeIf { it.isNotBlank() }
            ?: authTokenSnake?.takeIf { it.isNotBlank() }

    /**
     * Page where the user enters the 4-character [code].
     */
    val verificationUrl: String
        get() = PLEX_LINK_URL

    companion object {
        const val PLEX_LINK_URL = "https://plex.tv/link"
    }
}
