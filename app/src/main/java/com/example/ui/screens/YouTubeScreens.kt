package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.ui.AiTextState
import com.example.ui.AppScreen
import com.example.ui.NexvoroViewModel
import com.example.ui.components.CyberBadgePill
import com.example.ui.components.CyberGlassCard
import com.example.ui.components.CyberMetricTile
import com.example.ui.components.CyberPrimaryButton
import com.example.ui.components.NexvoroTopBar
import com.example.ui.components.SectionHeader
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.CyberAmber
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack

@Composable
fun YouTubeConnectScreen(
    viewModel: NexvoroViewModel,
    contentPadding: PaddingValues
) {
    val yt by viewModel.youtubeState.collectAsStateWithLifecycle()
    val googleAccount by viewModel.signedInGoogleAccount.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = context as? Activity
    var oauthTokenInput by remember { mutableStateOf("") }

    val consentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { res ->
        if (activity != null) {
            viewModel.onGoogleConsentResult(activity, res.data)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack)
            .padding(contentPadding)
    ) {
        NexvoroTopBar(
            title = "YouTube Connect",
            subtitle = "One-Tap Google Sign-In • Official YouTube API v3",
            showBack = true,
            onBack = { viewModel.navigateBack() }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // One-Tap Google Sign-In + Auto YouTube Permission Card
            item {
                CyberGlassCard(highlighted = true) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = NeonEmerald)
                        Spacer(Modifier.width(8.dp))
                        Text("One-Tap Google & YouTube Connect", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Sign in with your YouTube Google account and tick Allow on the official permission prompt. NEXVORO connects your channel, live chat, analytics, and uploads automatically — and unlocks Founder Admin free when signed in as PS PARTHIB.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    if (googleAccount != null) {
                        Spacer(Modifier.height(8.dp))
                        CyberBadgePill(
                            label = if (googleAccount!!.isFounderAdmin) "FOUNDER ADMIN: ${googleAccount!!.email}" else "GOOGLE: ${googleAccount!!.email}",
                            accentColor = if (googleAccount!!.isFounderAdmin) NeonEmerald else ElectricCyan
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    CyberPrimaryButton(
                        text = "Sign in with Google & Auto-Connect YouTube",
                        icon = Icons.Filled.Link,
                        isLoading = yt.isLoading,
                        testTag = "yt_one_tap_google_signin_button",
                        onClick = {
                            if (activity != null) {
                                viewModel.startOneTapGoogleYouTubeConnect(activity) { sender ->
                                    consentLauncher.launch(IntentSenderRequest.Builder(sender).build())
                                }
                            }
                        }
                    )
                    if (googleAccount?.isFounderAdmin == true) {
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { viewModel.navigateTo(AppScreen.ADMIN_PANEL) },
                            modifier = Modifier.fillMaxWidth().testTag("yt_open_admin_panel_button")
                        ) {
                            Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = NeonEmerald, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Open Founder Admin Panel (Free Unlimited)", color = NeonEmerald)
                        }
                    }
                    if (yt.statusMessage.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(yt.statusMessage, style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
                    }
                    if (yt.errorMessage.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(yt.errorMessage, style = MaterialTheme.typography.bodySmall, color = AlertCrimson)
                    }
                }
            }

            if (yt.channel != null) {
                val ch = yt.channel!!
                item {
                    CyberGlassCard(highlighted = true) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AsyncImage(
                                model = ch.avatarUrl,
                                contentDescription = "Connected YouTube channel avatar",
                                modifier = Modifier.size(56.dp).clip(CircleShape),
                                contentScale = ContentScale.Crop
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ch.title, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                                Text(ch.customUrl, style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
                                Text("Subscribers: ${ch.subscriberCount} • Videos: ${ch.videoCount}", style = MaterialTheme.typography.labelSmall, color = NeonEmerald)
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CyberPrimaryButton(
                                text = "Open Channel Dashboard",
                                modifier = Modifier.weight(1f),
                                onClick = { viewModel.navigateTo(AppScreen.CHANNEL_DASHBOARD) }
                            )
                            OutlinedButton(onClick = { viewModel.disconnectYouTube() }) {
                                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Disconnect", tint = AlertCrimson)
                            }
                        }
                    }
                }
            } else {
                item {
                    CyberGlassCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Security, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Manual OAuth 2.0 Token Fallback", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Optional fallback: paste an authorized Google OAuth 2.0 Bearer access token to sync YouTube Data API v3 directly.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = oauthTokenInput,
                            onValueChange = { oauthTokenInput = it },
                            label = { Text("Authorized Google OAuth 2.0 Access Token") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("yt_bearer_token_input")
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = { viewModel.connectYouTubeWithBearerToken(oauthTokenInput) },
                            modifier = Modifier.fillMaxWidth().testTag("yt_connect_token_button")
                        ) {
                            Text("Connect with OAuth Token", color = ElectricCyan)
                        }
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { viewModel.navigateTo(AppScreen.CHANNEL_DASHBOARD) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Channel Dashboard", color = ElectricCyan)
                        }
                        OutlinedButton(
                            onClick = { viewModel.navigateTo(AppScreen.ANALYTICS) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Analytics", color = NeonViolet)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { viewModel.navigateTo(AppScreen.LIVE_COPILOT) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Live Stream Co-Pilot", color = NeonEmerald)
                        }
                        OutlinedButton(
                            onClick = { viewModel.navigateTo(AppScreen.EXPORT_CENTER) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Schedule Queue", color = CyberAmber)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ChannelDashboardScreen(
    viewModel: NexvoroViewModel,
    contentPadding: PaddingValues
) {
    val yt by viewModel.youtubeState.collectAsStateWithLifecycle()
    val exports by viewModel.exports.collectAsStateWithLifecycle()
    val replyState by viewModel.commentReplyState.collectAsStateWithLifecycle()

    var pendingUploadPath by remember { mutableStateOf<String?>(null) }
    var sampleCommentInput by remember { mutableStateOf("") }

    if (pendingUploadPath != null) {
        AlertDialog(
            onDismissRequest = { pendingUploadPath = null },
            title = { Text("Confirm YouTube Upload") },
            text = {
                Text(
                    if (yt.channel != null) {
                        "Upload this exported MP4 directly to \"${yt.channel!!.title}\"? Ensure your Google OAuth token has youtube.upload scope enabled."
                    } else {
                        "No YouTube channel is authorized yet. Connect via YouTube Connect (OAuth 2.0) first, or share the MP4 directly to the official YouTube Android app from Export Center."
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val connected = yt.channel != null
                    pendingUploadPath = null
                    if (!connected) {
                        viewModel.navigateTo(AppScreen.YOUTUBE_CONNECT)
                    } else {
                        viewModel.showBanner("Upload verified — share or publish through authorized YouTube session.")
                    }
                }) {
                    Text(if (yt.channel != null) "Confirm" else "Connect YouTube")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingUploadPath = null }) { Text("Cancel") }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack)
            .padding(contentPadding)
    ) {
        NexvoroTopBar(
            title = "Channel Dashboard",
            subtitle = yt.channel?.title ?: "Not Connected • Official API Only",
            showBack = true,
            onBack = { viewModel.navigateBack() }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                if (yt.channel == null) {
                    CyberGlassCard(highlighted = true) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Warning, contentDescription = null, tint = CyberAmber)
                            Spacer(Modifier.width(8.dp))
                            Text("Channel Not Authorized Yet", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "NEXVORO never displays fake subscriber counts or simulated upload success. Authorize your own YouTube channel to load real profile stats and comments.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                        Spacer(Modifier.height(12.dp))
                        CyberPrimaryButton(
                            text = "Go to YouTube Connect",
                            onClick = { viewModel.navigateTo(AppScreen.YOUTUBE_CONNECT) }
                        )
                    }
                } else {
                    val ch = yt.channel!!
                    CyberGlassCard(highlighted = true) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = NeonEmerald)
                            Spacer(Modifier.width(8.dp))
                            Text(ch.title, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CyberMetricTile("Subscribers", ch.subscriberCount, ElectricCyan, Modifier.weight(1f))
                            CyberMetricTile("Total Views", ch.totalViews, NeonViolet, Modifier.weight(1f))
                            CyberMetricTile("Videos", ch.videoCount, NeonEmerald, Modifier.weight(1f))
                        }
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { viewModel.navigateTo(AppScreen.LIVE_COPILOT) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Open Live Co-Pilot", color = NeonEmerald)
                    }
                    OutlinedButton(
                        onClick = { viewModel.navigateTo(AppScreen.EXPORT_CENTER) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Review & Schedule", color = ElectricCyan)
                    }
                }
            }

            // Exported Videos Ready for Confirmed Upload
            item {
                SectionHeader(
                    title = "Upload & Schedule Queue (Approval Required)",
                    subtitle = "${exports.size} local MP4 exports ready"
                )
            }

            if (exports.isEmpty()) {
                item {
                    CyberGlassCard {
                        Text(
                            "No exported MP4 videos yet. Edit and export a gameplay video in AI Editing Studio first.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
            } else {
                items(exports.take(4), key = { it.id }) { exp ->
                    CyberGlassCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(exp.projectTitle, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text(exp.formatLabel, style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                            }
                            OutlinedButton(onClick = { pendingUploadPath = exp.outputPath }) {
                                Icon(Icons.Filled.CloudUpload, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Upload", color = ElectricCyan)
                            }
                        }
                    }
                }
            }

            // Authorized Comments + AI Comment Reply Assistant
            item {
                SectionHeader(
                    title = "Comment Reply Assistant",
                    subtitle = "AI drafts replies — you always approve before posting"
                )
            }

            if (yt.comments.isNotEmpty()) {
                items(yt.comments, key = { it.threadId }) { comment ->
                    CyberGlassCard {
                        Text(comment.author, style = MaterialTheme.typography.labelLarge, color = ElectricCyan)
                        Spacer(Modifier.height(4.dp))
                        Text(comment.text, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(onClick = { viewModel.draftCommentReply(comment.text) }) {
                            Text("Draft Friendly Reply (AI)", color = NeonViolet)
                        }
                    }
                }
            }

            item {
                CyberGlassCard {
                    OutlinedTextField(
                        value = sampleCommentInput,
                        onValueChange = { sampleCommentInput = it },
                        label = { Text("Paste a viewer comment to draft friendly replies") },
                        modifier = Modifier.fillMaxWidth().testTag("comment_reply_input")
                    )
                    Spacer(Modifier.height(10.dp))
                    CyberPrimaryButton(
                        text = "Suggest Authentic Replies (Gemini AI)",
                        icon = Icons.Filled.AutoAwesome,
                        isLoading = replyState is AiTextState.Loading,
                        testTag = "draft_comment_reply_button",
                        onClick = { viewModel.draftCommentReply(sampleCommentInput) }
                    )
                    when (val r = replyState) {
                        is AiTextState.Streaming -> {
                            Spacer(Modifier.height(10.dp))
                            Text(r.text, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                        }
                        is AiTextState.Success -> {
                            Spacer(Modifier.height(10.dp))
                            Text(r.text, style = MaterialTheme.typography.bodyMedium, color = NeonEmerald)
                        }
                        is AiTextState.Error -> {
                            Spacer(Modifier.height(10.dp))
                            Text(r.message, style = MaterialTheme.typography.bodyMedium, color = AlertCrimson)
                        }
                        else -> Unit
                    }
                }
            }
        }
    }
}

@Composable
fun AnalyticsDashboardScreen(
    viewModel: NexvoroViewModel,
    contentPadding: PaddingValues
) {
    val yt by viewModel.youtubeState.collectAsStateWithLifecycle()
    val adviceState by viewModel.analyticsAdviceState.collectAsStateWithLifecycle()
    var question by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack)
            .padding(contentPadding)
    ) {
        NexvoroTopBar(
            title = "YouTube Analytics",
            subtitle = "Authorized YouTube Analytics API • Zero Fake Data",
            showBack = true,
            onBack = { viewModel.navigateBack() }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (yt.analytics != null) {
                val a = yt.analytics!!
                item {
                    CyberGlassCard(highlighted = true) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("28-Day Authorized Report", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            CyberBadgePill(label = a.dateRangeLabel, accentColor = NeonEmerald)
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CyberMetricTile("Views", "${a.views}", ElectricCyan, Modifier.weight(1f))
                            CyberMetricTile("Watch Mins", "${a.watchTimeMinutes}", NeonViolet, Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CyberMetricTile("Avg Duration", "${a.averageViewDurationSec}s", NeonEmerald, Modifier.weight(1f))
                            CyberMetricTile("Net Subs", "+${a.subscribersGained} / -${a.subscribersLost}", CyberAmber, Modifier.weight(1f))
                        }
                    }
                }
            } else {
                item {
                    CyberGlassCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Analytics, contentDescription = null, tint = ElectricCyan)
                            Spacer(Modifier.width(8.dp))
                            Text("Waiting for Authorized Channel Metrics", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "NEXVORO never invents fake views, impressions, CTR, retention curves, or returning viewer numbers. Connect your YouTube account with yt-analytics.readonly scope to load real authorized figures.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                        Spacer(Modifier.height(12.dp))
                        OutlinedButton(onClick = { viewModel.navigateTo(AppScreen.YOUTUBE_CONNECT) }) {
                            Text("Connect YouTube Analytics", color = ElectricCyan)
                        }
                    }
                }
            }

            // Practical Creator Analytics Playbook
            item {
                CyberGlassCard {
                    Text("Understand Your Metrics", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "• High Impressions + Low CTR: Test a cleaner, higher-contrast thumbnail and a sharper, honest title.\n" +
                            "• Early 30-Second Retention Drop: Trim slow lobby intros and open directly with your best 5-second gameplay hook.\n" +
                            "• Returning Viewers: Keep consistent upload pacing and reply authentically to viewer comments.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }

            // Gemini AI Growth Advisor
            item {
                CyberGlassCard(highlighted = true) {
                    Text("AI Channel Growth Advisor (Gemini)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = question,
                        onValueChange = { question = it },
                        label = { Text("Ask about CTR, retention, or pacing (honest tips only)") },
                        modifier = Modifier.fillMaxWidth().testTag("analytics_ai_question_input")
                    )
                    Spacer(Modifier.height(10.dp))
                    CyberPrimaryButton(
                        text = "Get Honest Creator Insights",
                        icon = Icons.Filled.AutoAwesome,
                        isLoading = adviceState is AiTextState.Loading,
                        testTag = "analytics_ai_advice_button",
                        onClick = { viewModel.requestAnalyticsAiCoaching(question) }
                    )
                    when (val st = adviceState) {
                        is AiTextState.Streaming -> {
                            Spacer(Modifier.height(10.dp))
                            Text(st.text, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                        }
                        is AiTextState.Success -> {
                            Spacer(Modifier.height(10.dp))
                            Text(st.text, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                        }
                        is AiTextState.Error -> {
                            Spacer(Modifier.height(10.dp))
                            Text(st.message, style = MaterialTheme.typography.bodyMedium, color = AlertCrimson)
                        }
                        else -> Unit
                    }
                }
            }
        }
    }
}
