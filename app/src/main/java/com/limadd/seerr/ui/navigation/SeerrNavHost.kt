package com.limadd.seerr.ui.navigation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.ui.NavDisplay
import com.limadd.seerr.ui.screens.DiscoverScreen
import com.limadd.seerr.ui.screens.MediaDetailsScreen
import com.limadd.seerr.ui.screens.RequestDetailScreen
import com.limadd.seerr.ui.screens.RequestsListScreen
import com.limadd.seerr.ui.screens.ServerConfigScreen
import com.limadd.seerr.ui.theme.DarkBackground
import com.limadd.seerr.ui.theme.DarkSurface
import com.limadd.seerr.ui.theme.PrimaryTeal
import com.limadd.seerr.ui.theme.TextSecondaryDark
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

    val currentTab = when (currentKey) {
        is DiscoverKey, is MediaDetailsKey -> "Discover"
        is RequestsListKey, is RequestDetailKey -> "Requests"
        is ServerConfigKey -> "Settings"
        else -> "Discover"
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = DarkBackground,
        bottomBar = {
            NavigationBar(
                containerColor = DarkSurface,
                contentColor = PrimaryTeal
            ) {
                // Tab 1: Discover
                NavigationBarItem(
                    selected = currentTab == "Discover",
                    onClick = {
                        if (currentKey !is DiscoverKey) {
                            backStack.clear()
                            backStack.add(DiscoverKey)
                        }
                    },
                    icon = {
                        Icon(
                            imageVector = Icons.Rounded.Explore,
                            contentDescription = "Discover"
                        )
                    },
                    label = {
                        Text(
                            text = "Discover",
                            fontSize = 12.sp,
                            fontWeight = if (currentTab == "Discover") FontWeight.Bold else FontWeight.Normal
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = PrimaryTeal,
                        selectedTextColor = PrimaryTeal,
                        unselectedIconColor = TextSecondaryDark,
                        unselectedTextColor = TextSecondaryDark,
                        indicatorColor = PrimaryTeal.copy(alpha = 0.15f)
                    )
                )

                // Tab 2: Requests
                NavigationBarItem(
                    selected = currentTab == "Requests",
                    onClick = {
                        if (currentKey !is RequestsListKey) {
                            backStack.clear()
                            backStack.add(RequestsListKey)
                        }
                    },
                    icon = {
                        Icon(
                            imageVector = Icons.Rounded.Inbox,
                            contentDescription = "Requests"
                        )
                    },
                    label = {
                        Text(
                            text = "Requests",
                            fontSize = 12.sp,
                            fontWeight = if (currentTab == "Requests") FontWeight.Bold else FontWeight.Normal
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = PrimaryTeal,
                        selectedTextColor = PrimaryTeal,
                        unselectedIconColor = TextSecondaryDark,
                        unselectedTextColor = TextSecondaryDark,
                        indicatorColor = PrimaryTeal.copy(alpha = 0.15f)
                    )
                )

                // Tab 3: Settings
                NavigationBarItem(
                    selected = currentTab == "Settings",
                    onClick = {
                        if (currentKey !is ServerConfigKey) {
                            backStack.clear()
                            backStack.add(ServerConfigKey)
                        }
                    },
                    icon = {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Settings"
                        )
                    },
                    label = {
                        Text(
                            text = "Settings",
                            fontSize = 12.sp,
                            fontWeight = if (currentTab == "Settings") FontWeight.Bold else FontWeight.Normal
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = PrimaryTeal,
                        selectedTextColor = PrimaryTeal,
                        unselectedIconColor = TextSecondaryDark,
                        unselectedTextColor = TextSecondaryDark,
                        indicatorColor = PrimaryTeal.copy(alpha = 0.15f)
                    )
                )
            }
        }
    ) { innerPadding ->
        NavDisplay(
            backStack = backStack,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            onBack = {
                if (backStack.size > 1) {
                    backStack.removeAt(backStack.lastIndex)
                }
            },
            entryProvider = { key ->
                NavEntry(key) {
                    when (key) {
                        is DiscoverKey -> {
                            DiscoverScreen(
                                viewModel = discoverViewModel,
                                onMediaClick = { mediaId, mediaType ->
                                    backStack.add(MediaDetailsKey(mediaId, mediaType))
                                },
                                onOpenServerConfig = {
                                    backStack.add(ServerConfigKey)
                                }
                            )
                        }
                        is MediaDetailsKey -> {
                            MediaDetailsScreen(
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
    }
}
