package com.limadd.seerr.ui.screens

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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.limadd.seerr.data.model.MediaInfo
import com.limadd.seerr.data.model.MediaResult
import com.limadd.seerr.ui.state.DiscoverUiState
import com.limadd.seerr.ui.theme.ApproveGreen
import com.limadd.seerr.ui.theme.DarkBackground
import com.limadd.seerr.ui.theme.DarkSurface
import com.limadd.seerr.ui.theme.DarkSurfaceVariant
import com.limadd.seerr.ui.theme.DeclineRed
import com.limadd.seerr.ui.theme.PrimaryTeal
import com.limadd.seerr.ui.theme.SeerrTheme
import com.limadd.seerr.ui.theme.TextPrimaryDark
import com.limadd.seerr.ui.theme.TextSecondaryDark
import com.limadd.seerr.ui.viewmodel.DiscoverViewModel

enum class DiscoverCategory(val label: String) {
    TRENDING("Trending"),
    MOVIES("Movies"),
    TV_SHOWS("TV Shows"),
    ALL("All")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiscoverScreen(
    viewModel: DiscoverViewModel,
    onMediaClick: (Int, String) -> Unit,
    onOpenServerConfig: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()

    Surface(
        modifier = modifier.fillMaxSize(),
        color = DarkBackground
    ) {
        DiscoverContent(
            uiState = uiState,
            searchQuery = searchQuery,
            onSearchQueryChange = viewModel::onSearchQueryChanged,
            onSearchSubmit = viewModel::searchMedia,
            onClearSearch = viewModel::clearSearch,
            onRefresh = viewModel::loadDiscoverMedia,
            onMediaClick = onMediaClick,
            onOpenServerConfig = onOpenServerConfig
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiscoverContent(
    uiState: DiscoverUiState,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onSearchSubmit: (String) -> Unit,
    onClearSearch: () -> Unit,
    onRefresh: () -> Unit,
    onMediaClick: (Int, String) -> Unit,
    onOpenServerConfig: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedCategory by remember { mutableStateOf(DiscoverCategory.TRENDING) }
    val keyboardController = LocalSoftwareKeyboardController.current

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = DarkBackground,
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(DarkBackground)
                    .padding(top = 12.dp, bottom = 8.dp, start = 16.dp, end = 16.dp)
            ) {
                // Top row with Search Bar and Settings button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp),
                        placeholder = {
                            Text(
                                "Search media...",
                                color = TextSecondaryDark,
                                fontSize = 14.sp
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = "Search",
                                tint = PrimaryTeal
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = onClearSearch) {
                                    Icon(
                                        imageVector = Icons.Rounded.Clear,
                                        contentDescription = "Clear search",
                                        tint = TextSecondaryDark
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = {
                            keyboardController?.hide()
                            onSearchSubmit(searchQuery)
                        }),
                        shape = RoundedCornerShape(26.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PrimaryTeal,
                            unfocusedBorderColor = DarkSurfaceVariant,
                            focusedContainerColor = DarkSurface,
                            unfocusedContainerColor = DarkSurface,
                            focusedTextColor = TextPrimaryDark,
                            unfocusedTextColor = TextPrimaryDark
                        )
                    )

                    Spacer(modifier = Modifier.width(10.dp))

                    IconButton(
                        onClick = onOpenServerConfig,
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(DarkSurface)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AccountCircle,
                            contentDescription = "Settings",
                            tint = TextPrimaryDark,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                // Category Chips Row (Only visible when not actively searching)
                if (!uiState.isSearching) {
                    Spacer(modifier = Modifier.height(12.dp))
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(DiscoverCategory.entries) { category ->
                            val isSelected = category == selectedCategory
                            FilterChip(
                                selected = isSelected,
                                onClick = { selectedCategory = category },
                                label = {
                                    Text(
                                        text = category.label,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 13.sp
                                    )
                                },
                                shape = RoundedCornerShape(20.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = PrimaryTeal,
                                    selectedLabelColor = Color.Black,
                                    containerColor = DarkSurface,
                                    labelColor = TextSecondaryDark
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = isSelected,
                                    borderColor = DarkSurfaceVariant,
                                    selectedBorderColor = PrimaryTeal
                                )
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = uiState.isDiscoverLoading || uiState.isSearchLoading,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when {
                // Active Search View
                uiState.isSearching -> {
                    if (uiState.isSearchLoading) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(color = PrimaryTeal)
                                Spacer(modifier = Modifier.height(12.dp))
                                Text("Searching media...", color = TextSecondaryDark)
                            }
                        }
                    } else if (uiState.searchError != null) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(24.dp)
                            ) {
                                Text(
                                    text = uiState.searchError,
                                    color = DeclineRed,
                                    fontSize = 14.sp
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                OutlinedButton(onClick = { onSearchSubmit(searchQuery) }) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Retry")
                                }
                            }
                        }
                    } else if (uiState.searchResults.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No results found for \"$searchQuery\"",
                                color = TextSecondaryDark,
                                fontSize = 15.sp
                            )
                        }
                    } else {
                        Column(modifier = Modifier.fillMaxSize()) {
                            Text(
                                text = "Search Results (${uiState.searchResults.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimaryDark,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                            MediaGrid(
                                items = uiState.searchResults,
                                onMediaClick = onMediaClick
                            )
                        }
                    }
                }

                // Discover Main Content Grid
                uiState.isDiscoverLoading && uiState.trending.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = PrimaryTeal)
                    }
                }

                uiState.discoverError != null && uiState.trending.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Text(
                                text = uiState.discoverError,
                                color = DeclineRed,
                                fontSize = 14.sp
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            OutlinedButton(onClick = onRefresh) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Retry")
                            }
                        }
                    }
                }

                else -> {
                    val displayedList = when (selectedCategory) {
                        DiscoverCategory.TRENDING -> uiState.trending
                        DiscoverCategory.MOVIES -> uiState.popularMovies.ifEmpty { uiState.trending.filter { it.effectiveMediaType == "movie" } }
                        DiscoverCategory.TV_SHOWS -> uiState.popularTv.ifEmpty { uiState.trending.filter { it.effectiveMediaType == "tv" } }
                        DiscoverCategory.ALL -> (uiState.trending + uiState.popularMovies + uiState.popularTv).distinctBy { it.id }
                    }

                    Column(modifier = Modifier.fillMaxSize()) {
                        Text(
                            text = when (selectedCategory) {
                                DiscoverCategory.TRENDING -> "Trending Movies & TV"
                                DiscoverCategory.MOVIES -> "Popular Movies"
                                DiscoverCategory.TV_SHOWS -> "Popular TV Shows"
                                DiscoverCategory.ALL -> "Discover All Media"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimaryDark,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )

                        if (displayedList.isEmpty()) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "No media available in this section",
                                    color = TextSecondaryDark
                                )
                            }
                        } else {
                            MediaGrid(
                                items = displayedList,
                                onMediaClick = onMediaClick
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MediaGrid(
    items: List<MediaResult>,
    onMediaClick: (Int, String) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier.fillMaxSize()
    ) {
        items(items, key = { "${it.effectiveMediaType}_${it.id ?: 0}" }) { media ->
            MediaPosterCard(
                media = media,
                onClick = {
                    val mediaId = media.id ?: 0
                    if (mediaId > 0) {
                        onMediaClick(mediaId, media.effectiveMediaType)
                    }
                }
            )
        }
    }
}

@Composable
fun MediaPosterCard(
    media: MediaResult,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val posterUrl = media.getFullPosterUrl()
    val mediaInfo = media.mediaInfo

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.68f)
                    .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                    .background(DarkSurfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                if (!posterUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(posterUrl)
                            .crossfade(true)
                            .build(),
                        contentDescription = media.displayTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    // Gradient placeholder card if image is not available
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color(0xFF2D3748),
                                        Color(0xFF1A202C)
                                    )
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Icon(
                                imageVector = if (media.effectiveMediaType == "tv") Icons.Rounded.Tv else Icons.Rounded.Movie,
                                contentDescription = null,
                                tint = PrimaryTeal,
                                modifier = Modifier.size(36.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = media.displayTitle,
                                color = TextPrimaryDark,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Media Type Badge (Top Left)
                Surface(
                    shape = RoundedCornerShape(bottomEnd = 10.dp, topStart = 16.dp),
                    color = Color.Black.copy(alpha = 0.65f),
                    modifier = Modifier.align(Alignment.TopStart)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (media.effectiveMediaType == "tv") Icons.Rounded.Tv else Icons.Rounded.Movie,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (media.effectiveMediaType == "tv") "TV" else "Movie",
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Media Status Badge Overlay (Top Right)
                val (statusText, statusBg) = getMediaStatusInfo(mediaInfo)
                if (statusText != null) {
                    Surface(
                        shape = RoundedCornerShape(bottomStart = 10.dp, topEnd = 16.dp),
                        color = statusBg,
                        modifier = Modifier.align(Alignment.TopEnd)
                    ) {
                        Text(
                            text = statusText,
                            color = Color.Black,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Title & Year Section
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp)
            ) {
                Text(
                    text = media.displayTitle,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimaryDark,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                val year = (media.releaseDate ?: media.firstAirDate)?.take(4) ?: ""
                if (year.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = year,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondaryDark
                    )
                }
            }
        }
    }
}

private fun getMediaStatusInfo(mediaInfo: MediaInfo?): Pair<String?, Color> {
    if (mediaInfo == null) return Pair(null, Color.Transparent)
    return when (mediaInfo.status) {
        5 -> Pair("Available", ApproveGreen)
        4 -> Pair("Partially", Color(0xFF3B82F6))
        3 -> Pair("Processing", Color(0xFF3B82F6))
        2 -> Pair("Pending", Color(0xFFE5A00D))
        1 -> Pair("Requested", Color(0xFFEC4899))
        else -> if (mediaInfo.id != null) Pair("Requested", PrimaryTeal) else Pair(null, Color.Transparent)
    }
}

@Preview(name = "Discover Screen Content Preview")
@Composable
fun DiscoverContentPreview() {
    SeerrTheme {
        DiscoverContent(
            uiState = DiscoverUiState(
                trending = listOf(
                    MediaResult(id = 1, title = "Dune: Part Two", mediaType = "movie", releaseDate = "2024-03-01"),
                    MediaResult(id = 2, title = "Barbie", mediaType = "movie", releaseDate = "2023-07-21"),
                    MediaResult(id = 3, name = "The Bear", mediaType = "tv", firstAirDate = "2022-06-23")
                )
            ),
            searchQuery = "",
            onSearchQueryChange = {},
            onSearchSubmit = {},
            onClearSearch = {},
            onRefresh = {},
            onMediaClick = { _, _ -> },
            onOpenServerConfig = {}
        )
    }
}
