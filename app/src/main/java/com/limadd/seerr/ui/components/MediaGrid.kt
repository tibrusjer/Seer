package com.limadd.seerr.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Downloading
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.limadd.seerr.data.model.CardSize
import com.limadd.seerr.data.model.MediaInfo
import com.limadd.seerr.data.model.MediaResult
import com.limadd.seerr.data.model.MediaStatus
import com.limadd.seerr.ui.theme.ApproveGreen
import com.limadd.seerr.ui.theme.DarkSurface
import com.limadd.seerr.ui.theme.DarkSurfaceVariant
import com.limadd.seerr.ui.theme.DeclineRed
import com.limadd.seerr.ui.theme.PlexYellow
import com.limadd.seerr.ui.theme.PrimaryTeal
import com.limadd.seerr.ui.theme.ProgressBlue
import com.limadd.seerr.ui.theme.SeerrTheme
import com.limadd.seerr.ui.theme.TextPrimaryDark
import com.limadd.seerr.ui.theme.TextSecondaryDark
import kotlinx.coroutines.flow.distinctUntilChanged

private val LargePosterWidth = 150.dp

/** As many large posters as fit, or more of them for the smaller sizes. */
private data class PosterColumns(private val cardSize: CardSize) : GridCells {
    override fun Density.calculateCrossAxisCellSizes(availableSize: Int, spacing: Int): List<Int> {
        val largeColumns = ((availableSize + spacing) / (LargePosterWidth.roundToPx() + spacing)).coerceAtLeast(1)
        val count = cardSize.columnsFor(largeColumns)
        val usable = availableSize - spacing * (count - 1)
        return List(count) { index -> usable / count + if (index < usable % count) 1 else 0 }
    }
}

/** Runs [action] with the id and type of a title that has a details page. */
internal fun MediaResult.open(action: (Int, String) -> Unit) {
    if (id != null && id > 0) action(id, effectiveMediaType)
}

@Composable
fun MediaGrid(
    items: List<MediaResult>,
    onMediaClick: (Int, String) -> Unit,
    onMediaLongClick: (Int, String) -> Unit,
    modifier: Modifier = Modifier,
    cardSize: CardSize = CardSize.LARGE,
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

    val spacing = when (cardSize) {
        CardSize.LARGE -> 14.dp
        CardSize.MEDIUM -> 10.dp
        CardSize.SMALL -> 8.dp
        CardSize.TINY -> 6.dp
    }
    LazyVerticalGrid(
        state = gridState,
        columns = PosterColumns(cardSize),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 8.dp,
            bottom = 16.dp + bottomPadding.calculateBottomPadding()
        ),
        horizontalArrangement = Arrangement.spacedBy(spacing),
        verticalArrangement = Arrangement.spacedBy(spacing + 2.dp),
        modifier = modifier.fillMaxSize()
    ) {
        items(items, key = { "${it.effectiveMediaType}_${it.id ?: 0}" }) { media ->
            MediaPosterCard(
                media = media,
                onClick = { media.open(onMediaClick) },
                onLongClick = { media.open(onMediaLongClick) },
                cardSize = cardSize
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

/** A poster with its title and status. Smaller cards leave out what no longer fits. */
@Composable
fun MediaPosterCard(
    media: MediaResult,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    cardSize: CardSize = CardSize.LARGE
) {
    val shape = RoundedCornerShape(
        when (cardSize) {
            CardSize.LARGE -> 16.dp
            CardSize.MEDIUM -> 12.dp
            else -> 8.dp
        }
    )

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .combinedClickable(
                onClick = onClick,
                onLongClickLabel = "Request",
                onLongClick = onLongClick
            ),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column {
            Poster(media, cardSize)
            if (cardSize != CardSize.TINY) TitleAndYear(media, cardSize)
        }
    }
}

@Composable
private fun Poster(media: MediaResult, cardSize: CardSize) {
    val posterUrl = media.getFullPosterUrl()
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(0.68f)
            .background(DarkSurfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        if (!posterUrl.isNullOrBlank()) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(posterUrl)
                    .crossfade(true)
                    .build(),
                // Otherwise the title is written below
                contentDescription = media.displayTitle.takeIf { cardSize == CardSize.TINY },
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            PosterPlaceholder(media, cardSize)
        }

        val status = media.mediaInfo.toStatusBadge()
        TypeBadge(
            isTv = media.effectiveMediaType == "tv",
            // Next to a status there is only room for the icon
            showText = cardSize == CardSize.LARGE && status == null,
            isSmall = cardSize <= CardSize.SMALL,
            modifier = Modifier.align(Alignment.TopStart)
        )
        if (status != null) {
            StatusBadge(status, cardSize, Modifier.align(Alignment.TopEnd))
        }
    }
}

@Composable
private fun PosterPlaceholder(media: MediaResult, cardSize: CardSize) {
    val isSmall = cardSize <= CardSize.SMALL
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF2D3748), Color(0xFF1A202C))))
            .padding(if (isSmall) 4.dp else 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (!isSmall) {
            Icon(
                imageVector = if (media.effectiveMediaType == "tv") Icons.Rounded.Tv else Icons.Rounded.Movie,
                contentDescription = null,
                tint = PrimaryTeal,
                modifier = Modifier.size(36.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
        }
        Text(
            text = media.displayTitle,
            color = TextPrimaryDark,
            fontSize = if (isSmall) 11.sp else 12.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun TypeBadge(isTv: Boolean, showText: Boolean, isSmall: Boolean, modifier: Modifier = Modifier) {
    val text = if (isTv) "TV" else "Movie"
    Surface(
        shape = RoundedCornerShape(bottomEnd = 10.dp),
        color = Color.Black.copy(alpha = 0.65f),
        modifier = modifier
    ) {
        Row(
            modifier = if (isSmall) Modifier.padding(4.dp) else Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (isTv) Icons.Rounded.Tv else Icons.Rounded.Movie,
                contentDescription = text,
                tint = Color.White,
                modifier = Modifier.size(if (isSmall) 14.dp else 16.dp)
            )
            if (showText) {
                Spacer(modifier = Modifier.width(4.dp))
                Text(text = text, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun StatusBadge(status: MediaStatusBadge, cardSize: CardSize, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(bottomStart = 10.dp),
        color = status.color,
        modifier = modifier
    ) {
        if (cardSize == CardSize.LARGE) {
            Text(
                text = status.text,
                color = Color.Black,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
        } else {
            Icon(
                imageVector = status.icon,
                contentDescription = status.text,
                tint = Color.Black,
                modifier = Modifier
                    .padding(4.dp)
                    .size(if (cardSize == CardSize.MEDIUM) 18.dp else 14.dp)
            )
        }
    }
}

@Composable
private fun TitleAndYear(media: MediaResult, cardSize: CardSize) {
    val typography = MaterialTheme.typography
    Column(
        modifier = Modifier
            .fillMaxWidth()
            // Room for all lines of text, so all cards are equally high
            .heightIn(
                min = when (cardSize) {
                    CardSize.LARGE -> 78.dp
                    CardSize.MEDIUM -> 66.dp
                    else -> 40.dp
                }
            )
            .padding(
                when (cardSize) {
                    CardSize.LARGE -> 10.dp
                    CardSize.MEDIUM -> 8.dp
                    else -> 5.dp
                }
            )
    ) {
        Text(
            text = media.displayTitle,
            style = when (cardSize) {
                CardSize.LARGE -> typography.bodyMedium
                CardSize.MEDIUM -> typography.bodySmall
                else -> typography.labelSmall.copy(lineHeight = 14.sp)
            },
            fontWeight = FontWeight.Bold,
            color = TextPrimaryDark,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (cardSize != CardSize.SMALL) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = media.releaseYear ?: "",
                style = typography.bodySmall,
                color = TextSecondaryDark
            )
        }
    }
}

private class MediaStatusBadge(val text: String, val color: Color, val icon: ImageVector)

private fun MediaInfo?.toStatusBadge(): MediaStatusBadge? =
    this?.status.toStatusBadge() ?: this?.status4k.toStatusBadge(prefix = "4K ")

private fun Int?.toStatusBadge(prefix: String = ""): MediaStatusBadge? = when (this) {
    MediaStatus.AVAILABLE -> MediaStatusBadge("${prefix}Available", ApproveGreen, Icons.Rounded.Check)
    MediaStatus.PARTIALLY_AVAILABLE -> MediaStatusBadge("${prefix}Partly", ProgressBlue, Icons.Rounded.Check)
    MediaStatus.PROCESSING -> MediaStatusBadge("${prefix}Processing", ProgressBlue, Icons.Rounded.Downloading)
    MediaStatus.PENDING -> MediaStatusBadge("${prefix}Pending", PlexYellow, Icons.Rounded.Schedule)
    MediaStatus.BLOCKLISTED -> MediaStatusBadge("${prefix}Blocklisted", DeclineRed, Icons.Rounded.Block)
    MediaStatus.DECLINED -> MediaStatusBadge("${prefix}Declined", DeclineRed, Icons.Rounded.Block)
    else -> null
}

private val previewMedia = listOf(
    MediaResult(id = 1, title = "Avengers: Doomsday", mediaType = "movie", releaseDate = "2026-12-18"),
    MediaResult(
        id = 2, title = "The Hunger Games: Sunrise on the Reaping", mediaType = "movie", releaseDate = "2026-11-20",
        mediaInfo = MediaInfo(status = MediaStatus.PROCESSING)
    ),
    MediaResult(
        id = 3, name = "The Bear", mediaType = "tv", firstAirDate = "2022-06-23",
        mediaInfo = MediaInfo(status = MediaStatus.AVAILABLE)
    ),
    MediaResult(
        id = 4, title = "Dune: Part Three", mediaType = "movie", releaseDate = "2026-12-18",
        mediaInfo = MediaInfo(status = MediaStatus.PENDING)
    ),
    MediaResult(id = 5, title = "Revenge", mediaType = "movie", releaseDate = "2026-01-01"),
    MediaResult(id = 6, title = "Barbie", mediaType = "movie", releaseDate = "2023-07-21")
)

@Preview(name = "All card sizes", widthDp = 380, heightDp = 1100)
@Composable
private fun MediaGridPreview() {
    SeerrTheme {
        Column {
            CardSize.entries.forEach { size ->
                MediaGrid(
                    items = previewMedia,
                    onMediaClick = { _, _ -> },
                    onMediaLongClick = { _, _ -> },
                    cardSize = size,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
