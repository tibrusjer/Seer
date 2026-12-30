package com.limadd.seerr.notification

import android.content.Context
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.limadd.seerr.data.local.UserPreferencesRepository
import com.limadd.seerr.data.model.PushPayload
import com.limadd.seerr.data.model.PushSubscription
import com.limadd.seerr.data.model.RequestProgress
import com.limadd.seerr.data.repository.SeerrRepositoryImpl
import com.limadd.seerr.data.repository.ServerRepository
import com.limadd.seerr.seerrApp
import com.squareup.moshi.Moshi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.unifiedpush.android.connector.FailedReason
import org.unifiedpush.android.connector.PushService
import org.unifiedpush.android.connector.UnifiedPush
import org.unifiedpush.android.connector.data.PushEndpoint
import org.unifiedpush.android.connector.data.PushMessage
import java.util.concurrent.TimeUnit

private const val TAG = "SeerrPush"

/**
 * Instant notifications through Seerr's own Web Push: Seerr sends encrypted messages to an address
 * this device gets from Google Play services, without a server or Firebase project of ours.
 */
object PushAlerts {

    /** Asks for a push address. The answer arrives in [SeerrPushService]. */
    fun enable(context: Context, vapidKey: String) {
        try {
            val distributors = UnifiedPush.getDistributors(context)
            val distributor = distributors.find { it == context.packageName } ?: distributors.firstOrNull() ?: return
            UnifiedPush.saveDistributor(context, distributor)
            UnifiedPush.register(context, vapid = vapidKey)
        } catch (e: Exception) {
            // The regular background check still works
            Log.w(TAG, "Push is unavailable: ${e.message}")
        }
    }

    /** Gives up the address. Seerr drops it when it can no longer deliver to it. */
    fun disable(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(PushRegistrationWorker.WORK_NAME)
        try {
            UnifiedPush.unregister(context)
        } catch (e: Exception) {
            Log.w(TAG, "Couldn't unregister from push: ${e.message}")
        }
    }
}

class SeerrPushService : PushService() {

    override fun onNewEndpoint(endpoint: PushEndpoint, instance: String) {
        val keys = endpoint.pubKeySet ?: return
        PushRegistrationWorker.enqueue(
            applicationContext,
            PushSubscription(endpoint = endpoint.url, p256dh = keys.pubKey, auth = keys.auth)
        )
    }

    override fun onMessage(message: PushMessage, instance: String) {
        // Seerr always encrypts, so anything else isn't from Seerr
        if (!message.decrypted) return
        val payload = try {
            payloadAdapter.fromJson(message.content.decodeToString())
        } catch (_: Exception) {
            null
        } ?: return

        val notification = payload.toNotification() ?: return
        NotificationHelper.showRequestNotification(
            context = applicationContext,
            requestId = notification.requestId,
            title = notification.title,
            text = notification.text,
            showActions = notification.needsDecision
        )
        SeerrRepositoryImpl.notifyRequestsChanged()

        // Keeps the background check from announcing it a second time
        val app = applicationContext.seerrApp()
        val preferences = app?.userPreferencesRepository ?: UserPreferencesRepository(applicationContext)
        val scope = app?.appScope ?: fallbackScope
        scope.launch {
            if (notification.progress == null) {
                preferences.addPushedRequestId(notification.requestId)
            } else {
                preferences.saveRequestProgress(notification.requestId, notification.progress)
            }
        }
    }

    override fun onRegistrationFailed(reason: FailedReason, instance: String) {
        Log.w(TAG, "Push registration failed: $reason")
        saveUnregistered()
    }

    override fun onUnregistered(instance: String) = saveUnregistered()

    private fun saveUnregistered() {
        val app = applicationContext.seerrApp()
        val preferences = app?.userPreferencesRepository ?: UserPreferencesRepository(applicationContext)
        val scope = app?.appScope ?: fallbackScope
        scope.launch { preferences.savePushRegistered(false) }
    }

    private companion object {
        val payloadAdapter = Moshi.Builder().build().adapter(PushPayload::class.java)
        val fallbackScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}

/** Tells Seerr where to send push messages, and keeps trying while the server is out of reach. */
class PushRegistrationWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext.seerrApp()
        val preferences = app?.userPreferencesRepository ?: UserPreferencesRepository(applicationContext)
        if (!preferences.getServerConfigOnce().isValid) return Result.success()

        val subscription = PushSubscription(
            endpoint = inputData.getString(KEY_ENDPOINT) ?: return Result.failure(),
            p256dh = inputData.getString(KEY_P256DH) ?: return Result.failure(),
            auth = inputData.getString(KEY_AUTH) ?: return Result.failure()
        )
        val repository = app?.serverRepository ?: ServerRepository(preferences)
        return repository.registerPushSubscription(subscription).fold(
            onSuccess = {
                preferences.savePushRegistered(true)
                Result.success()
            },
            onFailure = { error ->
                Log.w(TAG, "Couldn't register for push on the server: ${error.message}")
                if (runAttemptCount < MAX_ATTEMPTS) Result.retry() else Result.failure()
            }
        )
    }

    companion object {
        const val WORK_NAME = "push_registration"
        private const val KEY_ENDPOINT = "endpoint"
        private const val KEY_P256DH = "p256dh"
        private const val KEY_AUTH = "auth"
        private const val MAX_ATTEMPTS = 10

        fun enqueue(context: Context, subscription: PushSubscription) {
            val work = OneTimeWorkRequestBuilder<PushRegistrationWorker>()
                .setInputData(
                    workDataOf(
                        KEY_ENDPOINT to subscription.endpoint,
                        KEY_P256DH to subscription.p256dh,
                        KEY_AUTH to subscription.auth
                    )
                )
                .setConstraints(
                    Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
                )
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
                .build()
            WorkManager.getInstance(context)
                .enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.REPLACE, work)
        }
    }
}

data class PushNotification(
    val requestId: Int,
    val title: String,
    val text: String,
    /** What happened to the user's own request, or null when it is about someone else's. */
    val progress: RequestProgress?,
    val needsDecision: Boolean = false
)

/** Null for messages that aren't about a request, like reported issues. */
fun PushPayload.toNotification(): PushNotification? {
    val id = requestId ?: return null
    val media = subject ?: "Request #$id"
    return when (notificationType) {
        "MEDIA_PENDING", "MEDIA_AUTO_REQUESTED" -> PushNotification(
            requestId = id,
            title = "New request: $media",
            text = message ?: "Waiting for approval",
            progress = null,
            needsDecision = notificationType == "MEDIA_PENDING"
        )
        "MEDIA_AUTO_APPROVED" -> PushNotification(
            requestId = id,
            title = "New request: $media",
            text = message ?: "Approved automatically",
            progress = null
        )
        "MEDIA_APPROVED" ->
            PushNotification(id, media, message ?: "Your request was approved", RequestProgress.APPROVED)
        "MEDIA_DECLINED" ->
            PushNotification(id, media, message ?: "Your request was declined", RequestProgress.DECLINED)
        "MEDIA_AVAILABLE" ->
            PushNotification(id, media, message ?: "Your request is now available", RequestProgress.AVAILABLE)
        "MEDIA_FAILED" ->
            PushNotification(id, media, message ?: "The request couldn't be sent for download", progress = null)
        else -> null
    }
}
