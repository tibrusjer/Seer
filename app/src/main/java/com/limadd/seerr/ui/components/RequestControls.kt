package com.limadd.seerr.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.limadd.seerr.data.model.Availability
import com.limadd.seerr.data.model.MediaDetails
import com.limadd.seerr.data.model.MediaInfo
import com.limadd.seerr.data.model.RequestStatus
import com.limadd.seerr.data.model.Season
import com.limadd.seerr.data.model.SeasonStatus
import com.limadd.seerr.ui.state.MediaDetailsUiState
import com.limadd.seerr.ui.state.SeasonOption
import com.limadd.seerr.ui.theme.ApproveGreen
import com.limadd.seerr.ui.theme.DarkSurface
import com.limadd.seerr.ui.theme.DarkSurfaceVariant
import com.limadd.seerr.ui.theme.DeclineRed
import com.limadd.seerr.ui.theme.PlexYellow
import com.limadd.seerr.ui.theme.PrimaryTeal
import com.limadd.seerr.ui.theme.ProgressBlue
import com.limadd.seerr.ui.theme.RequestPurple
import com.limadd.seerr.ui.theme.SeerrTheme
import com.limadd.seerr.ui.theme.TextPrimaryDark
import com.limadd.seerr.ui.theme.TextSecondaryDark

val Availability.color: Color
    get() = when (this) {
        Availability.REQUESTABLE -> TextSecondaryDark
        Availability.PENDING -> PlexYellow
        Availability.PROCESSING, Availability.PARTIALLY_AVAILABLE -> ProgressBlue
        Availability.AVAILABLE -> ApproveGreen
        Availability.BLOCKLISTED, Availability.DECLINED -> DeclineRed
    }

/** Everything needed to request a title: its seasons, quality, optional server pickers, and button. */
@Composable
fun RequestControls(
    uiState: MediaDetailsUiState,
    onToggleSeason: (Int) -> Unit,
    onToggleAllSeasons: () -> Unit,
    onToggle4k: () -> Unit,
    onSubmitRequest: () -> Unit,
    modifier: Modifier = Modifier,
    onSelectServer: (Int) -> Unit = {},
    onSelectProfile: (Int) -> Unit = {},
    onSelectRootFolder: (String) -> Unit = {}
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        if (uiState.seasonOptions.isNotEmpty()) {
            SeasonsCard(uiState, onToggleSeason, onToggleAllSeasons)
        }
        if (uiState.canRequest4k) {
            QualityCard(is4k = uiState.is4k, onToggle4k = onToggle4k)
        }
        if (uiState.hasAdvancedOptions && uiState.availability == Availability.REQUESTABLE) {
            AdvancedOptionsCard(uiState, onSelectServer, onSelectProfile, onSelectRootFolder)
        }
        RequestButton(uiState, onSubmitRequest)

        val message = when {
            uiState.requestSubmissionError != null -> uiState.requestSubmissionError
            !uiState.requestSubmissionSuccess -> null
            uiState.createdRequest?.status == RequestStatus.PENDING.code -> "Request sent. It now waits for approval."
            else -> "Request sent and approved."
        }
        if (message != null) {
            Text(
                text = message,
                color = if (uiState.requestSubmissionError != null) DeclineRed else ApproveGreen,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdvancedOptionsCard(
    uiState: MediaDetailsUiState,
    onSelectServer: (Int) -> Unit,
    onSelectProfile: (Int) -> Unit,
    onSelectRootFolder: (String) -> Unit
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val selectedServer = uiState.selectedServer ?: return

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = DarkSurface)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .toggleable(value = expanded, role = Role.Button, onValueChange = { expanded = it }),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Tune, contentDescription = null, tint = PrimaryTeal, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Advanced options",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimaryDark,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = TextSecondaryDark
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (uiState.serviceServers.size > 1) {
                        PickerRow(label = "Server") {
                            uiState.serviceServers.forEach { details ->
                                OptionChip(
                                    label = details.server.name.ifBlank { "Server #${details.server.id}" },
                                    selected = details.server.id == selectedServer.server.id,
                                    onClick = { onSelectServer(details.server.id) }
                                )
                            }
                        }
                    }
                    if (selectedServer.profiles.size > 1) {
                        PickerRow(label = "Quality profile") {
                            selectedServer.profiles.forEach { profile ->
                                OptionChip(
                                    label = profile.name.ifBlank { "Profile #${profile.id}" },
                                    selected = profile.id == uiState.selectedProfileId,
                                    onClick = { onSelectProfile(profile.id) }
                                )
                            }
                        }
                    }
                    if (selectedServer.rootFolders.size > 1) {
                        PickerRow(label = "Root folder") {
                            selectedServer.rootFolders.forEach { folder ->
                                OptionChip(
                                    label = folder.path,
                                    selected = folder.path == uiState.selectedRootFolder,
                                    onClick = { onSelectRootFolder(folder.path) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PickerRow(label: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(text = label, style = MaterialTheme.typography.labelLarge, color = TextSecondaryDark)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            content()
        }
    }
}

@Composable
private fun OptionChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, maxLines = 1) },
        colors = FilterChipDefaults.filterChipColors(
            containerColor = DarkSurfaceVariant,
            labelColor = TextPrimaryDark,
            selectedContainerColor = PrimaryTeal,
            selectedLabelColor = Color.Black
        ),
        border = null
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SeasonsCard(
    uiState: MediaDetailsUiState,
    onToggleSeason: (Int) -> Unit,
    onToggleAllSeasons: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = DarkSurface)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Seasons",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimaryDark
                )
                if (uiState.canChooseSeasons && uiState.requestableSeasons.size > 1) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .toggleable(
                                value = uiState.isSelectAllSeasons,
                                role = Role.Checkbox,
                                onValueChange = { onToggleAllSeasons() }
                            )
                            .padding(8.dp)
                    ) {
                        SeasonCheckbox(checked = uiState.isSelectAllSeasons)
                        Text(
                            text = "Select all",
                            color = TextPrimaryDark,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                uiState.seasonOptions.forEach { season ->
                    SeasonChip(
                        season = season,
                        isSelected = season.number in uiState.selectedSeasons,
                        isEnabled = uiState.canChooseSeasons,
                        onToggle = { onToggleSeason(season.number) }
                    )
                }
            }
            if (!uiState.canChooseSeasons && uiState.availability == Availability.REQUESTABLE) {
                Text(
                    text = "This server takes requests for all seasons at once.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondaryDark
                )
            }
        }
    }
}

@Composable
private fun SeasonChip(season: SeasonOption, isSelected: Boolean, isEnabled: Boolean, onToggle: () -> Unit) {
    val isLocked = season.availability != Availability.REQUESTABLE
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isSelected) PrimaryTeal.copy(alpha = 0.2f) else DarkSurfaceVariant.copy(alpha = if (isLocked) 0.4f else 1f),
        border = BorderStroke(1.dp, if (isSelected) PrimaryTeal else DarkSurfaceVariant),
        modifier = Modifier.toggleable(
            value = isSelected,
            enabled = !isLocked && isEnabled,
            role = Role.Checkbox,
            onValueChange = { onToggle() }
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (isLocked) {
                Icon(
                    imageVector = season.availability.icon,
                    contentDescription = null,
                    tint = season.availability.color,
                    modifier = Modifier.size(20.dp)
                )
            } else {
                SeasonCheckbox(checked = isSelected)
            }
            Column {
                Text(
                    text = season.name,
                    color = when {
                        isSelected -> PrimaryTeal
                        isLocked -> TextSecondaryDark
                        else -> TextPrimaryDark
                    },
                    fontSize = 14.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                )
                if (isLocked) {
                    Text(text = season.availability.label, color = season.availability.color, fontSize = 12.sp)
                }
            }
        }
    }
}

/** The surrounding row handles the taps. */
@Composable
private fun SeasonCheckbox(checked: Boolean) {
    Checkbox(
        checked = checked,
        onCheckedChange = null,
        colors = CheckboxDefaults.colors(checkedColor = PrimaryTeal, checkmarkColor = Color.Black),
        modifier = Modifier.size(20.dp)
    )
}

@Composable
private fun QualityCard(is4k: Boolean, onToggle4k: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = DarkSurface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(value = is4k, role = Role.Switch, onValueChange = { onToggle4k() })
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.HighQuality,
                contentDescription = null,
                tint = PrimaryTeal,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = "Request in 4K",
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                color = TextPrimaryDark,
                modifier = Modifier.weight(1f)
            )
            Switch(
                checked = is4k,
                onCheckedChange = null,
                colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = PrimaryTeal)
            )
        }
    }
}

@Composable
private fun RequestButton(uiState: MediaDetailsUiState, onSubmitRequest: () -> Unit) {
    val isRequestable = uiState.availability == Availability.REQUESTABLE
    // The status is worth reading, so it isn't greyed out like a button that is merely not ready
    val statusColor = when {
        !isRequestable -> uiState.availability.color
        uiState.requestSubmissionSuccess && !uiState.isTv -> ApproveGreen
        else -> null
    }

    Button(
        onClick = onSubmitRequest,
        enabled = uiState.canSubmit,
        shape = RoundedCornerShape(50),
        colors = ButtonDefaults.buttonColors(
            containerColor = RequestPurple,
            contentColor = Color.White,
            disabledContainerColor = statusColor?.copy(alpha = 0.18f) ?: DarkSurfaceVariant,
            disabledContentColor = statusColor ?: TextSecondaryDark
        ),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
    ) {
        val icon = when {
            uiState.isSubmittingRequest -> null
            !isRequestable -> uiState.availability.icon
            uiState.requestSubmissionSuccess && !uiState.isTv -> Icons.Rounded.CheckCircle
            !uiState.isAllowedToRequest -> Icons.Rounded.Lock
            else -> Icons.AutoMirrored.Rounded.Send
        }
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
        } else {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = TextSecondaryDark, strokeWidth = 2.dp)
        }
        Spacer(modifier = Modifier.width(8.dp))
        val seasonCount = uiState.selectedSeasons.size
        Text(
            text = when {
                uiState.isSubmittingRequest -> "Sending request…"
                !isRequestable -> uiState.availability.label
                uiState.requestSubmissionSuccess && !uiState.isTv -> "Requested"
                !uiState.isAllowedToRequest ->
                    if (uiState.isTv) "Your account can't request shows" else "Your account can't request movies"
                !uiState.isTv -> "Request Movie"
                seasonCount == 0 ->
                    if (uiState.seasonOptions.isEmpty()) "No seasons to request yet" else "Select seasons to request"
                seasonCount == 1 -> "Request 1 Season"
                else -> "Request $seasonCount Seasons"
            },
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

private val Availability.icon
    get() = when (this) {
        Availability.AVAILABLE, Availability.PARTIALLY_AVAILABLE -> Icons.Rounded.CheckCircle
        Availability.BLOCKLISTED, Availability.DECLINED -> Icons.Rounded.Lock
        else -> Icons.Rounded.Schedule
    }

@Preview(showBackground = true, backgroundColor = 0xFF12121A)
@Composable
private fun RequestControlsPreview() {
    SeerrTheme {
        Column(verticalArrangement = Arrangement.spacedBy(24.dp), modifier = Modifier.padding(16.dp)) {
            RequestControls(
                uiState = MediaDetailsUiState(
                    mediaType = "tv",
                    selectedSeasons = setOf(4),
                    mediaDetails = MediaDetails(
                        id = 1,
                        name = "The Bear",
                        seasons = (1..5).map { Season(seasonNumber = it, name = "Season $it", episodeCount = 8) },
                        mediaInfo = MediaInfo(
                            status = 4,
                            seasons = listOf(
                                SeasonStatus(seasonNumber = 1, status = 5),
                                SeasonStatus(seasonNumber = 2, status = 3),
                                SeasonStatus(seasonNumber = 3, status = 2)
                            )
                        )
                    )
                ),
                onToggleSeason = {},
                onToggleAllSeasons = {},
                onToggle4k = {},
                onSubmitRequest = {}
            )
        }
    }
}
