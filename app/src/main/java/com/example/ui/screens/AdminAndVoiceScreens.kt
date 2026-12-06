package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.ScreenShare
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.ai.NexvoroActionType
import com.example.data.local.NexvoroVoiceProfile
import com.example.data.media.NexvoroInlineSpeechController
import com.example.data.media.NexvoroVoiceHelper
import com.example.data.media.TtsVoiceOption
import com.example.data.media.WakeWordResult
import com.example.data.media.formatFileSize
import com.example.data.youtube.FOUNDER_ADMIN_EMAIL
import com.example.ui.AppScreen
import com.example.ui.NexvoroViewModel
import com.example.ui.components.CyberBadgePill
import com.example.ui.components.CyberGlassCard
import com.example.ui.components.CyberMetricTile
import com.example.ui.components.CyberPrimaryButton
import com.example.ui.components.NexvoroTopBar
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.CyberAmber
import com.example.ui.theme.CyberMagenta
import com.example.ui.theme.CyberSurfaceElevated
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val VOICE_STUDIO_LANGUAGES = listOf(
    "English" to "en-US",
    "Bengali" to "bn-IN",
    "Hindi" to "hi-IN",
    "Spanish" to "es-ES",
    "Arabic" to "ar-SA",
    "French" to "fr-FR",
    "Japanese" to "ja-JP",
    "German" to "de-DE"
)

@Composable
fun AdminPanelScreen(
    viewModel: NexvoroViewModel,
    contentPadding: PaddingValues
) {
    val googleAccount by viewModel.signedInGoogleAccount.collectAsStateWithLifecycle()
    val yt by viewModel.youtubeState.collectAsStateWithLifecycle()
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val exports by viewModel.exports.collectAsStateWithLifecycle()
    val docs by viewModel.savedDocuments.collectAsStateWithLifecycle()
    val schedules by viewModel.scheduledPublishes.collectAsStateWithLifecycle()
    val webSearchEnabled by viewModel.nexvoroWebSearchEnabled.collectAsStateWithLifecycle()
    val cacheBytes by viewModel.cacheSizeBytes.collectAsStateWithLifecycle()
    val settings by viewModel.userSettings.collectAsStateWithLifecycle()
    val isAdultOrFounder by viewModel.isAgeAdultOrFounder.collectAsStateWithLifecycle()
    val matureModeActive by viewModel.effectiveMatureModeEnabled.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = context as? Activity

    var birthYearInput by remember(settings.birthYear) {
        mutableStateOf(if (settings.birthYear > 0) settings.birthYear.toString() else "")
    }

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
            title = "Founder Admin & Age Gate",
            subtitle = "Owner Controls (PS PARTHIB) & 18+ Verification",
            showBack = true,
            onBack = { viewModel.navigateBack() }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Verified Founder Admin Card (or Google Sign-In Gate)
            item {
                if (googleAccount == null || !googleAccount!!.isFounderAdmin) {
                    CyberGlassCard(highlighted = true) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(NeonViolet.copy(alpha = 0.2f))
                                    .border(1.5.dp, ElectricCyan, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Filled.Lock, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(28.dp))
                            }
                            Spacer(Modifier.height(10.dp))
                            Text("Founder Admin Panel Locked", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                if (googleAccount != null) {
                                    "Signed in as ${googleAccount!!.email}. Only the verified Founder Google account ($FOUNDER_ADMIN_EMAIL) can unlock Free Unlimited Admin access."
                                } else {
                                    "Sign in with Google using the verified Founder account ($FOUNDER_ADMIN_EMAIL) to unlock Free Unlimited NEXVORO AI quotas, Auto-Verified 18+ Adult status, and Admin controls."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(14.dp))
                            CyberPrimaryButton(
                                text = "Sign in with Google (Founder Verify)",
                                icon = Icons.Filled.VerifiedUser,
                                isLoading = yt.isLoading,
                                testTag = "admin_google_signin_button",
                                onClick = {
                                    if (activity != null) {
                                        viewModel.startOneTapGoogleYouTubeConnect(activity) { sender ->
                                            consentLauncher.launch(IntentSenderRequest.Builder(sender).build())
                                        }
                                    }
                                }
                            )
                            if (yt.errorMessage.isNotBlank()) {
                                Spacer(Modifier.height(8.dp))
                                Text(yt.errorMessage, style = MaterialTheme.typography.bodySmall, color = AlertCrimson, textAlign = TextAlign.Center)
                            }
                        }
                    }
                } else {
                    val admin = googleAccount!!
                    CyberGlassCard(highlighted = true) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (admin.photoUrl.isNotBlank()) {
                                AsyncImage(
                                    model = admin.photoUrl,
                                    contentDescription = "Founder avatar",
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(CircleShape)
                                        .border(1.5.dp, NeonEmerald, CircleShape),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(CircleShape)
                                        .background(NeonEmerald.copy(alpha = 0.2f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = NeonEmerald, modifier = Modifier.size(30.dp))
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(admin.displayName.ifBlank { "PS PARTHIB" }, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                                Text(admin.email, style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
                                Spacer(Modifier.height(4.dp))
                                CyberBadgePill(label = "VERIFIED FOUNDER • FREE UNLIMITED", accentColor = NeonEmerald)
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "Daily Free Tier limits (AI analysis, NEXVORO Auto-Edit, 9:16 Shorts) are automatically unlocked free for PS PARTHIB, and 18+ Adult Creator Mode is pre-verified.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }

            // 2. Age Verification & 18+ Mature Creator / Roast Mode Card
            item {
                CyberGlassCard(highlighted = matureModeActive) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Shield, contentDescription = null, tint = if (isAdultOrFounder) NeonEmerald else CyberAmber)
                            Spacer(Modifier.width(8.dp))
                            Text("Age Verification & 18+ Mode", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        }
                        CyberBadgePill(
                            label = when {
                                googleAccount?.isFounderAdmin == true -> "FOUNDER 18+"
                                settings.ageVerified && settings.isAdult18Plus -> "VERIFIED 18+"
                                settings.ageVerified && !settings.isAdult18Plus -> "UNDER 18 SAFE"
                                else -> "UNVERIFIED"
                            },
                            accentColor = when {
                                isAdultOrFounder -> NeonEmerald
                                settings.ageVerified -> AlertCrimson
                                else -> CyberAmber
                            }
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Minors (<18) remain locked in strict Safe Mode. Verified 18+ adults and Founder Admin can toggle 18+ Mature Creator Mode for edgy adult roast humor, broadcast censor-bleep SFX, and mature general/news research (core Play & legal safety laws always apply).",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )

                    if (googleAccount?.isFounderAdmin != true) {
                        Spacer(Modifier.height(10.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = birthYearInput,
                                onValueChange = { txt -> birthYearInput = txt.filter { it.isDigit() }.take(4) },
                                label = { Text("Birth Year (e.g. 2004)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f).testTag("age_birth_year_input")
                            )
                            OutlinedButton(
                                onClick = {
                                    val yr = birthYearInput.toIntOrNull() ?: 0
                                    viewModel.submitBirthYearAgeVerification(yr)
                                },
                                modifier = Modifier.testTag("age_verify_submit_button")
                            ) {
                                Text("Verify", color = ElectricCyan)
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("18+ Mature Creator & Roast Mode", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                            Text(
                                if (isAdultOrFounder) "Unlocks 18+ roast memes, censor-bleep SFX & adult research"
                                else "Verify age 18+ above or sign in as Founder Admin to unlock",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                        Switch(
                            checked = matureModeActive,
                            enabled = isAdultOrFounder,
                            onCheckedChange = { viewModel.setMatureCreatorMode(it) },
                            modifier = Modifier.testTag("mature_creator_mode_switch"),
                            colors = SwitchDefaults.colors(checkedThumbColor = VoidBlack, checkedTrackColor = CyberMagenta)
                        )
                    }
                }
            }

            // 3. Founder-Only System Dashboard (only visible when verified Founder is signed in)
            if (googleAccount?.isFounderAdmin == true) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CyberMetricTile("Projects", "${projects.size}", ElectricCyan, Modifier.weight(1f))
                        CyberMetricTile("Exports", "${exports.size}", NeonViolet, Modifier.weight(1f))
                        CyberMetricTile("Timers", "${schedules.size}", NeonEmerald, Modifier.weight(1f))
                        CyberMetricTile("Docs", "${docs.size}", CyberAmber, Modifier.weight(1f))
                    }
                }

                item {
                    CyberGlassCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("YouTube Channel Link", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            CyberBadgePill(
                                label = if (yt.channel != null) "CONNECTED" else "NOT LINKED",
                                accentColor = if (yt.channel != null) NeonEmerald else CyberAmber
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            yt.channel?.let { "${it.title} • ${it.subscriberCount} subs • ${it.videoCount} videos" }
                                ?: "Tap below to grant YouTube permissions with one tap.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    if (activity != null) {
                                        viewModel.startOneTapGoogleYouTubeConnect(activity) { sender ->
                                            consentLauncher.launch(IntentSenderRequest.Builder(sender).build())
                                        }
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Re-Sync YouTube", color = ElectricCyan)
                            }
                            OutlinedButton(onClick = { viewModel.disconnectYouTube() }) {
                                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign out", tint = AlertCrimson)
                            }
                        }
                    }
                }

                item {
                    CyberGlassCard {
                        Text("Admin System Controls", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("NEXVORO Live News & Web Search", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                                Text("Browse live Google News, DuckDuckGo & Wikipedia", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            }
                            Switch(
                                checked = webSearchEnabled,
                                onCheckedChange = { viewModel.toggleNexvoroWebSearch() },
                                colors = SwitchDefaults.colors(checkedThumbColor = VoidBlack, checkedTrackColor = ElectricCyan)
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Strict \"Hey Nexvoro\" Wake-Word Guard", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                                Text("Only reply when called Hey Nexvoro / Nexvoro", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            }
                            Switch(
                                checked = settings.wakeWordOnlyEnabled,
                                onCheckedChange = { viewModel.setWakeWordOnly(it) },
                                colors = SwitchDefaults.colors(checkedThumbColor = VoidBlack, checkedTrackColor = NeonEmerald)
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Temp Cache: ${formatFileSize(cacheBytes)}", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                            OutlinedButton(onClick = { viewModel.clearCache() }) {
                                Icon(Icons.Filled.DeleteSweep, contentDescription = null, tint = CyberAmber, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Clear Cache", color = CyberAmber)
                            }
                        }
                    }
                }

                item {
                    CyberGlassCard {
                        Text("Quick Admin Launchers", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { viewModel.navigateTo(AppScreen.VOICE_STUDIO) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.GraphicEq, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("NEXVORO Live", color = ElectricCyan)
                            }
                            OutlinedButton(
                                onClick = { viewModel.navigateTo(AppScreen.LIVE_COPILOT) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.LiveTv, contentDescription = null, tint = CyberMagenta, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Live Auto-Chat", color = CyberMagenta)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { viewModel.navigateTo(AppScreen.EXPORT_CENTER) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.Schedule, contentDescription = null, tint = NeonEmerald, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Publish Timers", color = NeonEmerald)
                            }
                            OutlinedButton(
                                onClick = { viewModel.navigateTo(AppScreen.NEXVORO_HUB) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.Psychology, contentDescription = null, tint = NeonViolet, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("NEXVORO Chat", color = NeonViolet)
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
fun VoiceConversationScreen(
    viewModel: NexvoroViewModel,
    contentPadding: PaddingValues
) {
    val messages by viewModel.nexvoroMessages.collectAsStateWithLifecycle()
    val isThinking by viewModel.nexvoroThinking.collectAsStateWithLifecycle()
    val speakEvent by viewModel.nexvoroSpeakEvent.collectAsStateWithLifecycle()
    val settings by viewModel.userSettings.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var selectedLangIdx by remember { mutableIntStateOf(0) } // Default English
    var isSpeaking by remember { mutableStateOf(false) }
    var showVoiceLab by remember { mutableStateOf(false) }
    var wakeNotice by remember { mutableStateOf("") }
    var liveVisualPreview by remember { mutableStateOf<Bitmap?>(null) }
    var liveVisualLabel by remember { mutableStateOf("") }
    var installedVoices by remember { mutableStateOf<List<TtsVoiceOption>>(emptyList()) }

    var customPitch by remember(settings.voicePitch) { mutableFloatStateOf(settings.voicePitch) }
    var customRate by remember(settings.voiceRate) { mutableFloatStateOf(settings.voiceRate) }

    var ttsEngine by remember { mutableStateOf<TextToSpeech?>(null) }

    // Headless zero-popup background SpeechRecognizer controller with instant barge-in interrupt!
    val speechController = remember(context) {
        NexvoroInlineSpeechController(
            context = context,
            onSpeechBargeIn = {
                ttsEngine?.stop()
                isSpeaking = false
            },
            onFinalTranscript = { rawTranscript ->
                when (val res = viewModel.handleSpokenVoiceUtterance(rawTranscript)) {
                    is WakeWordResult.Accepted -> {
                        wakeNotice = ""
                    }
                    is WakeWordResult.IgnoredOtherName -> {
                        wakeNotice = "Ignored \"${res.detectedName}\" — call me Nexvoro AI!"
                    }
                    is WakeWordResult.IgnoredNoWakeWord -> {
                        wakeNotice = "Background active — say \"Hey Nexvoro\" to wake me"
                    }
                }
            }
        )
    }

    val isMicListening by speechController.isListening.collectAsStateWithLifecycle()
    val rawAudioLevel by speechController.audioLevel.collectAsStateWithLifecycle()
    val partialTranscript by speechController.partialText.collectAsStateWithLifecycle()
    val micStatus by speechController.statusMessage.collectAsStateWithLifecycle()

    fun startSilentBackgroundMic() {
        val (_, bcp47) = VOICE_STUDIO_LANGUAGES[selectedLangIdx]
        ttsEngine?.stop()
        speechController.startListening(localeTag = bcp47, continuous = true)
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startSilentBackgroundMic()
        } else {
            viewModel.showBanner("Allow Microphone permission to run silent background voice listening.")
        }
    }

    fun toggleSilentMic() {
        if (isMicListening) {
            speechController.stopListening()
        } else {
            val hasPerm = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (hasPerm) {
                startSilentBackgroundMic()
            } else {
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    // Zero-permission Screen Share / Screenshot Troubleshooter
    val screenSharePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    android.graphics.BitmapFactory.decodeStream(stream)
                }
            }.getOrNull()?.let { bmp ->
                liveVisualPreview = bmp
                liveVisualLabel = "Shared Screen"
                speechController.pauseForAiSpeech()
                viewModel.sendLiveVisualFixCommand(
                    bitmap = bmp,
                    spokenPrompt = "NEXVORO, inspect this screen I just shared. Tell me what is happening and give me step-by-step live instructions to fix any issue.",
                    sourceLabel = "Live Shared Screen"
                )
            }
        }
    }

    // Zero-permission Live Camera Eye Troubleshooter (uses system camera preview intent, no CAMERA permission!)
    val cameraEyeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bmp ->
        if (bmp != null) {
            liveVisualPreview = bmp
            liveVisualLabel = "Live Camera Eye"
            speechController.pauseForAiSpeech()
            viewModel.sendLiveVisualFixCommand(
                bitmap = bmp,
                spokenPrompt = "NEXVORO, look through my live camera view and explain what you see or how to fix this problem step-by-step.",
                sourceLabel = "Live Camera Eye"
            )
        }
    }

    DisposableEffect(context) {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                NexvoroVoiceHelper.applyVoiceSettings(engine, settings, "en-US")
                installedVoices = NexvoroVoiceHelper.listInstalledVoicesForLocale(engine, "en-US")
                engine?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        isSpeaking = true
                        speechController.pauseForAiSpeech()
                    }

                    override fun onDone(utteranceId: String?) {
                        isSpeaking = false
                        speechController.resumeAfterAiSpeechIfContinuous()
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        isSpeaking = false
                        speechController.resumeAfterAiSpeechIfContinuous()
                    }
                })
            }
        }
        ttsEngine = engine
        onDispose {
            speechController.release()
            runCatching { engine.stop() }
            runCatching { engine.shutdown() }
        }
    }

    LaunchedEffect(isThinking) {
        if (isThinking) {
            speechController.pauseForAiSpeech()
        }
    }

    LaunchedEffect(speakEvent, settings) {
        val ev = speakEvent ?: return@LaunchedEffect
        runCatching {
            NexvoroVoiceHelper.applyVoiceSettings(ttsEngine, settings, ev.localeTag)
            ttsEngine?.speak(ev.text, TextToSpeech.QUEUE_FLUSH, null, "nexvoro_live_tts")
        }
        viewModel.consumeNexvoroSpeakEvent()
    }

    LaunchedEffect(selectedLangIdx, ttsEngine) {
        val (_, bcp47) = VOICE_STUDIO_LANGUAGES[selectedLangIdx]
        installedVoices = NexvoroVoiceHelper.listInstalledVoicesForLocale(ttsEngine, bcp47)
    }

    val lastUserMsg = messages.lastOrNull { it.isUser }
    val lastNexvoroMsg = messages.lastOrNull { !it.isUser }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack)
            .padding(contentPadding)
    ) {
        NexvoroTopBar(
            title = "NEXVORO Live",
            subtitle = "Voice + Text Chat • Live Screen/Camera Fix",
            showBack = true,
            onBack = {
                speechController.stopListening()
                ttsEngine?.stop()
                viewModel.navigateBack()
            },
            actions = {
                IconButton(
                    onClick = { showVoiceLab = !showVoiceLab },
                    modifier = Modifier.testTag("voice_lab_toggle_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Tune,
                        contentDescription = "Voice Customizer",
                        tint = if (showVoiceLab) CyberAmber else ElectricCyan
                    )
                }
            }
        )

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 1. Voice Profile Quick Selector (Deep Male, Creator Male, Natural Female, Custom)
            item {
                Column(modifier = Modifier.fillMaxWidth()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(NexvoroVoiceProfile.entries) { profile ->
                            FilterChip(
                                selected = settings.voiceProfile == profile,
                                onClick = {
                                    viewModel.updateVoiceProfile(profile)
                                    if (profile == NexvoroVoiceProfile.CUSTOM) showVoiceLab = true
                                },
                                label = { Text(profile.displayName, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = NeonViolet.copy(alpha = 0.25f),
                                    selectedLabelColor = ElectricCyan
                                )
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(VOICE_STUDIO_LANGUAGES.size) { idx ->
                            val (name, _) = VOICE_STUDIO_LANGUAGES[idx]
                            FilterChip(
                                selected = selectedLangIdx == idx,
                                onClick = {
                                    selectedLangIdx = idx
                                    if (isMicListening) {
                                        startSilentBackgroundMic()
                                    }
                                },
                                label = { Text(name, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ElectricCyan.copy(alpha = 0.2f),
                                    selectedLabelColor = ElectricCyan
                                )
                            )
                        }
                    }
                }
            }

            // 2. Expandable Custom Voice Lab (Pitch / Speed / Phone Voice Picker + Test)
            item {
                AnimatedVisibility(visible = showVoiceLab) {
                    CyberGlassCard(highlighted = true) {
                        Text("NEXVORO Voice Lab & Tone Match", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Tune Male, Natural Female, or Custom pitch/speed to match your personal speaking cadence. (Note: On-device Android TTS tunes pitch, speed, and installed phone voices; zero-cloud phone mode does not clone raw voiceprints.)",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                        Spacer(Modifier.height(8.dp))
                        Text("Pitch: ${String.format(Locale.US, "%.2f", customPitch)}", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                        Slider(
                            value = customPitch,
                            onValueChange = { customPitch = it },
                            valueRange = 0.65f..1.35f,
                            onValueChangeFinished = {
                                viewModel.updateVoiceTuning(customPitch, customRate, settings.selectedTtsVoiceName)
                            },
                            colors = SliderDefaults.colors(thumbColor = ElectricCyan, activeTrackColor = ElectricCyan)
                        )
                        Text("Speed: ${String.format(Locale.US, "%.2fx", customRate)}", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                        Slider(
                            value = customRate,
                            onValueChange = { customRate = it },
                            valueRange = 0.75f..1.35f,
                            onValueChangeFinished = {
                                viewModel.updateVoiceTuning(customPitch, customRate, settings.selectedTtsVoiceName)
                            },
                            colors = SliderDefaults.colors(thumbColor = NeonViolet, activeTrackColor = NeonViolet)
                        )
                        if (installedVoices.isNotEmpty()) {
                            Text("Installed Device Voices", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                            Spacer(Modifier.height(4.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                installedVoices.take(6).forEach { opt ->
                                    FilterChip(
                                        selected = settings.selectedTtsVoiceName == opt.voiceName,
                                        onClick = {
                                            viewModel.updateVoiceTuning(customPitch, customRate, opt.voiceName)
                                        },
                                        label = { Text(opt.label, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = {
                                val (_, bcp47) = VOICE_STUDIO_LANGUAGES[selectedLangIdx]
                                NexvoroVoiceHelper.applyVoiceSettings(ttsEngine, settings, bcp47)
                                ttsEngine?.speak(
                                    "NEXVORO online. My owner is PS Parthib. Ready for live voice and screen troubleshooting.",
                                    TextToSpeech.QUEUE_FLUSH,
                                    null,
                                    "nexvoro_voice_test"
                                )
                            },
                            modifier = Modifier.fillMaxWidth().testTag("voice_lab_test_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, tint = NeonEmerald, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Test NEXVORO Voice Now", color = NeonEmerald)
                        }
                    }
                }
            }

            // 3. Silky 60fps Lag-Free Kinetic Fluid Energy Orb (NO Google Popup Dialog!)
            item {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    NexvoroKineticMicOrb(
                        isListening = isMicListening,
                        isSpeaking = isSpeaking,
                        isThinking = isThinking,
                        audioLevel = rawAudioLevel,
                        onToggleMic = { toggleSilentMic() }
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = when {
                            partialTranscript.isNotBlank() -> "\"$partialTranscript\""
                            wakeNotice.isNotBlank() -> wakeNotice
                            isThinking -> "NEXVORO is browsing & preparing your answer..."
                            isSpeaking -> "NEXVORO is speaking — tap orb to interrupt"
                            isMicListening -> micStatus
                            else -> "Tap orb to listen silently in background (No Google popup)"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (wakeNotice.isNotBlank()) CyberAmber else ElectricCyan,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (settings.wakeWordOnlyEnabled) "Wake-Word: \"Hey Nexvoro\" Only" else "Direct Listen (Tap to Interrupt)",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                        Switch(
                            checked = settings.wakeWordOnlyEnabled,
                            onCheckedChange = { viewModel.setWakeWordOnly(it) },
                            modifier = Modifier.testTag("live_wake_word_switch"),
                            colors = SwitchDefaults.colors(checkedThumbColor = VoidBlack, checkedTrackColor = NeonEmerald)
                        )
                    }
                }
            }

            // 4. Live Screen Share & Live Camera Troubleshooting Buttons
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            screenSharePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.weight(1f).testTag("live_share_screen_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Filled.ScreenShare, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Share Screen Fix", color = ElectricCyan, style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = { cameraEyeLauncher.launch(null) },
                        modifier = Modifier.weight(1f).testTag("live_camera_eye_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Filled.CameraAlt, contentDescription = null, tint = NeonViolet, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Camera Eye Fix", color = NeonViolet, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            // Optional Live Shared Visual Frame Preview
            if (liveVisualPreview != null) {
                item {
                    CyberGlassCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(
                                bitmap = liveVisualPreview!!.asImageBitmap(),
                                contentDescription = "Live shared screen or camera frame",
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(RoundedCornerShape(10.dp)),
                                contentScale = ContentScale.Crop
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                CyberBadgePill(label = liveVisualLabel.uppercase(Locale.US), accentColor = NeonEmerald)
                                Spacer(Modifier.height(4.dp))
                                Text("NEXVORO inspected this live frame for errors & fixes.", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            }
                        }
                    }
                }
            }

            // 5. Live Transcript & Action Card
            item {
                CyberGlassCard(highlighted = true) {
                    if (lastUserMsg != null) {
                        Text("You said:", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                        Text(lastUserMsg.text, style = MaterialTheme.typography.bodyMedium, color = TextPrimary, maxLines = 2)
                        Spacer(Modifier.height(8.dp))
                    }
                    Text("NEXVORO AI:", style = MaterialTheme.typography.labelSmall, color = NeonViolet)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = lastNexvoroMsg?.text ?: "Tap the kinetic orb and say \"Nexvoro\" in English, Bengali, Hindi, or any language — or share a screen/camera photo for live fixes.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary,
                        maxLines = 8
                    )
                    if (lastNexvoroMsg != null && lastNexvoroMsg.action != NexvoroActionType.NONE) {
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = {
                                speechController.stopListening()
                                ttsEngine?.stop()
                                viewModel.executeNexvoroAction(lastNexvoroMsg.action, lastNexvoroMsg.suggestedScheduleHours)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Filled.Bolt, contentDescription = null, tint = NeonEmerald, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(lastNexvoroMsg.actionNote.ifBlank { lastNexvoroMsg.action.label }, color = NeonEmerald)
                        }
                    }
                }
            }
        }

        // Unified Text Chat Bar right inside NEXVORO Live (Chat OR Voice anytime!)
        var liveChatInput by remember { mutableStateOf("") }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(CyberSurfaceElevated)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = liveChatInput,
                onValueChange = { liveChatInput = it },
                placeholder = { Text("Type to chat, code, or generate image/video...", style = MaterialTheme.typography.bodySmall) },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("live_inline_chat_input")
            )
            IconButton(
                onClick = {
                    val text = liveChatInput.trim()
                    if (text.isNotBlank()) {
                        speechController.stopListening()
                        viewModel.sendNexvoroCommand(text, channel = "CHAT")
                        liveChatInput = ""
                    }
                },
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(ElectricCyan.copy(alpha = 0.22f))
                    .testTag("live_inline_chat_send_btn")
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send chat message", tint = ElectricCyan)
            }
        }
    }
}

/**
 * Silky-smooth 60fps lag-free custom kinetic audio visualizer orb.
 * All animation reads happen inside Canvas DrawScope to avoid recomposing parent layouts.
 */
@Composable
fun NexvoroKineticMicOrb(
    isListening: Boolean,
    isSpeaking: Boolean,
    isThinking: Boolean,
    audioLevel: Float,
    onToggleMic: () -> Unit
) {
    val smoothLevel by animateFloatAsState(
        targetValue = when {
            isSpeaking -> 0.65f
            isListening -> audioLevel.coerceIn(0.08f, 1f)
            isThinking -> 0.35f
            else -> 0.04f
        },
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 220f),
        label = "kineticAudioLevel"
    )

    val infinite = rememberInfiniteTransition(label = "kineticPhase")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wavePhase"
    )

    val primaryColor = when {
        isSpeaking -> NeonEmerald
        isListening -> ElectricCyan
        isThinking -> NeonViolet
        else -> ElectricCyan.copy(alpha = 0.6f)
    }

    Box(
        modifier = Modifier
            .size(196.dp)
            .clip(CircleShape)
            .clickable(onClick = onToggleMic)
            .testTag("voice_studio_mic_orb"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val baseRadius = size.minDimension * 0.32f
            val dynamicBoost = baseRadius * 0.38f * smoothLevel

            // 1. Soft atmospheric radial aura
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryColor.copy(alpha = 0.35f + 0.25f * smoothLevel),
                        NeonViolet.copy(alpha = 0.16f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = baseRadius + dynamicBoost + 28.dp.toPx()
                ),
                radius = baseRadius + dynamicBoost + 28.dp.toPx(),
                center = center
            )

            // 2. Smooth 24-ray radial kinetic equalizer bars (zero-lag GPU lines)
            val barCount = 24
            for (i in 0 until barCount) {
                val angle = (i.toFloat() / barCount) * (2f * PI.toFloat()) + phase * 0.35f
                val wave = 0.5f + 0.5f * sin(phase * 2.2f + i * 0.65f)
                val barLen = if (isListening || isSpeaking || isThinking) {
                    (6.dp.toPx() + 26.dp.toPx() * smoothLevel * wave)
                } else {
                    4.dp.toPx()
                }
                val startR = baseRadius + 4.dp.toPx()
                val endR = startR + barLen
                val start = Offset(center.x + cos(angle) * startR, center.y + sin(angle) * startR)
                val end = Offset(center.x + cos(angle) * endR, center.y + sin(angle) * endR)
                drawLine(
                    color = if (i % 2 == 0) primaryColor else NeonViolet.copy(alpha = 0.85f),
                    start = start,
                    end = end,
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // 3. Sleek glowing inner ring
            drawCircle(
                color = CyberSurfaceElevated.copy(alpha = 0.9f),
                radius = baseRadius,
                center = center
            )
            drawCircle(
                color = primaryColor,
                radius = baseRadius,
                center = center,
                style = Stroke(width = 2.6.dp.toPx())
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = when {
                    isSpeaking -> Icons.Filled.GraphicEq
                    isListening -> Icons.Filled.Mic
                    else -> Icons.Filled.MicOff
                },
                contentDescription = if (isListening) "Stop NEXVORO background mic" else "Start NEXVORO background mic",
                tint = primaryColor,
                modifier = Modifier.size(38.dp)
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = when {
                    isThinking -> "THINKING"
                    isSpeaking -> "SPEAKING"
                    isListening -> "LISTENING"
                    else -> "TAP LIVE"
                },
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = TextPrimary
            )
        }
    }
}
