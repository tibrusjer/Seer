package com.limadd.seerr.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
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
            onSelectAllSeasons = viewModel::selectAllSeasons,
            onToggle4k = viewModel::toggleIs4k,
            onSubmitRequest = viewModel::submitRequest,
            onNavigateBack = onNavigateBack,
            onRetry = { viewModel.loadMediaDetails(mediaId, mediaType) }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MediaDetailsContent(
    uiState: MediaDetailsUiState,
    onToggleSeason: (Int) -> Unit,
    onSelectAllSeasons: (List<Int>) -> Unit,
    onToggle4k: () -> Unit,
    onSubmitRequest: () -> Unit,
    onNavigateBack: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val snackbarHostState = remember { SnackbarHostState() }
    var synopsisExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.requestSubmissionSuccess) {
        if (uiState.requestSubmissionSuccess) {
            snackbarHostState.showSnackbar("Media request submitted successfully!")
        }
    }

    LaunchedEffect(uiState.requestSubmissionError) {
        uiState.requestSubmissionError?.let { err ->
            snackbarHostState.showSnackbar(err)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = DarkBackground,
        snackbarHost = { SnackbarHost(snackbarHostState) }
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

                            // Top Back Button
                            IconButton(
                                onClick = onNavigateBack,
                                modifier = Modifier
                                    .padding(top = 16.dp, start = 16.dp)
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.6f))
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Back",
                                    tint = Color.White
                                )
                            }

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
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSecondaryDark,
                                        lineHeight = 20.sp
                                    )

                                    if (overview.length > 200) {
                                        Text(
                                            text = if (synopsisExpanded) "Show less" else "Read more",
                                            color = Color(0xFFA855F7),
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            modifier = Modifier.clickable { synopsisExpanded = !synopsisExpanded }
                                        )
                                    }
                                }
                            }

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

                            // TV Show Season Options Section
                            if (uiState.mediaType == "tv" && !details.seasons.isNullOrEmpty()) {
                                val validSeasons = details.seasons.filter { (it.seasonNumber ?: 0) > 0 }
                                val allSeasonNumbers = validSeasons.mapNotNull { it.seasonNumber }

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
                                                text = "Select Seasons",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = TextPrimaryDark
                                            )

                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.clickable { onSelectAllSeasons(allSeasonNumbers) }
                                            ) {
                                                Checkbox(
                                                    checked = uiState.isSelectAllSeasons,
                                                    onCheckedChange = { onSelectAllSeasons(allSeasonNumbers) },
                                                    colors = CheckboxDefaults.colors(
                                                        checkedColor = PrimaryTeal,
                                                        checkmarkColor = Color.Black
                                                    )
                                                )
                                                Text(
                                                    text = "Select All",
                                                    color = TextPrimaryDark,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Medium
                                                )
                                            }
                                        }

                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            validSeasons.forEach { season ->
                                                val seasonNum = season.seasonNumber ?: return@forEach
                                                val isSelected = uiState.selectedSeasons.contains(seasonNum)

                                                Surface(
                                                    shape = RoundedCornerShape(12.dp),
                                                    color = if (isSelected) PrimaryTeal.copy(alpha = 0.2f) else DarkSurfaceVariant,
                                                    border = BorderStroke(
                                                        width = 1.dp,
                                                        color = if (isSelected) PrimaryTeal else DarkSurfaceVariant
                                                    ),
                                                    modifier = Modifier.clickable { onToggleSeason(seasonNum) }
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Checkbox(
                                                            checked = isSelected,
                                                            onCheckedChange = { onToggleSeason(seasonNum) },
                                                            colors = CheckboxDefaults.colors(
                                                                checkedColor = PrimaryTeal,
                                                                checkmarkColor = Color.Black
                                                            ),
                                                            modifier = Modifier.size(20.dp)
                                                        )
                                                        Spacer(modifier = Modifier.width(6.dp))
                                                        Text(
                                                            text = season.name ?: "Season $seasonNum",
                                                            color = if (isSelected) PrimaryTeal else TextPrimaryDark,
                                                            fontSize = 13.sp,
                                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // 4K Toggle Switch Card
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = DarkSurface)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Rounded.HighQuality,
                                            contentDescription = "4K Quality",
                                            tint = PrimaryTeal,
                                            modifier = Modifier.size(24.dp)
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column {
                                            Text(
                                                text = "Request in 4K",
                                                style = MaterialTheme.typography.bodyLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = TextPrimaryDark
                                            )
                                            Text(
                                                text = "Submit request for 4K quality profile",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = TextSecondaryDark
                                            )
                                        }
                                    }

                                    Switch(
                                        checked = uiState.is4k,
                                        onCheckedChange = { onToggle4k() },
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = Color.Black,
                                            checkedTrackColor = PrimaryTeal
                                        )
                                    )
                                }
                            }

                            // Main Request Media Button
                            Button(
                                onClick = onSubmitRequest,
                                enabled = !uiState.isSubmittingRequest && (uiState.mediaType != "tv" || uiState.selectedSeasons.isNotEmpty() || details.seasons.isNullOrEmpty()),
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFFA855F7), // Vibrant Purple per mockup
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                            ) {
                                if (uiState.isSubmittingRequest) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(22.dp),
                                        color = Color.White,
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Submitting Request...")
                                } else if (uiState.requestSubmissionSuccess) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Requested!", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                } else {
                                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (uiState.mediaType == "tv" && uiState.selectedSeasons.isNotEmpty()) {
                                            "Request Selected Seasons (${uiState.selectedSeasons.size})"
                                        } else {
                                            "Request Media"
                                        },
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(24.dp))
                        }
                    }
                }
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
        modifier = modifier.width(72.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = DarkSurfaceVariant,
            modifier = Modifier.size(60.dp)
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
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = TextPrimaryDark,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        if (!cast.character.isNullOrBlank()) {
            Text(
                text = cast.character,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondaryDark,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun getMediaDetailsStatusInfo(mediaInfo: MediaInfo?): Pair<String, Color> {
    if (mediaInfo == null) return Pair("Not Requested", TextSecondaryDark.copy(alpha = 0.2f))
    return when (mediaInfo.status) {
        5 -> Pair("Available", ApproveGreen)
        4 -> Pair("Partially Available", Color(0xFF3B82F6))
        3 -> Pair("Processing", Color(0xFF3B82F6))
        2 -> Pair("Pending Approval", Color(0xFFE5A00D))
        1 -> Pair("Requested", Color(0xFFEC4899))
        else -> Pair("Requested", PrimaryTeal)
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
            onSelectAllSeasons = {},
            onToggle4k = {},
            onSubmitRequest = {},
            onNavigateBack = {},
            onRetry = {}
        )
    }
}
