package com.example.navigation

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.auth.attemptAutoSignIn
import com.example.auth.authStateFlow
import com.example.di.AppContainer
import com.example.ui.JarvisViewModel
import com.example.ui.ai.ModelCenterScreen
import com.example.ui.android.AndroidControlScreen
import com.example.ui.character.CharacterScreen
import com.example.ui.chat.ChatScreen
import com.example.ui.components.ActionConfirmationDialog
import com.example.ui.diagnostics.DiagnosticsScreen
import com.example.ui.home.HomeScreen
import com.example.ui.memory.MemoryCenterScreen
import com.example.ui.settings.AboutScreen
import com.example.ui.settings.ApiSettingsScreen
import com.example.ui.settings.CharacterSettingsScreen
import com.example.ui.settings.NotificationSettingsScreen
import com.example.ui.settings.PrivacySettingsScreen
import com.example.ui.settings.SettingsHubScreen
import com.example.ui.splash.SplashScreen
import com.example.ui.tasks.TaskCenterScreen
import com.example.ui.voice.VoiceScreen
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

private data class TopLevelNavItem(
    val route: AppRoute,
    val labelRes: Int,
    val icon: ImageVector,
    val testTag: String
)

private val topLevelDestinations = listOf(
    TopLevelNavItem(AppRoute.Home, R.string.nav_home, Icons.Filled.Home, "tab_home"),
    TopLevelNavItem(AppRoute.Character, R.string.nav_character, Icons.Filled.Face, "tab_character"),
    TopLevelNavItem(AppRoute.Chat, R.string.nav_chat, Icons.AutoMirrored.Filled.Chat, "tab_chat"),
    TopLevelNavItem(AppRoute.Voice, R.string.nav_voice, Icons.Filled.Mic, "tab_voice"),
    TopLevelNavItem(AppRoute.SettingsHub, R.string.nav_settings, Icons.Filled.Settings, "tab_settings")
)

@Composable
fun AppNavigation(
    container: AppContainer,
    skipSplashForTest: Boolean = false
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val hasFirebase = remember(context) { FirebaseApp.getApps(context).isNotEmpty() }

    val authFlow = remember(hasFirebase) {
        if (hasFirebase) Firebase.auth.authStateFlow() else flowOf(null)
    }
    val initialUser: FirebaseUser? = remember(hasFirebase) {
        if (hasFirebase) runCatching { Firebase.auth.currentUser }.getOrNull() else null
    }
    val firebaseUser by authFlow.collectAsStateWithLifecycle(initialValue = initialUser)

    LaunchedEffect(hasFirebase) {
        if (hasFirebase && !skipSplashForTest) {
            val cm = CredentialManager.create(context)
            attemptAutoSignIn(
                context = context,
                credentialManager = cm,
                onAuthSuccess = {},
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    val userKey = firebaseUser?.uid ?: "offline_local"

    key(userKey) {
        val viewModel: JarvisViewModel = viewModel(
            key = userKey,
            factory = object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return JarvisViewModel(container, firebaseUser?.uid) as T
                }
            }
        )
        JarvisNavHostScaffold(
            viewModel = viewModel,
            startRoute = if (skipSplashForTest) AppRoute.Home else AppRoute.Splash
        )
    }
}

@Composable
private fun JarvisNavHostScaffold(
    viewModel: JarvisViewModel,
    startRoute: AppRoute
) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val isTopLevelRoute = topLevelDestinations.any { item ->
        currentDestination?.hasRoute(item.route::class) == true
    }

    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val pendingConfirmation by viewModel.pendingConfirmation.collectAsStateWithLifecycle()

    var listenAfterMicGrant by remember { mutableStateOf(false) }

    val micLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.refreshEnvironment()
        if (granted) {
            if (listenAfterMicGrant) {
                listenAfterMicGrant = false
                viewModel.startVoiceListening(speakReply = true)
            } else {
                scope.launch { snackbarHostState.showSnackbar("Microphone permission granted.") }
            }
        } else {
            listenAfterMicGrant = false
            scope.launch {
                snackbarHostState.showSnackbar("Microphone permission denied. Type queries in Chat anytime.")
            }
        }
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.refreshEnvironment()
        scope.launch {
            snackbarHostState.showSnackbar(
                if (granted) "Notification permission granted."
                else "Notification permission denied."
            )
        }
    }

    val modelPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importLocalModel(uri)
        }
    }

    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        viewModel.onDocumentPicked(uri)
    }

    LaunchedEffect(viewModel) {
        viewModel.attachNavigationHandler { target ->
            if (target == "TASKS") {
                navController.navigate(AppRoute.TaskCenter)
            }
        }
    }

    LaunchedEffect(statusBanner) {
        val msg = statusBanner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    pendingConfirmation?.let { confirmation ->
        ActionConfirmationDialog(
            confirmation = confirmation,
            onConfirm = { viewModel.confirmPendingAction() },
            onDismiss = { viewModel.dismissPendingAction() }
        )
    }

    val requestMic: (Boolean) -> Unit = { startListen ->
        if (viewModel.permissions.value.microphoneGranted) {
            if (startListen) viewModel.startVoiceListening(speakReply = true)
        } else {
            listenAfterMicGrant = startListen
            micLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val requestNotifications: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val navigateTopLevel: (AppRoute) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (isTopLevelRoute && !useRail) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        topLevelDestinations.forEach { item ->
                            val selected = currentDestination?.hasRoute(item.route::class) == true
                            val label = stringResource(item.labelRes)
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTopLevel(item.route) },
                                icon = { Icon(item.icon, contentDescription = label) },
                                label = { Text(label, maxLines = 1) },
                                modifier = Modifier.testTag(item.testTag)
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
                if (isTopLevelRoute && useRail) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        topLevelDestinations.forEach { item ->
                            val selected = currentDestination?.hasRoute(item.route::class) == true
                            val label = stringResource(item.labelRes)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopLevel(item.route) },
                                icon = { Icon(item.icon, contentDescription = label) },
                                label = { Text(label, maxLines = 1) },
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    NavHost(
                        navController = navController,
                        startDestination = startRoute
                    ) {
                        composable<AppRoute.Splash> {
                            SplashScreen(
                                onFinished = {
                                    navController.navigate(AppRoute.Home) {
                                        popUpTo(AppRoute.Splash) { inclusive = true }
                                    }
                                }
                            )
                        }
                        composable<AppRoute.Home> {
                            HomeScreen(
                                viewModel = viewModel,
                                onOpenCharacter = { navigateTopLevel(AppRoute.Character) },
                                onOpenChat = { navigateTopLevel(AppRoute.Chat) },
                                onOpenVoice = { navigateTopLevel(AppRoute.Voice) },
                                onOpenTasks = { navController.navigate(AppRoute.TaskCenter) },
                                onOpenModelCenter = { navController.navigate(AppRoute.ModelCenter) },
                                onOpenMemory = { navController.navigate(AppRoute.MemoryCenter) },
                                onOpenAndroidControl = { navController.navigate(AppRoute.AndroidControl) },
                                onOpenSettings = { navigateTopLevel(AppRoute.SettingsHub) },
                                onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                            )
                        }
                        composable<AppRoute.Character> {
                            CharacterScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() },
                                onOpenCharacterSettings = { navController.navigate(AppRoute.CharacterSettings) }
                            )
                        }
                        composable<AppRoute.Chat> {
                            ChatScreen(
                                viewModel = viewModel,
                                onRequestMicPermissionAndListen = { requestMic(true) }
                            )
                        }
                        composable<AppRoute.Voice> {
                            VoiceScreen(
                                viewModel = viewModel,
                                onRequestMicPermission = { requestMic(false) }
                            )
                        }
                        composable<AppRoute.ModelCenter> {
                            ModelCenterScreen(
                                viewModel = viewModel,
                                onPickModelFile = { modelPickerLauncher.launch(arrayOf("*/*")) },
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable<AppRoute.MemoryCenter> {
                            MemoryCenterScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() },
                                onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                            )
                        }
                        composable<AppRoute.TaskCenter> {
                            TaskCenterScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable<AppRoute.AndroidControl> {
                            AndroidControlScreen(
                                viewModel = viewModel,
                                onPickDocument = { documentPickerLauncher.launch(arrayOf("*/*")) },
                                onRequestMicPermission = { requestMic(false) },
                                onRequestNotificationPermission = requestNotifications,
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable<AppRoute.SettingsHub> {
                            SettingsHubScreen(
                                viewModel = viewModel,
                                onOpenApiSettings = { navController.navigate(AppRoute.ApiSettings) },
                                onOpenModelCenter = { navController.navigate(AppRoute.ModelCenter) },
                                onOpenMemoryCenter = { navController.navigate(AppRoute.MemoryCenter) },
                                onOpenTaskCenter = { navController.navigate(AppRoute.TaskCenter) },
                                onOpenAndroidControl = { navController.navigate(AppRoute.AndroidControl) },
                                onOpenCharacterSettings = { navController.navigate(AppRoute.CharacterSettings) },
                                onOpenPrivacySettings = { navController.navigate(AppRoute.PrivacySettings) },
                                onOpenNotificationSettings = { navController.navigate(AppRoute.NotificationSettings) },
                                onOpenDiagnostics = { navController.navigate(AppRoute.Diagnostics) },
                                onOpenAbout = { navController.navigate(AppRoute.About) }
                            )
                        }
                        composable<AppRoute.ApiSettings> {
                            ApiSettingsScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable<AppRoute.CharacterSettings> {
                            CharacterSettingsScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable<AppRoute.PrivacySettings> {
                            PrivacySettingsScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() },
                                onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                            )
                        }
                        composable<AppRoute.NotificationSettings> {
                            NotificationSettingsScreen(
                                viewModel = viewModel,
                                onRequestNotificationPermission = requestNotifications,
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable<AppRoute.Diagnostics> {
                            DiagnosticsScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable<AppRoute.About> {
                            AboutScreen(onBack = { navController.popBackStack() })
                        }
                    }
                }
            }
        }
    }
}
