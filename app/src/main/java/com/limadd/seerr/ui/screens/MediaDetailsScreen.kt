package com.limadd.seerr.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.limadd.seerr.data.model.Cast
import com.limadd.seerr.data.model.Genre
import com.limadd.seerr.data.model.IssueType
import com.limadd.seerr.data.model.MediaDetails
import com.limadd.seerr.data.model.Season
import com.limadd.seerr.ui.components.MediaPosterCard
import com.limadd.seerr.ui.components.MediaDetailsSkeleton
import com.limadd.seerr.ui.components.RequestControls
import com.limadd.seerr.ui.components.color
import com.limadd.seerr.ui.state.MediaDetailsUiState
import com.limadd.seerr.ui.theme.ApproveGreen
import com.limadd.seerr.ui.theme.DarkBackground
import com.limadd.seerr.ui.theme.DarkSurface
import com.limadd.seerr.ui.theme.DarkSurfaceVariant
import com.limadd.seerr.ui.theme.DeclineRed
import com.limadd.seerr.ui.theme.PrimaryTeal
import com.limadd.seerr.ui.theme.SeerrTheme
import com.limadd.seerr.ui.theme.TextPrimaryDark
import com.limadd.seerr.ui.theme.TextSecondaryDark
import com.limadd.seerr.ui.viewmodel.MediaDetailsViewModel

@Composable
fun MediaDetailsScreen(
    mediaId: Int,
    mediaType: String,
    viewModel: MediaDetailsViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    onMediaClick: (Int, String) -> Unit = { _, _ -> },
    onMediaLongClick: (Int, String) -> Unit = { _, _ -> },
    onCastClick: (Int, String) -> Unit = { _, _ -> }
) {
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(mediaId, mediaType) {
        viewModel.loadMediaDetails(mediaId, mediaType)
    }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = DarkBackground
    ) {
        MediaDetailsContent(
            uiState = uiState,
            onToggleSeason = viewModel::toggleSeasonSelection,
            onToggleAllSeasons = viewModel::toggleAllSeasons,
            onToggle4k = viewModel::toggleIs4k,
            onSelectServer = viewModel::selectServer,
            onSelectProfile = viewModel::selectProfile,
            onSelectRootFolder = viewModel::selectRootFolder,
            onSubmitRequest = viewModel::submitRequest,
            onReportIssue = viewModel::reportIssue,
            onClearIssueStatus = viewModel::clearIssueStatus,
            onMediaClick = onMediaClick,
            onMediaLongClick = onMediaLongClick,
            onCastClick = onCastClick,
            onNavigateBack = onNavigateBack,
            onRetry = { viewModel.loadMediaDetails(mediaId, mediaType) }
        )
    }
}

@Composable
fun MediaDetailsContent(
    uiState: MediaDetailsUiState,
    onToggleSeason: (Int) -> Unit,
    onToggleAllSeasons: () -> Unit,
    onToggle4k: () -> Unit,
    onSubmitRequest: () -> Unit,
    onNavigateBack: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    onSelectServer: (Int) -> Unit = {},
    onSelectProfile: (Int) -> Unit = {},
    onSelectRootFolder: (String) -> Unit = {},
    onReportIssue: (IssueType, String) -> Unit = { _, _ -> },
    onClearIssueStatus: () -> Unit = {},
    onMediaClick: (Int, String) -> Unit = { _, _ -> },
    onMediaLongClick: (Int, String) -> Unit = { _, _ -> },
    onCastClick: (Int, String) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    var synopsisExpanded by rememberSaveable(uiState.mediaId, uiState.mediaType) {
        mutableStateOf(false)
    }
    var showIssueDialog by rememberSaveable(uiState.mediaId, uiState.mediaType) {
        mutableStateOf(false)
    }

    if (showIssueDialog) {
        ReportIssueDialog(
            title = uiState.mediaDetails?.displayTitle.orEmpty(),
            onSubmit = { type, message ->
                showIssueDialog = false
                onReportIssue(type, message)
            },
            onDismiss = { showIssueDialog = false }
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = DarkBackground
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when {
                uiState.isLoadingDetails -> MediaDetailsSkeleton()

                uiState.detailsError != null -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Text(
                                text = uiState.detailsError,
                                color = DeclineRed,
                                fontSize = 14.sp
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            OutlinedButton(onClick = onRetry) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Retry")
                            }
                        }
                    }
                }

                uiState.mediaDetails != null -> {
                    val details = uiState.mediaDetails
                    val posterUrl = details.getFullPosterUrl()
                    val backdropUrl = details.getFullBackdropUrl()

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                    ) {
                        // Header Backdrop + Floating Poster Layout
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(260.dp)
                        ) {
                            if (!backdropUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = ImageRequest.Builder(context)
                                        .data(backdropUrl)
                                        .crossfade(true)
                                        .build(),
                                    contentDescription = details.displayTitle,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                colors = listOf(Color(0xFF2D3748), DarkBackground)
                                            )
                                        )
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(
                                                Color.Black.copy(alpha = 0.3f),
                                                DarkBackground.copy(alpha = 0.85f),
                                                DarkBackground
                                            )
                                        )
                                    )
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .align(Alignment.BottomStart)
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.Bottom
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    shadowElevation = 8.dp,
                                    color = DarkSurfaceVariant,
                                    modifier = Modifier
                                        .width(110.dp)
                                        .aspectRatio(0.68f)
                                ) {
                                    if (!posterUrl.isNullOrBlank()) {
                                        AsyncImage(
                                            model = ImageRequest.Builder(context)
                                                .data(posterUrl)
                                                .crossfade(true)
                                                .build(),
                                            contentDescription = details.displayTitle,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier.fillMaxSize(),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = if (uiState.mediaType == "tv") Icons.Rounded.Tv else Icons.Rounded.Movie,
                                                contentDescription = null,
                                                tint = PrimaryTeal,
                                                modifier = Modifier.size(36.dp)
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.width(16.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = details.displayTitle,
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimaryDark,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )

                                    Spacer(modifier = Modifier.height(4.dp))

                                    val metadataItems = mutableListOf<String>()
                                    if (details.releaseYear != "N/A") metadataItems.add(details.releaseYear)
                                    details.genres?.firstOrNull()?.name?.let { metadataItems.add(it) }
                                    if (details.formattedRuntime.isNotBlank()) metadataItems.add(details.formattedRuntime)

                                    if (metadataItems.isNotEmpty()) {
                                        Text(
                                            text = metadataItems.joinToString(" · "),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = TextSecondaryDark
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(8.dp))

                                    val availability = uiState.availability
                                    Surface(
                                        shape = RoundedCornerShape(20.dp),
                                        color = availability.color
                                    ) {
                                        Text(
                                            text = availability.label,
                                            color = Color.Black,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Main Content Sections
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(20.dp)
                        ) {
                            // External quick links (Trailer, IMDb, TMDB)
                            val trailerUrl = details.trailerUrl
                            val imdbUrl = details.imdbUrl
                            val tmdbUrl = details.tmdbUrl(uiState.mediaType)
                            if (trailerUrl != null || imdbUrl != null || tmdbUrl != null) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (trailerUrl != null) {
                                        item {
                                            ExternalLinkPill(
                                                label = "Watch Trailer",
                                                icon = Icons.Rounded.PlayArrow,
                                                accent = PrimaryTeal,
                                                onClick = { openExternalUrl(context, trailerUrl) }
                                            )
                                        }
                                    }
                                    if (imdbUrl != null) {
                                        item {
                                            ExternalLinkPill(
                                                label = "IMDb",
                                                icon = Icons.AutoMirrored.Rounded.OpenInNew,
                                                accent = TextPrimaryDark,
                                                onClick = { openExternalUrl(context, imdbUrl) }
                                            )
                                        }
                                    }
                                    if (tmdbUrl != null) {
                                        item {
                                            ExternalLinkPill(
                                                label = "TMDB",
                                                icon = Icons.AutoMirrored.Rounded.OpenInNew,
                                                accent = TextPrimaryDark,
                                                onClick = { openExternalUrl(context, tmdbUrl) }
                                            )
                                        }
                                    }
                                }
                            }

                            // Synopsis Section
                            if (!details.overview.isNullOrBlank()) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = "Synopsis",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimaryDark
                                    )

                                    val overview = details.overview
                                    val shouldTruncate = (overview.length > 200) && !synopsisExpanded

                                    Text(
                                        text = if (shouldTruncate) overview.take(200) + "..." else overview,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = TextPrimaryDark
                                    )

                                    if (overview.length > 200) {
                                        TextButton(
                                            onClick = { synopsisExpanded = !synopsisExpanded },
                                            contentPadding = PaddingValues(0.dp)
                                        ) {
                                            Text(
                                                text = if (synopsisExpanded) "Show less" else "Read more",
                                                color = PrimaryTeal,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }

                            RequestControls(
                                uiState = uiState,
                                onToggleSeason = onToggleSeason,
                                onToggleAllSeasons = onToggleAllSeasons,
                                onToggle4k = onToggle4k,
                                onSelectServer = onSelectServer,
                                onSelectProfile = onSelectProfile,
                                onSelectRootFolder = onSelectRootFolder,
                                onSubmitRequest = onSubmitRequest
                            )

                            if (uiState.canReportIssue) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedButton(
                                        onClick = {
                                            onClearIssueStatus()
                                            showIssueDialog = true
                                        },
                                        enabled = !uiState.isReportingIssue,
                                        shape = RoundedCornerShape(50),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(Icons.Rounded.ReportProblem, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = if (uiState.isReportingIssue) "Sending report…" else "Report an issue",
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    if (uiState.issueReportSuccess) {
                                        Text(
                                            text = "Issue reported. Thank you!",
                                            color = ApproveGreen,
                                            style = MaterialTheme.typography.bodyMedium,
                                            modifier = Modifier.align(Alignment.CenterHorizontally)
                                        )
                                    }
                                    uiState.issueReportError?.let { error ->
                                        Text(
                                            text = error,
                                            color = DeclineRed,
                                            style = MaterialTheme.typography.bodyMedium,
                                            modifier = Modifier.align(Alignment.CenterHorizontally)
                                        )
                                    }
                                }
                            }

                            // Cast Section
                            val castList = details.credits?.cast
                            if (!castList.isNullOrEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(
                                        text = "Cast",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimaryDark
                                    )

                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        items(castList.take(10)) { castMember ->
                                            CastCard(
                                                cast = castMember,
                                                onClick = castMember.id?.takeIf { it > 0 }?.let { personId ->
                                                    { onCastClick(personId, castMember.name.orEmpty()) }
                                                }
                                            )
                                        }
                                    }
                                }
                            }

                            // Recommendations / Similar Section
                            if (uiState.recommendations.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(
                                        text = "More Like This",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimaryDark
                                    )

                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        items(uiState.recommendations) { rec ->
                                            MediaPosterCard(
                                                media = rec,
                                                onClick = { rec.id?.takeIf { it > 0 }?.let { onMediaClick(it, rec.effectiveMediaType) } },
                                                onLongClick = { rec.id?.takeIf { it > 0 }?.let { onMediaLongClick(it, rec.effectiveMediaType) } },
                                                modifier = Modifier.width(136.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(24.dp))
                        }
                    }
                }
            }

            IconButton(
                onClick = onNavigateBack,
                modifier = Modifier
                    .padding(start = 16.dp, top = 16.dp)
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.6f))
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White
                )
            }
        }
    }
}

@Composable
private fun ExternalLinkPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = DarkSurface
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            Text(text = label, color = accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun ReportIssueDialog(
    title: String,
    onSubmit: (IssueType, String) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedType by rememberSaveable { mutableStateOf(IssueType.VIDEO) }
    var message by rememberSaveable { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Report an issue", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Describe the problem with $title.")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(IssueType.entries) { type ->
                        FilterChip(
                            selected = type == selectedType,
                            onClick = { selectedType = type },
                            label = { Text(type.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = DarkSurfaceVariant,
                                labelColor = TextPrimaryDark,
                                selectedContainerColor = PrimaryTeal,
                                selectedLabelColor = Color.Black
                            ),
                            border = null
                        )
                    }
                }
                OutlinedTextField(
                    value = message,
                    onValueChange = { message = it },
                    label = { Text("What's wrong?") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSubmit(selectedType, message) },
                enabled = message.isNotBlank()
            ) {
                Text("Send", color = PrimaryTeal, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextPrimaryDark)
            }
        },
        containerColor = DarkSurface,
        titleContentColor = TextPrimaryDark,
        textContentColor = TextSecondaryDark
    )
}

private fun openExternalUrl(context: android.content.Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
    } catch (_: ActivityNotFoundException) {
        // Ignore if no app can open external URLs (e.g. minimal TV device)
    }
}

@Composable
fun CastCard(
    cast: Cast,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val profileUrl = cast.getFullProfileUrl()

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .width(88.dp)
            .clip(RoundedCornerShape(12.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 4.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = DarkSurfaceVariant,
            modifier = Modifier.size(72.dp)
        ) {
            if (!profileUrl.isNullOrBlank()) {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(profileUrl)
                        .crossfade(true)
                        .build(),
                    contentDescription = cast.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = cast.name?.take(1) ?: "?",
                        color = TextPrimaryDark,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = cast.name ?: "Actor",
            style = MaterialTheme.typography.labelMedium,
            color = TextPrimaryDark,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        if (!cast.character.isNullOrBlank()) {
            Text(
                text = cast.character,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondaryDark,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Preview(name = "Media Details Content Preview")
@Composable
fun MediaDetailsContentPreview() {
    SeerrTheme {
        MediaDetailsContent(
            uiState = MediaDetailsUiState(
                mediaDetails = MediaDetails(
                    id = 1,
                    title = "Dune: Part Two",
                    releaseDate = "2024-03-01",
                    runtime = 166,
                    overview = "Paul Atreides unites with Chani and the Fremen while seeking revenge against the conspirators who destroyed his family.",
                    genres = listOf(Genre(id = 1, name = "Sci-Fi")),
                    seasons = listOf(
                        Season(id = 1, seasonNumber = 1, name = "Season 1"),
                        Season(id = 2, seasonNumber = 2, name = "Season 2")
                    )
                ),
                mediaType = "movie"
            ),
            onToggleSeason = {},
            onToggleAllSeasons = {},
            onToggle4k = {},
            onSubmitRequest = {},
            onNavigateBack = {},
            onRetry = {}
        )
    }
}
