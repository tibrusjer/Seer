package com.limadd.seerr.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.ui.NavDisplay
import com.limadd.seerr.ui.screens.RequestDetailScreen
import com.limadd.seerr.ui.screens.RequestsListScreen
import com.limadd.seerr.ui.screens.ServerConfigScreen
import com.limadd.seerr.ui.viewmodel.MainViewModel
import com.limadd.seerr.ui.viewmodel.ServerConfigViewModel

@Composable
fun SeerrNavHost(
    mainViewModel: MainViewModel,
    serverConfigViewModel: ServerConfigViewModel,
    modifier: Modifier = Modifier
) {
    val backStack = remember { mutableStateListOf<NavKey>(RequestsListKey) }

    NavDisplay(
        backStack = backStack,
        modifier = modifier,
        onBack = {
            if (backStack.size > 1) {
                backStack.removeAt(backStack.lastIndex)
            }
        },
        entryProvider = { key ->
            NavEntry(key) {
                when (key) {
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
