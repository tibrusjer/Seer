package com.limadd.seerr.notification

import android.content.Context
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

object WebhookNotificationHandler {

    private val moshi by lazy {
        Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
    }

    fun handleWebhookPayload(context: Context, jsonPayload: String): Boolean {
        return try {
            val adapter = moshi.adapter(Map::class.java)
            @Suppress("UNCHECKED_CAST")
            val rawMap = adapter.fromJson(jsonPayload) as? Map<String, Any?> ?: return false

            val event = rawMap["event"] as? String ?: ""
            val subject = rawMap["subject"] as? String ?: "New Media Request"
            val message = rawMap["message"] as? String ?: ""
            val image = rawMap["image"] as? String

            @Suppress("UNCHECKED_CAST")
            val requestMap = rawMap["request"] as? Map<String, Any?>
            @Suppress("UNCHECKED_CAST")
            val mediaMap = rawMap["media"] as? Map<String, Any?>

            val requestIdDouble = (requestMap?.get("request_id") ?: rawMap["request_id"] ?: rawMap["requestId"]) as? Number
            val requestId = requestIdDouble?.toInt() ?: 1

            val requestedBy = (requestMap?.get("requestedBy_username")
                ?: rawMap["requested_by"]
                ?: rawMap["requestedBy"]
                ?: "User") as String

            val mediaType = (mediaMap?.get("media_type")
                ?: rawMap["media_type"]
                ?: rawMap["type"]
                ?: "Movie") as String

            NotificationHelper.showRequestNotification(
                context = context,
                requestId = requestId,
                mediaTitle = subject,
                requestedBy = requestedBy,
                mediaType = mediaType,
                posterUrl = image
            )
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }
}
