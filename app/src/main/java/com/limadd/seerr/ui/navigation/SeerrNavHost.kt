package com.limadd.seerr.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.ui.NavDisplay
import com.limadd.seerr.ui.screens.DiscoverScreen
import com.limadd.seerr.ui.screens.DiscoverSection
import com.limadd.seerr.ui.screens.MediaDetailsScreen
import com.limadd.seerr.ui.screens.RequestDetailScreen
import com.limadd.seerr.ui.screens.RequestsListScreen
import com.limadd.seerr.ui.screens.ServerConfigScreen
import com.limadd.seerr.ui.viewmodel.DiscoverViewModel
import com.limadd.seerr.ui.viewmodel.MainViewModel
import com.limadd.seerr.ui.viewmodel.MediaDetailsViewModel
import com.limadd.seerr.ui.viewmodel.ServerConfigViewModel

@Composable
fun SeerrNavHost(
    mainViewModel: MainViewModel,
    serverConfigViewModel: ServerConfigViewModel,
    discoverViewModel: DiscoverViewModel,
    mediaDetailsViewModel: MediaDetailsViewModel,
    modifier: Modifier = Modifier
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

    val backStack = remember { mutableStateListOf<NavKey>(DiscoverKey) }
    val currentKey = backStack.lastOrNull()

    // Tapping a notification highlights its request, so show the list it is in
    val mainState by mainViewModel.uiState.collectAsState()
    LaunchedEffect(mainState.highlightedRequestId) {
        if (mainState.highlightedRequestId != null && backStack.lastOrNull() !is RequestsListKey) {
            backStack.clear()
            backStack.add(RequestsListKey)
        }
    }

    // Details screens belong to the tab they were opened from
    val currentTab = SeerrTab.entries.firstOrNull { it.key == backStack.firstOrNull() } ?: SeerrTab.DISCOVER

    // Media screens scroll underneath the floating bar, the others end above it
    val bottomPadding = PaddingValues(
        bottom = FloatingNavBarHeight + 8.dp +
            WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    )
    val aboveBar = Modifier
        .navigationBarsPadding()
        .padding(bottom = FloatingNavBarHeight)

    Box(modifier = modifier.fillMaxSize()) {
        NavDisplay(
            backStack = backStack,
            modifier = Modifier.fillMaxSize(),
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
                                bottomPadding = bottomPadding
                            )
                        }
                        is MediaDetailsKey -> {
                            MediaDetailsScreen(
                                modifier = aboveBar,
                                mediaId = key.mediaId,
                                mediaType = key.mediaType,
                                viewModel = mediaDetailsViewModel,
                                onNavigateBack = {
                                    if (backStack.size > 1) {
                                        backStack.removeAt(backStack.lastIndex)
                                    }
                                }
                            )
                        }
                        is RequestsListKey -> {
                            RequestsListScreen(
                                modifier = aboveBar,
                                viewModel = mainViewModel,
                                onOpenServerConfig = {
                                    backStack.add(ServerConfigKey)
                                },
                                onRequestClick = { requestId ->
                                    backStack.add(RequestDetailKey(requestId))
                                }
                            )
                        }
                        is ServerConfigKey -> {
                            ServerConfigScreen(
                                modifier = aboveBar,
                                viewModel = serverConfigViewModel,
                                onNavigateBack = {
                                    if (backStack.size > 1) {
                                        backStack.removeAt(backStack.lastIndex)
                                    }
                                }
                            )
                        }
                        is RequestDetailKey -> {
                            RequestDetailScreen(
                                modifier = aboveBar,
                                requestId = key.requestId,
                                viewModel = mainViewModel,
                                onNavigateBack = {
                                    if (backStack.size > 1) {
                                        backStack.removeAt(backStack.lastIndex)
                                    }
                                }
                            )
                        }
                        else -> {}
                    }
                }
            }
        )

        FloatingNavBar(
            selectedTab = currentTab,
            onTabClick = { tab ->
                if (currentKey != tab.key) {
                    discoverViewModel.clearSearch()
                    backStack.clear()
                    backStack.add(tab.key)
                }
            },
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}
