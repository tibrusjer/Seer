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
import com.limadd.seerr.data.local.WidgetRequestItem
import com.limadd.seerr.data.local.WidgetSnapshot
import com.limadd.seerr.data.model.MediaRequest
import com.limadd.seerr.data.model.RequestProgress
import com.limadd.seerr.data.model.RequestStatus
import com.limadd.seerr.data.model.ServerType
import com.limadd.seerr.data.model.User
import com.limadd.seerr.data.repository.ServerRepository
import com.limadd.seerr.data.repository.withMediaDetails
import com.limadd.seerr.seerrApp
import com.limadd.seerr.widget.refreshSeerWidgets
import java.util.concurrent.TimeUnit

/**
 * Checks the server for new requests and for progress on the user's own ones. Push messages are faster,
 * but they need Seerr with Web Push turned on and Google Play services on the device.
 */
class RequestCheckWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    private val app = applicationContext.seerrApp()
    private val preferences = app?.userPreferencesRepository ?: UserPreferencesRepository(applicationContext)
    private val repository = app?.serverRepository ?: ServerRepository(preferences)

    override suspend fun doWork(): Result {
        val config = preferences.getServerConfigOnce()
        if (!config.isValid) return Result.success()

        // Ombi's lists are large and most checks find nothing new, which its counter already tells
        val count = if (config.serverType == ServerType.OMBI) {
            repository.getRequestCount().getOrElse { return Result.failure() }.toString()
        } else {
            null
        }
        if (count != null && count == preferences.getLastRequestCountOnce()) return Result.success()

        // On failure (e.g. away from the home network) the next periodic run tries again.
        // Retrying with backoff could delay that run by hours.
        val user = repository.getCurrentUser().getOrElse { return Result.failure() }
        val requests = repository.getAllRequests(filter = "all").getOrElse { return Result.failure() }
        val ownRequests = repository.getAllRequests(take = 50, filter = "all", requestedBy = user.id)
            .getOrElse { return Result.failure() }

        val lastSeenAt = preferences.getLastSeenRequestAtOnce()
        notifyAboutNewRequests(requests, user, lastSeenAt)
        notifyAboutOwnRequests(ownRequests, lastSeenAt)
        updateWidgetSnapshot(requests, ownRequests, user)

        // An empty text marks the first check on a server without requests
        val newestAt = (requests + ownRequests).mapNotNull { it.createdAt }.plus(lastSeenAt.orEmpty()).max()
        if (newestAt != lastSeenAt) preferences.saveLastSeenRequestAt(newestAt)
        if (count != null) preferences.saveLastRequestCount(count)
        return Result.success()
    }

    private suspend fun updateWidgetSnapshot(
        requests: List<MediaRequest>,
        ownRequests: List<MediaRequest>,
        user: User
    ) {
        val widgetSource = if (user.canManageRequests) {
            requests.filter { it.statusEnum == RequestStatus.PENDING }.ifEmpty { requests }
        } else {
            ownRequests
        }.take(3)
        val widgetItems = runCatching { repository.withMediaDetails(widgetSource) }.getOrDefault(widgetSource)
        val pendingCount = if (user.canManageRequests) {
            repository.getRequestCount().getOrNull()?.pending
                ?: requests.count { it.statusEnum == RequestStatus.PENDING }
        } else {
            0
        }
        preferences.saveWidgetSnapshot(
            WidgetSnapshot(
                isConfigured = true,
                canManage = user.canManageRequests,
                pendingCount = pendingCount,
                items = widgetItems.map {
                    WidgetRequestItem(
                        id = it.id,
                        title = it.title,
                        statusLabel = it.progress.label,
                        isPending = it.statusEnum == RequestStatus.PENDING
                    )
                },
                updatedAtMillis = System.currentTimeMillis()
            )
        )
        refreshSeerWidgets(applicationContext)
    }

    private suspend fun notifyAboutNewRequests(requests: List<MediaRequest>, user: User, lastSeenAt: String?) {
        val pushedIds = preferences.getPushedRequestIdsOnce()
        requests.unseenRequests(ownUserId = user.id, lastSeenAt = lastSeenAt)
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

        val coveredIds = pushedIds intersect requests.map { it.id }.toSet()
        if (coveredIds.isNotEmpty()) preferences.removePushedRequestIds(coveredIds)
    }

    private suspend fun notifyAboutOwnRequests(requests: List<MediaRequest>, lastSeenAt: String?) {
        val known = preferences.getOwnRequestProgressOnce()
        requests.progressUpdates(known, lastSeenAt).forEach { request ->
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
 * Requests made after [lastSeenAt] by anyone except the signed-in user, oldest first.
 * Empty before the first check, so existing requests don't all trigger notifications. The time decides
 * what is new, since ids don't grow with every request on every server.
 */
fun List<MediaRequest>.unseenRequests(ownUserId: Int, lastSeenAt: String?): List<MediaRequest> =
    if (lastSeenAt == null) {
        emptyList()
    } else {
        filter { it.isNewerThan(lastSeenAt) && it.requestedBy?.id != ownUserId }.sortedBy { it.createdAt }
    }

/** The times are in the same format, so they can be compared as text. */
private fun MediaRequest.isNewerThan(time: String): Boolean = createdAt.orEmpty() > time

/**
 * The user's own requests that were approved, declined or became available since the last check.
 * [known] has the progress seen back then, or is null before the first check. A request missing from it
 * is only news when it was made after [lastSeenAt].
 */
fun List<MediaRequest>.progressUpdates(known: Map<Int, String>?, lastSeenAt: String?): List<MediaRequest> {
    if (known == null) return emptyList()
    return filter { request ->
        val before = known[request.id]
        when (request.progress) {
            // Approved from the start means automatically, which isn't news
            RequestProgress.APPROVED -> before == RequestProgress.PENDING.name
            RequestProgress.DECLINED, RequestProgress.AVAILABLE ->
                if (before == null) lastSeenAt != null && request.isNewerThan(lastSeenAt) else before != request.progress.name
            else -> false
        }
    }
}
