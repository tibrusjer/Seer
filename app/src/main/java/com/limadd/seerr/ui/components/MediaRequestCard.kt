package com.limadd.seerr.ui.components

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.limadd.seerr.data.model.MediaInfo
import com.limadd.seerr.data.model.MediaRequest
import com.limadd.seerr.data.model.RequestProgress
import com.limadd.seerr.data.model.SeasonStatus
import com.limadd.seerr.data.model.User
import com.limadd.seerr.ui.theme.ApproveGreen
import com.limadd.seerr.ui.theme.DarkSurface
import com.limadd.seerr.ui.theme.DeclineButtonRed
import com.limadd.seerr.ui.theme.DeclineRed
import com.limadd.seerr.ui.theme.MovieBadgeBg
import com.limadd.seerr.ui.theme.OnApproveGreen
import com.limadd.seerr.ui.theme.PlexYellow
import com.limadd.seerr.ui.theme.PrimaryTeal
import com.limadd.seerr.ui.theme.ProgressBlue
import com.limadd.seerr.ui.theme.SeerrTheme
import com.limadd.seerr.ui.theme.TextPrimaryDark
import com.limadd.seerr.ui.theme.TextSecondaryDark
import com.limadd.seerr.ui.theme.TvBadgeBg

private val CardShape = RoundedCornerShape(20.dp)

val RequestProgress.color: Color
    get() = when (this) {
        RequestProgress.PENDING -> PlexYellow
        RequestProgress.APPROVED -> ProgressBlue
        RequestProgress.AVAILABLE -> ApproveGreen
        RequestProgress.DECLINED, RequestProgress.FAILED -> DeclineRed
        RequestProgress.REMOVED, RequestProgress.UNKNOWN -> TextSecondaryDark
    }

private val RequestProgress.icon: ImageVector
    get() = when (this) {
        RequestProgress.APPROVED -> Icons.Rounded.Check
        RequestProgress.AVAILABLE -> Icons.Rounded.CheckCircle
        RequestProgress.DECLINED, RequestProgress.FAILED, RequestProgress.REMOVED -> Icons.Rounded.Close
        RequestProgress.PENDING, RequestProgress.UNKNOWN -> Icons.Rounded.Schedule
    }

/** Swipe right to approve and left to decline. */
@Composable
fun SwipeableRequestCard(
    request: MediaRequest,
    onApprove: (Int) -> Unit,
    onDecline: (Int) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    // Deliberately not saveable: a request that comes back after an undo must not still be swiped away
    val state = remember(request.id) {
        SwipeToDismissBoxState(SwipeToDismissBoxValue.Settled, positionalThreshold = { it * 0.35f })
    }
    SwipeToDismissBox(
        state = state,
        modifier = modifier,
        onDismiss = { direction ->
            when (direction) {
                SwipeToDismissBoxValue.StartToEnd -> onApprove(request.id)
                SwipeToDismissBoxValue.EndToStart -> onDecline(request.id)
                SwipeToDismissBoxValue.Settled -> Unit
            }
        },
        backgroundContent = {
            val isApproving = state.dismissDirection == SwipeToDismissBoxValue.StartToEnd
            if (state.dismissDirection != SwipeToDismissBoxValue.Settled) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CardShape)
                        .background(if (isApproving) ApproveGreen else DeclineButtonRed)
                        .padding(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(
                        8.dp,
                        if (isApproving) Alignment.Start else Alignment.End
                    ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val contentColor = if (isApproving) OnApproveGreen else Color.White
                    Icon(
                        imageVector = if (isApproving) Icons.Rounded.Check else Icons.Rounded.Close,
                        contentDescription = null,
                        tint = contentColor
                    )
                    Text(
                        text = if (isApproving) "Approve" else "Decline",
                        color = contentColor,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        },
        content = { content() }
    )
}

@Composable
fun MediaRequestCard(
    request: MediaRequest,
    canManage: Boolean,
    onApprove: (Int) -> Unit,
    onDecline: (Int) -> Unit,
    onCardClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
    baseUrl: String? = null,
    isHighlighted: Boolean = false,
    canCancel: Boolean = false,
    onCancel: ((Int) -> Unit)? = null
) {
    val posterUrl = request.getPosterUrl(baseUrl)
    val isTv = request.type.lowercase() == "tv"

    Card(
        onClick = { onCardClick(request.id) },
        modifier = modifier.fillMaxWidth(),
        shape = CardShape,
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        border = if (isHighlighted) BorderStroke(2.dp, PrimaryTeal) else null
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Media Poster Image
            Box(
                modifier = Modifier
                    .width(100.dp)
                    .height(145.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                if (!posterUrl.isNullOrEmpty()) {
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(posterUrl)
                            .crossfade(true)
                            .build(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = if (isTv) Icons.Rounded.Tv else Icons.Rounded.Movie,
                        contentDescription = null,
                        tint = TextSecondaryDark,
                        modifier = Modifier.size(36.dp)
                    )
                }

                RequestBadge(
                    text = if (isTv) "TV" else "Movie",
                    color = if (isTv) TvBadgeBg else MovieBadgeBg,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                )
                if (request.is4k == true) {
                    RequestBadge(
                        text = "4K",
                        color = Color.Black.copy(alpha = 0.75f),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(16.dp))

            // Details and Actions Column
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = request.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimaryDark,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                request.seasonsText?.let { seasons ->
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = seasons,
                        style = MaterialTheme.typography.bodyMedium,
                        color = PrimaryTeal,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (canManage) {
                        "${request.requestedByName}  •  ${request.formattedDate}"
                    } else {
                        "Requested ${request.formattedDate}"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondaryDark,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(12.dp))

                if (canManage && request.progress == RequestProgress.PENDING) {
                    DecisionButtons(
                        onApprove = { onApprove(request.id) },
                        onDecline = { onDecline(request.id) },
                        height = 48.dp
                    )
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ProgressLabel(request.progress)
                        if (canCancel && onCancel != null) {
                            Surface(
                                onClick = { onCancel(request.id) },
                                shape = RoundedCornerShape(50),
                                color = DeclineButtonRed.copy(alpha = 0.18f)
                            ) {
                                Text(
                                    text = "Cancel",
                                    color = DeclineRed,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RequestBadge(text: String, color: Color, modifier: Modifier = Modifier) {
    Surface(modifier = modifier, shape = RoundedCornerShape(6.dp), color = color) {
        Text(
            text = text,
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun ProgressLabel(progress: RequestProgress, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(progress.color.copy(alpha = 0.18f))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(progress.icon, contentDescription = null, tint = progress.color, modifier = Modifier.size(16.dp))
        Text(text = progress.label, color = progress.color, fontWeight = FontWeight.Bold, fontSize = 14.sp)
    }
}

@Composable
fun DecisionButtons(onApprove: () -> Unit, onDecline: () -> Unit, height: Dp, modifier: Modifier = Modifier) {
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val buttonModifier = Modifier
            .weight(1f)
            .heightIn(min = height)
        DecisionButton("Approve", Icons.Rounded.Check, ApproveGreen, OnApproveGreen, onApprove, buttonModifier)
        DecisionButton("Decline", Icons.Rounded.Close, DeclineButtonRed, Color.White, onDecline, buttonModifier)
    }
}

@Composable
private fun DecisionButton(
    text: String,
    icon: ImageVector,
    color: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier
) {
    Button(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(50),
        colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = contentColor),
        contentPadding = PaddingValues(horizontal = 8.dp)
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text(text = text, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1)
    }
}

@Preview(name = "Media Request Card Preview")
@Composable
fun MediaRequestCardPreview() {
    val request = MediaRequest(
        id = 101,
        status = 1,
        type = "tv",
        createdAt = "2024-05-21T14:30:00.000Z",
        requestedBy = User(id = 1, username = "Alex K"),
        media = MediaInfo(id = 1, name = "The Last of Us"),
        seasons = listOf(1, 2, 4).map { SeasonStatus(seasonNumber = it) },
        is4k = true
    )
    SeerrTheme {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            MediaRequestCard(request, canManage = true, onApprove = {}, onDecline = {}, onCardClick = {})
            MediaRequestCard(request, canManage = false, onApprove = {}, onDecline = {}, onCardClick = {})
            MediaRequestCard(
                request.copy(status = 2),
                canManage = true,
                onApprove = {},
                onDecline = {},
                onCardClick = {}
            )
        }
    }
}
