package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.data.media.formatFileSize
import com.example.data.media.formatTimecode
import com.example.ui.AppScreen
import com.example.ui.ExportUiState
import com.example.ui.NexvoroViewModel
import com.example.ui.YouTubeUploadUiState
import com.example.ui.components.CyberBadgePill
import com.example.ui.components.CyberGlassCard
import com.example.ui.components.CyberPrimaryButton
import com.example.ui.components.NexvoroTopBar
import com.example.ui.components.SectionHeader
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.CyberAmber
import com.example.ui.theme.CyberGlassBorder
import com.example.ui.theme.CyberSurfaceElevated
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ProjectsScreen(
    viewModel: NexvoroViewModel,
    contentPadding: PaddingValues
) {
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }

    val filtered = remember(projects, query) {
        if (query.isBlank()) projects
        else projects.filter {
            it.title.contains(query, ignoreCase = true) ||
                it.gameCategory.contains(query, ignoreCase = true)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack)
            .padding(contentPadding)
    ) {
        NexvoroTopBar(
            title = "Projects",
            subtitle = "${projects.size} saved on-device video projects",
            actions = {
                IconButton(
                    onClick = { viewModel.navigateTo(AppScreen.EXPORT_CENTER) },
                    modifier = Modifier.testTag("projects_open_exports_button")
                ) {
                    Icon(Icons.Filled.Download, contentDescription = "Export & Schedule Hub", tint = ElectricCyan)
                }
            }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Search projects by title or niche") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = ElectricCyan) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("projects_search_input")
                )
            }

            item {
                CyberPrimaryButton(
                    text = "Import New Raw Video",
                    icon = Icons.Filled.Add,
                    testTag = "projects_new_button",
                    onClick = { viewModel.navigateTo(AppScreen.IMPORT_GAMEPLAY) }
                )
            }

            if (filtered.isEmpty()) {
                item {
                    CyberGlassCard {
                        Text("No matching projects found", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Import any raw unedited video to let NEXVORO auto-edit, preview, and publish or schedule it to YouTube.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
            } else {
                items(filtered, key = { it.id }) { proj ->
                    CyberGlassCard(highlighted = true) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(proj.title, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "${proj.gameCategory} • ${formatTimecode(proj.totalDurationMs)} • ${proj.width}×${proj.height}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ElectricCyan
                                )
                            }
                            CyberBadgePill(label = proj.colorPreset.take(10), accentColor = NeonViolet)
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { viewModel.openProject(proj.id, AppScreen.EDITING_STUDIO) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.MovieCreation, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Edit", color = ElectricCyan)
                            }
                            OutlinedButton(
                                onClick = { viewModel.openProject(proj.id, AppScreen.VIDEO_ANALYSIS) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = NeonViolet, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("AI Scan", color = NeonViolet)
                            }
                            IconButton(onClick = { viewModel.duplicateProject(proj) }) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = "Duplicate project", tint = TextSecondary)
                            }
                            IconButton(onClick = { viewModel.deleteProject(proj.id) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete project", tint = AlertCrimson)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExportCenterScreen(
    viewModel: NexvoroViewModel,
    contentPadding: PaddingValues
) {
    val activeProject by viewModel.activeProject.collectAsStateWithLifecycle()
    val exportState by viewModel.exportState.collectAsStateWithLifecycle()
    val exports by viewModel.exports.collectAsStateWithLifecycle()
    val scheduledPublishes by viewModel.scheduledPublishes.collectAsStateWithLifecycle()
    val youtubeUploadState by viewModel.youtubeUploadState.collectAsStateWithLifecycle()
    val youtubeState by viewModel.youtubeState.collectAsStateWithLifecycle()
    val preferredScheduleHours by viewModel.preferredScheduleHours.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var selectedQualityHeight by remember { mutableIntStateOf(720) }
    var reviewVideoPath by remember { mutableStateOf<String?>(null) }
    var publishTitle by remember { mutableStateOf("") }
    var publishDescription by remember { mutableStateOf("Edited & managed with NEXVORO AI by PS PARTHIB") }
    var selectedDelayHours by remember(preferredScheduleHours) { mutableIntStateOf(preferredScheduleHours) }
    var customHoursText by remember { mutableStateOf("") }

    // Automatically open Review & Approval Preview as soon as an MP4 export completes
    LaunchedEffect(exportState) {
        val st = exportState
        if (st is ExportUiState.Success) {
            reviewVideoPath = st.outputPath
            if (publishTitle.isBlank()) {
                publishTitle = activeProject?.title ?: "NEXVORO AI Video"
            }
        }
    }

    // Inline ExoPlayer for watching & approving the edited MP4 before posting/scheduling
    val previewPlayer = remember(context) { ExoPlayer.Builder(context).build() }
    DisposableEffect(previewPlayer) {
        onDispose { previewPlayer.release() }
    }
    LaunchedEffect(reviewVideoPath) {
        val path = reviewVideoPath
        if (!path.isNullOrBlank() && File(path).exists()) {
            runCatching {
                previewPlayer.setMediaItem(MediaItem.fromUri(Uri.fromFile(File(path))))
                previewPlayer.prepare()
                previewPlayer.playWhenReady = false
            }
        }
    }

    val dateFormatter = remember { SimpleDateFormat("MMM dd, hh:mm a", Locale.US) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack)
            .padding(contentPadding)
    ) {
        NexvoroTopBar(
            title = "Export, Review & Schedule",
            subtitle = "Render MP4 • Watch & Approve • Post Now or Schedule Timer",
            showBack = true,
            onBack = { viewModel.navigateBack() }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Export MP4 Card
            item {
                CyberGlassCard(highlighted = true) {
                    Text(
                        text = activeProject?.let { "Render Edited MP4: ${it.title}" } ?: "Select a Project to Render",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                    Spacer(Modifier.height(8.dp))
                    Text("Export Resolution", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(720 to "720p Fast (Long Videos)", 1080 to "1080p Full HD").forEach { (h, label) ->
                            FilterChip(
                                selected = selectedQualityHeight == h,
                                onClick = { selectedQualityHeight = h },
                                label = { Text(label) }
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    if (exportState is ExportUiState.Exporting) {
                        val ex = exportState as ExportUiState.Exporting
                        Text(ex.stage, style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { (ex.progressPercent / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                            color = ElectricCyan,
                            trackColor = CyberSurfaceElevated
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = { viewModel.cancelActiveExport() },
                            modifier = Modifier.fillMaxWidth().testTag("export_cancel_button")
                        ) {
                            Icon(Icons.Filled.Cancel, contentDescription = null, tint = AlertCrimson)
                            Spacer(Modifier.width(6.dp))
                            Text("Cancel Export", color = AlertCrimson)
                        }
                    } else {
                        CyberPrimaryButton(
                            text = "Export Edited MP4 for Review",
                            icon = Icons.Filled.Download,
                            enabled = activeProject != null,
                            testTag = "export_start_mp4_button",
                            onClick = { viewModel.exportActiveProject(qualityHeight = selectedQualityHeight) }
                        )
                    }
                    if (exportState is ExportUiState.Error) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            (exportState as ExportUiState.Error).message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = AlertCrimson
                        )
                    }
                }
            }

            // 2. Review Preview + Approve & Post / Schedule Timer (1h, 3h, 6h, 24h, Custom)
            val activeReviewPath = reviewVideoPath ?: exports.firstOrNull()?.outputPath
            if (!activeReviewPath.isNullOrBlank() && File(activeReviewPath).exists()) {
                item {
                    CyberGlassCard(highlighted = true) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Review & Approve Before Posting", style = MaterialTheme.typography.titleMedium, color = NeonEmerald)
                            CyberBadgePill(
                                label = if (youtubeState.channel != null) "YT CONNECTED" else "LOCAL / SHARE",
                                accentColor = if (youtubeState.channel != null) NeonEmerald else CyberAmber
                            )
                        }
                        Spacer(Modifier.height(8.dp))

                        // Inline Video Review Player
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.Black)
                                .border(1.dp, CyberGlassBorder, RoundedCornerShape(14.dp))
                        ) {
                            AndroidView(
                                factory = { ctx ->
                                    PlayerView(ctx).apply {
                                        player = previewPlayer
                                        useController = true
                                    }
                                },
                                update = { pv -> pv.player = previewPlayer },
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(
                            value = publishTitle.ifBlank { activeProject?.title ?: "NEXVORO AI Video" },
                            onValueChange = { publishTitle = it },
                            label = { Text("YouTube Video Title") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("publish_title_input")
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = publishDescription,
                            onValueChange = { publishDescription = it },
                            label = { Text("YouTube Description") },
                            maxLines = 3,
                            modifier = Modifier.fillMaxWidth().testTag("publish_desc_input")
                        )

                        Spacer(Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Schedule, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Auto-Publish Timer", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                        }
                        Spacer(Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                0 to "Post Now",
                                1 to "After 1 Hour",
                                3 to "After 3 Hours",
                                6 to "After 6 Hours",
                                24 to "After 24 Hours"
                            ).forEach { (hrs, label) ->
                                FilterChip(
                                    selected = selectedDelayHours == hrs && customHoursText.isBlank(),
                                    onClick = {
                                        selectedDelayHours = hrs
                                        customHoursText = ""
                                        viewModel.setPreferredScheduleHours(hrs)
                                    },
                                    label = { Text(label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ElectricCyan.copy(alpha = 0.22f),
                                        selectedLabelColor = ElectricCyan
                                    )
                                )
                            }
                        }

                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = customHoursText,
                            onValueChange = { txt ->
                                val digits = txt.filter { it.isDigit() }.take(3)
                                customHoursText = digits
                                digits.toIntOrNull()?.let { selectedDelayHours = it }
                            },
                            label = { Text("Or Custom Delay Hours (e.g. 12 or 48)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("publish_custom_hours_input")
                        )

                        Spacer(Modifier.height(12.dp))
                        when (val up = youtubeUploadState) {
                            is YouTubeUploadUiState.Uploading -> {
                                Text(up.stage, style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
                                Spacer(Modifier.height(6.dp))
                                LinearProgressIndicator(
                                    progress = { (up.progressPercent / 100f).coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                                    color = NeonEmerald,
                                    trackColor = CyberSurfaceElevated
                                )
                            }
                            is YouTubeUploadUiState.Success -> {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = NeonEmerald)
                                    Spacer(Modifier.width(6.dp))
                                    Text(up.message, style = MaterialTheme.typography.bodyMedium, color = NeonEmerald)
                                }
                            }
                            is YouTubeUploadUiState.Error -> {
                                Row(verticalAlignment = Alignment.Top) {
                                    Icon(Icons.Filled.Warning, contentDescription = null, tint = AlertCrimson)
                                    Spacer(Modifier.width(6.dp))
                                    Text(up.message, style = MaterialTheme.typography.bodyMedium, color = AlertCrimson)
                                }
                            }
                            YouTubeUploadUiState.Idle -> Unit
                        }

                        Spacer(Modifier.height(12.dp))
                        val finalHours = customHoursText.toIntOrNull() ?: selectedDelayHours
                        CyberPrimaryButton(
                            text = if (finalHours > 0) {
                                "Approve & Schedule (+${finalHours}h Timer)"
                            } else {
                                "Approve & Publish to YouTube Now"
                            },
                            icon = if (finalHours > 0) Icons.Filled.Schedule else Icons.Filled.CloudUpload,
                            isLoading = youtubeUploadState is YouTubeUploadUiState.Uploading,
                            testTag = "approve_and_schedule_button",
                            onClick = {
                                viewModel.publishOrScheduleVideoToYouTube(
                                    videoFilePath = activeReviewPath,
                                    title = publishTitle.ifBlank { activeProject?.title ?: "NEXVORO AI Video" },
                                    description = publishDescription,
                                    delayHours = finalHours
                                )
                            }
                        )

                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    viewModel.buildShareFileIntent(activeReviewPath, "video/mp4")?.let { intent ->
                                        context.startActivity(Intent.createChooser(intent, "Upload / Share Video"))
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.Share, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Share to YouTube App", color = ElectricCyan, style = MaterialTheme.typography.labelMedium)
                            }
                            if (youtubeState.channel == null) {
                                OutlinedButton(
                                    onClick = { viewModel.navigateTo(AppScreen.YOUTUBE_CONNECT) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Connect YT OAuth", color = CyberAmber, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }

            // 3. Scheduled Publish Queue
            if (scheduledPublishes.isNotEmpty()) {
                item {
                    SectionHeader(
                        title = "Scheduled Publish Queue (${scheduledPublishes.size})",
                        subtitle = "YouTube native publishAt timers & local countdowns"
                    )
                }
                items(scheduledPublishes, key = { it.id }) { item ->
                    val remainingMs = (item.scheduledPublishAtMs - System.currentTimeMillis()).coerceAtLeast(0L)
                    val remHrs = remainingMs / 3_600_000L
                    val remMins = (remainingMs % 3_600_000L) / 60_000L
                    val countdownText = when {
                        item.status == "PUBLISHED_NOW" -> "Published live on YouTube"
                        remainingMs == 0L -> "Scheduled time reached"
                        else -> "Publishes in ${remHrs}h ${remMins}m (${dateFormatter.format(Date(item.scheduledPublishAtMs))})"
                    }
                    CyberGlassCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Spacer(Modifier.height(2.dp))
                                Text(countdownText, style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
                                Spacer(Modifier.height(4.dp))
                                CyberBadgePill(
                                    label = when (item.status) {
                                        "YOUTUBE_SCHEDULED" -> "YT AUTO-PUBLISH ARMED"
                                        "PUBLISHED_NOW" -> "PUBLISHED LIVE"
                                        else -> "LOCAL TIMER SAVED"
                                    },
                                    accentColor = if (item.status == "LOCAL_TIMER_READY") CyberAmber else NeonEmerald
                                )
                            }
                            IconButton(onClick = { viewModel.deleteScheduledPublish(item.id) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Remove schedule", tint = AlertCrimson)
                            }
                        }
                    }
                }
            }

            // 4. Exported MP4 History
            item {
                SectionHeader(
                    title = "Exported Videos (${exports.size})",
                    subtitle = "Tap Review to watch, publish, or schedule any export"
                )
            }

            if (exports.isEmpty()) {
                item {
                    CyberGlassCard {
                        Text(
                            "No MP4 exports yet. Render your edited video above to preview, approve, and post or schedule to YouTube.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
            } else {
                items(exports, key = { it.id }) { rec ->
                    CyberGlassCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(rec.projectTitle, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text(
                                    "${rec.formatLabel} • ${formatFileSize(rec.fileSizeBytes)} • ${formatTimecode(rec.durationMs)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ElectricCyan
                                )
                            }
                            Row {
                                IconButton(onClick = {
                                    reviewVideoPath = rec.outputPath
                                    publishTitle = rec.projectTitle
                                }) {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = "Review & Schedule", tint = NeonEmerald)
                                }
                                IconButton(onClick = {
                                    viewModel.buildShareFileIntent(rec.outputPath, "video/mp4")?.let { intent ->
                                        context.startActivity(Intent.createChooser(intent, "Share MP4"))
                                    }
                                }) {
                                    Icon(Icons.Filled.Share, contentDescription = "Share export", tint = ElectricCyan)
                                }
                                IconButton(onClick = { viewModel.deleteExportRecord(rec) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete export", tint = AlertCrimson)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
