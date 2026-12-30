package com.limadd.seerr.notification

import android.util.Log
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.limadd.seerr.data.local.UserPreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class SeerrFirebaseMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        try {
            super.onNewToken(token)
            val userPreferencesRepository = UserPreferencesRepository(applicationContext)
            CoroutineScope(Dispatchers.IO).launch {
                userPreferencesRepository.saveFcmToken(token)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to process FCM onNewToken: ${e.message}")
        } catch (t: Throwable) {
            Log.w(TAG, "Google Play Services / FCM service unavailable: ${t.message}")
        }
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        try {
            super.onMessageReceived(remoteMessage)

            val payloadMap: Map<String, String> = remoteMessage.data
            val notificationPayload = remoteMessage.notification

            val requestIdStr: String? = payloadMap["request_id"] ?: payloadMap["requestId"] ?: payloadMap["id"]
            val requestId: Int = requestIdStr?.toIntOrNull() ?: 1

            val title: String = payloadMap["title"]
                ?: payloadMap["subject"]
                ?: notificationPayload?.title
                ?: "New Media Request"

            val requestedBy: String = payloadMap["requested_by"]
                ?: payloadMap["requestedBy"]
                ?: payloadMap["user"]
                ?: "User"

            val mediaType: String = payloadMap["media_type"]
                ?: payloadMap["type"]
                ?: "Movie"

            val posterUrl: String? = payloadMap["image"] ?: payloadMap["poster"]

            NotificationHelper.showRequestNotification(
                context = applicationContext,
                requestId = requestId,
                mediaTitle = title,
                requestedBy = requestedBy,
                mediaType = mediaType,
                posterUrl = posterUrl
            )
        } catch (e: Exception) {
            Log.w(TAG, "Failed to handle FCM onMessageReceived: ${e.message}")
        } catch (t: Throwable) {
            Log.w(TAG, "Google Play Services / FCM service unavailable: ${t.message}")
        }
    }

    companion object {
        private const val TAG = "SeerrFCM"
    }
}
