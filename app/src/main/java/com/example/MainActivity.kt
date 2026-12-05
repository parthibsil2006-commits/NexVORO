package com.example

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.auth.MicrosoftAuthService
import com.example.data.device.ApkPackageExporter
import com.example.data.device.DeviceTelemetryAndPackInspector
import com.example.data.firebase.NexvoroFirestoreRepository
import com.example.data.minecraft.GameEngineManager
import com.example.data.minecraft.MinecraftMetadataService
import com.example.data.network.MinecraftServerPinger
import com.example.data.security.SecureTokenVault
import com.example.ui.NexvoroViewModel
import com.example.ui.components.NexvoroStatusBadge
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.HubAndAdminScreen
import com.example.ui.screens.LauncherScreen
import com.example.ui.screens.ModsScreen
import com.example.ui.screens.MultiplayerScreen
import com.example.ui.screens.ServerManagerScreen
import com.example.ui.theme.NexvoroBorder
import com.example.ui.theme.NexvoroCyberPurple
import com.example.ui.theme.NexvoroElectricBlue
import com.example.ui.theme.NexvoroEmerald
import com.example.ui.theme.NexvoroObsidian
import com.example.ui.theme.NexvoroTheme
import com.example.ui.theme.NexvoroVoidBlack
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            NexvoroTheme {
                NexvoroRootContent()
            }
        }
    }
}

private enum class NexvoroDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    LAUNCHER("launcher", R.string.nav_launcher, Icons.Filled.SportsEsports, Icons.Outlined.SportsEsports),
    MULTIPLAYER("multiplayer", R.string.nav_servers, Icons.Filled.Public, Icons.Outlined.Public),
    MODS("mods", R.string.nav_mods, Icons.Filled.Extension, Icons.Outlined.Extension),
    SERVER_NODE("server_node", R.string.nav_host, Icons.Filled.Storage, Icons.Outlined.Storage),
    HUB("hub_admin", R.string.nav_hub, Icons.Filled.AdminPanelSettings, Icons.Outlined.AdminPanelSettings)
}

@Composable
private fun NexvoroRootContent() {
    val context = LocalContext.current
    val firebaseReady = remember(context) { FirebaseApp.getApps(context).isNotEmpty() }

    if (!firebaseReady) {
        AuthScreen(onAuthSuccess = {})
        return
    }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        val uid = user.uid
        key(uid) {
            NexvoroAuthenticatedShell(currentUserId = uid)
        }
    }
}

@Composable
private fun NexvoroAuthenticatedShell(currentUserId: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: NexvoroViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                NexvoroViewModel(
                    repository = NexvoroFirestoreRepository(db),
                    microsoftAuthService = MicrosoftAuthService(),
                    metadataService = MinecraftMetadataService(),
                    serverPinger = MinecraftServerPinger(),
                    tokenVault = SecureTokenVault(app),
                    deviceInspector = DeviceTelemetryAndPackInspector(app),
                    gameEngineManager = GameEngineManager(app),
                    apkExporter = ApkPackageExporter(app),
                    currentUserId = currentUserId
                )
            }
        }
    )

    var selectedTab by rememberSaveable { mutableStateOf(NexvoroDestination.LAUNCHER) }
    val snackbarHostState = remember { SnackbarHostState() }
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()
    val isAdmin by viewModel.isAdminVerified.collectAsStateWithLifecycle()

    LaunchedEffect(toastMessage) {
        val msg = toastMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearToast()
        }
    }

    // BackHandler returns from secondary tabs cleanly to the primary Launcher tab
    BackHandler(enabled = selectedTab != NexvoroDestination.LAUNCHER) {
        selectedTab = NexvoroDestination.LAUNCHER
    }

    val performSignOut: () -> Unit = {
        scope.launch {
            withContext(NonCancellable) {
                try {
                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                } catch (e: Exception) {
                    Log.w("Auth", "Failed to clear credential state: ${e.message}")
                } finally {
                    Firebase.auth.signOut()
                }
            }
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(NexvoroVoidBlack)
    ) {
        val useRail = maxWidth >= 680.dp

        if (useRail) {
            Row(modifier = Modifier.fillMaxSize()) {
                NavigationRail(
                    containerColor = NexvoroObsidian,
                    modifier = Modifier.fillMaxHeight()
                ) {
                    Spacer(Modifier.size(16.dp))
                    NexvoroDestination.entries.forEach { dest ->
                        val selected = selectedTab == dest
                        NavigationRailItem(
                            selected = selected,
                            onClick = { selectedTab = dest },
                            icon = {
                                Icon(
                                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                    contentDescription = stringResource(dest.labelRes)
                                )
                            },
                            label = { Text(stringResource(dest.labelRes), style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.testTag("nav_${dest.route}")
                        )
                    }
                }
                Scaffold(
                    containerColor = NexvoroVoidBlack,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    topBar = { NexvoroTopBar(isAdmin = isAdmin) }
                ) { innerPadding ->
                    Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                        DestinationHost(
                            selectedTab = selectedTab,
                            viewModel = viewModel,
                            onNavigateToHub = { selectedTab = NexvoroDestination.HUB },
                            onNavigateToApkGuide = {
                                viewModel.requestHubSection("RELEASE")
                                selectedTab = NexvoroDestination.HUB
                            },
                            onSignOut = performSignOut
                        )
                    }
                }
            }
        } else {
            Scaffold(
                containerColor = NexvoroVoidBlack,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = { NexvoroTopBar(isAdmin = isAdmin) },
                bottomBar = {
                    NavigationBar(
                        containerColor = NexvoroObsidian,
                        windowInsets = WindowInsets.navigationBars,
                        tonalElevation = 4.dp
                    ) {
                        NexvoroDestination.entries.forEach { dest ->
                            val selected = selectedTab == dest
                            NavigationBarItem(
                                selected = selected,
                                onClick = { selectedTab = dest },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(dest.labelRes),
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = NexvoroElectricBlue,
                                    selectedTextColor = NexvoroElectricBlue,
                                    indicatorColor = NexvoroElectricBlue.copy(alpha = 0.16f),
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag("nav_${dest.route}")
                            )
                        }
                    }
                }
            ) { innerPadding ->
                Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                    DestinationHost(
                        selectedTab = selectedTab,
                        viewModel = viewModel,
                        onNavigateToHub = { selectedTab = NexvoroDestination.HUB },
                        onNavigateToApkGuide = {
                            viewModel.requestHubSection("RELEASE")
                            selectedTab = NexvoroDestination.HUB
                        },
                        onSignOut = performSignOut
                    )
                }
            }
        }
    }
}

@Composable
private fun DestinationHost(
    selectedTab: NexvoroDestination,
    viewModel: NexvoroViewModel,
    onNavigateToHub: () -> Unit,
    onNavigateToApkGuide: () -> Unit,
    onSignOut: () -> Unit
) {
    when (selectedTab) {
        NexvoroDestination.LAUNCHER -> LauncherScreen(
            viewModel = viewModel,
            onNavigateToAccountHub = onNavigateToHub,
            onNavigateToApkGuide = onNavigateToApkGuide
        )
        NexvoroDestination.MULTIPLAYER -> MultiplayerScreen(viewModel)
        NexvoroDestination.MODS -> ModsScreen(viewModel)
        NexvoroDestination.SERVER_NODE -> ServerManagerScreen(viewModel)
        NexvoroDestination.HUB -> HubAndAdminScreen(viewModel, onSignOut = onSignOut)
    }
}

@Composable
private fun NexvoroTopBar(isAdmin: Boolean) {
    Surface(
        color = NexvoroObsidian,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = painterResource(id = R.drawable.img_nexvoro_icon_1796494226682),
                    contentDescription = stringResource(R.string.cd_nexvoro_logo),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .border(
                            1.dp,
                            Brush.linearGradient(listOf(NexvoroElectricBlue, NexvoroCyberPurple)),
                            RoundedCornerShape(10.dp)
                        )
                )
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        text = "NEXVORO",
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White
                    )
                    Text(
                        text = "ULTIMATE EDITION",
                        style = MaterialTheme.typography.labelSmall,
                        color = NexvoroElectricBlue
                    )
                }
            }
            NexvoroStatusBadge(
                text = if (isAdmin) "SUPER ADMIN" else "PLAYER",
                color = if (isAdmin) NexvoroCyberPurple else NexvoroEmerald
            )
        }
    }
}
