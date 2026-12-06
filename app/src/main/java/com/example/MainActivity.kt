package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.ai.configureAppCheck
import com.example.ui.AppScreen
import com.example.ui.NexvoroViewModel
import com.example.ui.components.NexvoroAppLockOverlay
import com.example.ui.components.NexvoroBottomNavBar
import com.example.ui.screens.AdminPanelScreen
import com.example.ui.screens.AnalyticsDashboardScreen
import com.example.ui.screens.ChannelDashboardScreen
import com.example.ui.screens.EditingStudioScreen
import com.example.ui.screens.ExportCenterScreen
import com.example.ui.screens.FlopDoctorScreen
import com.example.ui.screens.HelpAndSupportScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.ImportGameplayScreen
import com.example.ui.screens.NexvoroHudScreen
import com.example.ui.screens.LiveStreamCoPilotScreen
import com.example.ui.screens.MemeLibraryScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.ProjectsScreen
import com.example.ui.screens.ScriptAndDocsScreen
import com.example.ui.screens.SeoAndCommentaryScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ShortsGeneratorScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.SubscriptionScreen
import com.example.ui.screens.ThumbnailStudioScreen
import com.example.ui.screens.VideoAnalysisScreen
import com.example.ui.screens.VoiceConversationScreen
import com.example.ui.screens.YouTubeConnectScreen
import com.example.ui.theme.CyberSurfaceElevated
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NexvoroAiTheme
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.VoidBlack

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Mandatory Firebase App Check wiring with launch intent BEFORE UI or ViewModels
        configureAppCheck(this, intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        setContent {
            NexvoroAiTheme {
                NexvoroAiAppRoot()
            }
        }
    }
}

@Composable
fun NexvoroAiAppRoot(
    viewModel: NexvoroViewModel = viewModel()
) {
    val backStack by viewModel.backStack.collectAsStateWithLifecycle()
    val currentScreen = backStack.lastOrNull() ?: AppScreen.HOME
    val bannerMessage by viewModel.bannerMessage.collectAsStateWithLifecycle()
    val userSettings by viewModel.userSettings.collectAsStateWithLifecycle()
    val isAppUnlocked by viewModel.isAppUnlocked.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    if (userSettings.appLockEnabled && !isAppUnlocked && currentScreen != AppScreen.SPLASH) {
        NexvoroAppLockOverlay(
            useDeviceCredential = userSettings.appLockUseDeviceCredential,
            onVerifyPin = { pin -> viewModel.verifyAppLockPin(pin) },
            onUnlocked = { viewModel.unlockAppSession() }
        )
        return
    }

    LaunchedEffect(bannerMessage) {
        val msg = bannerMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    // Handle system Back across all secondary screens cleanly
    BackHandler(
        enabled = backStack.size > 1 || (currentScreen != AppScreen.HOME && currentScreen != AppScreen.SPLASH && currentScreen != AppScreen.ONBOARDING)
    ) {
        viewModel.navigateBack()
    }

    val showBottomBar = currentScreen != AppScreen.SPLASH && currentScreen != AppScreen.ONBOARDING

    if (!showBottomBar) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(VoidBlack)
        ) {
            when (currentScreen) {
                AppScreen.SPLASH -> SplashScreen(onFinished = { viewModel.finishSplash() })
                AppScreen.ONBOARDING -> OnboardingScreen(viewModel = viewModel)
                else -> Unit
            }
        }
        return
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = VoidBlack,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = CyberSurfaceElevated,
                    contentColor = TextPrimary,
                    actionColor = ElectricCyan
                )
            }
        },
        bottomBar = {
            NexvoroBottomNavBar(
                currentScreen = currentScreen,
                onSelectTab = { tab -> viewModel.navigateToRootTab(tab) }
            )
        }
    ) { innerPadding: PaddingValues ->
        when (currentScreen) {
            AppScreen.HOME -> HomeDashboardScreen(viewModel, innerPadding)
            AppScreen.IMPORT_GAMEPLAY -> ImportGameplayScreen(viewModel, innerPadding)
            AppScreen.VIDEO_ANALYSIS -> VideoAnalysisScreen(viewModel, innerPadding)
            AppScreen.EDITING_STUDIO -> EditingStudioScreen(viewModel, innerPadding)
            AppScreen.MEME_LIBRARY -> MemeLibraryScreen(viewModel, innerPadding)
            AppScreen.SHORTS_GENERATOR -> ShortsGeneratorScreen(viewModel, innerPadding)
            AppScreen.THUMBNAIL_STUDIO -> ThumbnailStudioScreen(viewModel, innerPadding)
            AppScreen.SEO_ASSISTANT -> SeoAndCommentaryScreen(viewModel, innerPadding)
            AppScreen.YOUTUBE_CONNECT -> YouTubeConnectScreen(viewModel, innerPadding)
            AppScreen.CHANNEL_DASHBOARD -> ChannelDashboardScreen(viewModel, innerPadding)
            AppScreen.ANALYTICS -> AnalyticsDashboardScreen(viewModel, innerPadding)
            AppScreen.PROJECTS -> ProjectsScreen(viewModel, innerPadding)
            AppScreen.EXPORT_CENTER -> ExportCenterScreen(viewModel, innerPadding)
            AppScreen.SUBSCRIPTION -> SubscriptionScreen(viewModel, innerPadding)
            AppScreen.SETTINGS -> SettingsScreen(viewModel, innerPadding)
            AppScreen.HELP_SUPPORT -> HelpAndSupportScreen(viewModel, innerPadding)
            AppScreen.NEXVORO_HUB -> NexvoroHudScreen(viewModel, innerPadding)
            AppScreen.FLOP_DOCTOR -> FlopDoctorScreen(viewModel, innerPadding)
            AppScreen.SCRIPT_DOCS -> ScriptAndDocsScreen(viewModel, innerPadding)
            AppScreen.LIVE_COPILOT -> LiveStreamCoPilotScreen(viewModel, innerPadding)
            AppScreen.ADMIN_PANEL -> AdminPanelScreen(viewModel, innerPadding)
            AppScreen.VOICE_STUDIO -> VoiceConversationScreen(viewModel, innerPadding)
            AppScreen.SPLASH, AppScreen.ONBOARDING -> Unit
        }
    }
}
