package com.limadd.seerr.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.limadd.seerr.ui.theme.DarkBackground
import com.limadd.seerr.ui.theme.DeclineRed
import com.limadd.seerr.ui.theme.PrimaryTeal
import com.limadd.seerr.ui.theme.TextPrimaryDark
import com.limadd.seerr.ui.theme.TextSecondaryDark
import com.limadd.seerr.ui.viewmodel.MediaDetailsViewModel
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

/** Requests a title without leaving the list it was long-pressed in. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickRequestSheet(
    mediaId: Int,
    mediaType: String,
    viewModel: MediaDetailsViewModel,
    onOpenDetails: () -> Unit,
    onDismiss: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    LaunchedEffect(mediaId, mediaType) {
        viewModel.loadMediaDetails(mediaId, mediaType)
    }

    // The view model may still hold the title that was opened before this one
    val isCurrent = uiState.mediaId == mediaId && uiState.mediaType == mediaType
    val isDone = isCurrent && uiState.requestSubmissionSuccess
    LaunchedEffect(isDone) {
        if (isDone) {
            delay(TIME_TO_READ_RESULT)
            sheetState.hide()
            onDismiss()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = DarkBackground
    ) {
        val details = uiState.mediaDetails.takeIf { isCurrent }
        when {
            isCurrent && uiState.detailsError != null -> Text(
                text = uiState.detailsError.orEmpty(),
                color = DeclineRed,
                modifier = Modifier.padding(24.dp)
            )
            details == null -> Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = PrimaryTeal)
            }
            else -> Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, end = 20.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column {
                    Text(
                        text = details.displayTitle,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimaryDark
                    )
                    Text(
                        text = listOfNotNull(
                            if (uiState.isTv) "TV Show" else "Movie",
                            (details.releaseDate ?: details.firstAirDate)?.take(4)?.ifBlank { null }
                        ).joinToString("  •  "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondaryDark
                    )
                }
                RequestControls(
                    uiState = uiState,
                    onToggleSeason = viewModel::toggleSeasonSelection,
                    onToggleAllSeasons = viewModel::toggleAllSeasons,
                    onToggle4k = viewModel::toggleIs4k,
                    onSubmitRequest = viewModel::submitRequest
                )
                TextButton(onClick = onOpenDetails, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    Text("Show details", color = PrimaryTeal)
                }
            }
        }
    }
}

private val TIME_TO_READ_RESULT = 1800.milliseconds
