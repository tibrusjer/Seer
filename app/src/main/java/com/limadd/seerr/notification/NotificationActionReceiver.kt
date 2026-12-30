package com.limadd.seerr.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.widget.Toast
import com.limadd.seerr.data.local.UserPreferencesRepository
import com.limadd.seerr.data.repository.SeerrRepositoryImpl
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class NotificationActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val requestId = intent.getIntExtra(NotificationHelper.EXTRA_REQUEST_ID, -1)
        if (requestId == -1) return

        val action = intent.action ?: return
        val pendingResult = goAsync()

        val userPreferencesRepository = UserPreferencesRepository(context.applicationContext)
        val repository = SeerrRepositoryImpl(userPreferencesRepository)

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val result = when (action) {
                    NotificationHelper.ACTION_APPROVE -> repository.approveRequest(requestId)
                    NotificationHelper.ACTION_DECLINE -> repository.declineRequest(requestId)
                    else -> null
                }

                withContext(Dispatchers.Main) {
                    if (result != null && result.isSuccess) {
                        val statusText = if (action == NotificationHelper.ACTION_APPROVE) "Approved" else "Declined"
                        Toast.makeText(
                            context.applicationContext,
                            "Media Request #$requestId $statusText",
                            Toast.LENGTH_SHORT
                        ).show()
                        NotificationHelper.cancelNotification(context.applicationContext, requestId)
                    } else {
                        val errorMsg = result?.exceptionOrNull()?.message ?: "Action failed"
                        Toast.makeText(
                            context.applicationContext,
                            "Failed to process request #$requestId: $errorMsg",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(
                        context.applicationContext,
                        "Error: ${e.message}",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
