package com.example

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.auth.signOut
import com.example.data.local.KsTrackDatabase
import com.example.data.prefs.PreferencesRepository
import com.example.data.remote.FirestoreRepository
import com.example.localization.AppLanguage
import com.example.localization.LocalLanguage
import com.example.localization.LocalStrings
import com.example.localization.stringsFor
import com.example.ui.screens.AlertsAndSosScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DeviceDetailScreen
import com.example.ui.screens.DevicesScreen
import com.example.ui.screens.HistoryAndZonesScreen
import com.example.ui.screens.PinLockScreen
import com.example.ui.screens.SettingsAndCompatScreen
import com.example.ui.theme.GlassCardBase
import com.example.ui.theme.KsPhoneTrackTheme
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.RadarCyan
import com.example.viewmodel.KsTrackViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

private object Routes {
    const val RADAR = "radar"
    const val DEVICES = "devices"
    const val HISTORY = "history"
    const val ALERTS = "alerts"
    const val SETTINGS = "settings"
    const val DEVICE_DETAIL = "device_detail/{deviceId}"
    fun deviceDetail(id: String) = "device_detail/$id"
}

private data class NavTab(val route: String, val icon: ImageVector, val label: String, val tag: String)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KsPhoneTrackTheme {
                AppContent()
            }
        }
    }
}

@Composable
private fun AppContent() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefsRepo = remember(context) { PreferencesRepository(context.applicationContext) }
    val prefs by prefsRepo.prefsFlow.collectAsStateWithLifecycle(
        initialValue = com.example.data.prefs.UserPrefs()
    )

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth -> currentUser = auth.currentUser }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    CompositionLocalProvider(
        LocalLanguage provides prefs.language,
        LocalStrings provides stringsFor(prefs.language)
    ) {
        if (currentUser == null) {
            AuthScreen(
                onLanguageChange = { lang: AppLanguage ->
                    scope.launch { prefsRepo.setLanguage(lang) }
                },
                onAuthSuccess = { currentUser = Firebase.auth.currentUser }
            )
        } else {
            val uid = currentUser!!.uid
            key(uid) {
                val vm: KsTrackViewModel = viewModel(
                    key = uid,
                    factory = viewModelFactory {
                        initializer {
                            val appCtx = context.applicationContext
                            KsTrackViewModel(
                                appContext = appCtx,
                                userId = uid,
                                firestoreRepo = FirestoreRepository(appCtx),
                                localDb = KsTrackDatabase.getInstance(appCtx),
                                prefsRepo = prefsRepo
                            )
                        }
                    }
                )
                AuthenticatedShell(
                    viewModel = vm,
                    onSignOutComplete = { currentUser = null }
                )
            }
        }
    }
}

@Composable
private fun AuthenticatedShell(
    viewModel: KsTrackViewModel,
    onSignOutComplete: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val strings = LocalStrings.current
    val prefs by viewModel.prefs.collectAsStateWithLifecycle()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var pinUnlocked by remember { mutableStateOf(false) }

    if (prefs.appLockEnabled && prefs.pinHash.isNotBlank() && !pinUnlocked) {
        PinLockScreen(
            expectedHash = prefs.pinHash,
            onUnlocked = { pinUnlocked = true }
        )
        return
    }

    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route ?: Routes.RADAR
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.snackbar.collect { msg -> snackbarHostState.showSnackbar(msg) }
    }

    val locationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        if (result.values.any { it }) {
            viewModel.refreshThisDeviceAndPush(captureLocation = true)
        }
    }
    val singlePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ ->
        viewModel.refreshHardwareSnapshot()
        viewModel.checkSimChange(manualFeedback = false)
    }

    val requestLocation = {
        locationLauncher.launch(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        )
    }
    val requestBgLocation = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            singlePermissionLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
        }
    }
    val requestNotif = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            singlePermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    val requestPhone = { singlePermissionLauncher.launch(Manifest.permission.READ_PHONE_STATE) }
    val requestBt = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            singlePermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
        }
    }
    val requestMotion = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            singlePermissionLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION)
        }
    }

    val tabs = listOf(
        NavTab(Routes.RADAR, Icons.Default.Radar, strings.navRadar, "nav_radar"),
        NavTab(Routes.DEVICES, Icons.Default.Devices, strings.navDevices, "nav_devices"),
        NavTab(Routes.HISTORY, Icons.Default.History, strings.navHistory, "nav_history"),
        NavTab(Routes.ALERTS, Icons.Default.Warning, strings.navAlerts, "nav_alerts"),
        NavTab(Routes.SETTINGS, Icons.Default.Settings, strings.navSettings, "nav_settings")
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            containerColor = ObsidianBg,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail && tabs.any { it.route == currentRoute }) {
                    NavigationBar(
                        containerColor = GlassCardBase.copy(alpha = 0.94f),
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        tabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(Routes.RADAR) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        tab.icon,
                                        contentDescription = tab.label,
                                        tint = if (selected) RadarCyan else androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(containerColor = GlassCardBase.copy(alpha = 0.92f)) {
                        tabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(Routes.RADAR) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = Routes.RADAR,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(Routes.RADAR) {
                        DashboardScreen(
                            viewModel = viewModel,
                            onRequestLocationPermission = requestLocation,
                            onOpenDeviceDetail = { id -> navController.navigate(Routes.deviceDetail(id)) }
                        )
                    }
                    composable(Routes.DEVICES) {
                        DevicesScreen(
                            viewModel = viewModel,
                            onOpenDeviceDetail = { id -> navController.navigate(Routes.deviceDetail(id)) }
                        )
                    }
                    composable(Routes.HISTORY) {
                        HistoryAndZonesScreen(
                            viewModel = viewModel,
                            onRequestLocationPermission = requestLocation
                        )
                    }
                    composable(Routes.ALERTS) {
                        AlertsAndSosScreen(
                            viewModel = viewModel,
                            onRequestPhonePermission = requestPhone
                        )
                    }
                    composable(Routes.SETTINGS) {
                        SettingsAndCompatScreen(
                            viewModel = viewModel,
                            onRequestLocationPermission = requestLocation,
                            onRequestBgLocationPermission = requestBgLocation,
                            onRequestNotificationPermission = requestNotif,
                            onRequestPhonePermission = requestPhone,
                            onRequestBluetoothPermission = requestBt,
                            onRequestMotionPermission = requestMotion,
                            onSignOut = {
                                signOut(
                                    credentialManager = credentialManager,
                                    scope = scope,
                                    onSignOutComplete = onSignOutComplete
                                )
                            }
                        )
                    }
                    composable(
                        route = Routes.DEVICE_DETAIL,
                        arguments = listOf(navArgument("deviceId") { type = NavType.StringType })
                    ) { entry ->
                        val id = entry.arguments?.getString("deviceId") ?: viewModel.myDeviceId
                        DeviceDetailScreen(
                            deviceId = id,
                            viewModel = viewModel,
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
    }
}
