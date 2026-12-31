package com.limadd.seerr.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.limadd.seerr.data.model.RequestProgress
import com.limadd.seerr.data.model.ServerType
import com.limadd.seerr.ui.components.DecisionButtons
import com.limadd.seerr.ui.components.ProgressLabel
import com.limadd.seerr.ui.theme.DarkSurface
import com.limadd.seerr.ui.theme.DeclineButtonRed
import com.limadd.seerr.ui.theme.DeclineRed
import com.limadd.seerr.ui.theme.MovieBadgeBg
import com.limadd.seerr.ui.theme.PrimaryTeal
import com.limadd.seerr.ui.theme.TextPrimaryDark
import com.limadd.seerr.ui.theme.TextSecondaryDark
import com.limadd.seerr.ui.theme.TvBadgeBg
import com.limadd.seerr.ui.viewmodel.MainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RequestDetailScreen(
    requestId: Int,
    viewModel: MainViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenMediaDetails: ((Int, String) -> Unit)? = null,
    showBackButton: Boolean = true
) {
    val uiState by viewModel.uiState.collectAsState()
    val request = uiState.requests.find { it.id == requestId }
    var showDeclineDialog by rememberSaveable(requestId) { mutableStateOf(false) }
    var declineReason by rememberSaveable(requestId) { mutableStateOf("") }

    if (showDeclineDialog && request != null) {
        val supportsReason = uiState.serverConfig.serverType == ServerType.OMBI
        AlertDialog(
            onDismissRequest = { showDeclineDialog = false },
            title = { Text("Decline request?", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = if (supportsReason) {
                            "Optionally add a reason for declining ${request.title}."
                        } else {
                            "Are you sure you want to decline ${request.title}?"
                        }
                    )
                    if (supportsReason) {
                        OutlinedTextField(
                            value = declineReason,
                            onValueChange = { declineReason = it },
                            label = { Text("Reason (optional)") },
                            singleLine = false,
                            maxLines = 3,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeclineDialog = false
                        viewModel.declineRequest(request.id, declineReason.takeIf { supportsReason })
                        declineReason = ""
                        onNavigateBack()
                    }
                ) {
                    Text("Decline", color = DeclineRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeclineDialog = false }) {
                    Text("Cancel", color = TextPrimaryDark)
                }
            },
            containerColor = DarkSurface,
            titleContentColor = TextPrimaryDark,
            textContentColor = TextSecondaryDark
        )
    }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = "Request",
                            fontWeight = FontWeight.Bold,
                            color = TextPrimaryDark,
                            maxLines = 1
                        )
                    },
                    navigationIcon = {
                        if (showBackButton) {
                            IconButton(onClick = onNavigateBack) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Back",
                                    tint = TextPrimaryDark
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            }
        ) { innerPadding ->
            if (request == null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "This request no longer exists",
                        color = TextSecondaryDark,
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            } else {
                val posterUrl = request.getPosterUrl(uiState.serverConfig.serverUrl)
                val tmdbId = request.effectiveMedia?.tmdbId?.takeIf { it > 0 }
                val openDetails: (() -> Unit)? = if (tmdbId != null && onOpenMediaDetails != null) {
                    { onOpenMediaDetails(tmdbId, request.type) }
                } else {
                    null
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(horizontal = 20.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Large Poster View
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .height(260.dp)
                            .aspectRatio(2f / 3f)
                            .clip(RoundedCornerShape(20.dp))
                            .background(DarkSurface)
                            .then(if (openDetails != null) Modifier.clickable(onClick = openDetails) else Modifier),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!posterUrl.isNullOrEmpty()) {
                            AsyncImage(
                                model = ImageRequest.Builder(LocalContext.current)
                                    .data(posterUrl)
                                    .crossfade(true)
                                    .build(),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(
                                imageVector = if (request.type.lowercase() == "tv") Icons.Rounded.Tv else Icons.Rounded.Movie,
                                contentDescription = null,
                                tint = TextSecondaryDark,
                                modifier = Modifier.size(64.dp)
                            )
                        }
                    }

                    // Title & Type Badge
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(if (openDetails != null) Modifier.clickable(onClick = openDetails) else Modifier)
                    ) {
                        Text(
                            text = request.title,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimaryDark,
                            modifier = Modifier.weight(1f)
                        )

                        Spacer(modifier = Modifier.width(12.dp))

                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (request.type.lowercase() == "tv") TvBadgeBg else MovieBadgeBg
                        ) {
                            Text(
                                text = if (request.type.lowercase() == "tv") "TV" else "Movie",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    // Metadata Card
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = DarkSurface)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Person,
                                    contentDescription = null,
                                    tint = PrimaryTeal,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "Requested by ${request.requestedByName}",
                                    color = TextPrimaryDark,
                                    style = MaterialTheme.typography.bodyLarge
                                )
                            }

                            val scope = listOfNotNull(
                                request.seasonsText,
                                "4K".takeIf { request.is4k == true }
                            ).joinToString(" in ")
                            if (scope.isNotEmpty()) {
                                Text(
                                    text = scope,
                                    color = PrimaryTeal,
                                    style = MaterialTheme.typography.bodyLarge
                                )
                            }

                            Text(
                                text = request.formattedDate,
                                color = TextSecondaryDark,
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }

                    if (openDetails != null) {
                        OutlinedButton(
                            onClick = openDetails,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = PrimaryTeal),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Rounded.Info, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("View title details", fontWeight = FontWeight.Bold)
                        }
                    }

                    if (uiState.canManageRequests && request.progress == RequestProgress.PENDING) {
                        // The list shows the undo, so go back there
                        DecisionButtons(
                            onApprove = {
                                viewModel.approveRequest(request.id)
                                onNavigateBack()
                            },
                            onDecline = {
                                if (uiState.serverConfig.serverType == ServerType.OMBI) {
                                    showDeclineDialog = true
                                } else {
                                    viewModel.declineRequest(request.id)
                                    onNavigateBack()
                                }
                            },
                            height = 52.dp
                        )
                    } else {
                        ProgressLabel(request.progress)
                    }

                    if (uiState.canCancel(request)) {
                        OutlinedButton(
                            onClick = {
                                viewModel.cancelRequest(request.id)
                                onNavigateBack()
                            },
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, DeclineButtonRed.copy(alpha = 0.6f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = DeclineRed),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Cancel request", fontWeight = FontWeight.Bold)
                        }
                    }

                    // Below the buttons, so a long text never pushes them off the screen
                    val overview = request.effectiveMedia?.overview
                    if (!overview.isNullOrEmpty()) {
                        Text(
                            text = overview,
                            color = TextPrimaryDark,
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }

                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }
}
