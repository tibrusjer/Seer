package com.limadd.seerr.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.color.ColorProvider
import com.limadd.seerr.MainActivity
import com.limadd.seerr.data.local.UserPreferencesRepository
import com.limadd.seerr.data.local.WidgetRequestItem
import com.limadd.seerr.data.local.WidgetSnapshot
import com.limadd.seerr.data.model.RequestStatus
import com.limadd.seerr.data.repository.ServerRepository
import com.limadd.seerr.data.repository.withMediaDetails
import com.limadd.seerr.seerrApp

private val CompactSize = DpSize(180.dp, 100.dp)
private val ExpandedSize = DpSize(250.dp, 180.dp)

private val WidgetBg = ColorProvider(day = Color(0xFF101323), night = Color(0xFF101323))
private val WidgetSurface = ColorProvider(day = Color(0xFF1B2038), night = Color(0xFF1B2038))
private val WidgetTeal = ColorProvider(day = Color(0xFF20E0A0), night = Color(0xFF20E0A0))
private val WidgetText = ColorProvider(day = Color(0xFFF3F4F6), night = Color(0xFFF3F4F6))
private val WidgetSubtext = ColorProvider(day = Color(0xFF9AA5BD), night = Color(0xFF9AA5BD))
private val WidgetPending = ColorProvider(day = Color(0xFFE5A00D), night = Color(0xFFE5A00D))

class SeerGlanceWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Responsive(setOf(CompactSize, ExpandedSize))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val prefs = context.seerrApp()?.userPreferencesRepository ?: UserPreferencesRepository(context)
        val snapshot = prefs.getWidgetSnapshotOnce()
        val isConfigured = snapshot.isConfigured || prefs.getServerConfigOnce().isValid
        provideContent {
            SeerWidgetContent(context, snapshot.copy(isConfigured = isConfigured))
        }
    }
}

@Composable
private fun SeerWidgetContent(context: Context, snapshot: WidgetSnapshot) {
    val showList = LocalSize.current.height >= 150.dp
    val openRequestsIntent = Intent(context, MainActivity::class.java).apply {
        action = MainActivity.ACTION_REQUESTS
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    val openSearchIntent = Intent(context, MainActivity::class.java).apply {
        action = MainActivity.ACTION_SEARCH
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(WidgetBg)
            .cornerRadius(20.dp)
            .padding(12.dp)
            .clickable(actionStartActivity(openRequestsIntent)),
        verticalAlignment = Alignment.Top,
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Seer",
                style = TextStyle(color = WidgetTeal, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            )
            Spacer(modifier = GlanceModifier.defaultWeight())
            Box(
                modifier = GlanceModifier
                    .background(WidgetSurface)
                    .cornerRadius(12.dp)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                    .clickable(actionStartActivity(openSearchIntent))
            ) {
                Text(
                    text = "Search",
                    style = TextStyle(color = WidgetText, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                )
            }
            Spacer(modifier = GlanceModifier.width(6.dp))
            Box(
                modifier = GlanceModifier
                    .background(WidgetSurface)
                    .cornerRadius(12.dp)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                    .clickable(actionRunCallback<RefreshSeerWidgetAction>())
            ) {
                Text(
                    text = "Sync",
                    style = TextStyle(color = WidgetTeal, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                )
            }
        }

        Spacer(modifier = GlanceModifier.height(8.dp))

        if (!snapshot.isConfigured) {
            Text(
                text = "Open Seer to sign in",
                style = TextStyle(color = WidgetSubtext, fontSize = 13.sp)
            )
        } else {
            val headline = if (snapshot.canManage) {
                when (snapshot.pendingCount) {
                    0 -> "All caught up"
                    1 -> "1 request waiting"
                    else -> "${snapshot.pendingCount} requests waiting"
                }
            } else {
                val latest = snapshot.items.firstOrNull()
                if (latest == null) "No requests yet" else "${latest.title}: ${latest.statusLabel}"
            }
            Text(
                text = headline,
                maxLines = 1,
                style = TextStyle(
                    color = if (snapshot.canManage && snapshot.pendingCount > 0) WidgetPending else WidgetText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            )

            if (showList && snapshot.items.isNotEmpty()) {
                Spacer(modifier = GlanceModifier.height(8.dp))
                snapshot.items.take(3).forEach { (_, title, statusLabel, isPending) ->
                    Row(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = title,
                            maxLines = 1,
                            modifier = GlanceModifier.defaultWeight(),
                            style = TextStyle(color = WidgetText, fontSize = 12.sp)
                        )
                        Spacer(modifier = GlanceModifier.width(8.dp))
                        Text(
                            text = statusLabel,
                            maxLines = 1,
                            style = TextStyle(
                                color = if (isPending) WidgetPending else WidgetSubtext,
                                fontSize = 11.sp
                            )
                        )
                    }
                }
            }
        }
    }
}

class SeerGlanceWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = SeerGlanceWidget()
}

class RefreshSeerWidgetAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val app = context.seerrApp()
        val prefs = app?.userPreferencesRepository ?: UserPreferencesRepository(context)
        val config = prefs.getServerConfigOnce()
        if (config.isValid) {
            val repo = app?.serverRepository ?: ServerRepository(prefs)
            val user = repo.getCurrentUser().getOrNull()
            if (user != null) {
                val filter = if (user.canManageRequests) "pending" else "all"
                val requests = repo.getAllRequests(
                    take = 5,
                    filter = filter,
                    requestedBy = user.id.takeUnless { user.canManageRequests }
                ).getOrNull().orEmpty()
                val enriched = runCatching { repo.withMediaDetails(requests.take(3)) }.getOrDefault(requests.take(3))
                val pending = if (user.canManageRequests) repo.getRequestCount().getOrNull()?.pending ?: 0 else 0
                prefs.saveWidgetSnapshot(
                    WidgetSnapshot(
                        isConfigured = true,
                        canManage = user.canManageRequests,
                        pendingCount = pending,
                        items = enriched.map {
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
            }
        }
        SeerGlanceWidget().update(context, glanceId)
    }
}

suspend fun refreshSeerWidgets(context: Context) {
    runCatching { SeerGlanceWidget().updateAll(context) }
}
