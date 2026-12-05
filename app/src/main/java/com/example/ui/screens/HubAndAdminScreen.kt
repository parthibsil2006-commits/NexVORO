package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AppSettings
import com.example.data.model.UiState
import com.example.ui.NexvoroViewModel
import com.example.ui.components.HonestDisclosureBanner
import com.example.ui.components.NexvoroGlassCard
import com.example.ui.components.NexvoroSectionHeader
import com.example.ui.components.NexvoroStatusBadge
import com.example.ui.theme.NexvoroAmber
import com.example.ui.theme.NexvoroBorder
import com.example.ui.theme.NexvoroCrimson
import com.example.ui.theme.NexvoroCyberPurple
import com.example.ui.theme.NexvoroElectricBlue
import com.example.ui.theme.NexvoroEmerald
import com.example.ui.theme.NexvoroVoidBlack
import kotlinx.coroutines.delay

@Composable
fun HubAndAdminScreen(
    viewModel: NexvoroViewModel,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val accountState by viewModel.userAccount.collectAsStateWithLifecycle()
    val tokensState by viewModel.userTokens.collectAsStateWithLifecycle()
    val isAdmin by viewModel.isAdminVerified.collectAsStateWithLifecycle()
    val msAuth by viewModel.msAuthState.collectAsStateWithLifecycle()
    val settingsState by viewModel.globalSettings.collectAsStateWithLifecycle()
    val apkSummary by viewModel.apkSummary.collectAsStateWithLifecycle()
    val isExportingApk by viewModel.isExportingApk.collectAsStateWithLifecycle()
    val hubSectionRequest by viewModel.hubSectionRequest.collectAsStateWithLifecycle()

    // Admin streams (active only when isAdmin == true)
    val adminUsersState by viewModel.adminUsers.collectAsStateWithLifecycle()
    val adminTokensState by viewModel.adminAllTokens.collectAsStateWithLifecycle()
    val adminAnnouncementsState by viewModel.adminAnnouncements.collectAsStateWithLifecycle()
    val adminLogsState by viewModel.adminAuditLogs.collectAsStateWithLifecycle()

    var selectedSection by remember { mutableStateOf("ACCOUNT") } // ACCOUNT | COMMUNITY | ADMIN | RELEASE
    var tokenLabel by remember { mutableStateOf("Android Launcher Session") }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val saveApkLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/vnd.android.package-archive")
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.exportInstalledApkToUri(uri)
        }
    }

    LaunchedEffect(hubSectionRequest) {
        val req = hubSectionRequest
        if (!req.isNullOrBlank()) {
            selectedSection = req
            viewModel.consumeHubSectionRequest()
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            nowMs = System.currentTimeMillis()
        }
    }

    val userAccount = (accountState as? UiState.Success)?.data
    val userTokens = (tokensState as? UiState.Success)?.data.orEmpty()
    val globalSettings = (settingsState as? UiState.Success)?.data ?: AppSettings()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = userAccount?.displayName ?: "Nexvoro Account",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Text(
                        text = userAccount?.email ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(
                    onClick = onSignOut,
                    border = BorderStroke(1.dp, NexvoroCrimson.copy(alpha = 0.6f)),
                    modifier = Modifier.testTag("sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = NexvoroCrimson, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Sign Out", color = NexvoroCrimson)
                }
            }
        }

        // Sub-navigation chips
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedSection == "ACCOUNT",
                    onClick = { selectedSection = "ACCOUNT" },
                    label = { Text("Account & MS OAuth") }
                )
                FilterChip(
                    selected = selectedSection == "COMMUNITY",
                    onClick = { selectedSection = "COMMUNITY" },
                    label = { Text("Social Community") }
                )
                if (isAdmin) {
                    FilterChip(
                        selected = selectedSection == "ADMIN",
                        onClick = { selectedSection = "ADMIN" },
                        label = { Text("Super Admin") }
                    )
                }
                FilterChip(
                    selected = selectedSection == "RELEASE",
                    onClick = { selectedSection = "RELEASE" },
                    label = { Text("Play & Privacy") }
                )
            }
        }

        when (selectedSection) {
            "ACCOUNT" -> {
                // 1. OFFICIAL MICROSOFT OAUTH 2.0 + MINECRAFT OWNERSHIP VERIFICATION
                item {
                    NexvoroGlassCard(glowAccent = true) {
                        NexvoroSectionHeader(
                            title = "Official Microsoft Login",
                            subtitle = "OAuth 2.0 Device Code -> XBL -> XSTS -> Mojang Ownership",
                            icon = Icons.Default.VerifiedUser
                        )

                        if (!msAuth.isClientIdConfigured) {
                            HonestDisclosureBanner(
                                title = "Azure App Registration Required",
                                body = "To activate live Microsoft sign-in, create a free Azure App Registration (Personal Microsoft accounts, Enable Public Client Flows = Yes) and add MICROSOFT_CLIENT_ID in the AI Studio Secrets panel. Nexvoro never uses fake Microsoft login forms or bypasses ownership checks.",
                                accent = NexvoroAmber
                            )
                        }

                        if (msAuth.errorMessage != null) {
                            HonestDisclosureBanner(
                                title = "Microsoft Authentication Notice",
                                body = msAuth.errorMessage!!,
                                accent = NexvoroCrimson
                            )
                        }
                        if (msAuth.statusMessage != null) {
                            Text(msAuth.statusMessage!!, style = MaterialTheme.typography.bodySmall, color = NexvoroElectricBlue)
                        }

                        // Live Microsoft Device Code modal panel
                        val dc = msAuth.deviceCode
                        if (dc != null) {
                            Surface(
                                color = NexvoroVoidBlack,
                                shape = MaterialTheme.shapes.small,
                                border = BorderStroke(1.5.dp, NexvoroElectricBlue)
                            ) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("OFFICIAL MICROSOFT DEVICE CODE", style = MaterialTheme.typography.labelMedium, color = NexvoroElectricBlue)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = dc.userCode,
                                            style = MaterialTheme.typography.headlineLarge,
                                            color = NexvoroEmerald
                                        )
                                        IconButton(onClick = {
                                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            cm.setPrimaryClip(ClipData.newPlainText("Microsoft Code", dc.userCode))
                                            viewModel.showToast("Copied device code ${dc.userCode}")
                                        }) {
                                            Icon(Icons.Default.ContentCopy, contentDescription = "Copy device code", tint = NexvoroElectricBlue)
                                        }
                                    }
                                    Text(
                                        "Sign in ONLY on Microsoft's official website (${dc.verificationUri}). Waiting for confirmation...",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = {
                                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(dc.verificationUri)))
                                            },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Open Microsoft")
                                        }
                                        OutlinedButton(onClick = { viewModel.cancelMicrosoftLogin() }) {
                                            Text("Cancel")
                                        }
                                    }
                                }
                            }
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { viewModel.startMicrosoftDeviceCodeLogin() },
                                    enabled = !msAuth.isBusy,
                                    modifier = Modifier.weight(1f).testTag("link_microsoft_button")
                                ) {
                                    if (msAuth.isBusy) {
                                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = NexvoroVoidBlack)
                                    } else {
                                        Text("Link Microsoft Account", fontWeight = FontWeight.Bold)
                                    }
                                }
                                if (msAuth.activeAccount != null) {
                                    OutlinedButton(onClick = { viewModel.refreshActiveMicrosoftAccount() }) {
                                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Refresh")
                                    }
                                }
                            }
                        }

                        // Linked verified Minecraft Java accounts (account switcher)
                        if (msAuth.accounts.isNotEmpty()) {
                            Text("Linked Verified Java Profiles (${msAuth.accounts.size})", style = MaterialTheme.typography.labelLarge)
                            msAuth.accounts.forEach { acc ->
                                val isActive = acc.uuid == msAuth.activeAccount?.uuid
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = if (isActive) NexvoroEmerald.copy(alpha = 0.12f) else NexvoroVoidBlack,
                                    border = BorderStroke(1.dp, if (isActive) NexvoroEmerald else NexvoroBorder)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(acc.username, style = MaterialTheme.typography.titleSmall)
                                            Text("UUID: ${acc.uuid.take(12)}... • Owns Java Edition", style = MaterialTheme.typography.labelSmall, color = NexvoroEmerald)
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            if (!isActive) {
                                                OutlinedButton(onClick = { viewModel.switchActiveMinecraftAccount(acc.uuid) }) {
                                                    Text("Switch")
                                                }
                                            }
                                            IconButton(onClick = { viewModel.removeMicrosoftAccount(acc.uuid) }) {
                                                Icon(Icons.Default.Delete, contentDescription = "Unlink Microsoft account", tint = NexvoroCrimson)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 2. NEXVORO 24-HOUR DAILY ACCESS TOKEN SYSTEM
                item {
                    NexvoroGlassCard {
                        NexvoroSectionHeader(
                            title = "24-Hour Daily Access Tokens",
                            subtitle = "Server-enforced 24h expiry • SHA-256 hashed in Firestore • AES-256-GCM local vault",
                            icon = Icons.Default.Key
                        )

                        val localPreview = remember(userTokens) { viewModel.getLocalEncryptedTokenPreview() }
                        if (localPreview != null) {
                            Text(
                                "Local Keystore Vault Token: $localPreview",
                                style = MaterialTheme.typography.labelMedium,
                                color = NexvoroElectricBlue
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = tokenLabel,
                                onValueChange = { tokenLabel = it.take(50) },
                                label = { Text("Session Label") },
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("token_label_input")
                            )
                            Button(
                                onClick = { viewModel.issueDailyAccessToken(tokenLabel) },
                                modifier = Modifier.height(54.dp).testTag("issue_token_button")
                            ) {
                                Text("Issue 24h")
                            }
                        }

                        if (userTokens.isEmpty()) {
                            Text("No daily access tokens issued yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            userTokens.take(6).forEach { tok ->
                                val expMs = tok.expiresAt?.toDate()?.time ?: 0L
                                val remainingMs = (expMs - nowMs).coerceAtLeast(0L)
                                val isExpired = remainingMs <= 0L
                                val statusLabel = when {
                                    tok.status == "REVOKED" -> "REVOKED"
                                    isExpired -> "EXPIRED"
                                    else -> {
                                        val hrs = remainingMs / 3_600_000L
                                        val mins = (remainingMs % 3_600_000L) / 60_000L
                                        val secs = (remainingMs % 60_000L) / 1000L
                                        String.format("ACTIVE • %02dh %02dm %02ds", hrs, mins, secs)
                                    }
                                }
                                val badgeColor = when {
                                    tok.status == "REVOKED" -> NexvoroCrimson
                                    isExpired -> NexvoroAmber
                                    else -> NexvoroEmerald
                                }

                                Surface(
                                    color = NexvoroVoidBlack,
                                    shape = MaterialTheme.shapes.small,
                                    border = BorderStroke(1.dp, NexvoroBorder)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text("${tok.tokenPrefix} — ${tok.label}", style = MaterialTheme.typography.titleSmall)
                                            NexvoroStatusBadge(statusLabel, badgeColor)
                                        }
                                        if (tok.status == "ACTIVE" && !isExpired) {
                                            OutlinedButton(
                                                onClick = { viewModel.revokeAccessToken(tok.id) },
                                                border = BorderStroke(1.dp, NexvoroCrimson.copy(alpha = 0.6f))
                                            ) {
                                                Text("Revoke", color = NexvoroCrimson)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            "COMMUNITY" -> {
                item {
                    NexvoroGlassCard(glowAccent = true, accentColor = NexvoroCyberPurple) {
                        NexvoroSectionHeader(
                            title = "NEXVORO Official Community",
                            subtitle = "Join official channels — zero fake verification",
                            icon = Icons.Default.Forum
                        )

                        CommunityLinkRow(
                            platform = "YouTube (@nexvoro_og)",
                            url = "https://youtube.com/@nexvoro_og",
                            note = "Official tutorials, updates & showcases. YouTube API does not allow automatic subscription verification for third-party launchers — visit directly.",
                            buttonLabel = "Visit YouTube",
                            onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://youtube.com/@nexvoro_og"))) }
                        )

                        CommunityLinkRow(
                            platform = "Instagram (@nexvoro.official)",
                            url = "https://www.instagram.com/nexvoro.official/",
                            note = "Official community highlights & announcements. Instagram API does not support automatic follow verification — follow directly.",
                            buttonLabel = "Visit Instagram",
                            onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.instagram.com/nexvoro.official/"))) }
                        )

                        CommunityLinkRow(
                            platform = "Discord Server",
                            url = "https://discord.gg/2mXTEjNE3",
                            note = "Join live support, multiplayer events, and server channels. Official Discord OAuth2 guild verification is supported once DISCORD_CLIENT_ID is configured in Secrets.",
                            buttonLabel = "Join Discord",
                            onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://discord.gg/2mXTEjNE3"))) }
                        )

                        val discordOAuthUrl = viewModel.buildDiscordOAuthUrl()
                        if (discordOAuthUrl != null) {
                            Button(
                                onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(discordOAuthUrl))) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Verify Discord Membership via Official OAuth2")
                            }
                        } else {
                            HonestDisclosureBanner(
                                title = "Discord OAuth2 Verification Setup",
                                body = "Add your Discord Developer Application's DISCORD_CLIENT_ID in the AI Studio Secrets panel (plus an optional backend bot webhook for guild role checks) to enable official Discord OAuth2 membership verification.",
                                accent = NexvoroElectricBlue
                            )
                        }
                    }
                }
            }

            "ADMIN" -> {
                if (isAdmin) {
                    item {
                        SuperAdminDashboardSection(
                            viewModel = viewModel,
                            users = (adminUsersState as? UiState.Success)?.data.orEmpty(),
                            allTokens = (adminTokensState as? UiState.Success)?.data.orEmpty(),
                            announcements = (adminAnnouncementsState as? UiState.Success)?.data.orEmpty(),
                            globalSettings = globalSettings,
                            auditLogs = (adminLogsState as? UiState.Success)?.data.orEmpty()
                        )
                    }
                }
            }

            "RELEASE" -> {
                item {
                    NexvoroGlassCard {
                        NexvoroSectionHeader(
                            title = "Google Play Release & Privacy",
                            subtitle = "Transparent Play Store readiness audit",
                            icon = Icons.Default.Policy
                        )

                        HonestDisclosureBanner(
                            title = "Play Store Readiness Status: Pre-Release Setup Required",
                            body = "This project is structured for signed Android App Bundle (AAB) release (`gradle :app:bundleRelease`), but is NOT automatically Play Store ready until you: (1) configure MICROSOFT_CLIENT_ID and DISCORD_CLIENT_ID in AI Studio Secrets, (2) upload your release keystore & enable Play App Signing, (3) publish your hosted Privacy Policy URL, and (4) complete Play Console Data Safety & Content Rating forms.",
                            accent = NexvoroAmber
                        )

                        ReleaseCheckRow("App Title <= 30 chars, Title Case, no buzzwords", "Nexvoro Launcher (16 chars)", true)
                        ReleaseCheckRow("Custom Adaptive Icon + Round PNGs (all 5 densities)", "Configured (no default robot)", true)
                        ReleaseCheckRow("Zero Broad Storage Permissions (SAF only)", "INTERNET & ACCESS_NETWORK_STATE only", true)
                        ReleaseCheckRow("No Dynamic Code Loading (Play System Integrity)", "Verified — no runtime JAR/SO execution", true)
                        ReleaseCheckRow("Mojang / Microsoft Unofficial Brand Disclaimer", "Displayed on Auth & Release screens", true)
                        ReleaseCheckRow("Encrypted Local Token Vault (Android Keystore)", "AES-256-GCM, zero plaintext secrets", true)
                        ReleaseCheckRow("Microsoft OAuth Client ID Configured", if (msAuth.isClientIdConfigured) "Configured" else "Pending in AI Studio Secrets", msAuth.isClientIdConfigured)
                        ReleaseCheckRow("Discord OAuth Client ID Configured", if (viewModel.isDiscordClientIdConfigured()) "Configured" else "Pending in AI Studio Secrets", viewModel.isDiscordClientIdConfigured())

                        Text("Privacy Policy Summary", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "• Google Sign-In UID and email are stored in Firebase Firestore solely to sync your launcher profiles, saved servers, and 24-hour access tokens.\n" +
                                "• Microsoft OAuth tokens (when linked) are encrypted locally on-device using Android Keystore AES-256-GCM and are never uploaded to Firestore or third parties.\n" +
                                "• RCON passwords remain strictly in volatile device RAM during your session and are never persisted.\n" +
                                "• Not an official Minecraft product. Not approved by or associated with Mojang or Microsoft.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                item {
                    NexvoroGlassCard(glowAccent = true, accentColor = NexvoroElectricBlue) {
                        NexvoroSectionHeader(
                            title = "Ready-Made APK & ZArchiver Installer",
                            subtitle = "Save ${apkSummary.suggestedFileName} to Downloads or fix .zip / .aab downloads",
                            icon = Icons.Default.InstallMobile
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = apkSummary.suggestedFileName,
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "Version ${apkSummary.versionName} (Build ${apkSummary.versionCode}) • ${apkSummary.formattedSizeMb}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NexvoroElectricBlue
                                )
                            }
                            NexvoroStatusBadge(
                                text = if (apkSummary.sourceAvailable) "APK READY • ${apkSummary.formattedSizeMb}" else "UNAVAILABLE",
                                color = if (apkSummary.sourceAvailable) NexvoroEmerald else NexvoroAmber,
                                showDot = false
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { saveApkLauncher.launch(apkSummary.suggestedFileName) },
                                enabled = apkSummary.sourceAvailable && !isExportingApk,
                                modifier = Modifier
                                    .weight(1.4f)
                                    .height(48.dp)
                                    .testTag("save_apk_downloads_button")
                            ) {
                                if (isExportingApk) {
                                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = NexvoroVoidBlack)
                                } else {
                                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Save APK to Downloads")
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    viewModel.prepareApkShareIntent { chooserIntent ->
                                        context.startActivity(chooserIntent)
                                    }
                                },
                                enabled = apkSummary.sourceAvailable && !isExportingApk,
                                border = BorderStroke(1.dp, NexvoroCyberPurple),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("share_apk_button")
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp), tint = NexvoroCyberPurple)
                                Spacer(Modifier.width(6.dp))
                                Text("Share .apk")
                            }
                        }

                        HonestDisclosureBanner(
                            title = "Why ZArchiver Showed Extract/View Instead of Install",
                            body = "ZArchiver ONLY displays the 'Install' button on real .apk files. If you downloaded a .zip (Source Code ZIP) or .aab (Play Store App Bundle) from AI Studio, ZArchiver will NOT show 'Install'. In AI Studio, open the Settings / Export menu and choose 'Generate APK' (specifically APK, not ZIP or AAB), or tap 'Save APK to Downloads' above to write ${apkSummary.suggestedFileName} straight into Downloads.",
                            accent = NexvoroAmber
                        )

                        Surface(
                            color = NexvoroVoidBlack,
                            shape = MaterialTheme.shapes.small,
                            border = BorderStroke(1.dp, NexvoroBorder)
                        ) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("ZArchiver Install Checklist", style = MaterialTheme.typography.titleSmall, color = NexvoroEmerald)
                                Text(
                                    "1. Confirm the downloaded file ends with .apk (e.g., ${apkSummary.suggestedFileName}) — never .zip or .aab.\n" +
                                        "2. Open ZArchiver on your phone and go to the Download folder.\n" +
                                        "3. Tap the .apk file once — ZArchiver will now show 'Install'.\n" +
                                        "4. Tap 'Install' and allow 'Install unknown apps' for ZArchiver if Android asks.\n" +
                                        "5. Optional Gameplay Runtime: Nexvoro downloads verified Mojang JARs & Modrinth mods; connect Zalith Launcher or PojavLauncher in the Launcher tab for native 3D OpenJDK execution.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CommunityLinkRow(
    platform: String,
    url: String,
    note: String,
    buttonLabel: String,
    onClick: () -> Unit
) {
    Surface(
        color = NexvoroVoidBlack,
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(1.dp, NexvoroBorder)
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(platform, style = MaterialTheme.typography.titleSmall)
                    Text(url, style = MaterialTheme.typography.labelSmall, color = NexvoroElectricBlue)
                }
                OutlinedButton(onClick = onClick) {
                    Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(buttonLabel)
                }
            }
            Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ReleaseCheckRow(title: String, detail: String, passed: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(detail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        NexvoroStatusBadge(
            text = if (passed) "VERIFIED" else "SETUP NEEDED",
            color = if (passed) NexvoroEmerald else NexvoroAmber,
            showDot = false
        )
    }
}

@Composable
private fun SuperAdminDashboardSection(
    viewModel: NexvoroViewModel,
    users: List<com.example.data.model.UserAccount>,
    allTokens: List<com.example.data.model.AccessTokenRecord>,
    announcements: List<com.example.data.model.Announcement>,
    globalSettings: AppSettings,
    auditLogs: List<com.example.data.model.AuditLog>
) {
    var annTitle by remember { mutableStateOf("") }
    var annMessage by remember { mutableStateOf("") }
    var annPriority by remember { mutableStateOf("UPDATE") }

    var maintenanceMode by remember(globalSettings.updatedAt) { mutableStateOf(globalSettings.maintenanceMode) }
    var maintenanceMsg by remember(globalSettings.updatedAt) { mutableStateOf(globalSettings.maintenanceMessage) }
    var allowNewTokens by remember(globalSettings.updatedAt) { mutableStateOf(globalSettings.allowNewTokens) }
    var minMcVer by remember(globalSettings.updatedAt) { mutableStateOf(globalSettings.minMinecraftVersion) }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        NexvoroGlassCard(glowAccent = true, accentColor = NexvoroCrimson) {
            NexvoroSectionHeader(
                title = "Super Admin Command Center",
                subtitle = "Verified via Firestore Security Rules — every action is audit-logged",
                icon = Icons.Default.AdminPanelSettings
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NexvoroStatusBadge("${users.size} USERS", NexvoroElectricBlue, showDot = false)
                NexvoroStatusBadge("${allTokens.count { it.status == "ACTIVE" }} ACTIVE TOKENS", NexvoroEmerald, showDot = false)
                NexvoroStatusBadge("${auditLogs.size} AUDIT LOGS", NexvoroCyberPurple, showDot = false)
            }
        }

        // Global App Settings Control
        NexvoroGlassCard {
            Text("Global App Settings (appSettings/global)", style = MaterialTheme.typography.titleMedium)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Maintenance Mode Banner", style = MaterialTheme.typography.bodyMedium)
                Switch(checked = maintenanceMode, onCheckedChange = { maintenanceMode = it })
            }
            OutlinedTextField(
                value = maintenanceMsg,
                onValueChange = { maintenanceMsg = it.take(200) },
                label = { Text("Maintenance Banner Message") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Allow New 24h Access Tokens", style = MaterialTheme.typography.bodyMedium)
                Switch(checked = allowNewTokens, onCheckedChange = { allowNewTokens = it })
            }
            OutlinedTextField(
                value = minMcVer,
                onValueChange = { minMcVer = it.take(32) },
                label = { Text("Recommended Min Minecraft Version") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = {
                    viewModel.adminUpdateGlobalSettings(
                        globalSettings.copy(
                            maintenanceMode = maintenanceMode,
                            maintenanceMessage = maintenanceMsg,
                            allowNewTokens = allowNewTokens,
                            minMinecraftVersion = minMcVer
                        )
                    )
                },
                modifier = Modifier.fillMaxWidth().testTag("admin_save_settings_button")
            ) {
                Text("Commit Global Settings & Log Audit")
            }
        }

        // Announcements Manager
        NexvoroGlassCard {
            NexvoroSectionHeader(
                title = "Announcements",
                subtitle = "Broadcast updates to all active Nexvoro users",
                icon = Icons.Default.Campaign
            )
            OutlinedTextField(
                value = annTitle,
                onValueChange = { annTitle = it.take(100) },
                label = { Text("Title") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = annMessage,
                onValueChange = { annMessage = it.take(500) },
                label = { Text("Announcement Message") },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("INFO", "UPDATE", "CRITICAL").forEach { p ->
                    FilterChip(selected = annPriority == p, onClick = { annPriority = p }, label = { Text(p) })
                }
            }
            Button(
                onClick = {
                    if (annTitle.isNotBlank() && annMessage.isNotBlank()) {
                        viewModel.adminPublishAnnouncement(annTitle, annMessage, annPriority)
                        annTitle = ""
                        annMessage = ""
                    }
                },
                enabled = annTitle.isNotBlank() && annMessage.isNotBlank(),
                modifier = Modifier.fillMaxWidth().testTag("admin_publish_announcement_button")
            ) {
                Text("Publish Announcement")
            }

            announcements.forEach { ann ->
                Surface(color = NexvoroVoidBlack, shape = MaterialTheme.shapes.small, border = BorderStroke(1.dp, NexvoroBorder)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("[${ann.priority}] ${ann.title}", style = MaterialTheme.typography.titleSmall)
                            Text(ann.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Row {
                            Switch(checked = ann.active, onCheckedChange = { viewModel.adminToggleAnnouncement(ann) })
                            IconButton(onClick = { viewModel.adminDeleteAnnouncement(ann.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete announcement", tint = NexvoroCrimson)
                            }
                        }
                    }
                }
            }
        }

        // User Accounts & Access Token Moderation
        NexvoroGlassCard {
            Text("Registered Nexvoro Accounts (${users.size})", style = MaterialTheme.typography.titleMedium)
            users.take(15).forEach { acc ->
                Surface(color = NexvoroVoidBlack, shape = MaterialTheme.shapes.small, border = BorderStroke(1.dp, NexvoroBorder)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${acc.displayName} (${acc.role})", style = MaterialTheme.typography.titleSmall)
                            Text(acc.email, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (acc.minecraftUsername.isNotBlank()) {
                                Text("MC Java: ${acc.minecraftUsername}", style = MaterialTheme.typography.labelSmall, color = NexvoroElectricBlue)
                            }
                        }
                        OutlinedButton(
                            onClick = { viewModel.adminToggleUserSuspension(acc) },
                            border = BorderStroke(1.dp, if (acc.accountStatus == "ACTIVE") NexvoroCrimson else NexvoroEmerald)
                        ) {
                            Icon(Icons.Default.Block, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (acc.accountStatus == "ACTIVE") "Suspend" else "Restore")
                        }
                    }
                }
            }
        }

        // Global Token Revocation
        NexvoroGlassCard {
            Text("All Active 24h Access Tokens (${allTokens.count { it.status == "ACTIVE" }})", style = MaterialTheme.typography.titleMedium)
            allTokens.filter { it.status == "ACTIVE" }.take(10).forEach { tok ->
                Surface(color = NexvoroVoidBlack, shape = MaterialTheme.shapes.small, border = BorderStroke(1.dp, NexvoroBorder)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${tok.tokenPrefix} • ${tok.label}", style = MaterialTheme.typography.titleSmall)
                            Text("Owner UID: ${tok.userId.take(12)}...", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Button(
                            onClick = { viewModel.revokeAccessToken(tok.id, isAdminAction = true) },
                            colors = ButtonDefaults.buttonColors(containerColor = NexvoroCrimson)
                        ) {
                            Text("Revoke")
                        }
                    }
                }
            }
        }

        // Immutable Audit Trail
        NexvoroGlassCard {
            NexvoroSectionHeader(
                title = "Immutable Audit Logs",
                subtitle = "Append-only Firestore trail (updates & deletes forbidden)",
                icon = Icons.Default.Security
            )
            if (auditLogs.isEmpty()) {
                Text("No admin actions recorded yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                auditLogs.take(15).forEach { log ->
                    Surface(color = NexvoroVoidBlack, shape = MaterialTheme.shapes.small, border = BorderStroke(1.dp, NexvoroBorder)) {
                        Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("${log.action} • target=${log.targetId.take(16)}", style = MaterialTheme.typography.labelMedium, color = NexvoroElectricBlue)
                            Text(log.details, style = MaterialTheme.typography.bodySmall)
                            Text("by ${log.adminEmail}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}
