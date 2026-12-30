package com.limadd.seerr.data.repository

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import com.limadd.seerr.BuildConfig
import com.limadd.seerr.data.model.AppRelease
import com.limadd.seerr.data.remote.GitHubApiService
import com.limadd.seerr.data.remote.RetrofitClient
import com.limadd.seerr.notification.InstallResultReceiver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.IOException

interface AppUpdater {
    suspend fun findUpdate(): AppRelease?
    fun canRequestPackageInstalls(): Boolean
    suspend fun install(release: AppRelease, onProgress: (Float?) -> Unit)
}

/** Finds new versions of this app on GitHub and installs them. */
class UpdateRepository(
    private val context: Context,
    private val api: GitHubApiService = RetrofitClient.createGitHubApiService(),
    private val downloadApi: GitHubApiService = RetrofitClient.createGitHubDownloadService()
) : AppUpdater {

    /** The latest release if it is newer than this app, or null. */
    override suspend fun findUpdate(): AppRelease? {
        val response = api.getLatestRelease()
        if (response.code() == 404) return null
        if (!response.isSuccessful) throw IOException("GitHub answered ${response.code()}")
        return response.body()?.takeIf { it.apk != null && it.isNewerThan(BuildConfig.VERSION_NAME) }
    }

    override fun canRequestPackageInstalls(): Boolean = context.packageManager.canRequestPackageInstalls()

    /**
     * Downloads [release] and hands it to Android, which asks the user to confirm. Android refuses
     * it unless it is this app, signed with the same key.
     */
    override suspend fun install(release: AppRelease, onProgress: (Float?) -> Unit) = withContext(Dispatchers.IO) {
        val apk = release.apk ?: throw IOException("The release has no APK")
        val installer = context.packageManager.packageInstaller
        // Left over from an update that wasn't finished
        installer.mySessions.forEach { session ->
            runCatching { installer.abandonSession(session.sessionId) }
        }

        downloadApi.download(apk.downloadUrl).use { body ->
            val size = body.contentLength()
            onProgress(if (size > 0) 0f else null)
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
            params.setAppPackageName(context.packageName)
            if (size > 0) params.setSize(size)

            val sessionId = installer.createSession(params)
            try {
                installer.openSession(sessionId).use { session ->
                    session.openWrite("seer.apk", 0, size).use { output ->
                        val input = body.byteStream()
                        val buffer = ByteArray(64 * 1024)
                        var written = 0L
                        while (true) {
                            ensureActive()
                            val count = input.read(buffer)
                            if (count < 0) break
                            output.write(buffer, 0, count)
                            written += count
                            if (size > 0) onProgress(written.toFloat() / size)
                        }
                        session.fsync(output)
                    }
                    session.commit(resultIntent(sessionId).intentSender)
                }
            } catch (e: Exception) {
                runCatching { installer.abandonSession(sessionId) }
                throw e
            }
        }
    }

    private fun resultIntent(sessionId: Int): PendingIntent = PendingIntent.getBroadcast(
        context,
        sessionId,
        Intent(context, InstallResultReceiver::class.java),
        // Android adds the result to the intent
        PendingIntent.FLAG_UPDATE_CURRENT or
            if (android.os.Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
    )
}
