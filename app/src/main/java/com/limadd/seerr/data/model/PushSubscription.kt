package com.limadd.seerr.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

/** Where and how Seerr should send encrypted push messages for the signed-in user. */
@JsonClass(generateAdapter = true)
data class PushSubscription(
    @param:Json(name = "endpoint") val endpoint: String,
    @param:Json(name = "p256dh") val p256dh: String,
    @param:Json(name = "auth") val auth: String,
    @param:Json(name = "userAgent") val userAgent: String = "Seerr for Android"
)

/** A push message from Seerr, in the format it sends to browsers. */
@JsonClass(generateAdapter = true)
data class PushPayload(
    @param:Json(name = "notificationType") val notificationType: String? = null,
    @param:Json(name = "subject") val subject: String? = null,
    @param:Json(name = "message") val message: String? = null,
    @param:Json(name = "requestId") val requestId: Int? = null
)
