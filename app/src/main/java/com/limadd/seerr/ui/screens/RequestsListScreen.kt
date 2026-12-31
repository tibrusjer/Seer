package com.limadd.seerr.ui.screens

import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.limadd.seerr.data.model.MediaInfo
import com.limadd.seerr.data.model.MediaRequest
import com.limadd.seerr.data.model.RequestStatus
import com.limadd.seerr.data.model.SeasonStatus
import com.limadd.seerr.data.model.User
import com.limadd.seerr.ui.components.MediaRequestCard
import com.limadd.seerr.ui.components.NotificationBanner
import com.limadd.seerr.ui.components.RequestsListSkeleton
import com.limadd.seerr.ui.components.SwipeableRequestCard
import com.limadd.seerr.ui.state.ConnectionStatus
import com.limadd.seerr.ui.state.MainUiState
import com.limadd.seerr.ui.state.RequestFilter
import com.limadd.seerr.ui.theme.DarkSurface
import com.limadd.seerr.ui.theme.DeclineRed
import com.limadd.seerr.ui.theme.PrimaryTeal
import com.limadd.seerr.ui.theme.SeerrTheme
import com.limadd.seerr.ui.theme.TextPrimaryDark
import com.limadd.seerr.ui.theme.TextSecondaryDark
import com.limadd.seerr.ui.viewmodel.MainViewModel
import kotlinx.coroutines.flow.distinctUntilChanged

@Composable
fun RequestsListScreen(
    viewModel: MainViewModel,
    onRequestClick: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsState()

    RequestsListContent(
        uiState = uiState,
        onRefresh = viewModel::refreshRequests,
        onSelectFilter = viewModel::selectFilter,
        onApprove = viewModel::approveRequest,
        onDecline = { id -> viewModel.declineRequest(id) },
        onCancel = viewModel::cancelRequest,
        onLoadMore = viewModel::loadMoreRequests,
        onRequestClick = onRequestClick,
        onClearHighlighted = viewModel::clearHighlightedRequestId,
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RequestsListContent(
    uiState: MainUiState,
    onRefresh: () -> Unit,
    onSelectFilter: (RequestFilter) -> Unit,
    onApprove: (Int) -> Unit,
    onDecline: (Int) -> Unit,
    onRequestClick: (Int) -> Unit,
    onClearHighlighted: () -> Unit,
    modifier: Modifier = Modifier,
    onCancel: ((Int) -> Unit)? = null,
    onLoadMore: () -> Unit = {}
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        // Until the account is known, don't claim that these are only your own
                        text = if (uiState.currentUser == null || uiState.canManageRequests) "Requests" else "My Requests",
                        fontWeight = FontWeight.Bold,
                        color = TextPrimaryDark,
                        fontSize = 22.sp
                    )
                },
                actions = {
                    if (uiState.connectionStatus == ConnectionStatus.ERROR) OfflineLabel()
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            FilterRow(uiState, onSelectFilter)

            PullToRefreshBox(
                isRefreshing = uiState.isRefreshing,
                onRefresh = onRefresh,
                modifier = Modifier.fillMaxSize()
            ) {
                val requests = uiState.visibleRequests
                when {
                    requests.isNotEmpty() -> RequestsList(
                        uiState = uiState,
                        requests = requests,
                        onApprove = onApprove,
                        onDecline = onDecline,
                        onCancel = onCancel,
                        onLoadMore = onLoadMore,
                        onRequestClick = onRequestClick,
                        onClearHighlighted = onClearHighlighted
                    )
                    uiState.isLoading && !uiState.isRefreshing -> RequestsListSkeleton()
                    else -> EmptyRequestsState(uiState)
                }
            }
        }
    }
}

/** Only speaks up when something is wrong, in words rather than with a color. */
@Composable
private fun OfflineLabel() {
    Row(
        modifier = Modifier.padding(end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(Icons.Rounded.CloudOff, contentDescription = null, tint = DeclineRed, modifier = Modifier.size(20.dp))
        Text(text = "Offline", color = DeclineRed, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun FilterRow(uiState: MainUiState, onSelectFilter: (RequestFilter) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        RequestFilter.entries.forEach { filter ->
            val count = uiState.visiblePendingCount.takeIf { filter == RequestFilter.PENDING && it > 0 }
            FilterChip(
                selected = filter == uiState.filter,
                onClick = { onSelectFilter(filter) },
                label = {
                    Text(
                        text = if (count != null) "${filter.label} ($count)" else filter.label,
                        fontWeight = FontWeight.Medium
                    )
                },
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

@Composable
private fun RequestsList(
    uiState: MainUiState,
    requests: List<MediaRequest>,
    onApprove: (Int) -> Unit,
    onDecline: (Int) -> Unit,
    onCancel: ((Int) -> Unit)?,
    onLoadMore: () -> Unit,
    onRequestClick: (Int) -> Unit,
    onClearHighlighted: () -> Unit
) {
    val listState = rememberLazyListState()
    val currentOnLoadMore by rememberUpdatedState(onLoadMore)
    LaunchedEffect(listState, uiState.hasMore, requests.size) {
        if (!uiState.hasMore || requests.isEmpty()) return@LaunchedEffect
        snapshotFlow {
            val total = listState.layoutInfo.totalItemsCount
            val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 0 && last >= total - 3
        }.distinctUntilChanged().collect { nearEnd ->
            if (nearEnd) currentOnLoadMore()
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Deep Link / Notification Highlight Banner
        val highlightedItem = requests.find { it.id == uiState.highlightedRequestId }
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

        items(items = requests, key = { it.id }) { request ->
            val card = @Composable {
                MediaRequestCard(
                    request = request,
                    canManage = uiState.canManageRequests,
                    baseUrl = uiState.serverConfig.serverUrl,
                    isHighlighted = request.id == uiState.highlightedRequestId,
                    canCancel = uiState.canCancel(request),
                    onApprove = onApprove,
                    onDecline = onDecline,
                    onCancel = onCancel,
                    onCardClick = onRequestClick
                )
            }
            if (uiState.canManageRequests && request.statusEnum == RequestStatus.PENDING) {
                SwipeableRequestCard(
                    request = request,
                    onApprove = onApprove,
                    onDecline = onDecline,
                    modifier = Modifier.animateItem()
                ) { card() }
            } else {
                card()
            }
        }

        if (uiState.isLoadingMore) {
            item(key = "loading_more") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = PrimaryTeal, modifier = Modifier.size(28.dp))
                }
            }
        }
    }
}

@Composable
private fun EmptyRequestsState(uiState: MainUiState) {
    // Scrollable, so pulling down to refresh works here too
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 32.dp, vertical = 96.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Rounded.Inbox,
            contentDescription = null,
            tint = TextSecondaryDark.copy(alpha = 0.5f),
            modifier = Modifier.size(64.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))
        val isOffline = uiState.connectionStatus == ConnectionStatus.ERROR
        Text(
            text = when {
                isOffline -> "Couldn't load requests"
                uiState.filter == RequestFilter.PENDING -> "Nothing waiting for approval"
                uiState.filter == RequestFilter.APPROVED -> "Nothing on its way"
                uiState.filter == RequestFilter.AVAILABLE -> "No requests available yet"
                uiState.filter == RequestFilter.DECLINED -> "No declined requests"
                else -> "No requests yet"
            },
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = TextPrimaryDark,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = when {
                isOffline -> "Pull down to try again."
                uiState.filter == RequestFilter.PENDING && uiState.canManageRequests ->
                    "New requests show up here for you to approve or decline."
                else -> "Find something in Discover and tap Request."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondaryDark,
            textAlign = TextAlign.Center
        )
    }
}

@Preview(name = "Requests List Screen Preview")
@Composable
fun RequestsListScreenPreview() {
    SeerrTheme {
        RequestsListContent(
            uiState = MainUiState(
                connectionStatus = ConnectionStatus.CONNECTED,
                currentUser = User(id = 1, permissions = 2),
                pendingCount = 2,
                requests = listOf(
                    MediaRequest(
                        id = 1,
                        type = "movie",
                        requestedBy = User(id = 1, username = "Alex K"),
                        media = MediaInfo(title = "Oppenheimer"),
                        createdAt = "2024-05-21T10:00:00Z"
                    ),
                    MediaRequest(
                        id = 2,
                        type = "tv",
                        requestedBy = User(id = 2, username = "Shernmien"),
                        media = MediaInfo(name = "The Last of Us"),
                        createdAt = "2024-05-21T11:30:00Z",
                        seasons = listOf(SeasonStatus(seasonNumber = 1), SeasonStatus(seasonNumber = 2))
                    )
                )
            ),
            onRefresh = {},
            onSelectFilter = {},
            onApprove = {},
            onDecline = {},
            onRequestClick = {},
            onClearHighlighted = {}
        )
    }
}
