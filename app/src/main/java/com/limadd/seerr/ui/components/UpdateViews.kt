package com.limadd.seerr.ui.components

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.limadd.seerr.data.model.AppRelease
import com.limadd.seerr.ui.state.UpdateStatus
import com.limadd.seerr.ui.state.UpdateUiState
import com.limadd.seerr.ui.theme.DarkSurface
import com.limadd.seerr.ui.theme.DarkSurfaceVariant
import com.limadd.seerr.ui.theme.DeclineRed
import com.limadd.seerr.ui.theme.PrimaryTeal
import com.limadd.seerr.ui.theme.SeerrTheme
import com.limadd.seerr.ui.theme.TextPrimaryDark
import com.limadd.seerr.ui.theme.TextSecondaryDark

/** Shows the installed version, and the way to a newer one. */
@Composable
fun UpdateCard(
    uiState: UpdateUiState,
    installedVersion: String,
    onCheck: () -> Unit,
    onInstall: () -> Unit,
    modifier: Modifier = Modifier,
    onPermissionResult: () -> Unit = {}
) {
    val context = LocalContext.current
    val status = uiState.status
    val found = status as? UpdateStatus.Found

    if (status is UpdateStatus.PermissionNeeded) {
        LifecycleResumeEffect(Unit) {
            onPermissionResult()
            onPauseOrDispose {}
        }
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = DarkSurface)
    ) {
        Row(modifier = Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(
                imageVector = if (found != null) Icons.Rounded.SystemUpdate else Icons.Rounded.Info,
                contentDescription = null,
                tint = PrimaryTeal
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (found != null) "Seer ${found.release.version} is available" else "Seer $installedVersion",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimaryDark
                )
                Text(
                    text = when (status) {
                        UpdateStatus.Idle -> "Looks for a new version when the app starts."
                        UpdateStatus.Checking -> "Checking for updates…"
                        UpdateStatus.UpToDate -> "You have the latest version."
                        UpdateStatus.CheckFailed -> "Couldn't check for updates. Check your internet connection."
                        is UpdateStatus.Available -> "You have $installedVersion. You stay signed in when you update."
                        is UpdateStatus.PermissionNeeded ->
                            "Allow Seer to install unknown apps in Android settings to update."
                        is UpdateStatus.Downloading ->
                            status.progress?.let { "Downloading… ${(it * 100).toInt()}%" } ?: "Downloading…"
                        is UpdateStatus.InstallFailed -> status.message
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (status is UpdateStatus.InstallFailed || status is UpdateStatus.CheckFailed) {
                        DeclineRed
                    } else {
                        TextSecondaryDark
                    }
                )
                when {
                    status is UpdateStatus.Downloading -> DownloadProgress(status.progress)
                    status is UpdateStatus.PermissionNeeded -> InstallButton(
                        text = "Open settings",
                        onClick = { openInstallSettings(context) }
                    )
                    found != null -> InstallButton(
                        text = if (status is UpdateStatus.InstallFailed) "Try again" else "Update",
                        onClick = onInstall
                    )
                    else -> OutlinedButton(
                        onClick = onCheck,
                        enabled = !uiState.isBusy,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = PrimaryTeal),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Check for updates", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

/** Tells about a new version when the app starts. */
@Composable
fun UpdateDialog(
    uiState: UpdateUiState,
    onInstall: () -> Unit,
    onLater: () -> Unit,
    onPermissionResult: () -> Unit = {}
) {
    val found = uiState.status as? UpdateStatus.Found
    if (!uiState.showDialog || found == null) return
    val context = LocalContext.current

    if (found is UpdateStatus.PermissionNeeded) {
        LifecycleResumeEffect(Unit) {
            onPermissionResult()
            onPauseOrDispose {}
        }
    }

    AlertDialog(
        onDismissRequest = onLater,
        icon = { Icon(Icons.Rounded.SystemUpdate, contentDescription = null, tint = PrimaryTeal) },
        title = { Text("Seer ${found.release.version} is available", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                if (found.release.notes.isNotBlank()) {
                    Text(
                        text = found.release.notes,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState())
                    )
                }
                when (found) {
                    is UpdateStatus.Available -> Unit
                    is UpdateStatus.PermissionNeeded -> Text(
                        "Allow Seer to install unknown apps in Android settings to update."
                    )
                    is UpdateStatus.Downloading -> DownloadProgress(found.progress)
                    is UpdateStatus.InstallFailed -> Text(found.message, color = DeclineRed)
                }
            }
        },
        confirmButton = {
            when (found) {
                is UpdateStatus.PermissionNeeded -> InstallButton(
                    text = "Open settings",
                    onClick = { openInstallSettings(context) }
                )
                is UpdateStatus.Downloading -> InstallButton(
                    text = "Downloading…",
                    onClick = onInstall,
                    enabled = false
                )
                else -> InstallButton(
                    text = if (found is UpdateStatus.InstallFailed) "Try again" else "Update",
                    onClick = onInstall
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onLater) { Text("Later", color = TextPrimaryDark) }
        },
        containerColor = DarkSurface,
        titleContentColor = TextPrimaryDark,
        textContentColor = TextSecondaryDark
    )
}

@Composable
private fun DownloadProgress(progress: Float?) {
    if (progress != null) {
        LinearProgressIndicator(
            progress = { progress },
            color = PrimaryTeal,
            trackColor = DarkSurfaceVariant,
            modifier = Modifier.fillMaxWidth()
        )
    } else {
        LinearProgressIndicator(
            color = PrimaryTeal,
            trackColor = DarkSurfaceVariant,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

private fun openInstallSettings(context: Context) {
    val intent = Intent(
        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
        "package:${context.packageName}".toUri()
    )
    runCatching { context.startActivity(intent) }
}

@Composable
private fun InstallButton(text: String, onClick: () -> Unit, enabled: Boolean = true) {
    Button(
        onClick = onClick,
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(containerColor = PrimaryTeal, contentColor = Color.Black),
        modifier = Modifier.heightIn(min = 48.dp)
    ) {
        Text(text, fontWeight = FontWeight.Bold)
    }
}

@Preview
@Composable
private fun UpdateCardPreview() {
    val release = AppRelease("v1.2")
    SeerrTheme {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                UpdateStatus.UpToDate,
                UpdateStatus.Available(release),
                UpdateStatus.PermissionNeeded(release),
                UpdateStatus.Downloading(release, 0.4f),
                UpdateStatus.Downloading(release, null),
                UpdateStatus.InstallFailed(release, "Android couldn't install the update.")
            ).forEach { UpdateCard(UpdateUiState(it), "1.1", onCheck = {}, onInstall = {}) }
        }
    }
}
