package com.limadd.seerr.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.limadd.seerr.ui.state.AlertStatus
import com.limadd.seerr.ui.theme.ApproveGreen
import com.limadd.seerr.ui.theme.DarkSurface
import com.limadd.seerr.ui.theme.PlexYellow
import com.limadd.seerr.ui.theme.SeerrTheme
import com.limadd.seerr.ui.theme.TextPrimaryDark
import com.limadd.seerr.ui.theme.TextSecondaryDark

/** Tells how fast alerts arrive, and what to do to make them instant. */
@Composable
fun AlertStatusCard(status: AlertStatus, modifier: Modifier = Modifier) {
    val isInstant = status == AlertStatus.INSTANT
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = DarkSurface)
    ) {
        Row(modifier = Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(
                imageVector = if (isInstant) Icons.Rounded.NotificationsActive else Icons.Rounded.Schedule,
                contentDescription = null,
                tint = if (isInstant) ApproveGreen else PlexYellow
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = if (isInstant) "Instant alerts are on" else "Alerts can take 15 minutes or more",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimaryDark
                )
                Text(
                    text = when (status) {
                        AlertStatus.INSTANT -> "Seerr tells this device about requests right away."
                        AlertStatus.NOT_REGISTERED ->
                            "This device isn't registered for instant alerts yet. That needs Google Play services. " +
                                "Reopen the app to try again."
                        AlertStatus.OFF_ON_SERVER ->
                            "For instant alerts, an admin has to open Seerr in a browser, go to " +
                                "Settings › Notifications › Web Push and enable it."
                        AlertStatus.NOT_SUPPORTED ->
                            "Ombi can't send instant alerts to this app, so it checks for news in the background."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondaryDark
                )
            }
        }
    }
}

@Preview
@Composable
private fun AlertStatusCardPreview() {
    SeerrTheme {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AlertStatus.entries.forEach { AlertStatusCard(it) }
        }
    }
}
