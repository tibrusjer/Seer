package com.limadd.seerr.notification

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.limadd.seerr.data.local.UserPreferencesRepository
import com.limadd.seerr.data.model.MediaRequest
import com.limadd.seerr.data.model.RequestProgress
import com.limadd.seerr.data.model.User
import com.limadd.seerr.data.repository.SeerrRepositoryImpl
import com.limadd.seerr.data.repository.withMediaDetails
import java.util.concurrent.TimeUnit

/**
 * Checks the Seerr server for new requests and for progress on the user's own ones. Push messages
 * are faster, but they need Web Push to be turned on in Seerr and Google Play services on the device.
 */
class RequestCheckWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    private val preferences = UserPreferencesRepository(applicationContext)
    private val repository = SeerrRepositoryImpl(preferences)

    override suspend fun doWork(): Result {
        if (!preferences.getServerConfigOnce().isValid) return Result.success()

        // On failure (e.g. away from the home network) the next periodic run tries again.
        // Retrying with backoff could delay that run by hours.
        val user = repository.getCurrentUser().getOrElse { return Result.failure() }
        val requests = repository.getAllRequests(filter = "all").getOrElse { return Result.failure() }
        val ownRequests = repository.getAllRequests(take = 50, filter = "all", requestedBy = user.id)
            .getOrElse { return Result.failure() }

        notifyAboutNewRequests(requests, user)
        notifyAboutOwnRequests(ownRequests)
        return Result.success()
    }

    private suspend fun notifyAboutNewRequests(requests: List<MediaRequest>, user: User) {
        val lastSeenId = preferences.getLastSeenRequestIdOnce()
        val pushedIds = preferences.getPushedRequestIdsOnce()
        requests.unseenRequests(ownUserId = user.id, lastSeenId = lastSeenId)
            .filter { it.id !in pushedIds }
            .forEach { request ->
                NotificationHelper.showRequestNotification(
                    context = applicationContext,
                    requestId = request.id,
                    title = "New request: ${titleOf(request)}",
                    text = listOfNotNull(
                        "From ${request.requestedByName}",
                        request.seasonsText,
                        "4K".takeIf { request.is4k == true }
                    ).joinToString("  •  "),
                    showActions = request.progress == RequestProgress.PENDING && user.canManageRequests
                )
            }

        val newestId = maxOf(requests.maxOfOrNull { it.id } ?: 0, lastSeenId ?: 0)
        if (newestId != lastSeenId) preferences.saveLastSeenRequestId(newestId)
        val coveredIds = pushedIds.filter { it <= newestId }.toSet()
        if (coveredIds.isNotEmpty()) preferences.removePushedRequestIds(coveredIds)
    }

    private suspend fun notifyAboutOwnRequests(requests: List<MediaRequest>) {
        val known = preferences.getOwnRequestProgressOnce()
        requests.progressUpdates(known).forEach { request ->
            NotificationHelper.showRequestNotification(
                context = applicationContext,
                requestId = request.id,
                title = titleOf(request),
                text = when (request.progress) {
                    RequestProgress.APPROVED -> "Your request was approved"
                    RequestProgress.DECLINED -> "Your request was declined"
                    else -> "Your request is now available"
                },
                showActions = false
            )
        }
        val progress = requests.associate { it.id to it.progress.name }
        if (progress != known) preferences.saveOwnRequestProgress(progress)
    }

    private suspend fun titleOf(request: MediaRequest): String {
        val media = repository.withMediaDetails(request).effectiveMedia
        return media?.title ?: media?.name ?: "Request #${request.id}"
    }

    companion object {
        private const val WORK_NAME = "request_check"

        fun schedule(context: Context) {
            // 15 minutes is the shortest interval Android allows
            val work = PeriodicWorkRequestBuilder<RequestCheckWorker>(15, TimeUnit.MINUTES)
                .setConstraints(
                    Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
                )
                .build()
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, work)
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
        }
    }
}

/**
 * Requests newer than [lastSeenId] made by anyone except the signed-in user, oldest first.
 * Empty before the first check, so existing requests don't all trigger notifications.
 */
fun List<MediaRequest>.unseenRequests(ownUserId: Int, lastSeenId: Int?): List<MediaRequest> =
    if (lastSeenId == null) {
        emptyList()
    } else {
        filter { it.id > lastSeenId && it.requestedBy?.id != ownUserId }.sortedBy { it.id }
    }

/**
 * The user's own requests that were approved, declined or became available since the last check.
 * [known] has the progress seen back then, or is null before the first check.
 */
fun List<MediaRequest>.progressUpdates(known: Map<Int, String>?): List<MediaRequest> {
    if (known == null) return emptyList()
    val newestKnownId = known.keys.maxOrNull() ?: 0
    return filter { request ->
        val before = known[request.id]
        when (request.progress) {
            // Approved from the start means automatically, which isn't news
            RequestProgress.APPROVED -> before == RequestProgress.PENDING.name
            RequestProgress.DECLINED, RequestProgress.AVAILABLE ->
                if (before == null) request.id > newestKnownId else before != request.progress.name
            else -> false
        }
    }
}
