package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.GameCategory
import com.example.data.local.UserSettings
import com.example.data.media.formatFileSize
import com.example.data.media.formatTimecode
import com.example.ui.AppScreen
import com.example.ui.NexvoroViewModel
import com.example.ui.components.CyberBadgePill
import com.example.ui.components.CyberGlassCard
import com.example.ui.components.CyberMetricTile
import com.example.ui.components.CyberPrimaryButton
import com.example.ui.components.NexvoroTopBar
import com.example.ui.components.QuickToolTile
import com.example.ui.components.SectionHeader
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.CyberAmber
import com.example.ui.theme.CyberMagenta
import com.example.ui.theme.CyberSurfaceElevated
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.NexvoroCardBorderBrush
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack
import java.util.Locale

@Composable
fun HomeDashboardScreen(
    viewModel: NexvoroViewModel,
    contentPadding: PaddingValues
) {
    val deviceHealth by viewModel.deviceHealth.collectAsStateWithLifecycle()
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val settings by viewModel.userSettings.collectAsStateWithLifecycle()
    val exports by viewModel.exports.collectAsStateWithLifecycle()
    val signedInAccount by viewModel.signedInGoogleAccount.collectAsStateWithLifecycle()
    val isFounder = signedInAccount?.isFounderAdmin == true

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack)
            .padding(contentPadding)
    ) {
        NexvoroTopBar(
            title = stringResource(R.string.brand_wordmark),
            subtitle = if (isFounder) "FOUNDER ADMIN • ${signedInAccount?.email}" else "NEXVORO AI • LIVE VOICE, CHAT & STUDIO",
            actions = {
                if (isFounder) {
                    IconButton(
                        onClick = { viewModel.navigateTo(AppScreen.ADMIN_PANEL) },
                        modifier = Modifier.testTag("home_admin_button")
                    ) {
                        Icon(Icons.Filled.AdminPanelSettings, contentDescription = "Founder Admin Panel", tint = NeonEmerald)
                    }
                }
                IconButton(
                    onClick = { viewModel.navigateTo(AppScreen.SUBSCRIPTION) },
                    modifier = Modifier.testTag("home_pro_button")
                ) {
                    Icon(Icons.Filled.WorkspacePremium, contentDescription = "Plans", tint = CyberAmber)
                }
                IconButton(
                    onClick = { viewModel.navigateTo(AppScreen.SETTINGS) },
                    modifier = Modifier.testTag("home_settings_button")
                ) {
                    Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.cd_settings), tint = ElectricCyan)
                }
                IconButton(
                    onClick = { viewModel.navigateTo(AppScreen.HELP_SUPPORT) },
                    modifier = Modifier.testTag("home_help_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.HelpOutline, contentDescription = stringResource(R.string.cd_help), tint = TextSecondary)
                }
            }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Hero Studio Banner
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .border(1.4.dp, NexvoroCardBorderBrush, RoundedCornerShape(22.dp))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_studio_hero_1796558621981),
                        contentDescription = stringResource(R.string.cd_hero_banner),
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(VoidBlack.copy(alpha = 0.2f), VoidBlack.copy(alpha = 0.90f))
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CyberBadgePill(label = "NEXVORO AI • PS PARTHIB", accentColor = ElectricCyan)
                            CyberBadgePill(label = "ALL LANGUAGES", accentColor = NeonViolet)
                        }
                        Column {
                            Text(
                                text = "Call NEXVORO. Live Voice, Auto-Edit & YouTube.",
                                style = MaterialTheme.typography.headlineMedium,
                                color = TextPrimary
                            )
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CyberPrimaryButton(
                                    text = "NEXVORO Live",
                                    icon = Icons.Filled.GraphicEq,
                                    testTag = "home_open_nexvoro_button",
                                    modifier = Modifier.weight(1f),
                                    onClick = { viewModel.navigateTo(AppScreen.VOICE_STUDIO) }
                                )
                                OutlinedButton(
                                    onClick = { viewModel.navigateTo(AppScreen.IMPORT_GAMEPLAY) },
                                    modifier = Modifier.weight(1f).height(52.dp).testTag("home_import_gameplay_button"),
                                    shape = RoundedCornerShape(16.dp)
                                ) {
                                    Icon(Icons.Filled.AddCircle, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Import Video", color = ElectricCyan, style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                }
            }

            // Device Readiness Card (Honest Mobile Hardware Check)
            item {
                CyberGlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Memory, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("On-Device Engine Readiness", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        }
                        CyberBadgePill(
                            label = deviceHealth.tierLabel,
                            accentColor = if (deviceHealth.warnings.isEmpty()) NeonEmerald else CyberAmber
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CyberMetricTile(
                            label = "Free Storage",
                            value = String.format(Locale.US, "%.1f GB", deviceHealth.freeStorageGb),
                            accent = ElectricCyan,
                            modifier = Modifier.weight(1f)
                        )
                        CyberMetricTile(
                            label = "Avail RAM",
                            value = String.format(Locale.US, "%.1f GB", deviceHealth.availableRamGb),
                            accent = NeonViolet,
                            modifier = Modifier.weight(1f)
                        )
                        CyberMetricTile(
                            label = "CPU Cores",
                            value = "${deviceHealth.cpuCores}x",
                            accent = NeonEmerald,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (deviceHealth.warnings.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        deviceHealth.warnings.forEach { warn ->
                            Row(verticalAlignment = Alignment.Top) {
                                Icon(Icons.Filled.Warning, contentDescription = null, tint = CyberAmber, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(warn, style = MaterialTheme.typography.bodyMedium, color = CyberAmber)
                            }
                        }
                    }
                }
            }

            // Free Tier Usage Limits (Honest & Transparent)
            item {
                CyberGlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (isFounder) "Founder Admin • Free Unlimited" else "Daily Free Tier Quota",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (isFounder) NeonEmerald else TextPrimary
                        )
                        Text(
                            text = "View Plans →",
                            style = MaterialTheme.typography.labelLarge,
                            color = ElectricCyan,
                            modifier = Modifier.clickable { viewModel.navigateTo(AppScreen.SUBSCRIPTION) }
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    if (isFounder) {
                        Text(
                            "Verified Founder Gmail (${signedInAccount?.email}) active — Unlimited AI Video Auto-Edit, Pro Coding, AI Image & Video, and exclusive Admin Panel unlocked.",
                            style = MaterialTheme.typography.bodySmall,
                            color = NeonEmerald
                        )
                    } else {
                        Text(
                            "AI Frame Analyses: ${settings.aiAnalysesUsedToday} / ${UserSettings.FREE_DAILY_AI_LIMIT} today",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                        Spacer(Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = { (settings.aiAnalysesUsedToday.toFloat() / UserSettings.FREE_DAILY_AI_LIMIT).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp)),
                            color = ElectricCyan,
                            trackColor = CyberSurfaceElevated
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Vertical 9:16 Shorts Exports: ${settings.shortsExportedToday} / ${UserSettings.FREE_DAILY_SHORTS_LIMIT} today",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                        Spacer(Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = { (settings.shortsExportedToday.toFloat() / UserSettings.FREE_DAILY_SHORTS_LIMIT).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp)),
                            color = NeonViolet,
                            trackColor = CyberSurfaceElevated
                        )
                    }
                }
            }

            // Creator Tools Grid (Direct Access to NEXVORO & All Studios)
            item {
                SectionHeader(title = "NEXVORO & Creator Studios", subtitle = "On-device Media3 + Gemini AI tools")
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        QuickToolTile(
                            title = "NEXVORO Live",
                            subtitle = "Voice + Chat & screen fix",
                            icon = Icons.Filled.GraphicEq,
                            accent = NeonEmerald,
                            onClick = { viewModel.navigateTo(AppScreen.VOICE_STUDIO) },
                            modifier = Modifier.weight(1f),
                            testTag = "tile_voice_studio"
                        )
                        QuickToolTile(
                            title = "NEXVORO Chat",
                            subtitle = "Code, AI Image/Video & Web",
                            icon = Icons.Filled.Psychology,
                            accent = ElectricCyan,
                            onClick = { viewModel.navigateTo(AppScreen.NEXVORO_HUB) },
                            modifier = Modifier.weight(1f),
                            testTag = "tile_nexvoro_hub"
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (isFounder) {
                            QuickToolTile(
                                title = "Founder Admin",
                                subtitle = "Verified Owner Panel",
                                icon = Icons.Filled.AdminPanelSettings,
                                accent = NeonViolet,
                                onClick = { viewModel.navigateTo(AppScreen.ADMIN_PANEL) },
                                modifier = Modifier.weight(1f),
                                testTag = "tile_admin_panel"
                            )
                        } else {
                            QuickToolTile(
                                title = "Creator Plans",
                                subtitle = "Pro & 18+ Age Gate",
                                icon = Icons.Filled.WorkspacePremium,
                                accent = CyberAmber,
                                onClick = { viewModel.navigateTo(AppScreen.SUBSCRIPTION) },
                                modifier = Modifier.weight(1f),
                                testTag = "tile_plans_panel"
                            )
                        }
                        QuickToolTile(
                            title = "Flop Doctor",
                            subtitle = "Fix low views & research",
                            icon = Icons.Filled.Bolt,
                            accent = CyberAmber,
                            onClick = { viewModel.navigateTo(AppScreen.FLOP_DOCTOR) },
                            modifier = Modifier.weight(1f),
                            testTag = "tile_flop_doctor"
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        QuickToolTile(
                            title = "Scripts & Docs",
                            subtitle = "Scripts & NEXVORO docs",
                            icon = Icons.Filled.Description,
                            accent = NeonViolet,
                            onClick = { viewModel.navigateTo(AppScreen.SCRIPT_DOCS) },
                            modifier = Modifier.weight(1f),
                            testTag = "tile_script_docs"
                        )
                        QuickToolTile(
                            title = "Live Co-Pilot",
                            subtitle = "Live chat AI & replies",
                            icon = Icons.Filled.LiveTv,
                            accent = CyberMagenta,
                            onClick = { viewModel.navigateTo(AppScreen.LIVE_COPILOT) },
                            modifier = Modifier.weight(1f),
                            testTag = "tile_live_copilot"
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        QuickToolTile(
                            title = "AI Video Analysis",
                            subtitle = "Frame + audio highlights",
                            icon = Icons.Filled.AutoAwesome,
                            accent = ElectricCyan,
                            onClick = { viewModel.navigateTo(AppScreen.VIDEO_ANALYSIS) },
                            modifier = Modifier.weight(1f),
                            testTag = "tile_video_analysis"
                        )
                        QuickToolTile(
                            title = "Shorts / Reels Lab",
                            subtitle = "9:16 vertical MP4",
                            icon = Icons.Filled.PhoneAndroid,
                            accent = CyberMagenta,
                            onClick = { viewModel.navigateTo(AppScreen.SHORTS_GENERATOR) },
                            modifier = Modifier.weight(1f),
                            testTag = "tile_shorts_generator"
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        QuickToolTile(
                            title = "Thumbnail Studio",
                            subtitle = "1280×720 NexVORO OP",
                            icon = Icons.Filled.Image,
                            accent = NeonViolet,
                            onClick = { viewModel.navigateTo(AppScreen.THUMBNAIL_STUDIO) },
                            modifier = Modifier.weight(1f),
                            testTag = "tile_thumbnail_studio"
                        )
                        QuickToolTile(
                            title = "Meme & SFX Lab",
                            subtitle = "Original creator SFX",
                            icon = Icons.Filled.MusicNote,
                            accent = CyberAmber,
                            onClick = { viewModel.navigateTo(AppScreen.MEME_LIBRARY) },
                            modifier = Modifier.weight(1f),
                            testTag = "tile_meme_library"
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        QuickToolTile(
                            title = "SEO & Commentary",
                            subtitle = "Titles, tags & scripts",
                            icon = Icons.Filled.RecordVoiceOver,
                            accent = NeonEmerald,
                            onClick = { viewModel.navigateTo(AppScreen.SEO_ASSISTANT) },
                            modifier = Modifier.weight(1f),
                            testTag = "tile_seo_assistant"
                        )
                        QuickToolTile(
                            title = "Review & Schedule",
                            subtitle = "${exports.size} MP4s • Post Timer",
                            icon = Icons.Filled.DownloadDone,
                            accent = ElectricBlue,
                            onClick = { viewModel.navigateTo(AppScreen.EXPORT_CENTER) },
                            modifier = Modifier.weight(1f),
                            testTag = "tile_export_center"
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        QuickToolTile(
                            title = "Channel Manager",
                            subtitle = "Official YouTube API",
                            icon = Icons.Filled.Tag,
                            accent = AlertCrimson,
                            onClick = { viewModel.navigateTo(AppScreen.CHANNEL_DASHBOARD) },
                            modifier = Modifier.weight(1f),
                            testTag = "tile_channel_dashboard"
                        )
                        QuickToolTile(
                            title = "YT Analytics",
                            subtitle = "Real metrics & coaching",
                            icon = Icons.Filled.Analytics,
                            accent = ElectricCyan,
                            onClick = { viewModel.navigateTo(AppScreen.ANALYTICS) },
                            modifier = Modifier.weight(1f),
                            testTag = "tile_analytics"
                        )
                    }
                }
            }

            // Recent Projects
            item {
                SectionHeader(
                    title = "Recent Projects",
                    subtitle = "${projects.size} saved locally on device",
                    actionLabel = "All Projects",
                    onAction = { viewModel.navigateTo(AppScreen.PROJECTS) }
                )
            }

            if (projects.isEmpty()) {
                item {
                    CyberGlassCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.MovieCreation, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(36.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("No video projects yet", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text(
                                    "Tap \"Import Video\" to load any raw YouTube recording (Gaming, Vlogs, Tech, Comedy, Shorts, or Live Highlights) and let NEXVORO auto-edit it.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                }
            } else {
                items(projects.take(3), key = { it.id }) { proj ->
                    CyberGlassCard(onClick = { viewModel.openProject(proj.id) }) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(proj.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "${proj.gameCategory} • ${formatTimecode(proj.totalDurationMs)} • ${proj.width}×${proj.height}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ElectricCyan
                                )
                            }
                            CyberBadgePill(label = "Edit", accentColor = NeonViolet)
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ImportGameplayScreen(
    viewModel: NexvoroViewModel,
    contentPadding: PaddingValues
) {
    val inspected by viewModel.inspectedImport.collectAsStateWithLifecycle()
    val importError by viewModel.importError.collectAsStateWithLifecycle()
    val deviceHealth by viewModel.deviceHealth.collectAsStateWithLifecycle()

    var projectTitle by remember { mutableStateOf("") }
    var selectedGame by remember { mutableStateOf(GameCategory.GAMING_BGMI) }

    // Zero-permission Android Photo Picker (Play Policy compliant)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.inspectPickedVideo(uri)
        }
    }

    // Zero-permission SAF OpenDocument fallback for long recordings in Downloads / ScreenRecorder folders
    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.inspectPickedVideo(uri)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack)
            .padding(contentPadding)
    ) {
        NexvoroTopBar(
            title = "Import Raw Video",
            subtitle = "Zero-Permission Picker • Hardware Check • AI Auto-Edit",
            showBack = true,
            onBack = { viewModel.navigateBack() }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                CyberGlassCard(highlighted = true) {
                    Text("Select Unedited Local Video", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Import any raw YouTube video (Gaming, Vlogs, Tech, Roast, Shorts, or Live recordings up to 1 hour when RAM & storage allow). Let NEXVORO auto-edit or edit manually.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    Spacer(Modifier.height(14.dp))
                    CyberPrimaryButton(
                        text = "Pick Video (Android Photo Picker)",
                        icon = Icons.Filled.VideoLibrary,
                        testTag = "import_photo_picker_button",
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                            )
                        }
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { documentPickerLauncher.launch(arrayOf("video/*")) },
                        modifier = Modifier.fillMaxWidth().testTag("import_saf_picker_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Filled.FolderOpen, contentDescription = null, tint = ElectricCyan)
                        Spacer(Modifier.width(8.dp))
                        Text("Browse Long Videos (File Picker / SAF)", color = ElectricCyan)
                    }
                }
            }

            if (importError != null) {
                item {
                    CyberGlassCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Warning, contentDescription = null, tint = AlertCrimson)
                            Spacer(Modifier.width(8.dp))
                            Text(importError.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = AlertCrimson)
                        }
                    }
                }
            }

            if (inspected != null) {
                val info = inspected!!
                item {
                    CyberGlassCard(highlighted = true) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.VideoFile, contentDescription = null, tint = NeonEmerald)
                            Spacer(Modifier.width(8.dp))
                            Text("Video Hardware Compatibility Report", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        }
                        Spacer(Modifier.height(12.dp))
                        info.previewThumbnail?.let { bmp ->
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Imported gameplay preview frame",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(168.dp)
                                    .clip(RoundedCornerShape(14.dp)),
                                contentScale = ContentScale.Crop
                            )
                            Spacer(Modifier.height(12.dp))
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CyberMetricTile("Duration", formatTimecode(info.durationMs), ElectricCyan, Modifier.weight(1f))
                            CyberMetricTile("Resolution", "${info.width}×${info.height}", NeonViolet, Modifier.weight(1f))
                            CyberMetricTile("Size", formatFileSize(info.fileSizeBytes), NeonEmerald, Modifier.weight(1f))
                        }

                        Spacer(Modifier.height(12.dp))
                        info.compatibilityNotes.forEach { note ->
                            Row(modifier = Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.Top) {
                                Icon(
                                    imageVector = if (info.canProcessSafely) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                                    contentDescription = null,
                                    tint = if (info.canProcessSafely) NeonEmerald else CyberAmber,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(note, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                            }
                        }

                        Spacer(Modifier.height(14.dp))
                        OutlinedTextField(
                            value = projectTitle.ifBlank { info.displayName.substringBeforeLast('.') },
                            onValueChange = { projectTitle = it },
                            label = { Text("Project Title") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("import_project_title_input")
                        )

                        Spacer(Modifier.height(12.dp))
                        Text("Select Video Category / Niche", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                        Spacer(Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            GameCategory.entries.forEach { cat ->
                                FilterChip(
                                    selected = selectedGame == cat,
                                    onClick = { selectedGame = cat },
                                    label = { Text(cat.displayName) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ElectricCyan.copy(alpha = 0.2f),
                                        selectedLabelColor = ElectricCyan
                                    )
                                )
                            }
                        }

                        Spacer(Modifier.height(16.dp))
                        CyberPrimaryButton(
                            text = "Import & Run NEXVORO Auto-Edit",
                            icon = Icons.Filled.AutoFixHigh,
                            enabled = info.canProcessSafely,
                            testTag = "import_nexvoro_auto_edit_button",
                            onClick = {
                                viewModel.createProjectFromImport(
                                    title = projectTitle.ifBlank { info.displayName.substringBeforeLast('.') },
                                    gameCategory = selectedGame,
                                    autoRunNexvoroEdit = true
                                )
                            }
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = {
                                viewModel.createProjectFromImport(
                                    title = projectTitle.ifBlank { info.displayName.substringBeforeLast('.') },
                                    gameCategory = selectedGame,
                                    autoRunNexvoroEdit = false
                                )
                            },
                            enabled = info.canProcessSafely,
                            modifier = Modifier.fillMaxWidth().testTag("import_create_project_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Filled.MovieCreation, contentDescription = null, tint = ElectricCyan)
                            Spacer(Modifier.width(8.dp))
                            Text("Create Project & Open Manual Studio", color = ElectricCyan)
                        }
                    }
                }
            }

            item {
                CyberGlassCard {
                    Text("Long-Video Device Advisory", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Your phone currently reports ${String.format(Locale.US, "%.1f GB", deviceHealth.freeStorageGb)} free storage and " +
                            "${String.format(Locale.US, "%.1f GB", deviceHealth.availableRamGb)} free RAM (${deviceHealth.tierLabel}). " +
                            "NEXVORO never claims every phone can export 1-hour 4K videos — for 30–60 min clips on mid-range phones, export at 720p or split into highlight chapters.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }
        }
    }
}
