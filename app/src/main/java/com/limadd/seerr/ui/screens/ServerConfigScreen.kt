package com.limadd.seerr.ui.screens

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.net.toUri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Person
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
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.limadd.seerr.R
import com.limadd.seerr.seerrApp
import com.limadd.seerr.ui.components.AlertStatusCard
import com.limadd.seerr.ui.state.AlertStatus
import com.limadd.seerr.ui.state.ConnectionStatus
import com.limadd.seerr.ui.state.PlexAuthState
import com.limadd.seerr.ui.state.ServerConfigUiState
import com.limadd.seerr.ui.state.TestConnectionState
import com.limadd.seerr.ui.theme.ApproveGreen
import com.limadd.seerr.ui.theme.DarkBackground
import com.limadd.seerr.ui.theme.DarkSurface
import com.limadd.seerr.ui.theme.DeclineRed
import com.limadd.seerr.ui.theme.PlexYellow
import com.limadd.seerr.ui.theme.PrimaryTeal
import com.limadd.seerr.ui.theme.SeerrTheme
import com.limadd.seerr.ui.theme.TextPrimaryDark
import com.limadd.seerr.ui.theme.TextSecondaryDark
import com.limadd.seerr.ui.viewmodel.ServerConfigViewModel

@Composable
fun ServerConfigScreen(
    viewModel: ServerConfigViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    isInitialSetup: Boolean = false,
    updateCard: @Composable () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val withLocalNetwork = rememberLocalNetworkRequest()

    // A message that was on screen when the user left is not news when they come back
    DisposableEffect(Unit) {
        onDispose { viewModel.messageShown() }
    }

    if (!isInitialSetup) {
        // Also when the user comes back from changing it in Seerr
        LifecycleResumeEffect(Unit) {
            viewModel.observeAlertStatus()
            context.seerrApp()?.ensurePushRegistered()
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
            onFallbackUrlChange = viewModel::updateFallbackUrl,
            onProfileNameChange = viewModel::updateProfileName,
            onSaveFallbackUrl = viewModel::saveFallbackUrl,
            onSwitchProfile = viewModel::switchProfile,
            onDeleteProfile = viewModel::deleteProfile,
            onStartAddingServer = viewModel::startAddingServer,
            onCancelAddingServer = viewModel::cancelAddingServer,
            onApiKeyChange = viewModel::updateApiKey,
            onStartPlexAuth = { withLocalNetwork(viewModel::startPlexAuth) },
            onContinuePlexAuth = { withLocalNetwork(viewModel::continuePlexAuth) },
            onCheckPlexPin = viewModel::checkPlexPinStatus,
            onCancelPlexAuth = viewModel::resetPlexAuthState,
            onTestConnection = { withLocalNetwork(viewModel::testConnection) },
            onSave = { withLocalNetwork { viewModel.saveServerConfig(onNavigateBack) } },
            onUserNameChange = viewModel::updateUserName,
            onPasswordChange = viewModel::updatePassword,
            onPasswordSignIn = { withLocalNetwork { viewModel.signInWithPassword(onNavigateBack) } },
            onClear = viewModel::clearServerConfig,
            onMessageShown = viewModel::messageShown,
            isInitialSetup = isInitialSetup,
            updateCard = updateCard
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
    onTestConnection: () -> Unit,
    onSave: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
    onFallbackUrlChange: (String) -> Unit = {},
    onProfileNameChange: (String) -> Unit = {},
    onSaveFallbackUrl: () -> Unit = {},
    onSwitchProfile: (String) -> Unit = {},
    onDeleteProfile: (String) -> Unit = {},
    onStartAddingServer: () -> Unit = {},
    onCancelAddingServer: () -> Unit = {},
    onUserNameChange: (String) -> Unit = {},
    onPasswordChange: (String) -> Unit = {},
    onPasswordSignIn: () -> Unit = {},
    onStartPlexAuth: () -> Unit = {},
    onContinuePlexAuth: () -> Unit = {},
    onCheckPlexPin: (Long) -> Unit = {},
    onCancelPlexAuth: () -> Unit = {},
    onMessageShown: () -> Unit = {},
    isInitialSetup: Boolean = false,
    updateCard: @Composable () -> Unit = {}
) {
    var showManual by rememberSaveable { mutableStateOf(false) }
    var confirmSignOut by rememberSaveable { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(uiState.saveSuccess) {
        if (uiState.saveSuccess) {
            snackbarHostState.showSnackbar("Connection saved")
            onMessageShown()
        }
    }

    LaunchedEffect(uiState.errorMessage) {
        uiState.errorMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            onMessageShown()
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
                    ?.setPrimaryClip(ClipData.newPlainText("Plex code", pinState.code))
                context.openInBrowser(pinState.verificationUrl)
            },
            onCancel = onCancelPlexAuth
        )
    }

    if (confirmSignOut) {
        val (active, others) = uiState.savedProfiles.partition { it.id == uiState.activeProfileId }
        SignOutDialog(
            server = active.firstOrNull()?.displayName ?: "this server",
            nextServer = others.firstOrNull()?.displayName,
            onConfirm = {
                confirmSignOut = false
                onClear()
            },
            onDismiss = { confirmSignOut = false }
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = DarkBackground,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (isInitialSetup) "Welcome to Seer" else "Settings",
                        fontWeight = FontWeight.Bold,
                        color = TextPrimaryDark
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = DarkBackground)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .padding(horizontal = 20.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (isInitialSetup) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_seer_logo),
                        contentDescription = null,
                        modifier = Modifier.size(72.dp)
                    )
                    Text(
                        text = "Browse movies and TV shows, request what you want to watch and approve requests. " +
                            "Works with Seerr and Ombi.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextSecondaryDark
                    )
                }
            }

            if (uiState.connectionStatus != ConnectionStatus.UNCONFIGURED) {
                ConnectionStatusCard(uiState)
            }

            if (!isInitialSetup && uiState.savedProfiles.isNotEmpty()) {
                SavedServersCard(
                    profiles = uiState.savedProfiles,
                    activeProfileId = uiState.activeProfileId,
                    isAddingServer = uiState.isAddingServer,
                    onSwitch = onSwitchProfile,
                    onDelete = onDeleteProfile,
                    onAddClick = {
                        showManual = true
                        onStartAddingServer()
                    },
                    onCancelAdd = {
                        showManual = false
                        onCancelAddingServer()
                    }
                )
            }

            if (uiState.isConfigured && !isInitialSetup && !uiState.isAddingServer) {
                FallbackUrlCard(
                    fallbackUrl = uiState.fallbackUrl,
                    onFallbackUrlChange = onFallbackUrlChange,
                    onSave = onSaveFallbackUrl
                )
            }

            if (uiState.alertStatus != null && !isInitialSetup) {
                AlertStatusCard(uiState.alertStatus)
            }

            updateCard()

            // Once signed in there is nothing left to do here, except while a new sign-in is running
            val isSignedInAsUser = uiState.isConfigured && uiState.apiKey.isBlank()
            val isPlexIdle = uiState.plexAuthState is PlexAuthState.Idle ||
                uiState.plexAuthState is PlexAuthState.Authenticated
            if (!isSignedInAsUser || !isPlexIdle || uiState.isAddingServer) {
                PlexAuthCard(
                    plexAuthState = uiState.plexAuthState,
                    onStartPlexAuth = onStartPlexAuth,
                    onContinue = onContinuePlexAuth,
                    canContinue = uiState.serverUrl.isNotBlank()
                )
            }

            val isServerNeeded = uiState.plexAuthState is PlexAuthState.ServerNeeded
            if (isServerNeeded && !showManual) {
                ServerUrlField(uiState.serverUrl, onUrlChange, ImeAction.Done)
            }

            ManualConnectionToggle(
                text = if (uiState.isConfigured && !uiState.isAddingServer) "Connection details" else "Other ways to sign in",
                isExpanded = showManual || uiState.isAddingServer,
                onToggle = { showManual = !showManual }
            )
            AnimatedVisibility(visible = showManual || uiState.isAddingServer) {
                ManualConnection(
                    uiState = uiState,
                    onUrlChange = onUrlChange,
                    onFallbackUrlChange = onFallbackUrlChange,
                    onProfileNameChange = onProfileNameChange,
                    onApiKeyChange = onApiKeyChange,
                    onTestConnection = onTestConnection,
                    onSave = onSave,
                    onUserNameChange = onUserNameChange,
                    onPasswordChange = onPasswordChange,
                    onPasswordSignIn = onPasswordSignIn
                )
            }

            if (uiState.isConfigured) {
                OutlinedButton(
                    onClick = { confirmSignOut = true },
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, DeclineRed.copy(alpha = 0.5f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = DeclineRed),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Text("Sign out", fontWeight = FontWeight.Bold)
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ManualConnectionToggle(text: String, isExpanded: Boolean, onToggle: () -> Unit) {
    TextButton(
        onClick = onToggle,
        modifier = Modifier.semantics { stateDescription = if (isExpanded) "Expanded" else "Collapsed" }
    ) {
        Text(text, color = PrimaryTeal, fontWeight = FontWeight.Medium)
        Spacer(modifier = Modifier.width(4.dp))
        Icon(
            imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
            contentDescription = null,
            tint = PrimaryTeal
        )
    }
}

/** Server address with an API key or an Ombi account, for people who don't sign in with Plex. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ManualConnection(
    uiState: ServerConfigUiState,
    onUrlChange: (String) -> Unit,
    onFallbackUrlChange: (String) -> Unit,
    onProfileNameChange: (String) -> Unit,
    onApiKeyChange: (String) -> Unit,
    onTestConnection: () -> Unit,
    onSave: () -> Unit,
    onUserNameChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onPasswordSignIn: () -> Unit
) {
    var useAccount by rememberSaveable { mutableStateOf(false) }
    // The stored settings may load after this screen
    val hasAccount = uiState.isConfigured && uiState.userName.isNotBlank() && !uiState.isAddingServer
    LaunchedEffect(hasAccount) { if (hasAccount) useAccount = true }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            listOf("API key" to false, "Ombi account" to true).forEachIndexed { index, (label, isAccount) ->
                SegmentedButton(
                    selected = useAccount == isAccount,
                    onClick = { useAccount = isAccount },
                    shape = SegmentedButtonDefaults.itemShape(index, count = 2),
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = PrimaryTeal,
                        activeContentColor = Color.Black,
                        inactiveContainerColor = DarkSurface,
                        inactiveContentColor = TextPrimaryDark
                    )
                ) {
                    Text(label)
                }
            }
        }

        if (uiState.isAddingServer) {
            OutlinedTextField(
                value = uiState.profileName,
                onValueChange = onProfileNameChange,
                label = { Text("Server name (optional)") },
                placeholder = { Text("Home, Cabin, Friends…") },
                leadingIcon = { Icon(Icons.Rounded.Dns, contentDescription = null, tint = PrimaryTeal) },
                singleLine = true,
                colors = fieldColors(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        ServerUrlField(uiState.serverUrl, onUrlChange, ImeAction.Next)

        if (!useAccount) {
            OutlinedTextField(
                value = uiState.fallbackUrl,
                onValueChange = onFallbackUrlChange,
                label = { Text("Remote / fallback address (optional)") },
                placeholder = { Text("https://seer.example.com") },
                leadingIcon = { Icon(Icons.Rounded.Link, contentDescription = null, tint = PrimaryTeal) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next),
                colors = fieldColors(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (useAccount) {
            AccountSignIn(uiState, onUserNameChange, onPasswordChange, onPasswordSignIn)
        } else {
            ApiKeySignIn(uiState, onApiKeyChange, onTestConnection, onSave)
        }
    }
}

@Composable
private fun SavedServersCard(
    profiles: List<com.limadd.seerr.data.local.ServerConfig>,
    activeProfileId: String,
    isAddingServer: Boolean,
    onSwitch: (String) -> Unit,
    onDelete: (String) -> Unit,
    onAddClick: () -> Unit,
    onCancelAdd: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = DarkSurface)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Saved servers",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = TextPrimaryDark
            )
            profiles.forEach { profile ->
                val isActive = profile.id == activeProfileId && !isAddingServer
                Surface(
                    onClick = { if (!isActive) onSwitch(profile.id) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (isActive) PrimaryTeal.copy(alpha = 0.14f) else DarkBackground.copy(alpha = 0.5f),
                    border = if (isActive) BorderStroke(1.dp, PrimaryTeal) else null
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = profile.displayName,
                                color = if (isActive) PrimaryTeal else TextPrimaryDark,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = profile.serverType.displayName +
                                    if (profile.fallbackUrl.isNotBlank()) " · Auto fallback" else "",
                                color = TextSecondaryDark,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        if (isActive) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = "Active", tint = PrimaryTeal)
                        }
                        if (profiles.size > 1) {
                            IconButton(onClick = { onDelete(profile.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove server", tint = TextSecondaryDark)
                            }
                        }
                    }
                }
            }
            TextButton(onClick = if (isAddingServer) onCancelAdd else onAddClick) {
                if (!isAddingServer) {
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = PrimaryTeal)
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                    text = if (isAddingServer) "Cancel adding server" else "Add another server",
                    color = PrimaryTeal,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun FallbackUrlCard(
    fallbackUrl: String,
    onFallbackUrlChange: (String) -> Unit,
    onSave: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = DarkSurface)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Remote / fallback address",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = TextPrimaryDark
            )
            Text(
                text = "Optional public address used automatically when your home network can't be reached.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondaryDark
            )
            OutlinedTextField(
                value = fallbackUrl,
                onValueChange = onFallbackUrlChange,
                placeholder = { Text("https://seer.example.com") },
                leadingIcon = { Icon(Icons.Rounded.Link, contentDescription = null, tint = PrimaryTeal) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
                colors = fieldColors(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedButton(
                onClick = onSave,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = PrimaryTeal),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Save fallback address", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun AccountSignIn(
    uiState: ServerConfigUiState,
    onUserNameChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onSignIn: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        OutlinedTextField(
            value = uiState.userName,
            onValueChange = onUserNameChange,
            label = { Text("Username") },
            leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null, tint = PrimaryTeal) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.None,
                autoCorrectEnabled = false,
                imeAction = ImeAction.Next
            ),
            colors = fieldColors(),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .semantics { contentType = ContentType.Username }
        )
        SecretField(
            value = uiState.password,
            onValueChange = onPasswordChange,
            name = "password",
            help = "The app signs in with it once and doesn't store it.",
            modifier = Modifier.semantics { contentType = ContentType.Password }
        )
        PrimaryButton(
            text = if (uiState.isSaving) "Signing in…" else "Sign in",
            enabled = uiState.isValidAccountInput && !uiState.isSaving,
            onClick = onSignIn
        )
    }
}

/** A field whose text is hidden until the user asks to see it. */
@Composable
private fun SecretField(
    value: String,
    onValueChange: (String) -> Unit,
    name: String,
    help: String,
    modifier: Modifier = Modifier
) {
    var isVisible by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(name.replaceFirstChar { it.uppercase() }) },
        supportingText = { Text(help, color = TextSecondaryDark) },
        leadingIcon = { Icon(Icons.Rounded.Key, contentDescription = null, tint = PrimaryTeal) },
        trailingIcon = {
            IconButton(onClick = { isVisible = !isVisible }) {
                Icon(
                    imageVector = if (isVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                    contentDescription = if (isVisible) "Hide $name" else "Show $name",
                    tint = TextSecondaryDark
                )
            }
        },
        singleLine = true,
        visualTransformation = if (isVisible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
        colors = fieldColors(),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
private fun PrimaryButton(text: String, enabled: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(50),
        colors = ButtonDefaults.buttonColors(containerColor = PrimaryTeal, contentColor = Color.Black),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
    ) {
        Text(text = text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ApiKeySignIn(
    uiState: ServerConfigUiState,
    onApiKeyChange: (String) -> Unit,
    onTestConnection: () -> Unit,
    onSave: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        SecretField(
            value = uiState.apiKey,
            onValueChange = onApiKeyChange,
            name = "API key",
            help = if (uiState.plexToken.isNullOrBlank()) {
                "In Seerr: Settings › General. In Ombi: Settings › Configuration › General."
            } else {
                "Not needed while you're signed in with Plex."
            }
        )

        val isTesting = uiState.connectionStatus == ConnectionStatus.TESTING
        OutlinedButton(
            onClick = onTestConnection,
            enabled = uiState.isValidInput && !isTesting,
            shape = RoundedCornerShape(50),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = PrimaryTeal),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Text(if (isTesting) "Testing…" else "Test connection", fontWeight = FontWeight.Bold)
        }

        PrimaryButton(
            text = if (uiState.isSaving) "Saving…" else "Save",
            enabled = uiState.isValidInput && !uiState.isSaving,
            onClick = onSave
        )
    }
}

@Composable
private fun ServerUrlField(serverUrl: String, onUrlChange: (String) -> Unit, imeAction: ImeAction) {
    OutlinedTextField(
        value = serverUrl,
        onValueChange = onUrlChange,
        label = { Text("Server address") },
        placeholder = { Text("http://192.168.1.100:5055") },
        leadingIcon = { Icon(Icons.Rounded.Link, contentDescription = null, tint = PrimaryTeal) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = imeAction),
        colors = fieldColors(),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = PrimaryTeal,
    unfocusedBorderColor = TextSecondaryDark.copy(alpha = 0.6f),
    focusedLabelColor = PrimaryTeal,
    unfocusedLabelColor = TextSecondaryDark,
    focusedPlaceholderColor = TextSecondaryDark,
    unfocusedPlaceholderColor = TextSecondaryDark,
    focusedTextColor = TextPrimaryDark,
    unfocusedTextColor = TextPrimaryDark,
    focusedContainerColor = DarkSurface,
    unfocusedContainerColor = DarkSurface
)

/** [nextServer] is the saved server that opens afterwards, if there is one. */
@Composable
private fun SignOutDialog(server: String, nextServer: String?, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Sign out?", fontWeight = FontWeight.Bold) },
        text = {
            Text(
                if (nextServer == null) {
                    "This device forgets your server and account. Your requests stay on the server."
                } else {
                    "This device forgets $server and your account there. You stay signed in to $nextServer, " +
                        "which opens instead. Your requests stay on the server."
                }
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("Sign out", color = DeclineRed, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextPrimaryDark)
            }
        },
        containerColor = DarkSurface,
        titleContentColor = TextPrimaryDark,
        textContentColor = TextSecondaryDark
    )
}

/**
 * Opens [url] in the default browser, even if another app such as Plex claims the address.
 */
private fun Context.openInBrowser(url: String) {
    // The selector matches any https address, which only browsers handle
    val anyWebPage = Intent(Intent.ACTION_VIEW, "https:".toUri())
        .addCategory(Intent.CATEGORY_BROWSABLE)
    val intent = Intent(Intent.ACTION_VIEW, url.toUri()).apply { selector = anyWebPage }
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
                tint = PlexYellow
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
                    text = "On any phone or computer, open plex.tv/link and enter this code. Or approve it in this device's browser.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    // Read as one code instead of four loose characters
                    modifier = Modifier.clearAndSetSemantics {
                        contentDescription = "Code: ${code.toList().joinToString(" ")}"
                    }
                ) {
                    code.forEach { character ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = PlexYellow.copy(alpha = 0.15f),
                            border = BorderStroke(1.dp, PlexYellow)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.size(width = 52.dp, height = 64.dp)
                            ) {
                                Text(
                                    text = character.toString(),
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = PlexYellow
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
                        color = PlexYellow,
                        strokeWidth = 2.dp
                    )
                    Text(
                        text = "You'll be signed in automatically",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onOpenPlex,
                colors = ButtonDefaults.buttonColors(containerColor = PlexYellow, contentColor = Color.Black)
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
                    color = PlexYellow.copy(alpha = 0.15f),
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = PlexYellow,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column {
                    Text(
                        text = "Plex account",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimaryDark
                    )
                    Text(
                        text = "Finds your server automatically",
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
                            containerColor = PlexYellow,
                            contentColor = Color.Black
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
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
                            color = PlexYellow,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Getting a code from Plex…", color = TextSecondaryDark, fontSize = 14.sp)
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
                        Text("Looking for your server…", color = TextSecondaryDark, fontSize = 14.sp)
                    }
                }
                is PlexAuthState.ServerNeeded -> {
                    Text(text = plexAuthState.message, color = TextSecondaryDark, fontSize = 14.sp)
                    Button(
                        onClick = onContinue,
                        enabled = canContinue,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PlexYellow,
                            contentColor = Color.Black
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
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
                        Text("Signing in…", color = TextSecondaryDark, fontSize = 14.sp)
                    }
                }
                is PlexAuthState.Authenticated -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(imageVector = Icons.Rounded.CheckCircle, contentDescription = null, tint = ApproveGreen, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Signed in as ${plexAuthState.user.displayName}", color = ApproveGreen, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                }
                is PlexAuthState.Error -> {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(text = plexAuthState.message, color = DeclineRed, style = MaterialTheme.typography.bodyMedium)
                        OutlinedButton(
                            onClick = onStartPlexAuth,
                            border = BorderStroke(1.dp, DeclineRed),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = DeclineRed)
                        ) {
                            Text("Try again")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ConnectionStatusCard(uiState: ServerConfigUiState, modifier: Modifier = Modifier) {
    val testState = uiState.testConnectionState
    val (statusColor, statusText, statusIcon) = when (uiState.connectionStatus) {
        ConnectionStatus.CONNECTED -> Triple(ApproveGreen, "Connected to ${uiState.serverType.displayName}", Icons.Rounded.CheckCircle)
        ConnectionStatus.TESTING -> Triple(PrimaryTeal, "Connecting…", Icons.Rounded.Dns)
        ConnectionStatus.DISCONNECTED, ConnectionStatus.ERROR ->
            Triple(DeclineRed, "Can't reach ${if (uiState.isConfigured) uiState.serverType.displayName else "the server"}", Icons.Rounded.ErrorOutline)
        ConnectionStatus.UNCONFIGURED -> Triple(TextSecondaryDark, "Not connected", Icons.Rounded.Dns)
    }
    val details = when {
        testState is TestConnectionState.Error -> testState.message
        testState is TestConnectionState.Success -> "Signed in as ${testState.user.displayName}"
        // While adding a server, the fields belong to the new one
        !uiState.isConfigured || uiState.isAddingServer -> null
        uiState.apiKey.isNotBlank() -> "Signed in with an API key"
        !uiState.plexToken.isNullOrBlank() -> "Signed in with Plex"
        else -> "Signed in as ${uiState.userName}"
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = DarkSurface)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(imageVector = statusIcon, contentDescription = null, tint = statusColor)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = statusColor
                )
                if (details != null) {
                    Text(text = details, style = MaterialTheme.typography.bodyMedium, color = TextPrimaryDark)
                }
                if (uiState.serverUrl.isNotBlank()) {
                    Text(
                        text = uiState.serverUrl,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondaryDark
                    )
                }
            }
        }
    }
}

@Preview(name = "Settings")
@Composable
private fun SettingsPreview() {
    SeerrTheme {
        ServerConfigContent(
            uiState = ServerConfigUiState(
                serverUrl = "http://192.168.1.100:5055",
                plexToken = "token",
                isConfigured = true,
                connectionStatus = ConnectionStatus.CONNECTED,
                alertStatus = AlertStatus.INSTANT
            ),
            onUrlChange = {},
            onApiKeyChange = {},
            onTestConnection = {},
            onSave = {},
            onClear = {}
        )
    }
}

@Preview(name = "First start")
@Composable
private fun FirstStartPreview() {
    SeerrTheme {
        ServerConfigContent(
            uiState = ServerConfigUiState(),
            onUrlChange = {},
            onApiKeyChange = {},
            onTestConnection = {},
            onSave = {},
            onClear = {},
            isInitialSetup = true
        )
    }
}
