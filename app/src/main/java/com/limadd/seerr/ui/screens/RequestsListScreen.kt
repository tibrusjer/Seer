package com.limadd.seerr.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.limadd.seerr.data.model.MediaInfo
import com.limadd.seerr.data.model.MediaRequest
import com.limadd.seerr.data.model.User
import com.limadd.seerr.ui.components.MediaRequestCard
import com.limadd.seerr.ui.components.NotificationBanner
import com.limadd.seerr.ui.state.ConnectionStatus
import com.limadd.seerr.ui.state.MainUiState
import com.limadd.seerr.ui.theme.ApproveGreen
import com.limadd.seerr.ui.theme.DarkSurface
import com.limadd.seerr.ui.theme.DeclineRed
import com.limadd.seerr.ui.theme.PrimaryTeal
import com.limadd.seerr.ui.theme.SeerrTheme
import com.limadd.seerr.ui.theme.TextPrimaryDark
import com.limadd.seerr.ui.theme.TextSecondaryDark
import com.limadd.seerr.ui.viewmodel.MainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RequestsListScreen(
    viewModel: MainViewModel,
    onOpenServerConfig: () -> Unit,
    onRequestClick: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsState()

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        RequestsListContent(
            uiState = uiState,
            onRefresh = viewModel::refreshPendingRequests,
            onLoadDemo = viewModel::loadDemoRequests,
            onApprove = viewModel::approveRequest,
            onDecline = viewModel::declineRequest,
            onOpenServerConfig = onOpenServerConfig,
            onRequestClick = onRequestClick,
            onClearHighlighted = viewModel::clearHighlightedRequestId,
            onClearError = viewModel::clearError
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RequestsListContent(
    uiState: MainUiState,
    onRefresh: () -> Unit,
    onLoadDemo: () -> Unit = {},
    onApprove: (Int) -> Unit,
    onDecline: (Int) -> Unit,
    onOpenServerConfig: () -> Unit,
    onRequestClick: (Int) -> Unit,
    onClearHighlighted: () -> Unit,
    onClearError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.error) {
        uiState.error?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            onClearError()
        }
    }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Media Requests",
                                fontWeight = FontWeight.Bold,
                                color = TextPrimaryDark,
                                fontSize = 22.sp
                            )
                            if (uiState.pendingCount > 0) {
                                Spacer(modifier = Modifier.width(10.dp))
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = PrimaryTeal.copy(alpha = 0.2f)
                                ) {
                                    Text(
                                        text = "${uiState.pendingCount} pending",
                                        color = PrimaryTeal,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    },
                    actions = {
                        // Connection Status Dot
                        val statusColor = when (uiState.connectionStatus) {
                            ConnectionStatus.CONNECTED -> ApproveGreen
                            ConnectionStatus.TESTING -> PrimaryTeal
                            ConnectionStatus.DISCONNECTED, ConnectionStatus.ERROR -> DeclineRed
                            ConnectionStatus.UNCONFIGURED -> TextSecondaryDark
                        }

                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .background(statusColor, CircleShape)
                        )

                        Spacer(modifier = Modifier.width(8.dp))

                        IconButton(onClick = onOpenServerConfig) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "Server Settings",
                                tint = TextPrimaryDark
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            },
            floatingActionButton = {
                FloatingActionButton(
                    onClick = onOpenServerConfig,
                    containerColor = PrimaryTeal,
                    contentColor = Color.Black,
                    shape = CircleShape,
                    modifier = Modifier.size(58.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Add Server / Settings",
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        ) { innerPadding ->
            PullToRefreshBox(
                isRefreshing = uiState.isRefreshing,
                onRefresh = onRefresh,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (uiState.connectionStatus == ConnectionStatus.UNCONFIGURED) {
                    UnconfiguredStateCard(
                        onOpenConfig = onOpenServerConfig,
                        onLoadDemo = onLoadDemo,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp)
                            .align(Alignment.Center)
                    )
                } else if (uiState.isLoading && uiState.requests.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = PrimaryTeal)
                    }
                } else if (uiState.requests.isEmpty()) {
                    EmptyRequestsState(
                        onRefresh = onRefresh,
                        onLoadDemo = onLoadDemo,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Deep Link / Notification Highlight Banner
                        val highlightedItem = uiState.requests.find { it.id == uiState.highlightedRequestId }
                        if (highlightedItem != null) {
                            item(key = "notification_banner") {
                                NotificationBanner(
                                    request = highlightedItem,
                                    baseUrl = uiState.serverConfig.serverUrl,
                                    onViewClick = { id ->
                                        onClearHighlighted()
                                        onRequestClick(id)
                                    }
                                )
                            }
                        }

                        // Requests list
                        items(
                            items = uiState.requests,
                            key = { it.id }
                        ) { request ->
                            MediaRequestCard(
                                request = request,
                                baseUrl = uiState.serverConfig.serverUrl,
                                actionState = uiState.actionStates[request.id],
                                isHighlighted = request.id == uiState.highlightedRequestId,
                                onApprove = onApprove,
                                onDecline = onDecline,
                                onCardClick = onRequestClick
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun UnconfiguredStateCard(
    onOpenConfig: () -> Unit,
    onLoadDemo: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = DarkSurface
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Dns,
                contentDescription = null,
                tint = PrimaryTeal,
                modifier = Modifier.size(56.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Welcome to Seerr",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = TextPrimaryDark
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Connect your Overseerr or Jellyseerr instance to manage media requests.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondaryDark,
                modifier = Modifier.padding(horizontal = 8.dp)
            )

            Spacer(modifier = Modifier.height(20.dp))

            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                OutlinedButton(
                    onClick = onOpenConfig,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.5.dp, PrimaryTeal),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = PrimaryTeal
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Configure Server",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                }

                Button(
                    onClick = onLoadDemo,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PrimaryTeal,
                        contentColor = Color.Black
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Load Demo / Mock Requests",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                }
            }
        }
    }
}

@Composable
fun EmptyRequestsState(
    onRefresh: () -> Unit,
    onLoadDemo: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Rounded.Inbox,
                contentDescription = null,
                tint = TextSecondaryDark.copy(alpha = 0.5f),
                modifier = Modifier.size(64.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "No Pending Requests",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = TextPrimaryDark
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "All media requests have been handled!",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondaryDark
            )

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onRefresh) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Refresh",
                        tint = PrimaryTeal
                    )
                }

                Button(
                    onClick = onLoadDemo,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PrimaryTeal,
                        contentColor = Color.Black
                    )
                ) {
                    Text(
                        text = "Load Demo Requests",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
            }
        }
    }
}

@Preview(name = "Requests List Screen Preview")
@Composable
fun RequestsListScreenPreview() {
    SeerrTheme {
        RequestsListContent(
            uiState = MainUiState(
                connectionStatus = ConnectionStatus.CONNECTED,
                pendingCount = 2,
                requests = listOf(
                    MediaRequest(
                        id = 1,
                        type = "movie",
                        requestedBy = User(id = 1, username = "Alex K"),
                        media = MediaInfo(title = "Oppenheimer", posterPath = "/ptpr0kGA5kUQydAOmwacGjYyIPP.jpg"),
                        createdAt = "2024-05-21T10:00:00Z"
                    ),
                    MediaRequest(
                        id = 2,
                        type = "tv",
                        requestedBy = User(id = 2, username = "Shernmien"),
                        media = MediaInfo(name = "The Last of Us", posterPath = "/u3bZgnGQ9T01sWNhyveQz0wH0Hl.jpg"),
                        createdAt = "2024-05-21T11:30:00Z"
                    )
                )
            ),
            onRefresh = {},
            onLoadDemo = {},
            onApprove = {},
            onDecline = {},
            onOpenServerConfig = {},
            onRequestClick = {},
            onClearHighlighted = {},
            onClearError = {}
        )
    }
}
