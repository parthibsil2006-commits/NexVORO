package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.CommentaryLanguage
import com.example.data.local.GameCategory
import com.example.ui.AiTextState
import com.example.ui.AppScreen
import com.example.ui.NexvoroViewModel
import com.example.ui.components.CyberBadgePill
import com.example.ui.components.CyberGlassCard
import com.example.ui.components.CyberPrimaryButton
import com.example.ui.components.NexvoroTopBar
import com.example.ui.components.SectionHeader
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.CyberAmber
import com.example.ui.theme.CyberMagenta
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FlopDoctorScreen(
    viewModel: NexvoroViewModel,
    contentPadding: PaddingValues
) {
    val state by viewModel.flopDoctorState.collectAsStateWithLifecycle()
    val settings by viewModel.userSettings.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current

    var videoTitle by remember { mutableStateOf("") }
    var statsContext by remember { mutableStateOf("") }
    var symptoms by remember { mutableStateOf("") }
    var selectedNiche by remember { mutableStateOf(GameCategory.GAMING_BGMI) }
    var selectedLang by remember(settings.preferredLanguage) { mutableStateOf(settings.preferredLanguage) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack)
            .padding(contentPadding)
    ) {
        NexvoroTopBar(
            title = "Flop Doctor & Research",
            subtitle = "Diagnose Low Views, Fix Retention & Research Next Hit",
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
                    Text("Audit Underperforming Video", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Tell NEXVORO which video isn't getting views. It diagnoses packaging, thumbnail, opening hook, and pacing — then builds a rescue & research plan.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = videoTitle,
                        onValueChange = { videoTitle = it },
                        label = { Text("Video Title or Topic") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("flop_title_input")
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = statsContext,
                        onValueChange = { statsContext = it },
                        label = { Text("Real Stats (e.g., 120 views, 2.4% CTR, 45s avg view)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = symptoms,
                        onValueChange = { symptoms = it },
                        label = { Text("What went wrong? (e.g., views stopped after 2 hours)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    Text("Report Language", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(CommentaryLanguage.BENGALI, CommentaryLanguage.HINGLISH, CommentaryLanguage.ENGLISH).forEach { lang ->
                            FilterChip(
                                selected = selectedLang == lang,
                                onClick = { selectedLang = lang },
                                label = { Text(lang.displayName) }
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("Content Category", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        GameCategory.entries.take(6).forEach { cat ->
                            FilterChip(
                                selected = selectedNiche == cat,
                                onClick = { selectedNiche = cat },
                                label = { Text(cat.displayName) }
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    CyberPrimaryButton(
                        text = "Diagnose Video & Research Fixes",
                        icon = Icons.Filled.Bolt,
                        isLoading = state is AiTextState.Loading,
                        testTag = "run_flop_doctor_button",
                        onClick = {
                            viewModel.runFlopDoctorAudit(
                                videoTitle = videoTitle.ifBlank { "My Recent YouTube Video" },
                                niche = selectedNiche.displayName,
                                symptoms = symptoms,
                                stats = statsContext,
                                language = selectedLang
                            )
                        }
                    )
                }
            }

            when (val st = state) {
                is AiTextState.Streaming -> {
                    item {
                        CyberGlassCard {
                            CyberBadgePill(label = "RESEARCHING & AUDITING...", accentColor = CyberAmber)
                            Spacer(Modifier.height(8.dp))
                            Text(st.text, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                        }
                    }
                }
                is AiTextState.Success -> {
                    item {
                        CyberGlassCard(highlighted = true) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("NEXVORO Diagnosis & Rescue Plan", style = MaterialTheme.typography.titleMedium, color = NeonEmerald)
                                Row {
                                    IconButton(onClick = {
                                        clipboard.setText(AnnotatedString(st.text))
                                        viewModel.showBanner("Copied research report!")
                                    }) {
                                        Icon(Icons.Filled.ContentCopy, contentDescription = "Copy report", tint = ElectricCyan)
                                    }
                                    IconButton(onClick = {
                                        viewModel.saveTextAsDocument(
                                            title = "Audit: ${videoTitle.ifBlank { "Video Rescue" }}",
                                            docType = "FLOP_AUDIT",
                                            language = selectedLang.displayName,
                                            content = st.text
                                        )
                                    }) {
                                        Icon(Icons.Filled.Save, contentDescription = "Save document", tint = NeonEmerald)
                                    }
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(st.text, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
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
                AiTextState.Idle, AiTextState.Loading -> Unit
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScriptAndDocsScreen(
    viewModel: NexvoroViewModel,
    contentPadding: PaddingValues
) {
    val scriptState by viewModel.scriptDocState.collectAsStateWithLifecycle()
    val savedDocs by viewModel.savedDocuments.collectAsStateWithLifecycle()
    val settings by viewModel.userSettings.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current

    var topic by remember { mutableStateOf("") }
    var docType by remember { mutableStateOf("VIDEO_SCRIPT") }
    var targetLength by remember { mutableStateOf("8–10 min YouTube Video") }
    var selectedLang by remember(settings.preferredLanguage) { mutableStateOf(settings.preferredLanguage) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack)
            .padding(contentPadding)
    ) {
        NexvoroTopBar(
            title = "Scripts & Docs Studio",
            subtitle = "YouTube Scripts, GFX Shot Lists & NEXVORO Briefs",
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
                    Text("Document Type", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            "VIDEO_SCRIPT" to "Full Video Script",
                            "REELS_SCRIPT" to "60s Reel / Short Script",
                            "PRODUCTION_BRIEF" to "NEXVORO Production Doc",
                            "RESEARCH_REPORT" to "Content Research Brief"
                        ).forEach { (key, label) ->
                            FilterChip(
                                selected = docType == key,
                                onClick = { docType = key },
                                label = { Text(label) }
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = topic,
                        onValueChange = { topic = it },
                        label = { Text("Topic / Video Idea / Document Goal") },
                        modifier = Modifier.fillMaxWidth().testTag("script_topic_input")
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = targetLength,
                        onValueChange = { targetLength = it },
                        label = { Text("Target Format / Duration") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(CommentaryLanguage.BENGALI, CommentaryLanguage.HINGLISH, CommentaryLanguage.ENGLISH).forEach { lang ->
                            FilterChip(
                                selected = selectedLang == lang,
                                onClick = { selectedLang = lang },
                                label = { Text(lang.displayName) }
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    CyberPrimaryButton(
                        text = "Generate with NEXVORO AI",
                        icon = Icons.Filled.Description,
                        isLoading = scriptState is AiTextState.Loading,
                        testTag = "generate_script_doc_button",
                        onClick = {
                            viewModel.generateScriptOrDocument(
                                docType = docType,
                                topic = topic.ifBlank { "High-Retention Creator Video Blueprint" },
                                targetLength = targetLength,
                                language = selectedLang
                            )
                        }
                    )
                }
            }

            when (val st = scriptState) {
                is AiTextState.Streaming -> {
                    item {
                        CyberGlassCard {
                            CyberBadgePill(label = "WRITING DOCUMENT...", accentColor = ElectricCyan)
                            Spacer(Modifier.height(8.dp))
                            Text(st.text, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                        }
                    }
                }
                is AiTextState.Success -> {
                    item {
                        CyberGlassCard(highlighted = true) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Generated Ready-to-Use Doc", style = MaterialTheme.typography.titleMedium, color = NeonEmerald)
                                Row {
                                    IconButton(onClick = {
                                        clipboard.setText(AnnotatedString(st.text))
                                        viewModel.showBanner("Copied script/document!")
                                    }) {
                                        Icon(Icons.Filled.ContentCopy, contentDescription = "Copy", tint = ElectricCyan)
                                    }
                                    IconButton(
                                        onClick = {
                                            viewModel.saveTextAsDocument(
                                                title = topic.ifBlank { docType },
                                                docType = docType,
                                                language = selectedLang.displayName,
                                                content = st.text
                                            )
                                        },
                                        modifier = Modifier.testTag("save_script_doc_button")
                                    ) {
                                        Icon(Icons.Filled.Save, contentDescription = "Save to phone", tint = NeonEmerald)
                                    }
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(st.text, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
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

            item {
                SectionHeader(
                    title = "Saved NEXVORO Documents (${savedDocs.size})",
                    subtitle = "Exported locally as .txt files for sharing"
                )
            }

            items(savedDocs, key = { it.id }) { doc ->
                CyberGlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            CyberBadgePill(label = doc.docType, accentColor = NeonViolet)
                            Spacer(Modifier.height(4.dp))
                            Text(doc.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text(doc.content.take(90) + "...", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        }
                        Row {
                            if (doc.filePath.isNotBlank()) {
                                IconButton(onClick = {
                                    viewModel.buildShareFileIntent(doc.filePath, "text/plain")?.let { intent ->
                                        context.startActivity(Intent.createChooser(intent, "Share Document"))
                                    }
                                }) {
                                    Icon(Icons.Filled.Share, contentDescription = "Share document", tint = ElectricCyan)
                                }
                            }
                            IconButton(onClick = { viewModel.deleteSavedDocument(doc.id, doc.filePath) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete document", tint = AlertCrimson)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LiveStreamCoPilotScreen(
    viewModel: NexvoroViewModel,
    contentPadding: PaddingValues
) {
    val yt by viewModel.youtubeState.collectAsStateWithLifecycle()
    val liveChatState by viewModel.liveReplyState.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current

    var streamTitle by remember { mutableStateOf(yt.activeLiveTitle.ifBlank { "PS PARTHIB LIVE STREAM" }) }
    var viewerName by remember { mutableStateOf("Viewer") }
    var viewerMsg by remember { mutableStateOf("") }
    var customReplyToSend by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack)
            .padding(contentPadding)
    ) {
        NexvoroTopBar(
            title = "Live Stream Co-Pilot",
            subtitle = "YouTube Live Chat API + NEXVORO Instant Replies",
            showBack = true,
            onBack = { viewModel.navigateBack() }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Live Broadcast Connection Card
            item {
                CyberGlassCard(highlighted = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.LiveTv, contentDescription = null, tint = CyberMagenta)
                            Spacer(Modifier.width(8.dp))
                            Text("YouTube Live Connection", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        }
                        CyberBadgePill(
                            label = if (yt.activeLiveChatId.isNotBlank()) "LIVE CHAT SYNCED" else "STANDBY",
                            accentColor = if (yt.activeLiveChatId.isNotBlank()) NeonEmerald else CyberAmber
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        if (yt.activeLiveChatId.isNotBlank()) {
                            "Connected to active stream: ${yt.activeLiveTitle} (${yt.liveChatMessages.size} recent messages)."
                        } else {
                            "Connect your YouTube channel in YouTube Connect with an active live broadcast to fetch real-time live chat and post approved replies via the official YouTube Live Chat API."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { viewModel.refreshActiveYouTubeLiveChat() },
                            modifier = Modifier.weight(1f).testTag("live_sync_chat_button")
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Sync Live Chat", color = ElectricCyan)
                        }
                        OutlinedButton(
                            onClick = { viewModel.navigateTo(AppScreen.YOUTUBE_CONNECT) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Connect Channel", color = NeonViolet)
                        }
                    }
                }
            }

            // Real Authorized Live Chat Messages (if streaming live)
            if (yt.liveChatMessages.isNotEmpty()) {
                item { SectionHeader(title = "Incoming Live Chat", subtitle = "Tap any viewer message to draft NEXVORO reply") }
                items(yt.liveChatMessages, key = { it.id }) { msg ->
                    CyberGlassCard(onClick = {
                        viewerName = msg.author
                        viewerMsg = msg.message
                        viewModel.draftLiveChatReply(streamTitle, msg.author, msg.message)
                    }) {
                        Text(msg.author, style = MaterialTheme.typography.labelLarge, color = ElectricCyan)
                        Text(msg.message, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                    }
                }
            }

            // NEXVORO Instant Live Reply Studio
            item {
                CyberGlassCard {
                    Text("NEXVORO Live Comment Assistant", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = streamTitle,
                        onValueChange = { streamTitle = it },
                        label = { Text("Live Stream Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = viewerName,
                            onValueChange = { viewerName = it },
                            label = { Text("Viewer") },
                            singleLine = true,
                            modifier = Modifier.weight(0.4f)
                        )
                        OutlinedTextField(
                            value = viewerMsg,
                            onValueChange = { viewerMsg = it },
                            label = { Text("Viewer Live Comment") },
                            singleLine = true,
                            modifier = Modifier.weight(0.6f).testTag("live_viewer_comment_input")
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    CyberPrimaryButton(
                        text = "Generate Instant Live Replies (NEXVORO)",
                        icon = Icons.Filled.AutoAwesome,
                        isLoading = liveChatState is AiTextState.Loading,
                        testTag = "live_draft_reply_button",
                        onClick = { viewModel.draftLiveChatReply(streamTitle, viewerName, viewerMsg) }
                    )

                    when (val st = liveChatState) {
                        is AiTextState.Streaming -> {
                            Spacer(Modifier.height(10.dp))
                            Text(st.text, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                        }
                        is AiTextState.Success -> {
                            Spacer(Modifier.height(10.dp))
                            Text(st.text, style = MaterialTheme.typography.bodyMedium, color = NeonEmerald)
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(onClick = {
                                clipboard.setText(AnnotatedString(st.text))
                                viewModel.showBanner("Copied live replies!")
                            }) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Copy Replies", color = ElectricCyan)
                            }
                        }
                        is AiTextState.Error -> {
                            Spacer(Modifier.height(10.dp))
                            Text(st.message, style = MaterialTheme.typography.bodyMedium, color = AlertCrimson)
                        }
                        else -> Unit
                    }

                    if (yt.activeLiveChatId.isNotBlank()) {
                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(
                            value = customReplyToSend,
                            onValueChange = { customReplyToSend = it },
                            label = { Text("Approved reply to post directly to YouTube Live Chat") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        CyberPrimaryButton(
                            text = "Approve & Post to Live Chat",
                            icon = Icons.AutoMirrored.Filled.Send,
                            onClick = {
                                if (customReplyToSend.isNotBlank()) {
                                    viewModel.approveAndPostLiveChatReply(customReplyToSend)
                                    customReplyToSend = ""
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}
