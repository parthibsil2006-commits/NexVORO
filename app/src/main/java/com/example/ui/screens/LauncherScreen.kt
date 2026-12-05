package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.offset
import androidx.compose.material.icons.filled.Launch
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.LauncherProfile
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
import com.example.ui.theme.NexvoroObsidian
import com.example.ui.theme.NexvoroVoidBlack
import kotlin.math.roundToInt

@Composable
fun LauncherScreen(
    viewModel: NexvoroViewModel,
    onNavigateToAccountHub: () -> Unit,
    onNavigateToApkGuide: () -> Unit = {}
) {
    val context = LocalContext.current
    val profilesState by viewModel.profiles.collectAsStateWithLifecycle()
    val selectedProfileId by viewModel.selectedProfileId.collectAsStateWithLifecycle()
    val mojangVersionsState by viewModel.mojangVersions.collectAsStateWithLifecycle()
    val versionDetail by viewModel.selectedVersionDetail.collectAsStateWithLifecycle()
    val loaderVersions by viewModel.loaderVersions.collectAsStateWithLifecycle()
    val msAuth by viewModel.msAuthState.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val launchLogs by viewModel.launchLogs.collectAsStateWithLifecycle()
    val announcementsState by viewModel.activeAnnouncements.collectAsStateWithLifecycle()
    val settingsState by viewModel.globalSettings.collectAsStateWithLifecycle()
    val engineDownloadProgress by viewModel.engineDownloadProgress.collectAsStateWithLifecycle()
    val installedVersions by viewModel.installedVersions.collectAsStateWithLifecycle()
    val nativeEngines by viewModel.nativeEngines.collectAsStateWithLifecycle()

    val profiles = (profilesState as? UiState.Success)?.data.orEmpty()
    val activeProfile = profiles.firstOrNull { it.id == selectedProfileId } ?: profiles.firstOrNull()

    // Editable profile draft state
    var editingId by remember(activeProfile?.id) { mutableStateOf(activeProfile?.id.orEmpty()) }
    var profileName by remember(activeProfile?.id) { mutableStateOf(activeProfile?.name ?: "Fabric Performance 1.21") }
    var mcVersion by remember(activeProfile?.id) { mutableStateOf(activeProfile?.minecraftVersion ?: "1.21.4") }
    var modLoader by remember(activeProfile?.id) { mutableStateOf(activeProfile?.modLoader ?: "FABRIC") }
    var loaderVersion by remember(activeProfile?.id) { mutableStateOf(activeProfile?.loaderVersion ?: "") }
    var javaVersion by remember(activeProfile?.id) { mutableStateOf((activeProfile?.javaVersion ?: 21L).toInt()) }
    var ramMb by remember(activeProfile?.id) {
        mutableFloatStateOf((activeProfile?.ramMb ?: minOf(2048L, telemetry.safeMaxLauncherRamMb)).toFloat())
    }
    var resolutionScale by remember(activeProfile?.id) { mutableFloatStateOf((activeProfile?.resolutionScale ?: 85L).toFloat()) }
    var renderer by remember(activeProfile?.id) { mutableStateOf(activeProfile?.renderer ?: "ZINK") }
    var jvmArgs by remember(activeProfile?.id) { mutableStateOf(activeProfile?.jvmArgs ?: "-XX:+UseG1GC -XX:+UnlockExperimentalVMOptions") }
    var touchLayout by remember(activeProfile?.id) { mutableStateOf(activeProfile?.touchControlLayout ?: "pro_combat_v1") }
    var includeSnapshots by remember { mutableStateOf(false) }

    // Interactive touch studio key toggles & sandbox dialog state
    var showDebugKey by remember { mutableStateOf(true) }
    var showSprintToggle by remember { mutableStateOf(true) }
    var showOffhandKey by remember { mutableStateOf(true) }
    var buttonScalePct by remember { mutableFloatStateOf(100f) }
    var showTouchSandbox by remember { mutableStateOf(false) }

    LaunchedEffect(modLoader, mcVersion) {
        viewModel.fetchModLoaderVersions(modLoader, mcVersion)
    }

    val exportLogLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(viewModel.buildLaunchLogText().toByteArray(Charsets.UTF_8))
                }
                viewModel.showToast("Exported launch diagnostic log")
            }.onFailure { viewModel.showToast("Export failed: ${it.localizedMessage}") }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Maintenance banner if enabled by Super Admin
        val globalSettings = (settingsState as? UiState.Success)?.data
        if (globalSettings?.maintenanceMode == true) {
            item {
                HonestDisclosureBanner(
                    title = "MAINTENANCE NOTICE (SUPER ADMIN)",
                    body = globalSettings.maintenanceMessage.ifBlank { "Nexvoro backend maintenance is active." },
                    accent = NexvoroCrimson
                )
            }
        }

        // Live Super Admin Announcements
        val liveAnnouncements = (announcementsState as? UiState.Success)?.data.orEmpty()
        if (liveAnnouncements.isNotEmpty()) {
            item {
                val top = liveAnnouncements.first()
                HonestDisclosureBanner(
                    title = "[${top.priority}] ${top.title}",
                    body = top.message,
                    accent = if (top.priority == "CRITICAL") NexvoroCrimson else NexvoroCyberPurple
                )
            }
        }

        // HERO LAUNCH CARD
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.large)
                    .border(
                        1.5.dp,
                        Brush.linearGradient(listOf(NexvoroElectricBlue, NexvoroCyberPurple)),
                        MaterialTheme.shapes.large
                    )
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_nexvoro_hero_1796494227101),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(215.dp)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(215.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    NexvoroVoidBlack.copy(alpha = 0.94f),
                                    NexvoroVoidBlack.copy(alpha = 0.72f),
                                    NexvoroVoidBlack.copy(alpha = 0.35f)
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        NexvoroStatusBadge(
                            text = if (msAuth.activeAccount?.ownsMinecraftJava == true)
                                "VERIFIED: ${msAuth.activeAccount!!.username}"
                            else "MICROSOFT LINK REQUIRED",
                            color = if (msAuth.activeAccount?.ownsMinecraftJava == true) NexvoroEmerald else NexvoroAmber
                        )
                        Text(
                            text = "JAVA $javaVersion • ${ramMb.roundToInt()}MB",
                            style = MaterialTheme.typography.labelMedium,
                            color = NexvoroElectricBlue
                        )
                    }

                    Text(
                        text = profileName.ifBlank { "Minecraft Java $mcVersion" },
                        style = MaterialTheme.typography.headlineLarge,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "MC $mcVersion • $modLoader ${loaderVersion.ifBlank { "Auto" }} • Renderer: $renderer (${resolutionScale.roundToInt()}%)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                val currentProfile = LauncherProfile(
                                    id = editingId,
                                    name = profileName,
                                    minecraftVersion = mcVersion,
                                    modLoader = modLoader,
                                    loaderVersion = loaderVersion,
                                    javaVersion = javaVersion.toLong(),
                                    ramMb = ramMb.roundToInt().toLong(),
                                    resolutionScale = resolutionScale.roundToInt().toLong(),
                                    renderer = renderer,
                                    jvmArgs = jvmArgs,
                                    touchControlLayout = touchLayout
                                )
                                viewModel.runLaunchPreFlight(currentProfile)
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NexvoroElectricBlue,
                                contentColor = NexvoroVoidBlack
                            ),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("launch_preflight_button")
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("VERIFY & LAUNCH", fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = onNavigateToAccountHub,
                            border = BorderStroke(1.dp, NexvoroCyberPurple),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("open_ms_auth_button")
                        ) {
                            Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = NexvoroElectricBlue)
                            Spacer(Modifier.width(6.dp))
                            Text("MS Auth", color = Color.White)
                        }
                    }
                }
            }
        }

        // ACTIVE GAME FILE DOWNLOAD PROGRESS
        if (engineDownloadProgress.active) {
            item {
                NexvoroGlassCard(glowAccent = true, accentColor = NexvoroElectricBlue) {
                    Text(engineDownloadProgress.title, style = MaterialTheme.typography.titleSmall, color = NexvoroElectricBlue)
                    if (engineDownloadProgress.totalBytes > 0L) {
                        LinearProgressIndicator(
                            progress = { engineDownloadProgress.fraction },
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                            color = NexvoroElectricBlue,
                            trackColor = NexvoroVoidBlack
                        )
                    } else {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                            color = NexvoroElectricBlue,
                            trackColor = NexvoroVoidBlack
                        )
                    }
                    Text(engineDownloadProgress.statusText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        // SAVED PROFILES CAROUSEL
        item {
            NexvoroSectionHeader(
                title = "Saved Profiles",
                subtitle = "Synced securely to your Firebase account",
                icon = Icons.Default.Gamepad,
                trailing = {
                    OutlinedButton(
                        onClick = {
                            editingId = ""
                            profileName = "New Profile $mcVersion"
                        },
                        modifier = Modifier.testTag("new_profile_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("New")
                    }
                }
            )
            if (profiles.isEmpty()) {
                NexvoroGlassCard {
                    Text(
                        "No saved launcher profiles yet. Configure a Minecraft version and loader below, then tap Save Profile.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(profiles, key = { it.id }) { prof ->
                        val isSelected = prof.id == editingId
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = if (isSelected) NexvoroElectricBlue.copy(alpha = 0.16f) else NexvoroObsidian,
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) NexvoroElectricBlue else NexvoroBorder
                            ),
                            modifier = Modifier
                                .width(200.dp)
                                .clickable {
                                    viewModel.selectProfile(prof.id)
                                    editingId = prof.id
                                    profileName = prof.name
                                    mcVersion = prof.minecraftVersion
                                    modLoader = prof.modLoader
                                    loaderVersion = prof.loaderVersion
                                    javaVersion = prof.javaVersion.toInt()
                                    ramMb = prof.ramMb.toFloat()
                                    resolutionScale = prof.resolutionScale.toFloat()
                                    renderer = prof.renderer
                                    jvmArgs = prof.jvmArgs
                                    touchLayout = prof.touchControlLayout
                                }
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        prof.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = { viewModel.deleteLauncherProfile(prof.id) },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete profile", tint = NexvoroCrimson, modifier = Modifier.size(16.dp))
                                    }
                                }
                                Text(
                                    "MC ${prof.minecraftVersion} • ${prof.modLoader}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = NexvoroElectricBlue
                                )
                                Text(
                                    "${prof.ramMb}MB RAM • Java ${prof.javaVersion} • ${prof.renderer}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // OFFICIAL MOJANG VERSION MANIFEST + MOD LOADER CONFIG
        item {
            NexvoroGlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Game Version & Mod Loader", style = MaterialTheme.typography.titleMedium)
                        Text("Live from piston-meta.mojang.com, Fabric, Forge & NeoForge APIs", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { viewModel.refreshMojangVersions(includeSnapshots) }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh Mojang versions", tint = NexvoroElectricBlue)
                    }
                }

                OutlinedTextField(
                    value = profileName,
                    onValueChange = { profileName = it.take(60) },
                    label = { Text("Profile Name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_name_input")
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = includeSnapshots,
                        onCheckedChange = {
                            includeSnapshots = it
                            viewModel.refreshMojangVersions(it)
                        }
                    )
                    Text("Include Mojang Snapshots", style = MaterialTheme.typography.bodySmall)
                }

                when (val vs = mojangVersionsState) {
                    is UiState.Loading -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text("Fetching official Mojang version manifest...", style = MaterialTheme.typography.bodySmall)
                    }
                    is UiState.Error -> Text(
                        "Mojang manifest error: ${vs.message}",
                        style = MaterialTheme.typography.bodySmall,
                        color = NexvoroCrimson
                    )
                    is UiState.Success -> {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(vs.data.take(18), key = { it.id }) { ver ->
                                FilterChip(
                                    selected = mcVersion == ver.id,
                                    onClick = {
                                        mcVersion = ver.id
                                        viewModel.fetchVersionDetails(ver)
                                    },
                                    label = { Text("${ver.id}${if (ver.type == "snapshot") " (snap)" else ""}") }
                                )
                            }
                        }
                    }
                }

                if (versionDetail != null) {
                    Surface(
                        color = NexvoroObsidian,
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(1.dp, NexvoroBorder)
                    ) {
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                "Manifest Verified: MC ${versionDetail!!.id} • Requires Java ${versionDetail!!.requiredJavaMajor}",
                                style = MaterialTheme.typography.labelMedium,
                                color = NexvoroEmerald
                            )
                            Text(
                                "Client JAR SHA-1: ${versionDetail!!.clientJarSha1.take(16)}... (${versionDetail!!.clientJarSizeBytes / (1024 * 1024)} MB)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                val selectedVersionEntry = (mojangVersionsState as? UiState.Success)?.data?.firstOrNull { it.id == mcVersion }
                Button(
                    onClick = { selectedVersionEntry?.let { viewModel.installMojangClientFiles(it) } },
                    enabled = selectedVersionEntry != null && !engineDownloadProgress.active,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NexvoroCyberPurple,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("download_client_jar_button")
                ) {
                    Icon(Icons.Default.Download, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Download & SHA-1 Verify MC $mcVersion Client")
                }

                if (installedVersions.isNotEmpty()) {
                    Text("Installed Local Game Clients (${installedVersions.size})", style = MaterialTheme.typography.labelLarge)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        installedVersions.take(5).forEach { ver ->
                            Surface(
                                color = NexvoroVoidBlack,
                                shape = MaterialTheme.shapes.small,
                                border = BorderStroke(1.dp, NexvoroEmerald.copy(alpha = 0.5f))
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "MC ${ver.versionId} (${ver.jarSizeBytes / (1024 * 1024)} MB)",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    NexvoroStatusBadge(
                                        text = if (ver.sha1Verified) "SHA-1 VERIFIED" else "DOWNLOADED",
                                        color = NexvoroEmerald,
                                        showDot = false
                                    )
                                }
                            }
                        }
                    }
                }

                Text("Mod Loader", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("VANILLA", "FABRIC", "FORGE", "NEOFORGE").forEach { loader ->
                        FilterChip(
                            selected = modLoader == loader,
                            onClick = {
                                modLoader = loader
                                loaderVersion = ""
                            },
                            label = { Text(loader) }
                        )
                    }
                }

                if (loaderVersions.isNotEmpty()) {
                    Text("Compatible $modLoader Builds for $mcVersion", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(loaderVersions) { lv ->
                            FilterChip(
                                selected = loaderVersion == lv,
                                onClick = { loaderVersion = lv },
                                label = { Text(lv) }
                            )
                        }
                    }
                } else if (modLoader != "VANILLA") {
                    Text(
                        "No published $modLoader builds found yet for MC $mcVersion.",
                        style = MaterialTheme.typography.bodySmall,
                        color = NexvoroAmber
                    )
                }
            }
        }

        // JAVA RUNTIME, RAM, RESOLUTION & PERFORMANCE SETTINGS
        item {
            NexvoroGlassCard {
                NexvoroSectionHeader(
                    title = "Runtime & Performance",
                    subtitle = "Capped to your device's real ${telemetry.totalRamMb}MB RAM",
                    icon = Icons.Default.Tune
                )

                Text("Java Runtime Target", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(8, 17, 21).forEach { jv ->
                        FilterChip(
                            selected = javaVersion == jv,
                            onClick = { javaVersion = jv },
                            label = { Text("OpenJDK $jv") }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("RAM Allocation", style = MaterialTheme.typography.labelLarge)
                    Text(
                        "${ramMb.roundToInt()} MB (Safe Cap: ${telemetry.safeMaxLauncherRamMb} MB)",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (ramMb > telemetry.safeMaxLauncherRamMb) NexvoroAmber else NexvoroElectricBlue
                    )
                }
                Slider(
                    value = ramMb,
                    onValueChange = { ramMb = (it / 256f).roundToInt() * 256f },
                    valueRange = 512f..telemetry.safeMaxLauncherRamMb.coerceAtLeast(2048L).toFloat(),
                    colors = SliderDefaults.colors(thumbColor = NexvoroElectricBlue, activeTrackColor = NexvoroElectricBlue)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Render Resolution Scale", style = MaterialTheme.typography.labelLarge)
                    Text("${resolutionScale.roundToInt()}%", style = MaterialTheme.typography.labelMedium, color = NexvoroCyberPurple)
                }
                Slider(
                    value = resolutionScale,
                    onValueChange = { resolutionScale = (it / 5f).roundToInt() * 5f },
                    valueRange = 50f..100f,
                    colors = SliderDefaults.colors(thumbColor = NexvoroCyberPurple, activeTrackColor = NexvoroCyberPurple)
                )

                Text("Graphics Renderer Backend", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("GL4ES", "ZINK", "ANGLE", "MOBILEGLUES").forEach { r ->
                        FilterChip(
                            selected = renderer == r,
                            onClick = { renderer = r },
                            label = { Text(r) }
                        )
                    }
                }

                OutlinedTextField(
                    value = jvmArgs,
                    onValueChange = { jvmArgs = it.take(300) },
                    label = { Text("Custom JVM Arguments") },
                    singleLine = false,
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = {
                        viewModel.saveLauncherProfile(
                            LauncherProfile(
                                id = editingId,
                                name = profileName,
                                minecraftVersion = mcVersion,
                                modLoader = modLoader,
                                loaderVersion = loaderVersion,
                                javaVersion = javaVersion.toLong(),
                                ramMb = ramMb.roundToInt().toLong(),
                                resolutionScale = resolutionScale.roundToInt().toLong(),
                                renderer = renderer,
                                jvmArgs = jvmArgs,
                                touchControlLayout = "$touchLayout|scale=${buttonScalePct.roundToInt()}|f3=$showDebugKey|sprint=$showSprintToggle|offhand=$showOffhandKey"
                            )
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("save_profile_button")
                ) {
                    Icon(Icons.Default.Save, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Save Launcher Profile to Cloud")
                }
            }
        }

        // INTERACTIVE TOUCH CONTROLS & KEY MAPPING STUDIO
        item {
            NexvoroGlassCard {
                NexvoroSectionHeader(
                    title = "Touch Controls & Key Mapping",
                    subtitle = "Customize mobile HUD overlay saved to profile",
                    icon = Icons.Default.Gamepad
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("pro_combat_v1" to "Pro PvP", "builder_clean" to "Builder", "claw_4finger" to "4-Finger Claw").forEach { (id, label) ->
                        FilterChip(
                            selected = touchLayout.startsWith(id),
                            onClick = { touchLayout = id },
                            label = { Text(label) }
                        )
                    }
                }

                // Visual interactive touch HUD preview canvas
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(148.dp)
                        .clip(MaterialTheme.shapes.small)
                        .background(NexvoroVoidBlack)
                        .border(1.dp, NexvoroBorder, MaterialTheme.shapes.small)
                        .padding(12.dp)
                ) {
                    // Left D-Pad Cluster
                    Column(
                        modifier = Modifier.align(Alignment.BottomStart),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        HudKeyCap("W")
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            HudKeyCap("A")
                            HudKeyCap("S")
                            HudKeyCap("D")
                        }
                    }

                    // Top utility keys
                    Row(
                        modifier = Modifier.align(Alignment.TopCenter),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        HudKeyCap("CHAT", width = 46)
                        HudKeyCap("INV", width = 40)
                        if (showDebugKey) HudKeyCap("F3", width = 34, accent = NexvoroCyberPurple)
                        if (showOffhandKey) HudKeyCap("F", width = 30, accent = NexvoroEmerald)
                    }

                    // Right action cluster
                    Column(
                        modifier = Modifier.align(Alignment.BottomEnd),
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            HudKeyCap("ATK", width = 42, accent = NexvoroCrimson)
                            HudKeyCap("USE", width = 42, accent = NexvoroElectricBlue)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (showSprintToggle) HudKeyCap("SPR", width = 42, accent = NexvoroAmber)
                            HudKeyCap("JMP", width = 46, accent = NexvoroEmerald)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("HUD Button Scale: ${buttonScalePct.roundToInt()}%", style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = showDebugKey, onClick = { showDebugKey = !showDebugKey }, label = { Text("F3") })
                        FilterChip(selected = showSprintToggle, onClick = { showSprintToggle = !showSprintToggle }, label = { Text("Sprint") })
                        FilterChip(selected = showOffhandKey, onClick = { showOffhandKey = !showOffhandKey }, label = { Text("Offhand") })
                    }
                }
                Slider(
                    value = buttonScalePct,
                    onValueChange = { buttonScalePct = it },
                    valueRange = 70f..140f
                )

                OutlinedButton(
                    onClick = { showTouchSandbox = true },
                    border = BorderStroke(1.dp, NexvoroElectricBlue),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("open_touch_sandbox_button")
                ) {
                    Icon(Icons.Default.TouchApp, contentDescription = null, tint = NexvoroElectricBlue)
                    Spacer(Modifier.width(8.dp))
                    Text("Open Interactive Touch HUD Sandbox", color = Color.White)
                }
            }
        }

        // NATIVE OPENJDK + LWJGL ENGINE BRIDGE
        item {
            NexvoroGlassCard(glowAccent = true, accentColor = NexvoroCyberPurple) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NexvoroSectionHeader(
                        title = "Native Java Gameplay Engine Bridge",
                        subtitle = "Detect & hand off to AArch64 OpenJDK + LWJGL runtimes",
                        icon = Icons.Default.Memory
                    )
                    IconButton(onClick = { viewModel.refreshInstalledEngineFiles() }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Rescan installed Java engines", tint = NexvoroElectricBlue)
                    }
                }

                Text(
                    "Nexvoro downloads official Mojang client JARs, Modrinth mods, and configures your controls. For actual 3D OpenJDK + LWJGL frame execution on Android, connect an installed open-source AArch64 runtime engine below:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                nativeEngines.forEach { engine ->
                    Surface(
                        color = NexvoroVoidBlack,
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(1.dp, if (engine.installed) NexvoroEmerald else NexvoroBorder)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(engine.displayName, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    if (engine.installed) "Detected on device (${engine.packageName})"
                                    else "Not installed (${engine.packageName})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (engine.installed) NexvoroEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (engine.installed) {
                                Button(
                                    onClick = {
                                        val intent = viewModel.getNativeEngineLaunchIntent(engine.packageName)
                                        if (intent != null) context.startActivity(intent)
                                        else viewModel.showToast("Could not open ${engine.displayName}")
                                    }
                                ) {
                                    Icon(Icons.Default.Launch, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Launch")
                                }
                            } else {
                                OutlinedButton(
                                    onClick = {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(engine.releasesUrl)))
                                    }
                                ) {
                                    Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Get Release")
                                }
                            }
                        }
                    }
                }

                OutlinedButton(
                    onClick = onNavigateToApkGuide,
                    border = BorderStroke(1.dp, NexvoroElectricBlue),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("open_apk_guide_button")
                ) {
                    Icon(Icons.Default.Download, contentDescription = null, tint = NexvoroElectricBlue)
                    Spacer(Modifier.width(8.dp))
                    Text("Save Ready-Made APK & ZArchiver Guide", color = Color.White)
                }
            }
        }

        // LAUNCH LOGS, CRASH DIAGNOSTICS & PLAY STORE DCL COMPLIANCE
        item {
            NexvoroGlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NexvoroSectionHeader(
                        title = "Launch & Crash Logs",
                        subtitle = "Pre-flight diagnostics & runtime output",
                        icon = Icons.Default.Terminal
                    )
                }

                HonestDisclosureBanner(
                    title = "Google Play System Integrity Compliance",
                    body = "Google Play strictly forbids Dynamic Code Loading (downloading & executing external OpenJDK .so/.jar files at runtime). This Play-compliant app performs genuine Microsoft ownership checks, Mojang manifest validation, Modrinth/mod inspection, live TCP server pings, and profile/control generation. Native JVM execution requires an open-source sideloaded runtime build (e.g., AArch64 OpenJDK + LWJGL) outside Google Play.",
                    accent = NexvoroAmber
                )

                Surface(
                    color = NexvoroVoidBlack,
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, NexvoroBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (launchLogs.isEmpty()) {
                            Text(
                                "[NEXVORO] Tap 'VERIFY & LAUNCH' above to run live pre-flight validation and generate launch logs.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            launchLogs.forEach { line ->
                                val tint = when {
                                    line.contains("[BLOCKED]") || line.contains("[ERROR]") -> NexvoroCrimson
                                    line.contains("[WARN]") -> NexvoroAmber
                                    line.contains("[OK]") -> NexvoroEmerald
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                                Text(line, style = MaterialTheme.typography.labelSmall, color = tint)
                            }
                        }
                    }
                }

                if (launchLogs.isNotEmpty()) {
                    OutlinedButton(
                        onClick = { exportLogLauncher.launch("nexvoro_launch_log.txt") },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Export Launch Log (.txt)")
                    }
                }
            }
        }
    }

    if (showTouchSandbox) {
        InteractiveTouchHudSandboxDialog(
            initialLayoutName = touchLayout,
            initialScalePct = buttonScalePct,
            showDebugKey = showDebugKey,
            showSprintToggle = showSprintToggle,
            showOffhandKey = showOffhandKey,
            onDismiss = { showTouchSandbox = false },
            onSaveScaleAndNotify = { newScale ->
                buttonScalePct = newScale
                showTouchSandbox = false
                viewModel.showToast("Applied HUD button layout (${newScale.roundToInt()}%) to draft profile")
            }
        )
    }
}

@Composable
private fun InteractiveTouchHudSandboxDialog(
    initialLayoutName: String,
    initialScalePct: Float,
    showDebugKey: Boolean,
    showSprintToggle: Boolean,
    showOffhandKey: Boolean,
    onDismiss: () -> Unit,
    onSaveScaleAndNotify: (Float) -> Unit
) {
    var scalePct by remember { mutableFloatStateOf(initialScalePct) }
    var lastPressedKey by remember { mutableStateOf("Drag any button to reposition or tap to test") }

    val offsets = remember {
        mutableStateMapOf(
            "WASD" to Pair(24f, 160f),
            "ATK" to Pair(240f, 150f),
            "USE" to Pair(296f, 150f),
            "JMP" to Pair(270f, 210f),
            "SPR" to Pair(210f, 210f),
            "F3" to Pair(135f, 24f),
            "F" to Pair(185f, 24f)
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize().padding(12.dp),
            color = NexvoroVoidBlack,
            shape = MaterialTheme.shapes.large,
            border = BorderStroke(1.5.dp, NexvoroElectricBlue)
        ) {
            Column(
                modifier = Modifier.fillMaxSize().padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Interactive Touch HUD Sandbox", style = MaterialTheme.typography.titleMedium)
                        Text("Layout: $initialLayoutName • $lastPressedKey", style = MaterialTheme.typography.labelSmall, color = NexvoroElectricBlue)
                    }
                    OutlinedButton(onClick = {
                        offsets["WASD"] = Pair(24f, 160f)
                        offsets["ATK"] = Pair(240f, 150f)
                        offsets["USE"] = Pair(296f, 150f)
                        offsets["JMP"] = Pair(270f, 210f)
                        offsets["SPR"] = Pair(210f, 210f)
                        offsets["F3"] = Pair(135f, 24f)
                        offsets["F"] = Pair(185f, 24f)
                        lastPressedKey = "Reset button positions"
                    }) {
                        Text("Reset")
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .background(NexvoroObsidian)
                        .border(1.dp, NexvoroBorder, MaterialTheme.shapes.medium)
                ) {
                    val scaleFactor = scalePct / 100f

                    val keysToRender = buildList {
                        add(Triple("WASD", "W/A/S/D", NexvoroElectricBlue))
                        add(Triple("ATK", "ATK", NexvoroCrimson))
                        add(Triple("USE", "USE", NexvoroElectricBlue))
                        add(Triple("JMP", "JMP", NexvoroEmerald))
                        if (showSprintToggle) add(Triple("SPR", "SPR", NexvoroAmber))
                        if (showDebugKey) add(Triple("F3", "F3", NexvoroCyberPurple))
                        if (showOffhandKey) add(Triple("F", "F", NexvoroEmerald))
                    }

                    keysToRender.forEach { (id, label, color) ->
                        val pos = offsets[id] ?: Pair(80f, 80f)
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = color.copy(alpha = 0.24f),
                            border = BorderStroke(1.5.dp, color),
                            modifier = Modifier
                                .offset { IntOffset(pos.first.roundToInt(), pos.second.roundToInt()) }
                                .pointerInput(id) {
                                    detectDragGestures { change, dragAmount ->
                                        change.consume()
                                        val cur = offsets[id] ?: Pair(0f, 0f)
                                        offsets[id] = Pair(
                                            (cur.first + dragAmount.x).coerceAtLeast(0f),
                                            (cur.second + dragAmount.y).coerceAtLeast(0f)
                                        )
                                    }
                                }
                                .clickable { lastPressedKey = "Tested input: $label" }
                                .size(width = ((if (id == "WASD") 86 else 52) * scaleFactor).dp, height = (46 * scaleFactor).dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(label, style = MaterialTheme.typography.labelMedium, color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                Text("Button Scale: ${scalePct.roundToInt()}%", style = MaterialTheme.typography.labelMedium)
                Slider(value = scalePct, onValueChange = { scalePct = it }, valueRange = 70f..140f)

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                        Text("Close")
                    }
                    Button(onClick = { onSaveScaleAndNotify(scalePct) }, modifier = Modifier.weight(1f)) {
                        Text("Apply HUD")
                    }
                }
            }
        }
    }
}

@Composable
private fun HudKeyCap(
    label: String,
    width: Int = 34,
    accent: Color = NexvoroElectricBlue
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = accent.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.65f)),
        modifier = Modifier
            .width(width.dp)
            .height(28.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White, fontWeight = FontWeight.Bold)
        }
    }
}
