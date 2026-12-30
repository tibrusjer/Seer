package com.limadd.seerr.notification

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.limadd.seerr.MainActivity
import com.limadd.seerr.R

object NotificationHelper {

    const val CHANNEL_ID = "seerr_media_requests"
    const val CHANNEL_NAME = "Media Requests"
    const val CHANNEL_DESC = "Notifications for new media requests, approvals, and declines"

    const val ACTION_APPROVE = "com.limadd.seerr.ACTION_APPROVE_REQUEST"
    const val ACTION_DECLINE = "com.limadd.seerr.ACTION_DECLINE_REQUEST"
    const val EXTRA_REQUEST_ID = "extra_request_id"

    fun createNotificationChannel(context: Context) {
        val channel = NotificationChannel(
            CHANNEL_ID,
            CHANNEL_NAME,
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = CHANNEL_DESC
            enableVibration(true)
        }
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(channel)
    }

    @SuppressLint("MissingPermission")
    fun showRequestNotification(
        context: Context,
        requestId: Int,
        mediaTitle: String,
        requestedBy: String,
        mediaType: String = "Movie",
        posterUrl: String? = null,
        showActions: Boolean = true
    ) {
        createNotificationChannel(context)

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_REQUEST_ID, requestId)
        }

        val contentPendingIntent = PendingIntent.getActivity(
            context,
            requestId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Approve Intent
        val approveIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = ACTION_APPROVE
            putExtra(EXTRA_REQUEST_ID, requestId)
        }
        val approvePendingIntent = PendingIntent.getBroadcast(
            context,
            requestId * 10 + 1,
            approveIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Decline Intent
        val declineIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = ACTION_DECLINE
            putExtra(EXTRA_REQUEST_ID, requestId)
        }
        val declinePendingIntent = PendingIntent.getBroadcast(
            context,
            requestId * 10 + 2,
            declineIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notificationTitle = "New Media Request:"
        val notificationText = "$mediaTitle (${mediaType.capitalize()}) from $requestedBy"

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(notificationTitle)
            .setContentText(notificationText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(notificationText))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .apply {
                if (showActions) {
                    addAction(R.drawable.ic_launcher_foreground, "Approve", approvePendingIntent)
                    addAction(R.drawable.ic_launcher_foreground, "Decline", declinePendingIntent)
                }
            }
            .build()

        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(requestId, notification)
    }

    fun cancelNotification(context: Context, requestId: Int) {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.cancel(requestId)
    }

    private fun String.capitalize(): String {
        return this.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
    }
}
