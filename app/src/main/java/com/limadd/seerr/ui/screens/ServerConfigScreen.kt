package com.limadd.seerr.ui.screens

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.limadd.seerr.ui.state.ConnectionStatus
import com.limadd.seerr.ui.components.AlertStatusCard
import com.limadd.seerr.ui.state.PlexAuthState
import com.limadd.seerr.ui.state.ServerConfigUiState
import com.limadd.seerr.ui.state.TestConnectionState
import com.limadd.seerr.ui.theme.ApproveGreen
import com.limadd.seerr.ui.theme.DarkBackground
import com.limadd.seerr.ui.theme.DarkSurface
import com.limadd.seerr.ui.theme.DarkSurfaceVariant
import com.limadd.seerr.ui.theme.DeclineRed
import com.limadd.seerr.ui.theme.PrimaryTeal
import com.limadd.seerr.ui.theme.SeerrTheme
import com.limadd.seerr.ui.theme.TextPrimaryDark
import com.limadd.seerr.ui.theme.TextSecondaryDark
import com.limadd.seerr.ui.viewmodel.ServerConfigViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ServerConfigScreen(
    viewModel: ServerConfigViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    isInitialSetup: Boolean = false
) {
    val uiState by viewModel.uiState.collectAsState()
    val withLocalNetwork = rememberLocalNetworkRequest()

    if (!isInitialSetup) {
        // Also when the user comes back from changing it in Seerr
        LifecycleResumeEffect(Unit) {
            viewModel.observeAlertStatus()
            onPauseOrDispose {}
        }
    }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = DarkBackground
    ) {
        ServerConfigContent(
            uiState = uiState,
            onUrlChange = viewModel::updateServerUrl,
            onApiKeyChange = viewModel::updateApiKey,
            onStartPlexAuth = { withLocalNetwork(viewModel::startPlexAuth) },
            onContinuePlexAuth = { withLocalNetwork(viewModel::continuePlexAuth) },
            onCheckPlexPin = viewModel::checkPlexPinStatus,
            onCancelPlexAuth = viewModel::resetPlexAuthState,
            onTestConnection = { withLocalNetwork(viewModel::testConnection) },
            onSave = { withLocalNetwork { viewModel.saveServerConfig(onNavigateBack) } },
            onClear = viewModel::clearServerConfig,
            onNavigateBack = onNavigateBack,
            isInitialSetup = isInitialSetup
        )
    }
}

/**
 * Returns a function that asks for local network access where Android requires it (17+), then runs
 * the action. The action also runs when access is denied, since the server may be on the internet.
 */
@Composable
private fun rememberLocalNetworkRequest(): (() -> Unit) -> Unit {
    val context = LocalContext.current
    var pendingAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        pendingAction?.invoke()
        pendingAction = null
    }
    return { action ->
        if (Build.VERSION.SDK_INT < 37 ||
            context.checkSelfPermission(Manifest.permission.ACCESS_LOCAL_NETWORK) == PackageManager.PERMISSION_GRANTED
        ) {
            action()
        } else {
            pendingAction = action
            launcher.launch(Manifest.permission.ACCESS_LOCAL_NETWORK)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ServerConfigContent(
    uiState: ServerConfigUiState,
    onUrlChange: (String) -> Unit,
    onApiKeyChange: (String) -> Unit,
    onStartPlexAuth: () -> Unit = {},
    onContinuePlexAuth: () -> Unit = {},
    onCheckPlexPin: (Long) -> Unit = {},
    onCancelPlexAuth: () -> Unit = {},
    onTestConnection: () -> Unit,
    onSave: () -> Unit,
    onClear: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    isInitialSetup: Boolean = false
) {
    var apiKeyVisible by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(uiState.saveSuccess) {
        if (uiState.saveSuccess) {
            snackbarHostState.showSnackbar("Server configuration saved successfully!")
        }
    }

    LaunchedEffect(uiState.errorMessage) {
        uiState.errorMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val pinState = uiState.plexAuthState as? PlexAuthState.PlexPinCreated
    if (pinState != null) {
        // Check right away when the user comes back from the browser
        LifecycleResumeEffect(pinState.pinId) {
            onCheckPlexPin(pinState.pinId)
            onPauseOrDispose {}
        }
        PlexPinDialog(
            code = pinState.code,
            onOpenPlex = {
                context.getSystemService(ClipboardManager::class.java)
                    .setPrimaryClip(ClipData.newPlainText("Plex code", pinState.code))
                context.openInBrowser(pinState.verificationUrl)
            },
            onCancel = onCancelPlexAuth
        )
    }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = DarkBackground
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = DarkBackground,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = if (isInitialSetup) "Connect to Seerr" else "Server Settings",
                            fontWeight = FontWeight.Bold,
                            color = TextPrimaryDark
                        )
                    },
                    navigationIcon = {
                        if (!isInitialSetup) {
                            IconButton(onClick = onNavigateBack) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Back",
                                    tint = TextPrimaryDark
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = DarkBackground
                    )
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Spacer(modifier = Modifier.height(4.dp))

                // Status Card
                ConnectionStatusCard(
                    connectionStatus = uiState.connectionStatus,
                    testState = uiState.testConnectionState
                )

                if (uiState.alertStatus != null && !isInitialSetup) {
                    AlertStatusCard(uiState.alertStatus)
                }

                // Plex OAuth Section
                PlexAuthCard(
                    plexAuthState = uiState.plexAuthState,
                    currentPlexToken = uiState.plexToken ?: "",
                    onStartPlexAuth = onStartPlexAuth,
                    onContinue = onContinuePlexAuth,
                    canContinue = uiState.serverUrl.isNotBlank()
                )

                Text(
                    text = if (uiState.plexAuthState is PlexAuthState.ServerNeeded) {
                        "Where is your Seerr server?"
                    } else {
                        "Or connect with a server URL and API key"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondaryDark
                )

                // Server URL input
                OutlinedTextField(
                    value = uiState.serverUrl,
                    onValueChange = onUrlChange,
                    label = { Text("Server URL", color = TextSecondaryDark) },
                    placeholder = { Text("http://192.168.1.100:5055", color = TextSecondaryDark.copy(alpha = 0.5f)) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Link,
                            contentDescription = null,
                            tint = PrimaryTeal
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Next
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PrimaryTeal,
                        unfocusedBorderColor = DarkSurfaceVariant,
                        focusedTextColor = TextPrimaryDark,
                        unfocusedTextColor = TextPrimaryDark,
                        focusedContainerColor = DarkSurface,
                        unfocusedContainerColor = DarkSurface
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                // API Key input (Alternative / Standard Auth)
                OutlinedTextField(
                    value = uiState.apiKey,
                    onValueChange = onApiKeyChange,
                    label = { Text("API Key", color = TextSecondaryDark) },
                    placeholder = { Text("Overseerr / Jellyseerr API key", color = TextSecondaryDark.copy(alpha = 0.5f)) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Key,
                            contentDescription = null,
                            tint = PrimaryTeal
                        )
                    },
                    trailingIcon = {
                        IconButton(onClick = { apiKeyVisible = !apiKeyVisible }) {
                            Icon(
                                imageVector = if (apiKeyVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (apiKeyVisible) "Hide API Key" else "Show API Key",
                                tint = TextSecondaryDark
                            )
                        }
                    },
                    singleLine = true,
                    visualTransformation = if (apiKeyVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PrimaryTeal,
                        unfocusedBorderColor = DarkSurfaceVariant,
                        focusedTextColor = TextPrimaryDark,
                        unfocusedTextColor = TextPrimaryDark,
                        focusedContainerColor = DarkSurface,
                        unfocusedContainerColor = DarkSurface
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                // Test Connection Button
                OutlinedButton(
                    onClick = onTestConnection,
                    enabled = uiState.isValidInput && uiState.connectionStatus != ConnectionStatus.TESTING,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, PrimaryTeal),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = PrimaryTeal
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    if (uiState.connectionStatus == ConnectionStatus.TESTING) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = PrimaryTeal,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Testing Connection...")
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Test Connection", fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Save Settings Button
                Button(
                    onClick = onSave,
                    enabled = uiState.isValidInput && !uiState.isSaving,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PrimaryTeal,
                        contentColor = Color.Black
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    if (uiState.isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = Color.Black,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Save,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Save Configuration",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Clear / Disconnect Button if configured
                if (uiState.isConfigured) {
                    OutlinedButton(
                        onClick = onClear,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, DeclineRed.copy(alpha = 0.5f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = DeclineRed
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Text("Disconnect & Clear Server", fontWeight = FontWeight.Medium)
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

/**
 * Opens [url] in the default browser, even if another app such as Plex claims the address.
 */
private fun Context.openInBrowser(url: String) {
    // The selector matches any https address, which only browsers handle
    val anyWebPage = Intent(Intent.ACTION_VIEW, Uri.parse("https:"))
        .addCategory(Intent.CATEGORY_BROWSABLE)
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply { selector = anyWebPage }
    try {
        startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        // No browser installed; the dialog still shows the code and plex.tv/link
    }
}

@Composable
private fun PlexPinDialog(
    code: String,
    onOpenPlex: () -> Unit,
    onCancel: () -> Unit
) {
    AlertDialog(
        onDismissRequest = {},
        icon = {
            Icon(
                imageVector = Icons.Rounded.Shield,
                contentDescription = null,
                tint = Color(0xFFE5A00D)
            )
        },
        title = { Text(text = "Link your Plex account", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Enter this code at plex.tv/link",
                    style = MaterialTheme.typography.bodyMedium
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    code.forEach { character ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFFE5A00D).copy(alpha = 0.15f),
                            border = BorderStroke(1.dp, Color(0xFFE5A00D))
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.size(width = 48.dp, height = 60.dp)
                            ) {
                                Text(
                                    text = character.toString(),
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFE5A00D)
                                )
                            }
                        }
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = Color(0xFFE5A00D),
                        strokeWidth = 2.dp
                    )
                    Text(
                        text = "You'll be signed in automatically",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onOpenPlex,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE5A00D), contentColor = Color.Black)
            ) {
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Open in browser", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onCancel) {
                Text("Cancel", color = TextSecondaryDark)
            }
        },
        containerColor = DarkSurface,
        titleContentColor = TextPrimaryDark,
        textContentColor = TextSecondaryDark
    )
}

@Preview(name = "Plex PIN Dialog Preview")
@Composable
private fun PlexPinDialogPreview() {
    SeerrTheme {
        PlexPinDialog(code = "AB12", onOpenPlex = {}, onCancel = {})
    }
}

@Composable
fun PlexAuthCard(
    plexAuthState: PlexAuthState,
    currentPlexToken: String,
    onStartPlexAuth: () -> Unit,
    onContinue: () -> Unit,
    canContinue: Boolean,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = DarkSurface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFFE5A00D).copy(alpha = 0.15f),
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = Color(0xFFE5A00D),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column {
                    Text(
                        text = "Plex Authentication",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimaryDark
                    )
                    Text(
                        text = when {
                            currentPlexToken.isNotBlank() -> "Signed in with Plex"
                            else -> "Finds your Seerr server automatically"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondaryDark
                    )
                }
            }

            when (plexAuthState) {
                is PlexAuthState.Idle -> {
                    Button(
                        onClick = onStartPlexAuth,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFE5A00D),
                            contentColor = Color.Black
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                    ) {
                        Text("Sign in with Plex", fontWeight = FontWeight.Bold)
                    }
                }
                is PlexAuthState.PlexPinLoading -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = Color(0xFFE5A00D),
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Generating Plex PIN...", color = TextSecondaryDark, fontSize = 14.sp)
                    }
                }
                is PlexAuthState.PlexPinCreated -> {
                    Text(
                        text = "Waiting for you to enter ${plexAuthState.code} at plex.tv/link",
                        color = TextSecondaryDark,
                        fontSize = 14.sp
                    )
                }
                is PlexAuthState.FindingServer -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = PrimaryTeal,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Looking for your Seerr server...", color = TextSecondaryDark, fontSize = 14.sp)
                    }
                }
                is PlexAuthState.ServerNeeded -> {
                    Text(text = plexAuthState.message, color = TextSecondaryDark, fontSize = 14.sp)
                    Button(
                        onClick = onContinue,
                        enabled = canContinue,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFE5A00D),
                            contentColor = Color.Black
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                    ) {
                        Text("Continue", fontWeight = FontWeight.Bold)
                    }
                }
                is PlexAuthState.Authenticating -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = PrimaryTeal,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Authenticating with Seerr server...", color = TextSecondaryDark, fontSize = 14.sp)
                    }
                }
                is PlexAuthState.Authenticated -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(imageVector = Icons.Rounded.CheckCircle, contentDescription = null, tint = ApproveGreen, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Authenticated as ${plexAuthState.user.displayName}", color = ApproveGreen, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                }
                is PlexAuthState.Error -> {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(text = plexAuthState.message, color = DeclineRed, style = MaterialTheme.typography.bodySmall)
                        OutlinedButton(
                            onClick = onStartPlexAuth,
                            border = BorderStroke(1.dp, DeclineRed),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = DeclineRed)
                        ) {
                            Text("Retry Plex Auth")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ConnectionStatusCard(
    connectionStatus: ConnectionStatus,
    testState: TestConnectionState,
    modifier: Modifier = Modifier
) {
    val (statusColor, statusText, statusIcon) = when (connectionStatus) {
        ConnectionStatus.CONNECTED -> Triple(ApproveGreen, "Connected to Server", Icons.Rounded.CheckCircle)
        ConnectionStatus.TESTING -> Triple(PrimaryTeal, "Connecting...", Icons.Rounded.Dns)
        ConnectionStatus.DISCONNECTED, ConnectionStatus.ERROR -> Triple(DeclineRed, "Connection Failed", Icons.Rounded.ErrorOutline)
        ConnectionStatus.UNCONFIGURED -> Triple(TextSecondaryDark, "Server Unconfigured", Icons.Rounded.Dns)
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = DarkSurface
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = statusColor.copy(alpha = 0.15f),
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = statusIcon,
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column {
                Text(
                    text = "Server Status",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondaryDark
                )
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = statusColor
                )
                if (testState is TestConnectionState.Success) {
                    Text(
                        text = "Logged in as: ${testState.user.displayName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondaryDark
                    )
                } else if (testState is TestConnectionState.Error) {
                    Text(
                        text = testState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = DeclineRed,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Preview(name = "Server Config Content Preview")
@Composable
fun ServerConfigContentPreview() {
    SeerrTheme {
        ServerConfigContent(
            uiState = ServerConfigUiState(
                serverUrl = "http://192.168.1.100:5055",
                apiKey = "abcdef1234567890",
                connectionStatus = ConnectionStatus.CONNECTED
            ),
            onUrlChange = {},
            onApiKeyChange = {},
            onTestConnection = {},
            onSave = {},
            onClear = {},
            onNavigateBack = {}
        )
    }
}
