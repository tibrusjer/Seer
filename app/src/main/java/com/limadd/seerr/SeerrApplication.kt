package com.limadd.seerr

import android.app.Application
import android.content.Context
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.limadd.seerr.data.local.ServerConfig
import com.limadd.seerr.data.local.UserPreferencesRepository
import com.limadd.seerr.data.repository.ServerRepository
import com.limadd.seerr.data.repository.UpdateRepository
import com.limadd.seerr.notification.NotificationHelper
import com.limadd.seerr.notification.PushAlerts
import com.limadd.seerr.notification.RequestCheckWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class SeerrApplication : Application(), ImageLoaderFactory {

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val userPreferencesRepository: UserPreferencesRepository by lazy {
        UserPreferencesRepository(this)
    }

    val serverRepository: ServerRepository by lazy {
        ServerRepository(userPreferencesRepository)
    }

    val updateRepository: UpdateRepository by lazy {
        UpdateRepository(this)
    }

    override fun onCreate() {
        super.onCreate()
        NotificationHelper.createNotificationChannel(this)
        observeAlerts()
        appScope.launch {
            // Works again at the next start if it fails
            runCatching { userPreferencesRepository.encryptOldSecrets() }
        }
    }

    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .memoryCache {
            MemoryCache.Builder(this)
                .maxSizePercent(0.25)
                .build()
        }
        .diskCache {
            DiskCache.Builder()
                .directory(cacheDir.resolve("image_cache"))
                .maxSizeBytes(100L * 1024 * 1024)
                .build()
        }
        .crossfade(true)
        .respectCacheHeaders(false)
        .build()

    private fun observeAlerts() {
        appScope.launch {
            var previous: ServerConfig? = null
            // Another name or fallback address is still the same account
            serverRepository.serverConfig.distinctUntilChangedBy { it.copy(name = "", fallbackUrl = "") }.collectLatest { config ->
                if (previous?.isValid == true) {
                    // Another account needs an address of its own
                    PushAlerts.disable(this@SeerrApplication)
                }
                previous = config
                if (config.isValid) {
                    RequestCheckWorker.schedule(this@SeerrApplication)
                    registerPushIfEnabled()
                } else {
                    RequestCheckWorker.cancel(this@SeerrApplication)
                }
            }
        }
    }

    /** Retries push registration when the server supports it and this device isn't registered yet. */
    fun ensurePushRegistered() {
        appScope.launch {
            if (!userPreferencesRepository.getServerConfigOnce().isValid) return@launch
            if (userPreferencesRepository.isPushRegisteredFlow.first()) return@launch
            registerPushIfEnabled()
        }
    }

    private suspend fun registerPushIfEnabled() {
        val settings = serverRepository.getServerSettings().getOrNull() ?: return
        val vapid = settings.vapidPublic?.takeIf { it.isNotBlank() } ?: return
        if (settings.webPushEnabled) {
            PushAlerts.enable(this@SeerrApplication, vapid)
        }
    }
}

fun Context.seerrApp(): SeerrApplication? = applicationContext as? SeerrApplication
