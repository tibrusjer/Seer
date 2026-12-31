package com.limadd.seerr.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.limadd.seerr.data.model.CardSize
import com.limadd.seerr.data.model.MediaResult
import com.limadd.seerr.data.repository.SeerrRepository
import com.limadd.seerr.ui.components.MediaGrid
import com.limadd.seerr.ui.theme.DarkBackground
import com.limadd.seerr.ui.theme.DeclineRed
import com.limadd.seerr.ui.theme.PrimaryTeal
import com.limadd.seerr.ui.theme.TextPrimaryDark
import com.limadd.seerr.ui.theme.TextSecondaryDark

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PersonCreditsScreen(
    personId: Int,
    personName: String,
    repository: SeerrRepository,
    onMediaClick: (Int, String) -> Unit,
    onMediaLongClick: (Int, String) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    cardSize: CardSize = CardSize.LARGE,
    bottomPadding: PaddingValues = PaddingValues()
) {
    var credits by remember(personId) { mutableStateOf<List<MediaResult>>(emptyList()) }
    var isLoading by remember(personId) { mutableStateOf(true) }
    var errorMessage by remember(personId) { mutableStateOf<String?>(null) }
    var retryToken by remember(personId) { mutableStateOf(0) }

    LaunchedEffect(personId, retryToken) {
        isLoading = true
        errorMessage = null
        repository.getPersonCredits(personId).fold(
            onSuccess = {
                credits = it
                isLoading = false
            },
            onFailure = { error ->
                errorMessage = error.message ?: "Failed to load filmography"
                isLoading = false
            }
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = DarkBackground,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = personName.ifBlank { "Filmography" },
                        color = TextPrimaryDark,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = TextPrimaryDark
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = DarkBackground)
            )
        }
    ) { innerPadding ->
        val err = errorMessage
        when {
            isLoading -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = PrimaryTeal)
            }
            err != null -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(text = err, color = DeclineRed, textAlign = TextAlign.Center)
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(onClick = { retryToken++ }) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Retry")
                }
            }
            credits.isEmpty() -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No movies or TV shows found",
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextSecondaryDark
                )
            }
            else -> MediaGrid(
                items = credits,
                onMediaClick = onMediaClick,
                onMediaLongClick = onMediaLongClick,
                cardSize = cardSize,
                bottomPadding = bottomPadding,
                modifier = Modifier.padding(innerPadding)
            )
        }
    }
}
