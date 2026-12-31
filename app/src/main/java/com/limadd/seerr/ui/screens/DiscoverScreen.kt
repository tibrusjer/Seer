package com.limadd.seerr.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.limadd.seerr.data.model.CardSize
import com.limadd.seerr.data.model.Genre
import com.limadd.seerr.data.model.MediaResult
import com.limadd.seerr.ui.components.CardSizePanel
import com.limadd.seerr.ui.components.DiscoverSkeleton
import com.limadd.seerr.ui.components.MediaGrid
import com.limadd.seerr.ui.components.MediaPosterCard
import com.limadd.seerr.ui.components.open
import com.limadd.seerr.ui.state.DiscoverUiState
import com.limadd.seerr.ui.theme.DarkBackground
import com.limadd.seerr.ui.theme.DarkSurface
import com.limadd.seerr.ui.theme.DarkSurfaceVariant
import com.limadd.seerr.ui.theme.DeclineRed
import com.limadd.seerr.ui.theme.PrimaryTeal
import com.limadd.seerr.ui.theme.SeerrTheme
import com.limadd.seerr.ui.theme.TextPrimaryDark
import com.limadd.seerr.ui.theme.TextSecondaryDark
import com.limadd.seerr.ui.viewmodel.DiscoverViewModel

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
        onCardSizeChange = viewModel::setCardSize,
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
    onCardSizeChange: (CardSize) -> Unit = {},
    bottomPadding: PaddingValues = PaddingValues()
) {
    var isSearchOpen by rememberSaveable { mutableStateOf(false) }
    var isCardSizeOpen by rememberSaveable { mutableStateOf(false) }
    val cardSizePanel: @Composable () -> Unit = {
        AnimatedVisibility(visible = isCardSizeOpen) {
            CardSizePanel(
                cardSize = uiState.cardSize,
                onCardSizeChange = onCardSizeChange,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }
    }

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
                        cardSizePanel = cardSizePanel,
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
                        cardSizePanel = cardSizePanel,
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

            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 8.dp, end = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (section != DiscoverSection.HOME) {
                    RoundButton(
                        icon = Icons.Rounded.GridView,
                        description = if (isCardSizeOpen) "Hide card size" else "Change card size",
                        tint = if (isCardSizeOpen) PrimaryTeal else Color.White,
                        onClick = { isCardSizeOpen = !isCardSizeOpen }
                    )
                }
                RoundButton(
                    icon = Icons.Rounded.Search,
                    description = "Search",
                    onClick = { isSearchOpen = true }
                )
            }
        }
    }
}

@Composable
private fun RoundButton(icon: ImageVector, description: String, onClick: () -> Unit, tint: Color = Color.White) {
    Surface(
        onClick = onClick,
        modifier = Modifier.size(48.dp),
        shape = CircleShape,
        color = DarkSurface.copy(alpha = 0.8f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.15f))
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(imageVector = icon, contentDescription = description, tint = tint)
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
    cardSizePanel: @Composable () -> Unit,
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
                .padding(start = 16.dp, end = 136.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = TextPrimaryDark,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() }
            )
        }
        cardSizePanel()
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
                cardSize = uiState.cardSize,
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
                cardSize = uiState.cardSize,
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
