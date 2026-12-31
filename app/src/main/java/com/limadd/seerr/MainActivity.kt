package com.limadd.seerr

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.app.ActivityCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.limadd.seerr.notification.InstallResultReceiver
import com.limadd.seerr.notification.NotificationHelper
import com.limadd.seerr.ui.components.UpdateCard
import com.limadd.seerr.ui.components.UpdateDialog
import com.limadd.seerr.ui.navigation.SeerrNavHost
import com.limadd.seerr.ui.theme.DarkBackground
import com.limadd.seerr.ui.theme.SeerrTheme
import com.limadd.seerr.ui.viewmodel.DiscoverViewModel
import com.limadd.seerr.ui.viewmodel.DiscoverViewModelFactory
import com.limadd.seerr.ui.viewmodel.MainViewModel
import com.limadd.seerr.ui.viewmodel.MainViewModelFactory
import com.limadd.seerr.ui.viewmodel.MediaDetailsViewModel
import com.limadd.seerr.ui.viewmodel.MediaDetailsViewModelFactory
import com.limadd.seerr.ui.viewmodel.ServerConfigViewModel
import com.limadd.seerr.ui.viewmodel.ServerConfigViewModelFactory
import com.limadd.seerr.ui.viewmodel.UpdateViewModel
import com.limadd.seerr.ui.viewmodel.UpdateViewModelFactory
import com.limadd.seerr.widget.refreshSeerWidgets
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private var mainViewModel: MainViewModel? = null
    private var discoverViewModel: DiscoverViewModel? = null
    private var openRequestsSignal by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        // Request notification permission for Android 13+ (API 33+) once per fresh launch
        if (
            savedInstanceState == null &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                101
            )
        }

        // Launch pending app-update confirmation intents while foregrounded to satisfy BAL restrictions
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                InstallResultReceiver.pendingInstallIntent.collect { pending ->
                    if (pending != null) {
                        val confirmIntent = InstallResultReceiver.consumePendingInstallIntent() ?: return@collect
                        runCatching { startActivity(confirmIntent) }
                    }
                }
            }
        }

        val app = application as SeerrApplication
        val userPreferencesRepository = app.userPreferencesRepository
        val repository = app.serverRepository

        setContent {
            SeerrTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = DarkBackground
                ) {
                    val vm: MainViewModel = viewModel(
                        factory = MainViewModelFactory(
                            repository = repository,
                            onWidgetSnapshotUpdated = { refreshSeerWidgets(applicationContext) }
                        )
                    )
                    val configVm: ServerConfigViewModel = viewModel(
                        factory = ServerConfigViewModelFactory(repository, beforeAccountChange = vm::finishDecisions)
                    )
                    val discoverVm: DiscoverViewModel = viewModel(factory = DiscoverViewModelFactory(repository))
                    val mediaDetailsVm: MediaDetailsViewModel = viewModel(factory = MediaDetailsViewModelFactory(repository))
                    // Releases can't replace a debug build, which is a separate app
                    val updateVm: UpdateViewModel? = if (BuildConfig.DEBUG) null else viewModel(
                        factory = UpdateViewModelFactory(app.updateRepository, userPreferencesRepository)
                    )
                    mainViewModel = vm
                    discoverViewModel = discoverVm

                    LaunchedEffect(intent) {
                        handleIntent(intent, vm, discoverVm)
                    }

                    SeerrNavHost(
                        mainViewModel = vm,
                        serverConfigViewModel = configVm,
                        discoverViewModel = discoverVm,
                        mediaDetailsViewModel = mediaDetailsVm,
                        repository = repository,
                        openRequestsSignal = openRequestsSignal,
                        updateCard = {
                            updateVm?.let { updates ->
                                val updateState by updates.uiState.collectAsState()
                                UpdateCard(
                                    uiState = updateState,
                                    installedVersion = BuildConfig.VERSION_NAME,
                                    onCheck = updates::checkForUpdate,
                                    onInstall = updates::install,
                                    onPermissionResult = updates::onInstallPermissionResult
                                )
                            }
                        }
                    )

                    updateVm?.let { updates ->
                        val updateState by updates.uiState.collectAsState()
                        UpdateDialog(
                            uiState = updateState,
                            onInstall = updates::install,
                            onLater = updates::postpone,
                            onPermissionResult = updates::onInstallPermissionResult
                        )
                    }
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        // There is no undo button outside the app
        if (!isChangingConfigurations) mainViewModel?.sendHeldDecision()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val vm = mainViewModel ?: return
        val discoverVm = discoverViewModel ?: return
        handleIntent(intent, vm, discoverVm)
    }

    private fun handleIntent(intent: Intent?, vm: MainViewModel, discoverVm: DiscoverViewModel) {
        if (intent == null) return
        when (intent.action) {
            ACTION_SEARCH -> {
                intent.action = null
                discoverVm.requestOpenSearch()
                return
            }
            ACTION_REQUESTS -> {
                intent.action = null
                openRequestsSignal++
                return
            }
        }

        val extraRequestId = intent.getIntExtra(NotificationHelper.EXTRA_REQUEST_ID, -1)
        val uriRequestId = intent.data?.lastPathSegment?.toIntOrNull() ?: -1

        val targetRequestId = if (extraRequestId != -1) extraRequestId else uriRequestId
        if (targetRequestId > 0) {
            intent.removeExtra(NotificationHelper.EXTRA_REQUEST_ID)
            intent.data = null
            vm.handleDeepLinkRequestId(targetRequestId)
        }
    }

    companion object {
        const val ACTION_SEARCH = "com.limadd.seerr.ACTION_SEARCH"
        const val ACTION_REQUESTS = "com.limadd.seerr.ACTION_REQUESTS"
    }
}
