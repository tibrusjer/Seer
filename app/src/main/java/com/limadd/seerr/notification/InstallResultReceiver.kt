package com.limadd.seerr.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.util.Log
import androidx.core.content.IntentCompat
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.getAndUpdate

/** Hears from Android how installing an update goes, and hands confirmation intents to the foreground Activity. */
class InstallResultReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        when (val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION ->
                IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java)?.let {
                    mutablePendingInstallIntent.value = it
                }
            // Android replaced the app, or the user said no
            PackageInstaller.STATUS_SUCCESS, PackageInstaller.STATUS_FAILURE_ABORTED -> Unit
            else -> {
                Log.w("InstallResult", "$status: ${intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)}")
                mutableFailures.tryEmit(Unit)
            }
        }
    }

    companion object {
        private val mutableFailures = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
        val failures: SharedFlow<Unit> = mutableFailures

        private val mutablePendingInstallIntent = MutableStateFlow<Intent?>(null)
        val pendingInstallIntent: StateFlow<Intent?> = mutablePendingInstallIntent.asStateFlow()

        fun consumePendingInstallIntent(): Intent? = mutablePendingInstallIntent.getAndUpdate { null }
    }
}
