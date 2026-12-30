package com.limadd.seerr

import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.core.app.ActivityCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.limadd.seerr.data.local.ServerConfig
import com.limadd.seerr.data.local.UserPreferencesRepository
import com.limadd.seerr.data.repository.ServerRepository
import com.limadd.seerr.data.repository.UpdateRepository
import com.limadd.seerr.notification.NotificationHelper
import com.limadd.seerr.notification.PushAlerts
import com.limadd.seerr.notification.RequestCheckWorker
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
import kotlinx.coroutines.flow.collectLatest

class MainActivity : ComponentActivity() {

    private var mainViewModel: MainViewModel? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        // Create notification channel
        NotificationHelper.createNotificationChannel(applicationContext)

        // Request notification permission for Android 13+ (API 33+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(android.Manifest.permission.POST_NOTIFICATIONS),
                101
            )
        }

        setContent {
            SeerrTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = DarkBackground
                ) {
                    val userPreferencesRepository = remember { UserPreferencesRepository(applicationContext) }
                    val repository = remember { ServerRepository(userPreferencesRepository) }

                    val vm: MainViewModel = viewModel(factory = MainViewModelFactory(repository))
                    val configVm: ServerConfigViewModel = viewModel(factory = ServerConfigViewModelFactory(repository))
                    val discoverVm: DiscoverViewModel = viewModel(factory = DiscoverViewModelFactory(repository))
                    val mediaDetailsVm: MediaDetailsViewModel = viewModel(factory = MediaDetailsViewModelFactory(repository))
                    // Releases can't replace a debug build, which is a separate app
                    val updateVm: UpdateViewModel? = if (BuildConfig.DEBUG) null else viewModel(
                        factory = UpdateViewModelFactory(UpdateRepository(applicationContext), userPreferencesRepository)
                    )
                    mainViewModel = vm

                    LaunchedEffect(intent) {
                        handleIntent(intent, vm)
                    }

                    // Keep alerts running for as long as a server is connected
                    LaunchedEffect(Unit) {
                        var previous: ServerConfig? = null
                        repository.serverConfig.collectLatest { config ->
                            if (previous?.isValid == true) {
                                // Another account needs an address of its own
                                PushAlerts.disable(applicationContext)
                            }
                            previous = config
                            if (config.isValid) {
                                RequestCheckWorker.schedule(applicationContext)
                                repository.getServerSettings().getOrNull()?.vapidPublic?.let {
                                    PushAlerts.enable(applicationContext, it)
                                }
                            } else {
                                RequestCheckWorker.cancel(applicationContext)
                            }
                        }
                    }

                    SeerrNavHost(
                        mainViewModel = vm,
                        serverConfigViewModel = configVm,
                        discoverViewModel = discoverVm,
                        mediaDetailsViewModel = mediaDetailsVm,
                        updateCard = {
                            updateVm?.let { updates ->
                                val updateState by updates.uiState.collectAsState()
                                UpdateCard(
                                    uiState = updateState,
                                    installedVersion = BuildConfig.VERSION_NAME,
                                    onCheck = updates::checkForUpdate,
                                    onInstall = updates::install
                                )
                            }
                        }
                    )

                    updateVm?.let { updates ->
                        val updateState by updates.uiState.collectAsState()
                        UpdateDialog(updateState, onInstall = updates::install, onLater = updates::postpone)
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
        mainViewModel?.let { vm ->
            handleIntent(intent, vm)
        }
    }

    private fun handleIntent(intent: Intent?, vm: MainViewModel) {
        if (intent == null) return
        val extraRequestId = intent.getIntExtra(NotificationHelper.EXTRA_REQUEST_ID, -1)
        val uriRequestId = intent.data?.lastPathSegment?.toIntOrNull() ?: -1

        val targetRequestId = if (extraRequestId != -1) extraRequestId else uriRequestId
        if (targetRequestId > 0) {
            vm.handleDeepLinkRequestId(targetRequestId)
        }
    }
}
