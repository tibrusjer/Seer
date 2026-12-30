package com.limadd.seerr

import android.app.Application
import android.content.Context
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class SeerrApplication : Application() {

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
    }

    private fun observeAlerts() {
        appScope.launch {
            var previous: ServerConfig? = null
            serverRepository.serverConfig.collectLatest { config ->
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
