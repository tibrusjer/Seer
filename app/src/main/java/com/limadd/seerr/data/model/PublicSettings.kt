package com.limadd.seerr.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

/** Server settings that decide what the app can offer. */
@JsonClass(generateAdapter = true)
data class PublicSettings(
    @param:Json(name = "movie4kEnabled") val movie4kEnabled: Boolean = false,
    @param:Json(name = "series4kEnabled") val series4kEnabled: Boolean = false,
    /** When off, shows can only be requested as a whole. */
    @param:Json(name = "partialRequestsEnabled") val partialRequestsEnabled: Boolean = true,
    @param:Json(name = "enableSpecialEpisodes") val enableSpecialEpisodes: Boolean = false,
    @param:Json(name = "vapidPublic") val vapidPublic: String? = null,
    /** Whether Web Push is turned on in Seerr's notification settings. */
    @param:Json(name = "enablePushRegistration") val webPushEnabled: Boolean = false
)
