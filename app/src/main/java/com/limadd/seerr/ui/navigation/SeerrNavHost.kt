package com.limadd.seerr.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import androidx.savedstate.serialization.SavedStateConfiguration
import androidx.lifecycle.viewmodel.compose.viewModel
import com.limadd.seerr.data.repository.SeerrRepository
import com.limadd.seerr.ui.components.QuickRequestSheet
import com.limadd.seerr.ui.screens.DiscoverScreen
import com.limadd.seerr.ui.screens.DiscoverSection
import com.limadd.seerr.ui.screens.MediaDetailsScreen
import com.limadd.seerr.ui.screens.PersonCreditsScreen
import com.limadd.seerr.ui.screens.RequestDetailScreen
import com.limadd.seerr.ui.screens.RequestsListScreen
import com.limadd.seerr.ui.screens.ServerConfigScreen
import com.limadd.seerr.ui.state.RequestDecision
import com.limadd.seerr.ui.theme.TextSecondaryDark
import com.limadd.seerr.ui.viewmodel.DiscoverViewModel
import com.limadd.seerr.ui.viewmodel.MainViewModel
import com.limadd.seerr.ui.viewmodel.MediaDetailsViewModel
import com.limadd.seerr.ui.viewmodel.MediaDetailsViewModelFactory
import com.limadd.seerr.ui.viewmodel.ServerConfigViewModel
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import kotlinx.serialization.modules.subclass

private val NavSavedStateConfig = SavedStateConfiguration {
    serializersModule = SerializersModule {
        polymorphic(NavKey::class) {
            subclass(DiscoverKey::class)
            subclass(MoviesKey::class)
            subclass(TvKey::class)
            subclass(MediaDetailsKey::class)
            subclass(PersonCreditsKey::class)
            subclass(RequestsListKey::class)
            subclass(ServerConfigKey::class)
            subclass(RequestDetailKey::class)
        }
    }
}

private val NullableMediaDetailsKeySaver = Saver<MediaDetailsKey?, List<String>>(
    save = { key -> if (key == null) emptyList() else listOf(key.mediaId.toString(), key.mediaType) },
    restore = { saved ->
        if (saved.size == 2) {
            saved[0].toIntOrNull()?.let { MediaDetailsKey(it, saved[1]) }
        } else {
            null
        }
    }
)

@Composable
fun SeerrNavHost(
    mainViewModel: MainViewModel,
    serverConfigViewModel: ServerConfigViewModel,
    discoverViewModel: DiscoverViewModel,
    mediaDetailsViewModel: MediaDetailsViewModel,
    repository: SeerrRepository,
    modifier: Modifier = Modifier,
    openRequestsSignal: Int = 0,
    updateCard: @Composable () -> Unit = {}
) {
    val configState by serverConfigViewModel.uiState.collectAsState()

    // Wait for the stored configuration so signed-in users never see the setup screen flash
    if (!configState.isConfigLoaded) return

    if (!configState.isConfigured) {
        ServerConfigScreen(
            viewModel = serverConfigViewModel,
            onNavigateBack = {},
            modifier = modifier,
            isInitialSetup = true
        )
        return
    }

    val backStack = rememberNavBackStack(NavSavedStateConfig, DiscoverKey)
    val currentKey = backStack.lastOrNull()

    LaunchedEffect(openRequestsSignal) {
        if (openRequestsSignal > 0) {
            discoverViewModel.clearSearch()
            backStack.clear()
            backStack.add(RequestsListKey)
        }
    }

    val discoverState by discoverViewModel.uiState.collectAsState()
    LaunchedEffect(discoverState.openSearchSignal) {
        if (discoverState.openSearchSignal > 0 && backStack.lastOrNull() !is DiscoverKey) {
            backStack.clear()
            backStack.add(DiscoverKey)
        }
    }

    // Tapping a notification highlights its request, so show the list it is in
    val mainState by mainViewModel.uiState.collectAsState()
    LaunchedEffect(mainState.highlightedRequestId) {
        if (mainState.highlightedRequestId != null && backStack.lastOrNull() !is RequestsListKey) {
            backStack.clear()
            backStack.add(RequestsListKey)
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(mainState.heldDecision) {
        val held = mainState.heldDecision ?: return@LaunchedEffect
        val verb = when (held.decision) {
            RequestDecision.APPROVE -> "Approved"
            RequestDecision.DECLINE -> "Declined"
            RequestDecision.CANCEL -> "Cancelled"
        }
        val result = snackbarHostState.showSnackbar(
            message = "$verb ${held.request.title}",
            actionLabel = "Undo",
            duration = SnackbarDuration.Indefinite
        )
        if (result == SnackbarResult.ActionPerformed) mainViewModel.undoDecision()
    }
    LaunchedEffect(mainState.error) {
        mainState.error?.let {
            snackbarHostState.showSnackbar(it)
            mainViewModel.clearError()
        }
    }

    var quickRequest by rememberSaveable(stateSaver = NullableMediaDetailsKeySaver) {
        mutableStateOf(null)
    }

    // Details screens belong to the tab they were opened from
    val currentTab = SeerrTab.entries.firstOrNull { it.key == backStack.firstOrNull() } ?: SeerrTab.DISCOVER
    val onTabClick: (SeerrTab) -> Unit = { tab ->
        if (currentKey != tab.key) {
            discoverViewModel.clearSearch()
            backStack.clear()
            backStack.add(tab.key)
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp
        val useTwoPaneRequests = maxWidth >= 840.dp

        val bottomPadding = if (useRail) {
            PaddingValues(bottom = 16.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding())
        } else {
            PaddingValues(bottom = FloatingNavBarHeight + 8.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding())
        }
        val aboveBar = if (useRail) {
            Modifier.navigationBarsPadding()
        } else {
            Modifier.navigationBarsPadding().padding(bottom = FloatingNavBarHeight)
        }

        val navContent: @Composable (Modifier) -> Unit = { contentModifier ->
            NavDisplay(
                backStack = backStack,
                modifier = contentModifier,
                onBack = {
                    if (backStack.size > 1) {
                        backStack.removeAt(backStack.lastIndex)
                    }
                },
                entryProvider = { key ->
                    NavEntry(key) {
                        when (key) {
                            is DiscoverKey, is MoviesKey, is TvKey -> {
                                DiscoverScreen(
                                    viewModel = discoverViewModel,
                                    section = when (key) {
                                        is MoviesKey -> DiscoverSection.MOVIES
                                        is TvKey -> DiscoverSection.TV
                                        else -> DiscoverSection.HOME
                                    },
                                    onMediaClick = { mediaId, mediaType ->
                                        backStack.add(MediaDetailsKey(mediaId, mediaType))
                                    },
                                    onMediaLongClick = { mediaId, mediaType ->
                                        quickRequest = MediaDetailsKey(mediaId, mediaType)
                                    },
                                    bottomPadding = bottomPadding
                                )
                            }
                            is MediaDetailsKey -> {
                                MediaDetailsScreen(
                                    modifier = aboveBar,
                                    mediaId = key.mediaId,
                                    mediaType = key.mediaType,
                                    viewModel = mediaDetailsViewModel,
                                    onMediaClick = { mediaId, mediaType ->
                                        backStack.add(MediaDetailsKey(mediaId, mediaType))
                                    },
                                    onMediaLongClick = { mediaId, mediaType ->
                                        quickRequest = MediaDetailsKey(mediaId, mediaType)
                                    },
                                    onCastClick = { personId, personName ->
                                        backStack.add(PersonCreditsKey(personId, personName))
                                    },
                                    onNavigateBack = {
                                        if (backStack.size > 1) {
                                            backStack.removeAt(backStack.lastIndex)
                                        }
                                    }
                                )
                            }
                            is PersonCreditsKey -> {
                                PersonCreditsScreen(
                                    personId = key.personId,
                                    personName = key.personName,
                                    repository = repository,
                                    cardSize = discoverState.cardSize,
                                    onMediaClick = { mediaId, mediaType ->
                                        backStack.add(MediaDetailsKey(mediaId, mediaType))
                                    },
                                    onMediaLongClick = { mediaId, mediaType ->
                                        quickRequest = MediaDetailsKey(mediaId, mediaType)
                                    },
                                    onNavigateBack = {
                                        if (backStack.size > 1) {
                                            backStack.removeAt(backStack.lastIndex)
                                        }
                                    },
                                    bottomPadding = bottomPadding
                                )
                            }
                            is RequestsListKey -> {
                                if (useTwoPaneRequests) {
                                    TwoPaneRequests(
                                        mainViewModel = mainViewModel,
                                        selectedRequestId = mainState.visibleRequests.firstOrNull()?.id,
                                        onOpenMediaDetails = { mediaId, mediaType ->
                                            backStack.add(MediaDetailsKey(mediaId, mediaType))
                                        },
                                        onRequestClick = { requestId ->
                                            backStack.add(RequestDetailKey(requestId))
                                        },
                                        modifier = aboveBar
                                    )
                                } else {
                                    RequestsListScreen(
                                        modifier = aboveBar,
                                        viewModel = mainViewModel,
                                        onRequestClick = { requestId ->
                                            backStack.add(RequestDetailKey(requestId))
                                        }
                                    )
                                }
                            }
                            is ServerConfigKey -> {
                                ServerConfigScreen(
                                    modifier = aboveBar,
                                    viewModel = serverConfigViewModel,
                                    updateCard = updateCard,
                                    onNavigateBack = {
                                        if (backStack.size > 1) {
                                            backStack.removeAt(backStack.lastIndex)
                                        }
                                    }
                                )
                            }
                            is RequestDetailKey -> {
                                if (useTwoPaneRequests) {
                                    TwoPaneRequests(
                                        mainViewModel = mainViewModel,
                                        selectedRequestId = key.requestId,
                                        onOpenMediaDetails = { mediaId, mediaType ->
                                            backStack.add(MediaDetailsKey(mediaId, mediaType))
                                        },
                                        onRequestClick = { requestId ->
                                            backStack[backStack.lastIndex] = RequestDetailKey(requestId)
                                        },
                                        onClearSelection = {
                                            if (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
                                        },
                                        modifier = aboveBar
                                    )
                                } else {
                                    RequestDetailScreen(
                                        modifier = aboveBar,
                                        requestId = key.requestId,
                                        viewModel = mainViewModel,
                                        onOpenMediaDetails = { mediaId, mediaType ->
                                            backStack.add(MediaDetailsKey(mediaId, mediaType))
                                        },
                                        onNavigateBack = {
                                            if (backStack.size > 1) {
                                                backStack.removeAt(backStack.lastIndex)
                                            }
                                        }
                                    )
                                }
                            }
                            else -> {}
                        }
                    }
                }
            )
        }

        if (useRail) {
            Row(modifier = Modifier.fillMaxSize()) {
                SeerrNavigationRail(
                    selectedTab = currentTab,
                    onTabClick = onTabClick,
                    pendingRequests = mainState.visiblePendingCount
                )
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    navContent(Modifier.fillMaxSize())
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = aboveBar.align(Alignment.BottomCenter)
                    )
                }
            }
        } else {
            Box(modifier = Modifier.fillMaxSize()) {
                navContent(Modifier.fillMaxSize())
                FloatingNavBar(
                    selectedTab = currentTab,
                    onTabClick = onTabClick,
                    pendingRequests = mainState.visiblePendingCount,
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = aboveBar.align(Alignment.BottomCenter)
                )
            }
        }
    }

    quickRequest?.let { media ->
        // Not the one of the details page, which may be open underneath with another title
        val quickRequestViewModel: MediaDetailsViewModel = viewModel(
            key = "quick_request",
            factory = MediaDetailsViewModelFactory(repository)
        )
        QuickRequestSheet(
            mediaId = media.mediaId,
            mediaType = media.mediaType,
            viewModel = quickRequestViewModel,
            onOpenDetails = {
                quickRequest = null
                backStack.add(media)
            },
            onDismiss = { quickRequest = null }
        )
    }
}

@Composable
private fun TwoPaneRequests(
    mainViewModel: MainViewModel,
    selectedRequestId: Int?,
    onRequestClick: (Int) -> Unit,
    onOpenMediaDetails: (Int, String) -> Unit,
    modifier: Modifier = Modifier,
    onClearSelection: () -> Unit = {}
) {
    Row(modifier = modifier.fillMaxSize()) {
        RequestsListScreen(
            viewModel = mainViewModel,
            onRequestClick = onRequestClick,
            modifier = Modifier.weight(0.44f).fillMaxHeight()
        )
        Box(modifier = Modifier.weight(0.56f).fillMaxHeight()) {
            if (selectedRequestId != null) {
                RequestDetailScreen(
                    requestId = selectedRequestId,
                    viewModel = mainViewModel,
                    onNavigateBack = onClearSelection,
                    onOpenMediaDetails = onOpenMediaDetails,
                    showBackButton = false
                )
            } else {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "Select a request",
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextSecondaryDark
                    )
                }
            }
        }
    }
}
