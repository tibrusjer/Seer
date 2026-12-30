package com.limadd.seerr.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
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
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.limadd.seerr.data.model.Cast
import com.limadd.seerr.data.model.Genre
import com.limadd.seerr.data.model.MediaDetails
import com.limadd.seerr.data.model.MediaInfo
import com.limadd.seerr.data.model.Season
import com.limadd.seerr.ui.components.RequestControls
import com.limadd.seerr.ui.state.MediaDetailsUiState
import com.limadd.seerr.ui.theme.ApproveGreen
import com.limadd.seerr.ui.theme.DarkBackground
import com.limadd.seerr.ui.theme.DarkSurfaceVariant
import com.limadd.seerr.ui.theme.DeclineRed
import com.limadd.seerr.ui.theme.PlexYellow
import com.limadd.seerr.ui.theme.PrimaryTeal
import com.limadd.seerr.ui.theme.ProgressBlue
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
    modifier: Modifier = Modifier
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
            onSubmitRequest = viewModel::submitRequest,
            onNavigateBack = onNavigateBack,
            onRetry = { viewModel.loadMediaDetails(mediaId, mediaType) }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MediaDetailsContent(
    uiState: MediaDetailsUiState,
    onToggleSeason: (Int) -> Unit,
    onToggleAllSeasons: () -> Unit,
    onToggle4k: () -> Unit,
    onSubmitRequest: () -> Unit,
    onNavigateBack: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    var synopsisExpanded by remember { mutableStateOf(false) }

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
                uiState.isLoadingDetails -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = PrimaryTeal)
                    }
                }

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
                            // Backdrop Image
                            if (!backdropUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = ImageRequest.Builder(LocalContext.current)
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

                            // Dark Gradient Overlay at bottom of backdrop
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

                            // Floating Poster + Main Details Header
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .align(Alignment.BottomStart)
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.Bottom
                            ) {
                                // Poster Image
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
                                            model = ImageRequest.Builder(LocalContext.current)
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

                                // Title & Quick Metadata
                                Column(
                                    modifier = Modifier.weight(1f)
                                ) {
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

                                    // Media Status Badge
                                    val (statusText, statusBg) = getMediaDetailsStatusInfo(details.mediaInfo)
                                    Surface(
                                        shape = RoundedCornerShape(20.dp),
                                        color = statusBg
                                    ) {
                                        Text(
                                            text = statusText,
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
                            // Synopsis Section
                            if (!details.overview.isNullOrBlank()) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "Synopsis",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimaryDark
                                    )

                                    val overview = details.overview
                                    val shouldTruncate = overview.length > 200 && !synopsisExpanded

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
                                onSubmitRequest = onSubmitRequest
                            )

                            // Cast Section
                            val castList = details.credits?.cast
                            if (!castList.isNullOrEmpty()) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "Cast",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimaryDark
                                    )

                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        items(castList.take(10)) { castMember ->
                                            CastCard(cast = castMember)
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(24.dp))
                        }
                    }
                }
            }

            // Outside the content, so it is also there while loading, after an error and when scrolled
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
fun CastCard(
    cast: Cast,
    modifier: Modifier = Modifier
) {
    val profileUrl = cast.getFullProfileUrl()

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.width(88.dp)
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

private fun getMediaDetailsStatusInfo(mediaInfo: MediaInfo?): Pair<String, Color> {
    return when (mediaInfo?.status) {
        6 -> Pair("Blocklisted", DeclineRed)
        5 -> Pair("Available", ApproveGreen)
        4 -> Pair("Partially Available", ProgressBlue)
        3 -> Pair("Processing", ProgressBlue)
        2 -> Pair("Pending Approval", PlexYellow)
        // 1 means unknown, e.g. after a declined request, and 7 means deleted
        else -> Pair("Not Requested", TextSecondaryDark)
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
