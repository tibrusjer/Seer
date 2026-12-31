package com.limadd.seerr.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.limadd.seerr.data.model.Genre
import com.limadd.seerr.data.model.MediaInfo
import com.limadd.seerr.data.model.MediaResult
import com.limadd.seerr.data.model.MediaStatus
import com.limadd.seerr.ui.components.DiscoverSkeleton
import com.limadd.seerr.ui.state.DiscoverUiState
import com.limadd.seerr.ui.theme.ApproveGreen
import com.limadd.seerr.ui.theme.DarkBackground
import com.limadd.seerr.ui.theme.DarkSurface
import com.limadd.seerr.ui.theme.DarkSurfaceVariant
import com.limadd.seerr.ui.theme.DeclineRed
import com.limadd.seerr.ui.theme.PlexYellow
import com.limadd.seerr.ui.theme.PrimaryTeal
import com.limadd.seerr.ui.theme.ProgressBlue
import com.limadd.seerr.ui.theme.SeerrTheme
import com.limadd.seerr.ui.theme.TextPrimaryDark
import com.limadd.seerr.ui.theme.TextSecondaryDark
import com.limadd.seerr.ui.viewmodel.DiscoverViewModel
import kotlinx.coroutines.flow.distinctUntilChanged

/** The tabs that browse media. They share their data and search. */
enum class DiscoverSection {
    HOME,
    MOVIES,
    TV
}

@Composable
fun DiscoverScreen(
    viewModel: DiscoverViewModel,
    section: DiscoverSection,
    onMediaClick: (Int, String) -> Unit,
    onMediaLongClick: (Int, String) -> Unit,
    modifier: Modifier = Modifier,
    bottomPadding: PaddingValues = PaddingValues()
) {
    val uiState by viewModel.uiState.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()

    DiscoverContent(
        uiState = uiState,
        section = section,
        searchQuery = searchQuery,
        onSearchQueryChange = viewModel::onSearchQueryChanged,
        onSearchSubmit = { query -> viewModel.searchMedia(query, saveToHistory = true) },
        onClearSearch = viewModel::clearSearch,
        onClearRecentSearches = viewModel::clearRecentSearches,
        onRefresh = viewModel::loadDiscoverMedia,
        onMediaClick = onMediaClick,
        onMediaLongClick = onMediaLongClick,
        onSelectMovieGenre = viewModel::selectMovieGenre,
        onSelectTvGenre = viewModel::selectTvGenre,
        onLoadMoreMovies = viewModel::loadNextMoviesPage,
        onLoadMoreTv = viewModel::loadNextTvPage,
        onLoadMoreSearch = viewModel::loadNextSearchPage,
        bottomPadding = bottomPadding,
        modifier = modifier
    )
}

@Composable
fun DiscoverContent(
    uiState: DiscoverUiState,
    section: DiscoverSection,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onSearchSubmit: (String) -> Unit,
    onClearSearch: () -> Unit,
    onRefresh: () -> Unit,
    onMediaClick: (Int, String) -> Unit,
    onMediaLongClick: (Int, String) -> Unit,
    modifier: Modifier = Modifier,
    onClearRecentSearches: () -> Unit = {},
    onSelectMovieGenre: (Int?) -> Unit = {},
    onSelectTvGenre: (Int?) -> Unit = {},
    onLoadMoreMovies: () -> Unit = {},
    onLoadMoreTv: () -> Unit = {},
    onLoadMoreSearch: () -> Unit = {},
    bottomPadding: PaddingValues = PaddingValues()
) {
    var isSearchOpen by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(uiState.openSearchSignal) {
        if (uiState.openSearchSignal > 0) isSearchOpen = true
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(DarkBackground)
    ) {
        if (isSearchOpen) {
            val closeSearch = {
                isSearchOpen = false
                onClearSearch()
            }
            BackHandler(onBack = closeSearch)
            SearchContent(
                uiState = uiState,
                searchQuery = searchQuery,
                onSearchQueryChange = onSearchQueryChange,
                onSearchSubmit = onSearchSubmit,
                onClearSearch = onClearSearch,
                onClearRecentSearches = onClearRecentSearches,
                onClose = closeSearch,
                onMediaClick = onMediaClick,
                onMediaLongClick = onMediaLongClick,
                onLoadMore = onLoadMoreSearch,
                bottomPadding = bottomPadding
            )
        } else {
            PullToRefreshBox(
                isRefreshing = uiState.isDiscoverLoading,
                onRefresh = onRefresh,
                modifier = Modifier.fillMaxSize()
            ) {
                when (section) {
                    DiscoverSection.HOME -> HomeSections(uiState, onRefresh, onMediaClick, onMediaLongClick, bottomPadding)
                    DiscoverSection.MOVIES -> CategoryGrid(
                        title = if (uiState.selectedMovieGenreId == null) "Popular Movies" else {
                            uiState.movieGenres.firstOrNull { it.id == uiState.selectedMovieGenreId }?.name ?: "Movies"
                        },
                        items = uiState.popularMovies,
                        genres = uiState.movieGenres,
                        selectedGenreId = uiState.selectedMovieGenreId,
                        onSelectGenre = onSelectMovieGenre,
                        uiState = uiState,
                        onRefresh = onRefresh,
                        onMediaClick = onMediaClick,
                        onMediaLongClick = onMediaLongClick,
                        canLoadMore = uiState.canLoadMoreMovies,
                        isLoadingMore = uiState.isLoadingMoreMovies,
                        onLoadMore = onLoadMoreMovies,
                        bottomPadding = bottomPadding
                    )
                    DiscoverSection.TV -> CategoryGrid(
                        title = if (uiState.selectedTvGenreId == null) "Popular TV Shows" else {
                            uiState.tvGenres.firstOrNull { it.id == uiState.selectedTvGenreId }?.name ?: "TV Shows"
                        },
                        items = uiState.popularTv,
                        genres = uiState.tvGenres,
                        selectedGenreId = uiState.selectedTvGenreId,
                        onSelectGenre = onSelectTvGenre,
                        uiState = uiState,
                        onRefresh = onRefresh,
                        onMediaClick = onMediaClick,
                        onMediaLongClick = onMediaLongClick,
                        canLoadMore = uiState.canLoadMoreTv,
                        isLoadingMore = uiState.isLoadingMoreTv,
                        onLoadMore = onLoadMoreTv,
                        bottomPadding = bottomPadding
                    )
                }
            }

            // Keeps the status bar readable when posters scroll underneath it
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(DarkBackground.copy(alpha = 0.9f), Color.Transparent)))
                    .statusBarsPadding()
                    .height(12.dp)
            )

            Surface(
                onClick = { isSearchOpen = true },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 8.dp, end = 16.dp)
                    .size(48.dp),
                shape = CircleShape,
                color = DarkSurface.copy(alpha = 0.8f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.15f))
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Search",
                        tint = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeSections(
    uiState: DiscoverUiState,
    onRefresh: () -> Unit,
    onMediaClick: (Int, String) -> Unit,
    onMediaLongClick: (Int, String) -> Unit,
    bottomPadding: PaddingValues
) {
    if (uiState.isDiscoverLoading && uiState.trending.isEmpty()) {
        DiscoverSkeleton(bottomPadding = bottomPadding)
        return
    }
    if (uiState.discoverError != null && uiState.trending.isEmpty()) {
        ErrorMessage(message = uiState.discoverError, onRetry = onRefresh)
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = bottomPadding
    ) {
        item(key = "featured") {
            FeaturedPager(
                items = uiState.featured,
                onMediaClick = onMediaClick,
                onMediaLongClick = onMediaLongClick,
                modifier = Modifier.fillParentMaxHeight(0.62f)
            )
        }
        item(key = "requested") {
            MediaRow(
                title = "Recently Requested",
                items = uiState.recentlyRequested,
                emptyText = when {
                    uiState.recentlyRequestedError != null -> "Couldn't load requests. Pull to refresh."
                    uiState.isDiscoverLoading -> "Loading…"
                    else -> "No recent requests"
                },
                onMediaClick = onMediaClick,
                onMediaLongClick = onMediaLongClick
            )
        }
        val emptyText = if (uiState.isDiscoverLoading) "Loading…" else "Couldn't load titles. Pull to refresh."
        item(key = "trending") { MediaRow("Trending", uiState.trending, emptyText, onMediaClick, onMediaLongClick) }
        item(key = "movies") { MediaRow("Popular Movies", uiState.popularMovies, emptyText, onMediaClick, onMediaLongClick) }
        if (uiState.upcomingMovies.isNotEmpty()) {
            item(key = "upcoming") { MediaRow("Upcoming Movies", uiState.upcomingMovies, emptyText, onMediaClick, onMediaLongClick) }
        }
        item(key = "tv") { MediaRow("Popular TV Shows", uiState.popularTv, emptyText, onMediaClick, onMediaLongClick) }
    }
}

/** Swipeable full-width artwork of the top trending titles. */
@Composable
private fun FeaturedPager(
    items: List<MediaResult>,
    onMediaClick: (Int, String) -> Unit,
    onMediaLongClick: (Int, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val pagerState = rememberPagerState { items.size }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(DarkSurface)
    ) {
        HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
            FeaturedItem(
                media = items[page],
                onClick = { items[page].open(onMediaClick) },
                onLongClick = { items[page].open(onMediaLongClick) }
            )
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            repeat(items.size) { index ->
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .background(
                            color = if (index == pagerState.currentPage) PrimaryTeal else Color.White.copy(alpha = 0.35f),
                            shape = CircleShape
                        )
                )
            }
        }
    }
}

@Composable
private fun FeaturedItem(media: MediaResult, onClick: () -> Unit, onLongClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .combinedClickable(
                onClick = onClick,
                onLongClickLabel = "Request",
                onLongClick = onLongClick
            )
    ) {
        AsyncImage(
            model = ImageRequest.Builder(LocalContext.current)
                .data(media.getFullBackdropUrl())
                .crossfade(true)
                .build(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        // Keeps the status bar and the text readable, and fades into the page below
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to DarkBackground.copy(alpha = 0.6f),
                        0.25f to Color.Transparent,
                        0.45f to Color.Transparent,
                        0.8f to DarkBackground.copy(alpha = 0.85f),
                        1f to DarkBackground
                    )
                )
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 16.dp, end = 16.dp, bottom = 28.dp)
        ) {
            Text(
                text = media.displayTitle,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = listOfNotNull(
                    if (media.effectiveMediaType == "tv") "TV Show" else "Movie",
                    media.releaseYear,
                    media.voteAverage?.takeIf { it > 0 }?.let { "★ " + String.format(LocalLocale.current.platformLocale, "%.1f", it) }
                ).joinToString("  •  "),
                color = PrimaryTeal,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
            if (!media.overview.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = media.overview,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimaryDark,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun MediaRow(
    title: String,
    items: List<MediaResult>,
    emptyText: String,
    onMediaClick: (Int, String) -> Unit,
    onMediaLongClick: (Int, String) -> Unit
) {
    Column(modifier = Modifier.padding(top = 20.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = TextPrimaryDark,
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .semantics { heading() }
        )
        Spacer(modifier = Modifier.height(12.dp))
        if (items.isEmpty()) {
            Text(
                text = emptyText,
                color = TextSecondaryDark,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        } else {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(items) { media ->
                    MediaPosterCard(
                        media = media,
                        onClick = { media.open(onMediaClick) },
                        onLongClick = { media.open(onMediaLongClick) },
                        modifier = Modifier.width(136.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryGrid(
    title: String,
    items: List<MediaResult>,
    genres: List<Genre>,
    selectedGenreId: Int?,
    onSelectGenre: (Int?) -> Unit,
    uiState: DiscoverUiState,
    onRefresh: () -> Unit,
    onMediaClick: (Int, String) -> Unit,
    onMediaLongClick: (Int, String) -> Unit,
    canLoadMore: Boolean,
    isLoadingMore: Boolean,
    onLoadMore: () -> Unit,
    bottomPadding: PaddingValues
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        Box(
            modifier = Modifier
                .height(64.dp)
                .padding(start = 16.dp, end = 80.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = TextPrimaryDark,
                modifier = Modifier.semantics { heading() }
            )
        }
        if (genres.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item(key = "popular") {
                    FilterChip(
                        selected = selectedGenreId == null,
                        onClick = { onSelectGenre(null) },
                        label = { Text("Popular") },
                        shape = CircleShape,
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = DarkSurface,
                            labelColor = TextPrimaryDark,
                            selectedContainerColor = PrimaryTeal,
                            selectedLabelColor = Color.Black
                        ),
                        border = null
                    )
                }
                items(genres.filter { it.id != null && !it.name.isNullOrBlank() }, key = { it.id ?: 0 }) { genre ->
                    FilterChip(
                        selected = genre.id == selectedGenreId,
                        onClick = { onSelectGenre(genre.id) },
                        label = { Text(genre.name.orEmpty()) },
                        shape = CircleShape,
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = DarkSurface,
                            labelColor = TextPrimaryDark,
                            selectedContainerColor = PrimaryTeal,
                            selectedLabelColor = Color.Black
                        ),
                        border = null
                    )
                }
            }
        }
        when {
            items.isNotEmpty() -> MediaGrid(
                items = items,
                onMediaClick = onMediaClick,
                onMediaLongClick = onMediaLongClick,
                canLoadMore = canLoadMore,
                isLoadingMore = isLoadingMore,
                onLoadMore = onLoadMore,
                bottomPadding = bottomPadding
            )
            uiState.isDiscoverLoading -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = PrimaryTeal)
            }
            else -> ErrorMessage(
                message = uiState.discoverError ?: "Couldn't load titles",
                onRetry = onRefresh
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SearchContent(
    uiState: DiscoverUiState,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onSearchSubmit: (String) -> Unit,
    onClearSearch: () -> Unit,
    onClearRecentSearches: () -> Unit,
    onClose: () -> Unit,
    onMediaClick: (Int, String) -> Unit,
    onMediaLongClick: (Int, String) -> Unit,
    onLoadMore: () -> Unit,
    bottomPadding: PaddingValues
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        // Not when returning from a result, where the keyboard would cover the list
        if (searchQuery.isEmpty()) focusRequester.requestFocus()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClose) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Close search",
                    tint = TextPrimaryDark
                )
            }
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(focusRequester),
                placeholder = { Text("Search movies and TV shows", color = TextSecondaryDark) },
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
                shape = RoundedCornerShape(28.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = PrimaryTeal,
                    unfocusedBorderColor = DarkSurfaceVariant,
                    focusedContainerColor = DarkSurface,
                    unfocusedContainerColor = DarkSurface,
                    focusedTextColor = TextPrimaryDark,
                    unfocusedTextColor = TextPrimaryDark
                )
            )
        }

        when {
            uiState.searchError != null -> ErrorMessage(
                message = uiState.searchError,
                onRetry = { onSearchSubmit(searchQuery) }
            )
            uiState.searchResults.isNotEmpty() -> MediaGrid(
                items = uiState.searchResults,
                onMediaClick = onMediaClick,
                onMediaLongClick = onMediaLongClick,
                canLoadMore = uiState.canLoadMoreSearch,
                isLoadingMore = uiState.isLoadingMoreSearch,
                onLoadMore = onLoadMore,
                bottomPadding = bottomPadding
            )
            uiState.isSearchLoading -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = PrimaryTeal)
            }
            uiState.hasSearched -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Nothing found for \"$searchQuery\". Check the spelling or try the original title.",
                    color = TextSecondaryDark,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(32.dp)
                )
            }
            searchQuery.isBlank() && uiState.recentSearches.isNotEmpty() -> Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Recent searches",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimaryDark
                    )
                    TextButton(onClick = onClearRecentSearches) {
                        Text("Clear", color = PrimaryTeal)
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    uiState.recentSearches.forEach { recent ->
                        FilterChip(
                            selected = false,
                            onClick = { onSearchSubmit(recent) },
                            label = { Text(recent) },
                            shape = CircleShape,
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = DarkSurface,
                                labelColor = TextPrimaryDark
                            ),
                            border = null
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ErrorMessage(message: String, onRetry: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(text = message, color = DeclineRed, fontSize = 16.sp, textAlign = TextAlign.Center)
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedButton(onClick = onRetry) {
            Icon(Icons.Rounded.Refresh, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text("Retry")
        }
    }
}

private fun MediaResult.open(onMediaClick: (Int, String) -> Unit) {
    if (id != null && id > 0) onMediaClick(id, effectiveMediaType)
}

@Composable
fun MediaGrid(
    items: List<MediaResult>,
    onMediaClick: (Int, String) -> Unit,
    onMediaLongClick: (Int, String) -> Unit,
    modifier: Modifier = Modifier,
    canLoadMore: Boolean = false,
    isLoadingMore: Boolean = false,
    onLoadMore: () -> Unit = {},
    bottomPadding: PaddingValues = PaddingValues()
) {
    val gridState = rememberLazyGridState()
    val currentOnLoadMore by rememberUpdatedState(onLoadMore)
    LaunchedEffect(gridState, canLoadMore, items.size) {
        if (!canLoadMore || items.isEmpty()) return@LaunchedEffect
        snapshotFlow {
            val total = gridState.layoutInfo.totalItemsCount
            val lastVisible = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 0 && lastVisible >= total - 4
        }.distinctUntilChanged().collect { nearEnd ->
            if (nearEnd) currentOnLoadMore()
        }
    }

    LazyVerticalGrid(
        state = gridState,
        columns = GridCells.Adaptive(minSize = 150.dp),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 8.dp,
            bottom = 16.dp + bottomPadding.calculateBottomPadding()
        ),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier.fillMaxSize()
    ) {
        items(items, key = { "${it.effectiveMediaType}_${it.id ?: 0}" }) { media ->
            MediaPosterCard(
                media = media,
                onClick = { media.open(onMediaClick) },
                onLongClick = { media.open(onMediaLongClick) }
            )
        }
        if (isLoadingMore) {
            item(key = "loading_more", span = { GridItemSpan(maxLineSpan) }) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = PrimaryTeal, modifier = Modifier.size(28.dp))
                }
            }
        }
    }
}

@Composable
fun MediaPosterCard(
    media: MediaResult,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val posterUrl = media.getFullPosterUrl()
    val mediaInfo = media.mediaInfo

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClickLabel = "Request",
                onLongClick = onLongClick
            ),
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
                        contentDescription = null, // The title is written below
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

                val (statusText, statusBg) = getMediaStatusInfo(mediaInfo)
                val typeText = if (media.effectiveMediaType == "tv") "TV" else "Movie"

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
                            contentDescription = typeText,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        // Next to a status there is only room for the icon
                        if (statusText == null) {
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = typeText,
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Media Status Badge Overlay (Top Right)
                if (statusText != null) {
                    Surface(
                        shape = RoundedCornerShape(bottomStart = 10.dp, topEnd = 16.dp),
                        color = statusBg,
                        modifier = Modifier.align(Alignment.TopEnd)
                    ) {
                        Text(
                            text = statusText,
                            color = Color.Black,
                            fontSize = 12.sp,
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
                    .heightIn(min = 78.dp) // Room for two lines of title, so all cards are equally high
                    .padding(10.dp)
            ) {
                Text(
                    text = media.displayTitle,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimaryDark,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = media.releaseYear ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondaryDark
                )
            }
        }
    }
}

private fun getMediaStatusInfo(mediaInfo: MediaInfo?): Pair<String?, Color> {
    if (mediaInfo == null) return Pair(null, Color.Transparent)
    return when (mediaInfo.status) {
        MediaStatus.AVAILABLE -> Pair("Available", ApproveGreen)
        MediaStatus.PARTIALLY_AVAILABLE -> Pair("Partly", ProgressBlue)
        MediaStatus.PROCESSING -> Pair("Processing", ProgressBlue)
        MediaStatus.PENDING -> Pair("Pending", PlexYellow)
        MediaStatus.BLOCKLISTED -> Pair("Blocklisted", DeclineRed)
        MediaStatus.DECLINED -> Pair("Declined", DeclineRed)
        else -> when (mediaInfo.status4k) {
            MediaStatus.AVAILABLE -> Pair("4K Available", ApproveGreen)
            MediaStatus.PARTIALLY_AVAILABLE -> Pair("4K Partly", ProgressBlue)
            MediaStatus.PROCESSING -> Pair("4K Processing", ProgressBlue)
            MediaStatus.PENDING -> Pair("4K Pending", PlexYellow)
            MediaStatus.BLOCKLISTED -> Pair("4K Blocklisted", DeclineRed)
            MediaStatus.DECLINED -> Pair("4K Declined", DeclineRed)
            else -> Pair(null, Color.Transparent)
        }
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
            section = DiscoverSection.HOME,
            searchQuery = "",
            onSearchQueryChange = {},
            onSearchSubmit = {},
            onClearSearch = {},
            onRefresh = {},
            onMediaClick = { _, _ -> },
            onMediaLongClick = { _, _ -> }
        )
    }
}
