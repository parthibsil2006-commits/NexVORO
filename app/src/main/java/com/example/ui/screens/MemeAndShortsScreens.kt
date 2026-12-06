package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.media.BuiltInMemeCatalog
import com.example.data.media.formatTimecode
import com.example.ui.AppScreen
import com.example.ui.ExportUiState
import com.example.ui.MemeSuggestUiState
import com.example.ui.NexvoroViewModel
import com.example.ui.components.CyberBadgePill
import com.example.ui.components.CyberGlassCard
import com.example.ui.components.CyberPrimaryButton
import com.example.ui.components.NexvoroTopBar
import com.example.ui.components.SectionHeader
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.CyberAmber
import com.example.ui.theme.CyberMagenta
import com.example.ui.theme.CyberSurfaceElevated
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.NexvoroCardBorderBrush
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack

@Composable
fun MemeLibraryScreen(
    viewModel: NexvoroViewModel,
    contentPadding: PaddingValues
) {
    val suggestState by viewModel.memeSuggestState.collectAsStateWithLifecycle()
    val customMemes by viewModel.customMemes.collectAsStateWithLifecycle()
    val matureModeActive by viewModel.effectiveMatureModeEnabled.collectAsStateWithLifecycle()
    var contextNote by remember { mutableStateOf("") }
    var customBadgeTitle by remember { mutableStateOf("") }

    val customAudioLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val label = customBadgeTitle.ifBlank { uri.lastPathSegment?.takeLast(18) ?: "My Meme Audio" }
            viewModel.addUserCustomMeme(label, "User Asset", "USER_AUDIO", uri.toString())
            customBadgeTitle = ""
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack)
            .padding(contentPadding)
    ) {
        NexvoroTopBar(
            title = "Meme & SFX Library",
            subtitle = "100% Original Royalty-Free Synth + User Assets",
            showBack = true,
            onBack = { viewModel.navigateBack() }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Copyright-Safe Guarantee Banner
            item {
                CyberGlassCard {
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = NeonEmerald, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Copyright-Safe Policy: Every built-in sound effect is synthesized mathematically on your device. NEXVORO never scrapes or bundles copyrighted meme clips. You can also import your own licensed audio files.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
            }

            // Gemini Contextual Meme Suggester
            item {
                CyberGlassCard(highlighted = true) {
                    Text("AI Contextual Meme Suggester", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = contextNote,
                        onValueChange = { contextNote = it },
                        label = { Text("Describe funny or clutch moment (optional)") },
                        modifier = Modifier.fillMaxWidth().testTag("meme_context_input")
                    )
                    Spacer(Modifier.height(10.dp))
                    CyberPrimaryButton(
                        text = "Suggest Context-Matched Memes (Gemini AI)",
                        icon = Icons.Filled.AutoAwesome,
                        isLoading = suggestState is MemeSuggestUiState.Loading,
                        testTag = "meme_suggest_ai_button",
                        onClick = { viewModel.requestAiMemeSuggestions(contextNote) }
                    )
                }
            }

            when (val st = suggestState) {
                is MemeSuggestUiState.Success -> {
                    item { SectionHeader(title = "AI Recommended Meme Cues", subtitle = "Preview and approve before applying") }
                    items(st.items) { item ->
                        val matchedPreset = BuiltInMemeCatalog.presets.firstOrNull {
                            it.title.equals(item.recommendedPresetTitle, ignoreCase = true)
                        } ?: BuiltInMemeCatalog.presets.first()

                        CyberGlassCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CyberBadgePill(label = item.timestampLabel, accentColor = ElectricCyan)
                                CyberBadgePill(label = matchedPreset.title, accentColor = CyberAmber)
                            }
                            Spacer(Modifier.height(8.dp))
                            Text("Overlay: \"${item.overlayText}\"", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text(item.reason, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { viewModel.previewMemeSfx(matchedPreset) }) {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Preview SFX", color = ElectricCyan)
                                }
                                OutlinedButton(onClick = {
                                    viewModel.applyMemePresetToProject(matchedPreset.copy(overlayText = item.overlayText))
                                }) {
                                    Icon(Icons.Filled.Check, contentDescription = null, tint = NeonEmerald, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Approve & Apply", color = NeonEmerald)
                                }
                            }
                        }
                    }
                }
                is MemeSuggestUiState.Error -> {
                    item {
                        CyberGlassCard {
                            Text(st.message, style = MaterialTheme.typography.bodyMedium, color = AlertCrimson)
                        }
                    }
                }
                else -> Unit
            }

            // Built-in Original Procedural SFX Catalog (All-Ages)
            item {
                SectionHeader(
                    title = "Original Gaming SFX & Reaction Badges",
                    subtitle = "Tap play to audition live synthesized audio"
                )
            }

            items(BuiltInMemeCatalog.presets.filter { !it.isMature18Plus }, key = { it.id }) { preset ->
                CyberGlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            CyberBadgePill(label = preset.category, accentColor = NeonViolet)
                            Spacer(Modifier.height(6.dp))
                            Text(preset.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text(preset.description, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        }
                        Row {
                            IconButton(
                                onClick = { viewModel.previewMemeSfx(preset) },
                                modifier = Modifier.testTag("play_sfx_${preset.id}")
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = "Preview sound", tint = ElectricCyan)
                            }
                            IconButton(
                                onClick = { viewModel.applyMemePresetToProject(preset) },
                                modifier = Modifier.testTag("apply_sfx_${preset.id}")
                            ) {
                                Icon(Icons.Filled.Check, contentDescription = "Apply to project", tint = NeonEmerald)
                            }
                        }
                    }
                }
            }

            // 18+ Mature Creator Comedy / Roast SFX Pack
            item {
                SectionHeader(
                    title = "18+ Mature Roast & Censor Bleep SFX",
                    subtitle = if (matureModeActive) "Unlocked via Verified 18+ / Founder Admin" else "Age-gated for 18+ creators"
                )
            }

            if (matureModeActive) {
                items(BuiltInMemeCatalog.presets.filter { it.isMature18Plus }, key = { it.id }) { preset ->
                    CyberGlassCard(highlighted = true) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                CyberBadgePill(label = preset.category, accentColor = CyberMagenta)
                                Spacer(Modifier.height(6.dp))
                                Text(preset.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text(preset.description, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                            }
                            Row {
                                IconButton(
                                    onClick = { viewModel.previewMemeSfx(preset) },
                                    modifier = Modifier.testTag("play_sfx_${preset.id}")
                                ) {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = "Preview 18+ roast sound", tint = CyberMagenta)
                                }
                                IconButton(
                                    onClick = { viewModel.applyMemePresetToProject(preset) },
                                    modifier = Modifier.testTag("apply_sfx_${preset.id}")
                                ) {
                                    Icon(Icons.Filled.Check, contentDescription = "Apply 18+ roast sound", tint = NeonEmerald)
                                }
                            }
                        }
                    }
                }
            } else {
                item {
                    CyberGlassCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Lock, contentDescription = null, tint = CyberAmber)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("18+ Roast & Broadcast Censor Bleep Pack Locked", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                Text(
                                    "Verify age (18+) or sign in as Founder Admin to unlock original 1kHz Censor Bleep and Savage Roast Drop SFX.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = { viewModel.navigateTo(AppScreen.ADMIN_PANEL) },
                            modifier = Modifier.fillMaxWidth().testTag("meme_unlock_18_button")
                        ) {
                            Text("Open Age Gate / Admin Panel", color = ElectricCyan)
                        }
                    }
                }
            }

            // User-Provided Meme Assets
            item {
                CyberGlassCard {
                    Text("Import Your Own Meme Audio / Text Badge", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = customBadgeTitle,
                        onValueChange = { customBadgeTitle = it },
                        label = { Text("Asset Label (e.g., Squad Laugh SFX)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { customAudioLauncher.launch(arrayOf("audio/*")) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Import Audio", color = ElectricCyan)
                        }
                        OutlinedButton(
                            onClick = {
                                if (customBadgeTitle.isNotBlank()) {
                                    viewModel.addUserCustomMeme(customBadgeTitle, "Text Meme", "TEXT_BADGE", customBadgeTitle)
                                    customBadgeTitle = ""
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Save Text Badge", color = NeonViolet)
                        }
                    }
                }
            }

            items(customMemes, key = { it.id }) { custom ->
                CyberGlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(custom.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text("${custom.assetType} • ${custom.category}", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                        }
                        IconButton(onClick = { viewModel.deleteCustomMeme(custom.id) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete custom meme", tint = AlertCrimson)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ShortsGeneratorScreen(
    viewModel: NexvoroViewModel,
    contentPadding: PaddingValues
) {
    val activeProject by viewModel.activeProject.collectAsStateWithLifecycle()
    val moments by viewModel.activeMoments.collectAsStateWithLifecycle()
    val exportState by viewModel.exportState.collectAsStateWithLifecycle()

    val maxDurationMs = (activeProject?.totalDurationMs ?: 60_000L).coerceAtLeast(5_000L)
    var rangeStartMs by remember(activeProject?.id) { mutableStateOf(0L) }
    var rangeEndMs by remember(activeProject?.id) { mutableStateOf(maxDurationMs.coerceAtMost(30_000L)) }
    var shortsTitle by remember { mutableStateOf("INSANE CLUTCH MOMENT!") }
    var captionsText by remember { mutableStateOf("Arre bhai dekh lo ye shot!") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack)
            .padding(contentPadding)
    ) {
        NexvoroTopBar(
            title = "AI Shorts Generator",
            subtitle = "Convert Highlights to Vertical 9:16 MP4",
            showBack = true,
            onBack = { viewModel.navigateBack() }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (activeProject == null) {
                item {
                    CyberGlassCard(highlighted = true) {
                        Text("Import Gameplay First", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Load a gameplay video to auto-crop highlights to 9:16 vertical Shorts with burned-in captions.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                        Spacer(Modifier.height(12.dp))
                        CyberPrimaryButton(
                            text = "Import Gameplay Video",
                            onClick = { viewModel.navigateTo(AppScreen.IMPORT_GAMEPLAY) }
                        )
                    }
                }
                return@LazyColumn
            }

            // 9:16 Vertical Framing Preview Card
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(176.dp)
                            .aspectRatio(9f / 16f)
                            .clip(RoundedCornerShape(22.dp))
                            .background(
                                Brush.verticalGradient(
                                    listOf(CyberSurfaceElevated, VoidBlack, NeonViolet.copy(alpha = 0.28f))
                                )
                            )
                            .border(1.5.dp, NexvoroCardBorderBrush, RoundedCornerShape(22.dp))
                            .padding(12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.SpaceBetween,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CyberBadgePill(label = "9:16 VERTICAL", accentColor = ElectricCyan)
                            Text(
                                text = shortsTitle.ifBlank { "SHORTS PREVIEW" },
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = TextPrimary,
                                textAlign = TextAlign.Center
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(VoidBlack.copy(alpha = 0.85f))
                                    .padding(8.dp)
                            ) {
                                Text(
                                    text = captionsText.ifBlank { "Live burned-in captions" },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = CyberAmber,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }

            // Detected Highlights quick selector
            if (moments.isNotEmpty()) {
                item {
                    SectionHeader(title = "Tap AI Highlight to Select Clip", subtitle = "Auto-fills timestamp window")
                }
                items(moments.filter { it.category != "BORING" }, key = { it.id }) { m ->
                    CyberGlassCard(onClick = {
                        rangeStartMs = m.timestampMs
                        rangeEndMs = m.endTimestampMs.coerceAtMost(m.timestampMs + 59_000L)
                        shortsTitle = m.title
                    }) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(m.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            CyberBadgePill(
                                label = "${formatTimecode(m.timestampMs)}–${formatTimecode(m.endTimestampMs)}",
                                accentColor = CyberMagenta
                            )
                        }
                    }
                }
            }

            // Manual Clip Selection & Captions
            item {
                CyberGlassCard(highlighted = true) {
                    Text(
                        "Clip Window: ${formatTimecode(rangeStartMs)} → ${formatTimecode(rangeEndMs)} (${formatTimecode(rangeEndMs - rangeStartMs)})",
                        style = MaterialTheme.typography.titleMedium,
                        color = ElectricCyan
                    )
                    RangeSlider(
                        value = rangeStartMs.toFloat().coerceIn(0f, maxDurationMs.toFloat())..rangeEndMs.toFloat().coerceIn(0f, maxDurationMs.toFloat()),
                        onValueChange = { r ->
                            rangeStartMs = r.start.toLong()
                            rangeEndMs = r.endInclusive.toLong().coerceAtLeast(rangeStartMs + 1500L)
                        },
                        valueRange = 0f..maxDurationMs.toFloat()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = shortsTitle,
                        onValueChange = { shortsTitle = it },
                        label = { Text("Shorts Overlay Hook Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("shorts_title_input")
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = captionsText,
                        onValueChange = { captionsText = it },
                        label = { Text("Burned-in Captions (Hinglish / English)") },
                        modifier = Modifier.fillMaxWidth().testTag("shorts_caption_input")
                    )
                    Spacer(Modifier.height(12.dp))
                    CyberPrimaryButton(
                        text = "Export Vertical 9:16 Short (MP4)",
                        icon = Icons.Filled.Download,
                        isLoading = exportState is ExportUiState.Exporting,
                        testTag = "export_shorts_mp4_button",
                        onClick = {
                            viewModel.exportShortClip(
                                startMs = rangeStartMs,
                                endMs = rangeEndMs,
                                captionText = captionsText,
                                shortsTitle = shortsTitle
                            )
                        }
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Honest Creator Note: Strong pacing and clear hooks help viewer retention, though no tool can guarantee viral views.",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }

            if (exportState is ExportUiState.Exporting) {
                val ex = exportState as ExportUiState.Exporting
                item {
                    CyberGlassCard {
                        Text(ex.stage, style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { ex.progressPercent / 100f },
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                            color = CyberMagenta,
                            trackColor = CyberSurfaceElevated
                        )
                    }
                }
            }
        }
    }
}
