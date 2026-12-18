package com.example.womensafetyapp.ui.navigation

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.TipsAndUpdates
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.womensafetyapp.service.EmergencyCallHelper
import com.example.womensafetyapp.service.LocationHelper
import com.example.womensafetyapp.service.ShakeDetector
import com.example.womensafetyapp.service.SmsEmergencyService
import com.example.womensafetyapp.ui.components.SosCountdownDialog
import com.example.womensafetyapp.ui.components.SosDispatchingDialog
import com.example.womensafetyapp.ui.components.SosResultDialog
import com.example.womensafetyapp.ui.screens.AlertHistoryScreen
import com.example.womensafetyapp.ui.screens.AuthScreen
import com.example.womensafetyapp.ui.screens.ContactsScreen
import com.example.womensafetyapp.ui.screens.FakeCallScreen
import com.example.womensafetyapp.ui.screens.FakeCallSetupDialog
import com.example.womensafetyapp.ui.screens.HomeScreen
import com.example.womensafetyapp.ui.screens.ProfileScreen
import com.example.womensafetyapp.ui.screens.SafetyTipsScreen
import com.example.womensafetyapp.ui.screens.SplashScreen
import com.example.womensafetyapp.ui.theme.WomenSafetyTheme
import com.example.womensafetyapp.ui.viewmodel.SafetyViewModel
import com.example.womensafetyapp.ui.viewmodel.SosState

object Routes {
    const val SPLASH = "splash"
    const val AUTH = "auth"
    const val HOME = "home"
    const val CONTACTS = "contacts"
    const val SAFETY_TIPS = "safety_tips"
    const val PROFILE = "profile"
    const val ALERT_HISTORY = "alert_history"
    const val FAKE_CALL = "fake_call"
}

private data class BottomNavTab(
    val route: String,
    val label: String,
    val icon: ImageVector
)

@Composable
fun WomenSafetyApp(
    viewModel: SafetyViewModel,
    smsEmergencyService: SmsEmergencyService
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val currentUserId by viewModel.currentUserId.collectAsStateWithLifecycle()
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val contacts by viewModel.contacts.collectAsStateWithLifecycle()
    val alerts by viewModel.alerts.collectAsStateWithLifecycle()
    val latestLocation by viewModel.latestLocation.collectAsStateWithLifecycle()
    val darkModeEnabled by viewModel.darkModeEnabled.collectAsStateWithLifecycle()
    val authState by viewModel.authState.collectAsStateWithLifecycle()
    val sosState by viewModel.sosState.collectAsStateWithLifecycle()
    val fakeCallState by viewModel.fakeCallState.collectAsStateWithLifecycle()
    val isFetchingLocation by viewModel.isFetchingLocation.collectAsStateWithLifecycle()

    var showFakeCallSetup by remember { mutableStateOf(false) }
    var permissionVersion by remember { mutableIntStateOf(0) }

    val hasSmsPermission = remember(permissionVersion) {
        hasPermission(context, Manifest.permission.SEND_SMS)
    }
    val hasLocationPermission = remember(permissionVersion) {
        hasPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ||
            hasPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
    }
    val hasCallPermission = remember(permissionVersion) {
        hasPermission(context, Manifest.permission.CALL_PHONE)
    }

    val allSafetyPermissions = remember {
        buildList {
            add(Manifest.permission.SEND_SMS)
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
            add(Manifest.permission.CALL_PHONE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.toTypedArray()
    }

    val safetyPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        permissionVersion++
        val locGranted = results[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            results[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (locGranted) {
            viewModel.refreshCurrentLocation(silent = true)
        }
        val deniedCount = results.values.count { !it }
        if (deniedCount > 0) {
            // Non-blocking guidance when user declines optional/core permissions
            viewModel.refreshCurrentLocation(silent = true)
        }
    }

    val locationOnlyLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        permissionVersion++
        val granted = results[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            results[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            viewModel.refreshCurrentLocation()
        } else {
            viewModel.refreshCurrentLocation(silent = true)
        }
    }

    // Refresh permission state when returning from system App Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permissionVersion++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Shake-to-Alert sensor lifecycle
    val shakeDetector = remember(context) {
        ShakeDetector(context) {
            viewModel.triggerSosCountdown(triggerType = "Shake Gesture")
        }
    }
    val shakeSupported = remember(shakeDetector) { shakeDetector.isSensorAvailable() }
    val shakeEnabled = currentUser?.shakeToAlertEnabled == true && currentUserId != null

    DisposableEffect(lifecycleOwner, shakeEnabled) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> if (shakeEnabled) shakeDetector.start() else shakeDetector.stop()
                Lifecycle.Event.ON_PAUSE -> shakeDetector.stop()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (shakeEnabled && lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            shakeDetector.start()
        } else {
            shakeDetector.stop()
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            shakeDetector.stop()
        }
    }

    // Collect one-shot snackbar events
    LaunchedEffect(Unit) {
        viewModel.uiEvents.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    // React to login / logout state transitions once past splash
    LaunchedEffect(currentUserId, currentRoute) {
        if (currentRoute == null || currentRoute == Routes.SPLASH) return@LaunchedEffect
        if (currentUserId == null && currentRoute != Routes.AUTH) {
            navController.navigate(Routes.AUTH) {
                popUpTo(0) { inclusive = true }
            }
        } else if (currentUserId != null && currentRoute == Routes.AUTH) {
            navController.navigate(Routes.HOME) {
                popUpTo(0) { inclusive = true }
            }
            if (hasLocationPermission) {
                viewModel.refreshCurrentLocation(silent = true)
            }
        }
    }

    val bottomTabs = remember {
        listOf(
            BottomNavTab(Routes.HOME, "Home", Icons.Rounded.Home),
            BottomNavTab(Routes.CONTACTS, "Contacts", Icons.Rounded.People),
            BottomNavTab("${Routes.SAFETY_TIPS}?tab=0", "Safety Tips", Icons.Rounded.TipsAndUpdates),
            BottomNavTab(Routes.PROFILE, "Profile", Icons.Rounded.Person)
        )
    }

    val showBottomBar = currentRoute in listOf(
        Routes.HOME,
        Routes.CONTACTS,
        "${Routes.SAFETY_TIPS}?tab={tab}",
        Routes.PROFILE
    )

    WomenSafetyTheme(darkTheme = darkModeEnabled) {
        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (showBottomBar) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        bottomTabs.forEach { tab ->
                            val isSelected = when {
                                tab.route.startsWith(Routes.SAFETY_TIPS) ->
                                    currentRoute?.startsWith(Routes.SAFETY_TIPS) == true
                                else -> currentRoute == tab.route
                            }
                            NavigationBarItem(
                                selected = isSelected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label) }
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                NavHost(
                    navController = navController,
                    startDestination = Routes.SPLASH
                ) {
                    composable(Routes.SPLASH) {
                        SplashScreen(
                            onSplashComplete = {
                                val target = if (viewModel.currentUserId.value != null) {
                                    Routes.HOME
                                } else {
                                    Routes.AUTH
                                }
                                navController.navigate(target) {
                                    popUpTo(Routes.SPLASH) { inclusive = true }
                                }
                            }
                        )
                    }

                    composable(Routes.AUTH) {
                        AuthScreen(
                            authState = authState,
                            onModeChange = viewModel::setRegisterMode,
                            onClearError = viewModel::clearAuthError,
                            onLogin = viewModel::login,
                            onRegister = viewModel::register
                        )
                    }

                    composable(Routes.HOME) {
                        HomeScreen(
                            user = currentUser,
                            selectedContactsCount = contacts.count { it.isSelectedForAlert },
                            latestLocation = latestLocation,
                            isFetchingLocation = isFetchingLocation,
                            hasSmsPermission = hasSmsPermission,
                            hasLocationPermission = hasLocationPermission,
                            darkModeEnabled = darkModeEnabled,
                            shakeSupported = shakeSupported,
                            onToggleDarkMode = viewModel::toggleDarkMode,
                            onToggleShakeToAlert = viewModel::setShakeToAlert,
                            onTriggerSos = { viewModel.triggerSosCountdown("SOS Button") },
                            onRefreshLocation = {
                                if (hasLocationPermission) {
                                    viewModel.refreshCurrentLocation()
                                } else {
                                    locationOnlyLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.ACCESS_FINE_LOCATION,
                                            Manifest.permission.ACCESS_COARSE_LOCATION
                                        )
                                    )
                                }
                            },
                            onShareLocation = {
                                val msg = viewModel.buildLocationShareMessage()
                                if (msg != null) {
                                    shareTextIntent(context, msg)
                                } else if (!hasLocationPermission) {
                                    locationOnlyLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.ACCESS_FINE_LOCATION,
                                            Manifest.permission.ACCESS_COARSE_LOCATION
                                        )
                                    )
                                } else {
                                    viewModel.refreshCurrentLocation()
                                }
                            },
                            onEmergencyCall = {
                                val number = currentUser?.emergencyCallNumber ?: "112"
                                EmergencyCallHelper.initiateCallOrDial(context, number)
                            },
                            onOpenFakeCallSetup = { showFakeCallSetup = true },
                            onOpenAlertHistory = {
                                navController.navigate(Routes.ALERT_HISTORY)
                            },
                            onOpenHelplines = {
                                navController.navigate("${Routes.SAFETY_TIPS}?tab=1")
                            },
                            onOpenContacts = {
                                navController.navigate(Routes.CONTACTS) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            onRequestPermissions = {
                                safetyPermissionLauncher.launch(allSafetyPermissions)
                            }
                        )
                    }

                    composable(Routes.CONTACTS) {
                        ContactsScreen(
                            contacts = contacts,
                            onToggleSelected = viewModel::toggleContactSelected,
                            onSaveContact = viewModel::saveContact,
                            onDeleteContact = viewModel::deleteContact,
                            onCallContact = { phone ->
                                EmergencyCallHelper.initiateCallOrDial(context, phone)
                            }
                        )
                    }

                    composable(
                        route = "${Routes.SAFETY_TIPS}?tab={tab}",
                        arguments = listOf(
                            navArgument("tab") {
                                type = NavType.IntType
                                defaultValue = 0
                            }
                        )
                    ) { entry ->
                        val tab = entry.arguments?.getInt("tab") ?: 0
                        SafetyTipsScreen(
                            initialTab = tab,
                            onCallHelpline = { number ->
                                EmergencyCallHelper.initiateCallOrDial(context, number)
                            }
                        )
                    }

                    composable(Routes.PROFILE) {
                        ProfileScreen(
                            user = currentUser,
                            darkModeEnabled = darkModeEnabled,
                            shakeSupported = shakeSupported,
                            hasSmsPermission = hasSmsPermission,
                            hasLocationPermission = hasLocationPermission,
                            hasCallPermission = hasCallPermission,
                            alertCount = alerts.size,
                            onToggleDarkMode = viewModel::toggleDarkMode,
                            onToggleShakeToAlert = viewModel::setShakeToAlert,
                            onChangeCountdownSeconds = viewModel::updateCountdownSeconds,
                            onUpdateProfile = viewModel::updateProfileDetails,
                            onOpenAlertHistory = {
                                navController.navigate(Routes.ALERT_HISTORY)
                            },
                            onRequestPermissions = {
                                safetyPermissionLauncher.launch(allSafetyPermissions)
                            },
                            onOpenAppSettings = { openAppSettings(context) },
                            onLogout = viewModel::logout
                        )
                    }

                    composable(Routes.ALERT_HISTORY) {
                        AlertHistoryScreen(
                            alerts = alerts,
                            onBack = { navController.popBackStack() },
                            onDeleteAlert = viewModel::deleteAlert,
                            onClearAll = viewModel::clearAllAlerts,
                            onOpenMapLocation = { lat, lng ->
                                openMapsCoordinates(context, lat, lng)
                            }
                        )
                    }

                    composable(Routes.FAKE_CALL) {
                        FakeCallScreen(
                            state = fakeCallState,
                            onAnswer = viewModel::answerFakeCall,
                            onDeclineOrEnd = {
                                viewModel.endFakeCall()
                                navController.popBackStack()
                            },
                            onToggleMute = viewModel::toggleFakeCallMute,
                            onToggleSpeaker = viewModel::toggleFakeCallSpeaker
                        )
                    }
                }

                // Scheduled Fake Call Countdown Pill
                AnimatedVisibility(
                    visible = fakeCallState.countdownToRing != null,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.secondary,
                        shadowElevation = 6.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Fake call from ${fakeCallState.callerName} in ${fakeCallState.countdownToRing}s",
                                color = MaterialTheme.colorScheme.onSecondary,
                                fontWeight = FontWeight.SemiBold
                            )
                            TextButton(onClick = viewModel::cancelScheduledFakeCall) {
                                Text(
                                    text = "Cancel",
                                    color = MaterialTheme.colorScheme.onSecondary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        // Fake Call Setup Modal
        if (showFakeCallSetup) {
            FakeCallSetupDialog(
                state = fakeCallState,
                onDismiss = { showFakeCallSetup = false },
                onStartFakeCall = { name, number, delay ->
                    showFakeCallSetup = false
                    viewModel.updateFakeCallConfig(name, number, delay)
                    viewModel.scheduleFakeCall {
                        navController.navigate(Routes.FAKE_CALL) {
                            launchSingleTop = true
                        }
                    }
                }
            )
        }

        // SOS Countdown / Dispatching / Result Overlays
        when (val state = sosState) {
            is SosState.CountingDown -> {
                SosCountdownDialog(
                    state = state,
                    onCancel = { viewModel.cancelSosCountdown(logCancellation = true) },
                    onSendNow = viewModel::sendSosImmediately
                )
            }
            is SosState.Dispatching -> {
                SosDispatchingDialog(triggerType = state.triggerType)
            }
            is SosState.ResultDialog -> {
                SosResultDialog(
                    state = state,
                    onDismiss = viewModel::dismissSosResult,
                    onOpenSmsComposer = { phones, message ->
                        val intent = smsEmergencyService.buildSmsComposerIntent(phones, message)
                        runCatching { context.startActivity(intent) }
                        viewModel.logComposerFallbackAlert(phones, message)
                    },
                    onOpenAppSettings = {
                        viewModel.dismissSosResult()
                        openAppSettings(context)
                    }
                )
            }
            SosState.Idle -> Unit
        }
    }
}

private fun hasPermission(context: Context, permission: String): Boolean =
    ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

private fun openAppSettings(context: Context) {
    val intent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.fromParts("package", context.packageName, null)
    ).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
}

private fun shareTextIntent(context: Context, text: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    val chooser = Intent.createChooser(intent, "Share Live Safety Location").apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(chooser) }
}

private fun openMapsCoordinates(context: Context, latitude: Double, longitude: Double) {
    val url = LocationHelper.buildGoogleMapsUrl(latitude, longitude)
    val intent = Intent(Intent.ACTION_VIEW, url.toUri()).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
}
