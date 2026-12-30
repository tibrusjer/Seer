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
import com.limadd.seerr.data.repository.SeerrRepository
import com.limadd.seerr.data.repository.SeerrRepositoryImpl
import java.util.concurrent.TimeUnit

/**
 * Checks the Seerr server for new requests and shows a notification for each one.
 * Seerr can't push to this app directly, so the app has to ask.
 */
class RequestCheckWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val preferences = UserPreferencesRepository(applicationContext)
        if (!preferences.getServerConfigOnce().isValid) return Result.success()

        // On failure (e.g. away from the home network) the next periodic run tries again.
        // Retrying with backoff could delay that run by hours.
        val repository = SeerrRepositoryImpl(preferences)
        val user = repository.getCurrentUser().getOrElse { return Result.failure() }
        val requests = repository.getAllRequests(filter = "all").getOrElse { return Result.failure() }

        val lastSeenId = preferences.getLastSeenRequestIdOnce()
        requests.unseenRequests(ownUserId = user.id, lastSeenId = lastSeenId).forEach { request ->
            NotificationHelper.showRequestNotification(
                context = applicationContext,
                requestId = request.id,
                mediaTitle = repository.titleOf(request),
                requestedBy = request.requestedByName,
                mediaType = if (request.type == "tv") "TV show" else "Movie",
                showActions = request.status == STATUS_PENDING && user.canManageRequests
            )
        }

        val newestId = maxOf(requests.maxOfOrNull { it.id } ?: 0, lastSeenId ?: 0)
        if (newestId != lastSeenId) preferences.saveLastSeenRequestId(newestId)
        return Result.success()
    }

    /** Seerr's request list has no titles, only TMDB ids. */
    private suspend fun SeerrRepository.titleOf(request: MediaRequest): String {
        val media = request.effectiveMedia
        (media?.title ?: media?.name)?.let { return it }
        val details = media?.tmdbId?.let { tmdbId ->
            if (request.type == "tv") getTvDetails(tmdbId) else getMovieDetails(tmdbId)
        }?.getOrNull()
        return details?.title ?: details?.name ?: "Request #${request.id}"
    }

    companion object {
        private const val WORK_NAME = "request_check"
        private const val STATUS_PENDING = 1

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
