package com.example.ui.screens

import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.MovieFilter
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.data.local.AspectRatioMode
import com.example.data.local.ColorGradePreset
import com.example.data.local.TransitionPreset
import com.example.data.media.SafeBitmapLoader
import com.example.data.media.formatTimecode
import com.example.ui.AppScreen
import com.example.ui.AutoEditUiState
import com.example.ui.NexvoroViewModel
import com.example.ui.components.CyberBadgePill
import com.example.ui.components.CyberGlassCard
import com.example.ui.components.CyberPrimaryButton
import com.example.ui.components.NexvoroTopBar
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.CyberAmber
import com.example.ui.theme.CyberGlassBorder
import com.example.ui.theme.CyberMagenta
import com.example.ui.theme.CyberSurface
import com.example.ui.theme.CyberSurfaceElevated
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditingStudioScreen(
    viewModel: NexvoroViewModel,
    contentPadding: PaddingValues
) {
    val activeProject by viewModel.activeProject.collectAsStateWithLifecycle()
    val clips by viewModel.activeClips.collectAsStateWithLifecycle()
    val autoEditState by viewModel.autoEditState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var selectedClipIdx by remember { mutableIntStateOf(0) }
    var selectedToolTab by remember { mutableIntStateOf(0) }
    var isPlaying by remember { mutableStateOf(false) }

    val safeClipIdx = selectedClipIdx.coerceIn(0, (clips.size - 1).coerceAtLeast(0))
    val selectedClip = clips.getOrNull(safeClipIdx)

    // Pick another clip to join onto the timeline
    val joinClipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) viewModel.appendClipToActiveProject(uri)
    }

    // Pick background audio track via zero-permission SAF
    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.attachBackgroundAudio(uri, uri.lastPathSegment?.takeLast(22) ?: "Audio Track")
        }
    }

    // Real Media3 ExoPlayer instance for live video preview
    val exoPlayer = remember(context) {
        ExoPlayer.Builder(context).build()
    }

    DisposableEffect(exoPlayer) {
        onDispose {
            exoPlayer.release()
        }
    }

    // Sync active clip + trim + speed + volume to ExoPlayer
    LaunchedEffect(
        selectedClip?.sourceUri,
        selectedClip?.trimStartMs,
        selectedClip?.trimEndMs,
        activeProject?.playbackSpeed,
        activeProject?.mainVolume
    ) {
        val clip = selectedClip ?: return@LaunchedEffect
        val proj = activeProject ?: return@LaunchedEffect
        runCatching {
            val item = MediaItem.Builder()
                .setUri(Uri.parse(clip.sourceUri))
                .setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(clip.trimStartMs.coerceAtLeast(0L))
                        .setEndPositionMs(clip.trimEndMs.coerceAtLeast(clip.trimStartMs + 250L))
                        .build()
                )
                .build()
            exoPlayer.setMediaItem(item)
            exoPlayer.playbackParameters = PlaybackParameters(proj.playbackSpeed.coerceIn(0.5f, 2.5f))
            exoPlayer.volume = proj.mainVolume.coerceIn(0f, 1f)
            exoPlayer.prepare()
            exoPlayer.playWhenReady = isPlaying
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack)
            .padding(contentPadding)
    ) {
        NexvoroTopBar(
            title = activeProject?.title ?: "AI Editing Studio",
            subtitle = activeProject?.let { "Media3 Engine • ${formatTimecode(it.totalDurationMs)} • ${clips.count { c -> !c.isBoringExcluded }} active clips" }
                ?: "Real On-Device Video Editor",
            showBack = true,
            onBack = { viewModel.navigateBack() },
            actions = {
                if (activeProject != null) {
                    IconButton(
                        onClick = { viewModel.navigateTo(AppScreen.EXPORT_CENTER) },
                        modifier = Modifier.testTag("studio_export_action")
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = "Export Center", tint = ElectricCyan)
                    }
                }
            }
        )

        if (activeProject == null) {
            Box(
                modifier = Modifier.fillMaxSize().padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                CyberGlassCard(highlighted = true) {
                    Text("No Project Loaded", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Import a local gameplay recording to unlock real ExoPlayer preview, trimming, joining clips, speed, zoom, text overlays, color grading, and MP4 export.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    Spacer(Modifier.height(16.dp))
                    CyberPrimaryButton(
                        text = "Import Gameplay Video",
                        icon = Icons.Filled.Add,
                        testTag = "studio_empty_import_button",
                        onClick = { viewModel.navigateTo(AppScreen.IMPORT_GAMEPLAY) }
                    )
                }
            }
            return
        }

        val proj = activeProject!!
        val aspectMode = runCatching { AspectRatioMode.valueOf(proj.aspectRatioMode) }
            .getOrDefault(AspectRatioMode.LANDSCAPE_16_9)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Live ExoPlayer Video Preview + Real-time Overlay Preview
            item {
                val previewRatio = when (aspectMode) {
                    AspectRatioMode.VERTICAL_9_16 -> 0.9f
                    AspectRatioMode.SQUARE_1_1 -> 1.15f
                    AspectRatioMode.LANDSCAPE_16_9 -> 16f / 9f
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(previewRatio)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color.Black)
                        .border(1.2.dp, CyberGlassBorder, RoundedCornerShape(18.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    AndroidView(
                        factory = { ctx ->
                            PlayerView(ctx).apply {
                                player = exoPlayer
                                useController = false
                            }
                        },
                        update = { pv -> pv.player = exoPlayer },
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer(
                                scaleX = proj.zoomScale.coerceIn(1f, 2f),
                                scaleY = proj.zoomScale.coerceIn(1f, 2f)
                            )
                    )

                    // Live Text Overlay preview matching export position
                    if (proj.overlayText.isNotBlank()) {
                        val align = when (proj.overlayPosition) {
                            "TOP" -> Alignment.TopCenter
                            "CENTER" -> Alignment.Center
                            else -> Alignment.BottomCenter
                        }
                        Surface(
                            modifier = Modifier
                                .align(align)
                                .padding(12.dp),
                            color = VoidBlack.copy(alpha = 0.78f),
                            shape = RoundedCornerShape(10.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, ElectricCyan)
                        ) {
                            Text(
                                text = proj.overlayText,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = TextPrimary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    // Live Caption Preview
                    if (proj.captionText.isNotBlank()) {
                        Surface(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 44.dp, start = 16.dp, end = 16.dp),
                            color = VoidBlack.copy(alpha = 0.82f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = proj.captionText,
                                style = MaterialTheme.typography.labelLarge,
                                color = Color(0xFFFFF275),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    // Applied Meme Badge + Downloaded Web Meme Sticker Preview
                    val completedAutoEdit = autoEditState as? AutoEditUiState.Completed
                    val webMemeSticker = remember(completedAutoEdit?.downloadedMemePath) {
                        SafeBitmapLoader.decodeSampledBitmap(completedAutoEdit?.downloadedMemePath, 384)?.asImageBitmap()
                    }
                    if (proj.appliedMemeLabel.isNotBlank() || webMemeSticker != null) {
                        Column(
                            modifier = Modifier.align(Alignment.TopEnd).padding(10.dp),
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (webMemeSticker != null) {
                                Image(
                                    bitmap = webMemeSticker,
                                    contentDescription = "Downloaded Web Meme Sticker",
                                    modifier = Modifier.size(54.dp),
                                    contentScale = ContentScale.Fit
                                )
                            }
                            if (proj.appliedMemeLabel.isNotBlank()) {
                                CyberBadgePill(
                                    label = proj.appliedMemeLabel,
                                    accentColor = CyberMagenta
                                )
                            }
                        }
                    }

                    // Play / Pause Transport Bar
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(8.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(VoidBlack.copy(alpha = 0.78f))
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                isPlaying = !isPlaying
                                exoPlayer.playWhenReady = isPlaying
                            },
                            modifier = Modifier.size(40.dp).testTag("studio_play_pause_button")
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = "Play or pause",
                                tint = ElectricCyan
                            )
                        }
                        Text(
                            text = "${String.format(Locale.US, "%.2fx", proj.playbackSpeed)} • ${aspectMode.displayName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextPrimary,
                            modifier = Modifier.padding(end = 10.dp)
                        )
                    }
                }
            }

            // 1B. Viral YouTube Research + Scene-Aware Web Meme & Filter Auto-Edit Bar
            item {
                CyberGlassCard(highlighted = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("NEXVORO Viral Trend Auto-Edit", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                            Text(
                                "Watches every scene, researches YouTube high-view trends live, downloads matching web memes & filters, and auto-edits your video.",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = { viewModel.runNexvoroAutoEdit("Viral YouTube High-Retention + Scene-Matched Web Memes & Filters") },
                            enabled = autoEditState !is AutoEditUiState.Running,
                            modifier = Modifier.testTag("studio_nexvoro_auto_edit_button")
                        ) {
                            Icon(Icons.Filled.AutoFixHigh, contentDescription = null, tint = NeonEmerald, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Viral Edit", color = NeonEmerald, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    when (val ae = autoEditState) {
                        is AutoEditUiState.Running -> {
                            Spacer(Modifier.height(8.dp))
                            Text(ae.stage, style = MaterialTheme.typography.labelMedium, color = NeonEmerald)
                            Spacer(Modifier.height(4.dp))
                            LinearProgressIndicator(
                                progress = { ae.progress.coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp)),
                                color = NeonEmerald,
                                trackColor = VoidBlack
                            )
                        }
                        is AutoEditUiState.Completed -> {
                            Spacer(Modifier.height(10.dp))
                            Text(ae.summary, style = MaterialTheme.typography.bodySmall, color = NeonEmerald)

                            if (ae.viralResearchInsight.isNotBlank()) {
                                Spacer(Modifier.height(8.dp))
                                Surface(
                                    color = VoidBlack.copy(alpha = 0.6f),
                                    shape = RoundedCornerShape(10.dp),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.4f))
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Filled.Public, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("YouTube & Web Viral Research", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(ae.viralResearchInsight, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                                    }
                                }
                            }

                            // Downloaded Web Meme & Filter LUT Badges
                            if (ae.downloadedFilterName.isNotBlank() || ae.downloadedMemeLabel.isNotBlank()) {
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val thumbBmp = remember(ae.downloadedMemePath) {
                                        SafeBitmapLoader.decodeSampledBitmap(ae.downloadedMemePath, 256)?.asImageBitmap()
                                    }
                                    if (thumbBmp != null) {
                                        Image(
                                            bitmap = thumbBmp,
                                            contentDescription = "Web meme asset",
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(VoidBlack)
                                                .padding(4.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        if (ae.downloadedMemeLabel.isNotBlank()) {
                                            Text("Web Meme Downloaded: ${ae.downloadedMemeLabel}", style = MaterialTheme.typography.labelMedium, color = CyberMagenta)
                                        }
                                        if (ae.downloadedFilterName.isNotBlank()) {
                                            Text("Web Filter LUT: ${ae.downloadedFilterName}", style = MaterialTheme.typography.labelSmall, color = CyberAmber)
                                        }
                                        if (ae.filterReason.isNotBlank()) {
                                            Text(ae.filterReason, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                        }
                                    }
                                }
                            }

                            // Scene-by-Scene Blueprint
                            if (ae.scenePlans.isNotEmpty()) {
                                Spacer(Modifier.height(8.dp))
                                Text("Scene-by-Scene AI Director Plan", style = MaterialTheme.typography.labelMedium, color = NeonViolet)
                                Spacer(Modifier.height(4.dp))
                                ae.scenePlans.forEach { sp ->
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 3.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(VoidBlack.copy(alpha = 0.55f))
                                            .padding(8.dp)
                                    ) {
                                        Text(
                                            "${formatTimecode(sp.startMs)}–${formatTimecode(sp.endMs)} • ${sp.sceneDetected}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = ElectricCyan
                                        )
                                        Text("Meme: ${sp.memeReaction} | Filter/FX: ${sp.filterAndEffect}", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                                        Text("Why viewers love it: ${sp.viewerRetentionReason}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                    }
                                }
                            }

                            // Live Web & YouTube Reference Links
                            if (ae.trendingSources.isNotEmpty()) {
                                Spacer(Modifier.height(8.dp))
                                Text("Live YouTube & Web Sources Analyzed", style = MaterialTheme.typography.labelSmall, color = NeonEmerald)
                                Spacer(Modifier.height(4.dp))
                                ae.trendingSources.take(4).forEach { ref ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 2.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(VoidBlack.copy(alpha = 0.5f))
                                            .clickable {
                                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(ref.url))) }
                                            }
                                            .padding(horizontal = 8.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            "${ref.title} (${ref.source})",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ElectricCyan,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                        is AutoEditUiState.Error -> {
                            Spacer(Modifier.height(6.dp))
                            Text(ae.message, style = MaterialTheme.typography.bodySmall, color = AlertCrimson)
                        }
                        AutoEditUiState.Idle -> Unit
                    }
                }
            }

            // 2. Multi-Clip Timeline Track (Join, Select, Reorder, Exclude Boring)
            item {
                CyberGlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Timeline Clips (${clips.size})", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    joinClipLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                    )
                                },
                                modifier = Modifier.testTag("studio_join_clip_button"),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Join Clip", color = ElectricCyan, style = MaterialTheme.typography.labelMedium)
                            }
                            OutlinedButton(
                                onClick = { viewModel.navigateTo(AppScreen.VIDEO_ANALYSIS) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = NeonViolet, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("AI Cut", color = NeonViolet, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        itemsIndexed(clips, key = { _, c -> c.id }) { idx, clip ->
                            val selected = idx == safeClipIdx
                            val borderColor = when {
                                clip.isBoringExcluded -> AlertCrimson
                                selected -> ElectricCyan
                                else -> CyberGlassBorder
                            }
                            Surface(
                                modifier = Modifier
                                    .width(156.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(if (selected) 1.6.dp else 1.dp, borderColor, RoundedCornerShape(12.dp))
                                    .clickable { selectedClipIdx = idx },
                                color = if (clip.isBoringExcluded) AlertCrimson.copy(alpha = 0.12f) else CyberSurfaceElevated
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(
                                        text = if (clip.isBoringExcluded) "[CUT] ${clip.label}" else clip.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (clip.isBoringExcluded) AlertCrimson else TextPrimary,
                                        maxLines = 1
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "${formatTimecode(clip.trimStartMs)} → ${formatTimecode(clip.trimEndMs)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ElectricCyan
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3. Tool Category Tabs
            item {
                val tabs = listOf("Cut & Trim", "Speed & Crop", "Text & Captions", "Color & FX", "Audio & Export")
                ScrollableTabRow(
                    selectedTabIndex = selectedToolTab,
                    containerColor = CyberSurface,
                    contentColor = ElectricCyan,
                    edgePadding = 4.dp,
                    modifier = Modifier.clip(RoundedCornerShape(14.dp))
                ) {
                    tabs.forEachIndexed { idx, label ->
                        Tab(
                            selected = selectedToolTab == idx,
                            onClick = { selectedToolTab = idx },
                            text = { Text(label, style = MaterialTheme.typography.labelLarge) }
                        )
                    }
                }
            }

            // 4. Active Tool Panel
            item {
                when (selectedToolTab) {
                    0 -> {
                        // Cut, Trim, Split, Reorder, Remove Boring
                        val clip = selectedClip
                        CyberGlassCard {
                            if (clip != null) {
                                val maxDur = clip.originalDurationMs.coerceAtLeast(1000L).toFloat()
                                Text("Trim Selected Clip: ${clip.label}", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    "In: ${formatTimecode(clip.trimStartMs)}   •   Out: ${formatTimecode(clip.trimEndMs)}   •   Kept: ${formatTimecode(clip.trimEndMs - clip.trimStartMs)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ElectricCyan
                                )
                                RangeSlider(
                                    value = clip.trimStartMs.toFloat().coerceIn(0f, maxDur)..clip.trimEndMs.toFloat().coerceIn(0f, maxDur),
                                    onValueChange = { range ->
                                        viewModel.updateClipTrim(clip, range.start.toLong(), range.endInclusive.toLong())
                                    },
                                    valueRange = 0f..maxDur,
                                    colors = SliderDefaults.colors(
                                        thumbColor = ElectricCyan,
                                        activeTrackColor = NeonViolet
                                    ),
                                    modifier = Modifier.testTag("studio_trim_slider")
                                )

                                Spacer(Modifier.height(8.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { viewModel.splitClipAtMidpoint(clip) },
                                        modifier = Modifier.testTag("studio_split_clip_button")
                                    ) {
                                        Icon(Icons.Filled.ContentCut, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Split Half", color = ElectricCyan)
                                    }
                                    OutlinedButton(
                                        onClick = { viewModel.toggleClipBoringExcluded(clip) },
                                        modifier = Modifier.testTag("studio_toggle_boring_button")
                                    ) {
                                        Icon(Icons.Filled.VisibilityOff, contentDescription = null, tint = CyberAmber, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            if (clip.isBoringExcluded) "Restore Clip" else "Cut Boring",
                                            color = CyberAmber
                                        )
                                    }
                                    OutlinedButton(onClick = { viewModel.moveClipOrder(clip, -1) }) {
                                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Move left", modifier = Modifier.size(16.dp))
                                    }
                                    OutlinedButton(onClick = { viewModel.moveClipOrder(clip, +1) }) {
                                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Move right", modifier = Modifier.size(16.dp))
                                    }
                                    if (clips.size > 1) {
                                        OutlinedButton(onClick = { viewModel.deleteClip(clip) }) {
                                            Icon(Icons.Filled.Delete, contentDescription = "Delete clip", tint = AlertCrimson, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        // Speed / Slow-Mo, Zoom, Crop / Aspect Ratio, Transitions
                        CyberGlassCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Speed, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Speed & Slow-Motion (${String.format(Locale.US, "%.2fx", proj.playbackSpeed)})", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            }
                            Spacer(Modifier.height(8.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(0.5f, 0.75f, 1.0f, 1.5f, 2.0f).forEach { spd ->
                                    FilterChip(
                                        selected = kotlin.math.abs(proj.playbackSpeed - spd) < 0.05f,
                                        onClick = { viewModel.updateActiveProject { it.copy(playbackSpeed = spd) } },
                                        label = { Text("${spd}x") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = ElectricCyan.copy(alpha = 0.2f),
                                            selectedLabelColor = ElectricCyan
                                        )
                                    )
                                }
                            }

                            Spacer(Modifier.height(12.dp))
                            Text("Zoom Effect (${String.format(Locale.US, "%.2fx", proj.zoomScale)})", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                            Slider(
                                value = proj.zoomScale,
                                onValueChange = { z -> viewModel.updateActiveProject { it.copy(zoomScale = z) } },
                                valueRange = 1.0f..1.8f,
                                colors = SliderDefaults.colors(thumbColor = NeonViolet, activeTrackColor = ElectricCyan)
                            )

                            Spacer(Modifier.height(10.dp))
                            Text("Crop & Aspect Ratio", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                            Spacer(Modifier.height(6.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                AspectRatioMode.entries.forEach { mode ->
                                    FilterChip(
                                        selected = proj.aspectRatioMode == mode.name,
                                        onClick = { viewModel.updateActiveProject { it.copy(aspectRatioMode = mode.name) } },
                                        label = { Text(mode.displayName) }
                                    )
                                }
                            }

                            Spacer(Modifier.height(10.dp))
                            Text("Clip Transition Style", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                            Spacer(Modifier.height(6.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TransitionPreset.entries.forEach { tr ->
                                    FilterChip(
                                        selected = proj.transitionPreset == tr.name,
                                        onClick = { viewModel.updateActiveProject { it.copy(transitionPreset = tr.name) } },
                                        label = { Text(tr.displayName) }
                                    )
                                }
                            }
                        }
                    }

                    2 -> {
                        // Text Overlays & Subtitles / Captions
                        CyberGlassCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.TextFields, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Burned-in Text Overlay & Captions", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            }
                            Spacer(Modifier.height(10.dp))
                            OutlinedTextField(
                                value = proj.overlayText,
                                onValueChange = { txt -> viewModel.updateActiveProject { it.copy(overlayText = txt) } },
                                label = { Text("Headline Text Overlay (e.g., 1v4 CLUTCH!)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("studio_overlay_text_input")
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("TOP", "CENTER", "BOTTOM").forEach { pos ->
                                    FilterChip(
                                        selected = proj.overlayPosition == pos,
                                        onClick = { viewModel.updateActiveProject { it.copy(overlayPosition = pos) } },
                                        label = { Text(pos) }
                                    )
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            OutlinedTextField(
                                value = proj.captionText,
                                onValueChange = { txt -> viewModel.updateActiveProject { it.copy(captionText = txt) } },
                                label = { Text("Subtitle / Hinglish Caption Bar") },
                                leadingIcon = { Icon(Icons.Filled.Subtitles, contentDescription = null, tint = CyberAmber) },
                                modifier = Modifier.fillMaxWidth().testTag("studio_caption_text_input")
                            )
                        }
                    }

                    3 -> {
                        // Color Grading & Cinematic Effects
                        CyberGlassCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.MovieFilter, contentDescription = null, tint = NeonViolet, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Cinematic & Cyberpunk Color Grading", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            }
                            Spacer(Modifier.height(8.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ColorGradePreset.entries.forEach { preset ->
                                    FilterChip(
                                        selected = proj.colorPreset == preset.name,
                                        onClick = { viewModel.updateActiveProject { it.copy(colorPreset = preset.name) } },
                                        label = { Text(preset.displayName) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = NeonViolet.copy(alpha = 0.25f),
                                            selectedLabelColor = ElectricCyan
                                        )
                                    )
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            Text("Fine Contrast (${(proj.customContrast * 100).toInt()}%)", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                            Slider(
                                value = proj.customContrast,
                                onValueChange = { c -> viewModel.updateActiveProject { it.copy(customContrast = c) } },
                                valueRange = -0.4f..0.4f
                            )
                            Text("Fine Saturation (${proj.customSaturation.toInt()})", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                            Slider(
                                value = proj.customSaturation,
                                onValueChange = { s -> viewModel.updateActiveProject { it.copy(customSaturation = s) } },
                                valueRange = -40f..40f
                            )
                        }
                    }

                    else -> {
                        // Audio Mixing, Background Music/SFX, & Export MP4
                        CyberGlassCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, tint = NeonEmerald, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Audio Mixer & Background Music", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            }
                            Spacer(Modifier.height(8.dp))
                            Text("Gameplay Audio Volume (${(proj.mainVolume * 100).toInt()}%)", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                            Slider(
                                value = proj.mainVolume,
                                onValueChange = { v -> viewModel.updateActiveProject { it.copy(mainVolume = v) } },
                                valueRange = 0f..1.5f
                            )
                            Spacer(Modifier.height(8.dp))
                            if (proj.bgMusicUri.isNotBlank()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Track: ${proj.bgMusicLabel}", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
                                    OutlinedButton(onClick = { viewModel.removeBackgroundAudio() }) {
                                        Text("Remove", color = AlertCrimson)
                                    }
                                }
                                Text("Music / SFX Level (${(proj.bgMusicVolume * 100).toInt()}%)", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                                Slider(
                                    value = proj.bgMusicVolume,
                                    onValueChange = { v -> viewModel.updateActiveProject { it.copy(bgMusicVolume = v) } },
                                    valueRange = 0.05f..1.2f
                                )
                            } else {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = { audioPickerLauncher.launch(arrayOf("audio/*")) },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Filled.AudioFile, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Add Music", color = ElectricCyan)
                                    }
                                    OutlinedButton(
                                        onClick = { viewModel.navigateTo(AppScreen.MEME_LIBRARY) },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Filled.FastForward, contentDescription = null, tint = CyberAmber, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Original SFX", color = CyberAmber)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 5. Primary Export -> Review & Schedule CTA
            item {
                CyberPrimaryButton(
                    text = "Export MP4 → Review & Schedule YouTube Post",
                    icon = Icons.Filled.Download,
                    testTag = "studio_export_mp4_button",
                    onClick = {
                        viewModel.navigateTo(AppScreen.EXPORT_CENTER)
                        viewModel.exportActiveProject()
                    }
                )
            }
        }
    }
}
