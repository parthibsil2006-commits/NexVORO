package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.CommentaryLanguage
import com.example.data.local.CommentaryStyle
import com.example.data.media.ThumbnailGlowTheme
import com.example.ui.AiTextState
import com.example.ui.NexvoroViewModel
import com.example.ui.SeoUiState
import com.example.ui.components.CyberBadgePill
import com.example.ui.components.CyberGlassCard
import com.example.ui.components.CyberPrimaryButton
import com.example.ui.components.NexvoroTopBar
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.CyberSurface
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.NexvoroCardBorderBrush
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThumbnailStudioScreen(
    viewModel: NexvoroViewModel,
    contentPadding: PaddingValues
) {
    val config by viewModel.thumbnailConfig.collectAsStateWithLifecycle()
    val previewBitmap by viewModel.thumbnailPreview.collectAsStateWithLifecycle()
    val savedPath by viewModel.thumbnailSavedPath.collectAsStateWithLifecycle()
    val activeProject by viewModel.activeProject.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) viewModel.loadThumbnailScreenshot(uri)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack)
            .padding(contentPadding)
    ) {
        NexvoroTopBar(
            title = "Thumbnail Studio",
            subtitle = "1280×720 Cyberpunk Gaming Canvas • NexVORO OP",
            showBack = true,
            onBack = { viewModel.navigateBack() }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Live 16:9 Canvas Preview
            item {
                previewBitmap?.let { bmp ->
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Live gaming thumbnail preview",
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(18.dp))
                            .border(1.5.dp, NexvoroCardBorderBrush, RoundedCornerShape(18.dp)),
                        contentScale = ContentScale.Crop
                    )
                }
            }

            // Source Screenshot / Video Frame Import
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            imagePicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.weight(1f).testTag("thumb_import_screenshot_button")
                    ) {
                        Icon(Icons.Filled.Image, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Import Screenshot", color = ElectricCyan)
                    }
                    OutlinedButton(
                        onClick = {
                            val mid = (activeProject?.totalDurationMs ?: 4000L) / 3L
                            viewModel.grabFrameFromActiveVideoForThumbnail(mid)
                        },
                        modifier = Modifier.weight(1f).testTag("thumb_grab_frame_button")
                    ) {
                        Icon(Icons.Filled.Movie, contentDescription = null, tint = NeonViolet, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Grab Video Frame", color = NeonViolet)
                    }
                }
            }

            // Text & Glow Controls
            item {
                CyberGlassCard(highlighted = true) {
                    OutlinedTextField(
                        value = config.headlineText,
                        onValueChange = { txt -> viewModel.updateThumbnailConfig { it.copy(headlineText = txt) } },
                        label = { Text("Main Bold Title (match real gameplay)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("thumb_headline_input")
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = config.subText,
                        onValueChange = { txt -> viewModel.updateThumbnailConfig { it.copy(subText = txt) } },
                        label = { Text("Subtitle Tagline") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(12.dp))
                    Text("Cyberpunk Lighting & Glow Theme", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ThumbnailGlowTheme.entries.forEach { theme ->
                            FilterChip(
                                selected = config.glowTheme == theme,
                                onClick = { viewModel.updateThumbnailConfig { it.copy(glowTheme = theme) } },
                                label = { Text(theme.displayName) }
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("Glow Intensity (${(config.glowIntensity * 100).toInt()}%)", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
                    Slider(
                        value = config.glowIntensity,
                        onValueChange = { v -> viewModel.updateThumbnailConfig { it.copy(glowIntensity = v) } },
                        valueRange = 0.15f..1.0f
                    )
                    Text("Title Scale (${(config.textScale * 100).toInt()}%)", style = MaterialTheme.typography.labelMedium, color = NeonViolet)
                    Slider(
                        value = config.textScale,
                        onValueChange = { v -> viewModel.updateThumbnailConfig { it.copy(textScale = v) } },
                        valueRange = 0.7f..1.3f
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("NexVORO OP Badge", style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
                        Switch(
                            checked = config.showNexvoroOpBadge,
                            onCheckedChange = { b -> viewModel.updateThumbnailConfig { it.copy(showNexvoroOpBadge = b) } }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Cyber RGB Frame Border", style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
                        Switch(
                            checked = config.showCyberFrame,
                            onCheckedChange = { b -> viewModel.updateThumbnailConfig { it.copy(showCyberFrame = b) } }
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    CyberPrimaryButton(
                        text = "Export High-Res 1280×720 PNG",
                        icon = Icons.Filled.Download,
                        testTag = "thumb_export_png_button",
                        onClick = { viewModel.exportHighResThumbnail() }
                    )
                    if (savedPath != null) {
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = {
                                viewModel.buildShareFileIntent(savedPath!!, "image/png")?.let { intent ->
                                    context.startActivity(Intent.createChooser(intent, "Share Thumbnail"))
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null, tint = NeonEmerald)
                            Spacer(Modifier.width(8.dp))
                            Text("Share Saved HD Thumbnail", color = NeonEmerald)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SeoAndCommentaryScreen(
    viewModel: NexvoroViewModel,
    contentPadding: PaddingValues
) {
    val seoState by viewModel.seoState.collectAsStateWithLifecycle()
    val commentaryState by viewModel.commentaryState.collectAsStateWithLifecycle()
    val settings by viewModel.userSettings.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current

    var activeTab by remember { mutableIntStateOf(0) }
    var selectedLang by remember(settings.preferredLanguage) { mutableStateOf(settings.preferredLanguage) }
    var selectedStyle by remember { mutableStateOf(CommentaryStyle.FUNNY_REACTION) }
    var extraContext by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack)
            .padding(contentPadding)
    ) {
        NexvoroTopBar(
            title = "SEO & Hinglish AI",
            subtitle = "Gemini AI Metadata & Multilingual Commentary",
            showBack = true,
            onBack = { viewModel.navigateBack() }
        )

        TabRow(
            selectedTabIndex = activeTab,
            containerColor = CyberSurface,
            contentColor = ElectricCyan
        ) {
            Tab(selected = activeTab == 0, onClick = { activeTab = 0 }, text = { Text("YouTube SEO Kit") })
            Tab(selected = activeTab == 1, onClick = { activeTab = 1 }, text = { Text("Hinglish Commentary") })
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                CyberGlassCard(highlighted = true) {
                    Text("Output Language", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CommentaryLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = selectedLang == lang,
                                onClick = { selectedLang = lang },
                                label = { Text(lang.displayName) }
                            )
                        }
                    }

                    if (activeTab == 1) {
                        Spacer(Modifier.height(10.dp))
                        Text("Commentary Style", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                        Spacer(Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CommentaryStyle.entries.forEach { st ->
                                FilterChip(
                                    selected = selectedStyle == st,
                                    onClick = { selectedStyle = st },
                                    label = { Text(st.displayName) }
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = extraContext,
                        onValueChange = { extraContext = it },
                        label = { Text("Actual Gameplay Topic / Events (grounded, no fake clickbait)") },
                        modifier = Modifier.fillMaxWidth().testTag("seo_commentary_context_input")
                    )

                    Spacer(Modifier.height(12.dp))
                    if (activeTab == 0) {
                        CyberPrimaryButton(
                            text = "Generate YouTube SEO Pack (Gemini AI)",
                            icon = Icons.Filled.AutoAwesome,
                            isLoading = seoState is SeoUiState.Loading,
                            testTag = "generate_seo_button",
                            onClick = { viewModel.generateSeoPack(selectedLang, extraContext) }
                        )
                    } else {
                        CyberPrimaryButton(
                            text = "Generate ${selectedLang.displayName} Commentary",
                            icon = Icons.Filled.RecordVoiceOver,
                            isLoading = commentaryState is AiTextState.Loading,
                            testTag = "generate_commentary_button",
                            onClick = { viewModel.generateCommentary(selectedLang, selectedStyle, extraContext) }
                        )
                    }
                }
            }

            if (activeTab == 0) {
                when (val st = seoState) {
                    is SeoUiState.Success -> {
                        val p = st.pack
                        item {
                            SeoCopyCard("SEO Title", p.title) {
                                clipboard.setText(AnnotatedString(p.title))
                                viewModel.showBanner("Copied Title!")
                            }
                        }
                        item {
                            SeoCopyCard("Description", p.description) {
                                clipboard.setText(AnnotatedString(p.description))
                                viewModel.showBanner("Copied Description!")
                            }
                        }
                        item {
                            SeoCopyCard("Video Chapters", p.chapters.joinToString("\n")) {
                                clipboard.setText(AnnotatedString(p.chapters.joinToString("\n")))
                                viewModel.showBanner("Copied Chapters!")
                            }
                        }
                        item {
                            SeoCopyCard("Tags & Hashtags", "${p.tags.joinToString(", ")}\n\n${p.hashtags.joinToString(" ")}") {
                                clipboard.setText(AnnotatedString(p.tags.joinToString(", ")))
                                viewModel.showBanner("Copied Tags!")
                            }
                        }
                        item {
                            SeoCopyCard("Pinned Comment Suggestion", p.pinnedComment) {
                                clipboard.setText(AnnotatedString(p.pinnedComment))
                                viewModel.showBanner("Copied Pinned Comment!")
                            }
                        }
                        item {
                            SeoCopyCard("Shorts Titles & Thumbnail Hooks", "SHORTS:\n• ${p.shortsTitles.joinToString("\n• ")}\n\nTHUMBNAIL TEXT:\n• ${p.thumbnailTexts.joinToString("\n• ")}") {
                                clipboard.setText(AnnotatedString(p.shortsTitles.joinToString("\n")))
                                viewModel.showBanner("Copied Shorts Titles!")
                            }
                        }
                    }
                    is SeoUiState.Error -> {
                        item {
                            CyberGlassCard {
                                Text(st.message, style = MaterialTheme.typography.bodyMedium, color = AlertCrimson)
                            }
                        }
                    }
                    else -> Unit
                }
            } else {
                when (val st = commentaryState) {
                    is AiTextState.Streaming -> {
                        item {
                            CyberGlassCard(highlighted = true) {
                                CyberBadgePill(label = "STREAMING LIVE...", accentColor = ElectricCyan)
                                Spacer(Modifier.height(8.dp))
                                Text(st.text, style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
                            }
                        }
                    }
                    is AiTextState.Success -> {
                        item {
                            SeoCopyCard("AI Commentary Script (${selectedLang.displayName})", st.text) {
                                clipboard.setText(AnnotatedString(st.text))
                                viewModel.showBanner("Copied Commentary Script!")
                            }
                        }
                    }
                    is AiTextState.Error -> {
                        item {
                            CyberGlassCard {
                                Text(st.message, style = MaterialTheme.typography.bodyMedium, color = AlertCrimson)
                            }
                        }
                    }
                    else -> Unit
                }
            }
        }
    }
}

@Composable
private fun SeoCopyCard(title: String, body: String, onCopy: () -> Unit) {
    CyberGlassCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
            IconButton(onClick = onCopy) {
                Icon(Icons.Filled.ContentCopy, contentDescription = "Copy $title", tint = NeonEmerald)
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(body, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
    }
}
