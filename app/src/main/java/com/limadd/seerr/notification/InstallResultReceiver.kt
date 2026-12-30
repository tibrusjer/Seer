package com.limadd.seerr.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.util.Log
import androidx.core.content.IntentCompat
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow

/** Hears from Android how installing an update goes, and opens the screen where the user confirms it. */
class InstallResultReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        when (val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION ->
                IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java)?.let {
                    context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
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
    }
}
