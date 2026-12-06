package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ai.NexvoroActionType
import com.example.data.local.NexvoroVoiceProfile
import com.example.data.media.NexvoroInlineSpeechController
import com.example.data.media.NexvoroVoiceHelper
import com.example.data.media.SafeBitmapLoader
import com.example.data.media.WakeWordResult
import com.example.ui.AiMediaGenUiState
import com.example.ui.AppScreen
import com.example.ui.AutoEditUiState
import com.example.ui.NexvoroViewModel
import com.example.ui.TranslationUiState
import com.example.ui.components.CyberBadgePill
import com.example.ui.components.CyberGlassCard
import com.example.ui.components.CyberPrimaryButton
import com.example.ui.components.NexvoroAgentPanel
import com.example.ui.components.NexvoroConfirmationBanner
import com.example.ui.components.NexvoroMemoryPanel
import com.example.ui.components.NexvoroSkillsHubPanel
import com.example.ui.components.NexvoroTopBar
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.CyberAmber
import com.example.ui.theme.CyberGlassBorder
import com.example.ui.theme.CyberMagenta
import com.example.ui.theme.CyberSurface
import com.example.ui.theme.CyberSurfaceElevated
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin

private val VOICE_RECOGNITION_LANGUAGES = listOf(
    "English" to "en-US",
    "Bengali" to "bn-IN",
    "Hindi" to "hi-IN",
    "Spanish" to "es-ES",
    "Arabic" to "ar-SA",
    "French" to "fr-FR",
    "Japanese" to "ja-JP",
    "German" to "de-DE"
)

private val TRANSLATOR_TARGET_LANGUAGES = listOf(
    "English", "Bengali", "Hindi", "Hinglish (Roman)", "Spanish",
    "Arabic", "French", "German", "Japanese", "Korean",
    "Portuguese", "Russian", "Tamil", "Telugu", "Urdu", "Chinese"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NexvoroHudScreen(
    viewModel: NexvoroViewModel,
    contentPadding: PaddingValues
) {
    val messages by viewModel.nexvoroMessages.collectAsStateWithLifecycle()
    val isThinking by viewModel.nexvoroThinking.collectAsStateWithLifecycle()
    val autoEditState by viewModel.autoEditState.collectAsStateWithLifecycle()
    val aiMediaGenState by viewModel.aiMediaGenState.collectAsStateWithLifecycle()
    val speakEvent by viewModel.nexvoroSpeakEvent.collectAsStateWithLifecycle()
    val activeProject by viewModel.activeProject.collectAsStateWithLifecycle()
    val webSearchEnabled by viewModel.nexvoroWebSearchEnabled.collectAsStateWithLifecycle()
    val attachment by viewModel.nexvoroAttachment.collectAsStateWithLifecycle()
    val translationState by viewModel.translationState.collectAsStateWithLifecycle()
    val settings by viewModel.userSettings.collectAsStateWithLifecycle()
    val matureModeActive by viewModel.effectiveMatureModeEnabled.collectAsStateWithLifecycle()
    val chatSessions by viewModel.chatSessions.collectAsStateWithLifecycle()
    val activeSessionId by viewModel.activeChatSessionId.collectAsStateWithLifecycle()
    val proCodingMode by viewModel.proCodingModeEnabled.collectAsStateWithLifecycle()
    val allSkills by viewModel.allSkills.collectAsStateWithLifecycle()
    val disabledSkillIds by viewModel.disabledSkillIds.collectAsStateWithLifecycle()
    val pinnedSkillIds by viewModel.pinnedSkillIds.collectAsStateWithLifecycle()
    val savedMemories by viewModel.savedMemories.collectAsStateWithLifecycle()
    val pendingConfirmation by viewModel.pendingConfirmation.collectAsStateWithLifecycle()
    val activeAgentPlan by viewModel.activeAgentPlan.collectAsStateWithLifecycle()
    val isAgentPlanning by viewModel.isAgentPlanning.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    var commandInput by remember { mutableStateOf("") }
    var voiceReplyEnabled by remember { mutableStateOf(true) }
    var selectedMicLangIdx by remember { mutableIntStateOf(0) }
    var showTranslatorPanel by remember { mutableStateOf(false) }
    var showHistoryPanel by remember { mutableStateOf(false) }
    var showSkillsPanel by remember { mutableStateOf(false) }
    var showMemoryPanel by remember { mutableStateOf(false) }
    var showAgentPanel by remember { mutableStateOf(false) }
    var showMediaCreatorPanel by remember { mutableStateOf(false) }
    var mediaCreatorPrompt by remember { mutableStateOf("") }
    var historySearch by remember { mutableStateOf("") }
    var translateInput by remember { mutableStateOf("") }
    var translateTargetLang by remember { mutableStateOf("Bengali") }
    var wakeNotice by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    var ttsEngine by remember { mutableStateOf<TextToSpeech?>(null) }

    // Headless zero-popup inline SpeechRecognizer with instant barge-in interrupt while Nexvoro speaks!
    val speechController = remember(context) {
        NexvoroInlineSpeechController(
            context = context,
            onSpeechBargeIn = {
                ttsEngine?.stop()
            },
            onFinalTranscript = { rawTranscript ->
                when (val res = viewModel.handleSpokenVoiceUtterance(rawTranscript)) {
                    is WakeWordResult.Accepted -> {
                        wakeNotice = ""
                    }
                    is WakeWordResult.IgnoredOtherName -> {
                        wakeNotice = "Ignored \"${res.detectedName}\" — say \"Hey Nexvoro\"!"
                    }
                    is WakeWordResult.IgnoredNoWakeWord -> {
                        wakeNotice = "Silent mic active — say \"Hey Nexvoro\" to wake me"
                    }
                }
            }
        )
    }

    val isMicListening by speechController.isListening.collectAsStateWithLifecycle()
    val audioLevel by speechController.audioLevel.collectAsStateWithLifecycle()
    val partialTranscript by speechController.partialText.collectAsStateWithLifecycle()

    DisposableEffect(context) {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                NexvoroVoiceHelper.applyVoiceSettings(engine, settings, "en-US")
                engine?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        speechController.pauseForAiSpeech()
                    }
                    override fun onDone(utteranceId: String?) {
                        speechController.resumeAfterAiSpeechIfContinuous()
                    }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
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

    LaunchedEffect(speakEvent, voiceReplyEnabled, settings) {
        val ev = speakEvent
        if (voiceReplyEnabled && ev != null && ev.text.isNotBlank()) {
            runCatching {
                NexvoroVoiceHelper.applyVoiceSettings(ttsEngine, settings, ev.localeTag)
                ttsEngine?.speak(ev.text, TextToSpeech.QUEUE_FLUSH, null, "nexvoro_ai_tts")
            }
            viewModel.consumeNexvoroSpeakEvent()
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    fun startInlineBackgroundMic() {
        val (_, bcp47) = VOICE_RECOGNITION_LANGUAGES[selectedMicLangIdx]
        ttsEngine?.stop()
        speechController.startListening(localeTag = bcp47, continuous = true)
    }

    val micPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startInlineBackgroundMic()
        } else {
            viewModel.showBanner("Allow Microphone permission for silent background voice control.")
        }
    }

    fun toggleInlineMic() {
        if (isMicListening) {
            speechController.stopListening()
            wakeNotice = ""
        } else {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                startInlineBackgroundMic()
            } else {
                micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    // Skill 4: Real Camera Vision Capture (with runtime CAMERA permission)
    val cameraCaptureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bmp ->
        if (bmp != null) {
            viewModel.attachBitmapForNexvoro(bmp, "Camera Vision Shot")
        }
    }

    val cameraPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            cameraCaptureLauncher.launch(null)
        } else {
            viewModel.showBanner("Allow Camera permission to capture photos for Vision & OCR.")
        }
    }

    fun launchCameraVision() {
        val hasPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPerm) {
            cameraCaptureLauncher.launch(null)
        } else {
            cameraPermLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    // Zero-permission Photo Picker for Vision / OCR / Image Understanding
    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) viewModel.attachImageForNexvoro(uri)
    }

    // Zero-permission SAF Document Picker for PDF / TXT / Notes reading
    val docPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.attachDocumentForNexvoro(uri)
    }

    val infinite = rememberInfiniteTransition(label = "nexvoroOrb")
    val ringScale by infinite.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (isThinking) 420 else 1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orbPulse"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack)
            .padding(contentPadding)
    ) {
        val activeSkillCount = allSkills.count { it.id !in disabledSkillIds }
        NexvoroTopBar(
            title = "Nexvoro AI",
            subtitle = if (proCodingMode) {
                "Pro Coding • $activeSkillCount Skills • ${savedMemories.size} Memories"
            } else {
                "$activeSkillCount Skills • ${savedMemories.size} Memories • Voice & Phone Control"
            },
            actions = {
                IconButton(
                    onClick = { showSkillsPanel = !showSkillsPanel },
                    modifier = Modifier.testTag("nexvoro_skills_topbar_toggle")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Bolt,
                        contentDescription = "Open Nexvoro Skills Matrix",
                        tint = if (showSkillsPanel || pinnedSkillIds.isNotEmpty()) NeonEmerald else ElectricCyan
                    )
                }
                IconButton(
                    onClick = { showHistoryPanel = !showHistoryPanel },
                    modifier = Modifier.testTag("nexvoro_history_toggle")
                ) {
                    Icon(
                        imageVector = Icons.Filled.History,
                        contentDescription = "Open Chat History",
                        tint = if (showHistoryPanel) CyberAmber else ElectricCyan
                    )
                }
                IconButton(
                    onClick = {
                        speechController.stopListening()
                        viewModel.navigateTo(AppScreen.VOICE_STUDIO)
                    },
                    modifier = Modifier.testTag("nexvoro_open_live_voice")
                ) {
                    Icon(
                        imageVector = Icons.Filled.GraphicEq,
                        contentDescription = "Open Nexvoro Live Voice",
                        tint = NeonEmerald
                    )
                }
                IconButton(
                    onClick = { viewModel.toggleNexvoroWebSearch() },
                    modifier = Modifier.testTag("nexvoro_web_search_toggle")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Public,
                        contentDescription = "Toggle Live Web, Weather & News Search",
                        tint = if (webSearchEnabled) NeonEmerald else TextSecondary
                    )
                }
                IconButton(
                    onClick = {
                        voiceReplyEnabled = !voiceReplyEnabled
                        if (!voiceReplyEnabled) ttsEngine?.stop()
                    },
                    modifier = Modifier.testTag("nexvoro_tts_toggle")
                ) {
                    Icon(
                        imageVector = if (voiceReplyEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                        contentDescription = "Toggle Nexvoro AI voice reply",
                        tint = if (voiceReplyEnabled) ElectricCyan else TextSecondary
                    )
                }
            }
        )

        // Sensitive Action 1-Tap Confirmation Banner (Calls, SMS, Email, Public Upload, Delete)
        pendingConfirmation?.let { pending ->
            NexvoroConfirmationBanner(
                pending = pending,
                onConfirm = { viewModel.confirmPendingSensitiveAction() },
                onCancel = { viewModel.cancelPendingSensitiveAction() }
            )
        }

        // Chat & Voice History Panel
        AnimatedVisibility(visible = showHistoryPanel) {
            val filteredSessions = remember(chatSessions, historySearch) {
                if (historySearch.isBlank()) chatSessions
                else chatSessions.filter { it.title.contains(historySearch, ignoreCase = true) }
            }
            val dateFmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.US) }

            CyberGlassCard(
                highlighted = true,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Chat & Voice History (${chatSessions.size})", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedButton(
                            onClick = {
                                viewModel.startNewChatSession()
                                showHistoryPanel = false
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                            modifier = Modifier.testTag("nexvoro_new_chat_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, tint = NeonEmerald, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("New Chat", color = NeonEmerald, style = MaterialTheme.typography.labelSmall)
                        }
                        IconButton(onClick = { showHistoryPanel = false }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Filled.Close, contentDescription = "Close history", tint = TextSecondary)
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = historySearch,
                    onValueChange = { historySearch = it },
                    placeholder = { Text("Search past chats...", style = MaterialTheme.typography.bodySmall) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("nexvoro_history_search_input")
                )
                Spacer(Modifier.height(8.dp))
                if (filteredSessions.isEmpty()) {
                    Text(
                        "No saved threads yet — start talking or chatting with Nexvoro AI and every conversation is saved automatically.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 200.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(filteredSessions, key = { it.sessionId }) { session ->
                            val isActive = session.sessionId == activeSessionId
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isActive) ElectricBlue.copy(alpha = 0.25f) else VoidBlack.copy(alpha = 0.5f))
                                    .border(
                                        1.dp,
                                        if (isActive) ElectricCyan else CyberGlassBorder.copy(alpha = 0.4f),
                                        RoundedCornerShape(10.dp)
                                    )
                                    .clickable {
                                        viewModel.openChatSession(session.sessionId)
                                        showHistoryPanel = false
                                    }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = session.title.ifBlank { "Nexvoro AI Conversation" },
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (isActive) ElectricCyan else TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${session.messageCount} msgs • ${dateFmt.format(Date(session.updatedAtMs))}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                }
                                IconButton(
                                    onClick = { viewModel.deleteChatSession(session.sessionId) },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete thread", tint = AlertCrimson, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Skill 1: Persistent Room Memory Panel
        AnimatedVisibility(visible = showMemoryPanel) {
            NexvoroMemoryPanel(
                memories = savedMemories,
                onAddMemory = { key, cat, value -> viewModel.saveMemory(key, cat, value) },
                onDeleteMemory = { viewModel.deleteMemory(it) },
                onClearAll = { viewModel.clearMemories() },
                onClose = { showMemoryPanel = false }
            )
        }

        // Skill 5: Autonomous Multi-Step Agent Task Planner Panel
        AnimatedVisibility(visible = showAgentPanel) {
            NexvoroAgentPanel(
                activePlan = activeAgentPlan,
                isPlanning = isAgentPlanning,
                onStartGoal = { viewModel.startAgentGoal(it) },
                onApproveStep = { viewModel.approveAgentStep(it) },
                onSkipStep = { viewModel.skipAgentStep(it) },
                onClearPlan = { viewModel.clearAgentPlan() },
                onClose = { showAgentPanel = false }
            )
        }

        // Modular 16+ SKILL.md Matrix Panel
        AnimatedVisibility(visible = showSkillsPanel) {
            NexvoroSkillsHubPanel(
                skills = allSkills,
                disabledSkillIds = disabledSkillIds,
                pinnedSkillIds = pinnedSkillIds,
                onToggleEnabled = { viewModel.toggleSkillEnabled(it) },
                onTogglePinned = { viewModel.toggleSkillPinned(it) },
                onRunSamplePrompt = { skill ->
                    if (skill.id !in pinnedSkillIds) viewModel.toggleSkillPinned(skill.id)
                    showSkillsPanel = false
                    viewModel.sendNexvoroCommand(skill.samplePrompt)
                },
                onCreateCustomSkill = { name, cat, tag, triggers, body ->
                    viewModel.createCustomSkill(name, cat, tag, triggers, body)
                },
                onDeleteCustomSkill = { viewModel.deleteCustomSkill(it) },
                onClose = { showSkillsPanel = false }
            )
        }

        // Holographic Nexvoro AI Core Header + Quick Modes
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp),
            shape = RoundedCornerShape(20.dp),
            color = CyberSurface,
            border = androidx.compose.foundation.BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.4f))
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier.size(50.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val r = (size.minDimension / 2f) * 0.84f
                            drawCircle(
                                brush = Brush.radialGradient(
                                    listOf(ElectricCyan.copy(alpha = 0.5f), NeonViolet.copy(alpha = 0.15f), Color.Transparent)
                                ),
                                radius = r * ringScale
                            )
                            drawCircle(color = ElectricCyan, radius = r * 0.78f, style = Stroke(width = 2.6.dp.toPx()))
                            drawCircle(color = NeonViolet, radius = r * 0.52f, style = Stroke(width = 1.8.dp.toPx()))
                        }
                        Icon(
                            imageVector = Icons.Filled.Psychology,
                            contentDescription = "Nexvoro AI Core",
                            tint = ElectricCyan,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = if (isThinking) "THINKING..." else "NEXVORO AI ONLINE",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = ElectricCyan
                            )
                            CyberBadgePill(
                                label = if (webSearchEnabled) "WEB & WEATHER" else "WEB OFF",
                                accentColor = if (webSearchEnabled) NeonEmerald else TextSecondary
                            )
                            if (matureModeActive) {
                                CyberBadgePill(label = "18+", accentColor = CyberMagenta)
                            }
                        }
                        Text(
                            text = activeProject?.let { "Active Video: ${it.title}" }
                                ?: "Say \"Hey Nexvoro\" • Voice: ${settings.voiceProfile.displayName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                // Spoken Mic Language Selector
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    item {
                        Icon(Icons.Filled.Language, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(16.dp))
                    }
                    items(VOICE_RECOGNITION_LANGUAGES.size) { idx ->
                        val (name, _) = VOICE_RECOGNITION_LANGUAGES[idx]
                        FilterChip(
                            selected = selectedMicLangIdx == idx,
                            onClick = {
                                selectedMicLangIdx = idx
                                if (isMicListening) startInlineBackgroundMic()
                            },
                            label = { Text("Mic: $name", style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ElectricCyan.copy(alpha = 0.2f),
                                selectedLabelColor = ElectricCyan
                            )
                        )
                    }
                }

                // Direct Executable Personal Butler, Memory, Agent, Skills & Studio Chips
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = showMemoryPanel,
                            onClick = { showMemoryPanel = !showMemoryPanel },
                            label = { Text("Memory (${savedMemories.size})", style = MaterialTheme.typography.labelSmall) },
                            leadingIcon = {
                                Icon(
                                    Icons.Filled.Memory,
                                    contentDescription = null,
                                    tint = if (showMemoryPanel) VoidBlack else NeonViolet,
                                    modifier = Modifier.size(15.dp)
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NeonViolet,
                                selectedLabelColor = VoidBlack
                            ),
                            modifier = Modifier.testTag("nexvoro_chip_memory")
                        )
                    }
                    item {
                        FilterChip(
                            selected = showAgentPanel || activeAgentPlan != null,
                            onClick = { showAgentPanel = !showAgentPanel },
                            label = { Text("Agent Tasks", style = MaterialTheme.typography.labelSmall) },
                            leadingIcon = {
                                Icon(
                                    Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    tint = if (showAgentPanel || activeAgentPlan != null) VoidBlack else CyberAmber,
                                    modifier = Modifier.size(15.dp)
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CyberAmber,
                                selectedLabelColor = VoidBlack
                            ),
                            modifier = Modifier.testTag("nexvoro_chip_agent_tasks")
                        )
                    }
                    item {
                        FilterChip(
                            selected = showSkillsPanel || pinnedSkillIds.isNotEmpty(),
                            onClick = { showSkillsPanel = !showSkillsPanel },
                            label = {
                                Text(
                                    "Skills (${allSkills.count { it.id !in disabledSkillIds }}/${allSkills.size})",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    Icons.Filled.Bolt,
                                    contentDescription = null,
                                    tint = if (showSkillsPanel || pinnedSkillIds.isNotEmpty()) VoidBlack else NeonEmerald,
                                    modifier = Modifier.size(15.dp)
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NeonEmerald,
                                selectedLabelColor = VoidBlack
                            ),
                            modifier = Modifier.testTag("nexvoro_chip_skills_matrix")
                        )
                    }
                    item {
                        AssistChip(
                            onClick = { launchCameraVision() },
                            label = { Text("Camera OCR", style = MaterialTheme.typography.labelSmall) },
                            leadingIcon = { Icon(Icons.Filled.CameraAlt, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(15.dp)) },
                            colors = AssistChipDefaults.assistChipColors(containerColor = CyberSurfaceElevated),
                            modifier = Modifier.testTag("nexvoro_chip_camera_ocr")
                        )
                    }
                    item {
                        AssistChip(
                            onClick = { showMediaCreatorPanel = !showMediaCreatorPanel },
                            label = { Text("AI Image & Video", style = MaterialTheme.typography.labelSmall) },
                            leadingIcon = { Icon(Icons.Filled.Movie, contentDescription = null, tint = CyberMagenta, modifier = Modifier.size(15.dp)) },
                            colors = AssistChipDefaults.assistChipColors(containerColor = CyberSurfaceElevated),
                            modifier = Modifier.testTag("nexvoro_chip_ai_media_gen")
                        )
                    }
                    item {
                        val isMaleVoice = settings.voiceProfile.preferMale
                        AssistChip(
                            onClick = {
                                val nextProfile = if (isMaleVoice) NexvoroVoiceProfile.NATURAL_FEMALE else NexvoroVoiceProfile.DEEP_MALE
                                viewModel.updateVoiceProfile(nextProfile)
                            },
                            label = {
                                Text(
                                    if (isMaleVoice) "Voice: Deep Male" else "Voice: Female",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = null,
                                    tint = if (isMaleVoice) ElectricCyan else CyberMagenta,
                                    modifier = Modifier.size(15.dp)
                                )
                            },
                            colors = AssistChipDefaults.assistChipColors(containerColor = CyberSurfaceElevated),
                            modifier = Modifier.testTag("nexvoro_chip_voice_gender_toggle")
                        )
                    }
                    item {
                        FilterChip(
                            selected = proCodingMode,
                            onClick = { viewModel.toggleProCodingMode() },
                            label = { Text("Pro Coding", style = MaterialTheme.typography.labelSmall) },
                            leadingIcon = { Icon(Icons.Filled.Code, contentDescription = null, tint = if (proCodingMode) VoidBlack else ElectricCyan, modifier = Modifier.size(15.dp)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ElectricCyan,
                                selectedLabelColor = VoidBlack
                            ),
                            modifier = Modifier.testTag("nexvoro_chip_pro_coding")
                        )
                    }
                    item {
                        AssistChip(
                            onClick = { showHistoryPanel = !showHistoryPanel },
                            label = { Text("History", style = MaterialTheme.typography.labelSmall) },
                            leadingIcon = { Icon(Icons.Filled.History, contentDescription = null, tint = CyberAmber, modifier = Modifier.size(15.dp)) },
                            colors = AssistChipDefaults.assistChipColors(containerColor = CyberSurfaceElevated),
                            modifier = Modifier.testTag("nexvoro_chip_history")
                        )
                    }
                    item {
                        AssistChip(
                            onClick = {
                                speechController.stopListening()
                                viewModel.navigateTo(AppScreen.VOICE_STUDIO)
                            },
                            label = { Text("Nexvoro Live", style = MaterialTheme.typography.labelSmall) },
                            leadingIcon = { Icon(Icons.Filled.GraphicEq, contentDescription = null, tint = NeonEmerald, modifier = Modifier.size(15.dp)) },
                            colors = AssistChipDefaults.assistChipColors(containerColor = CyberSurfaceElevated),
                            modifier = Modifier.testTag("nexvoro_chip_live_voice")
                        )
                    }
                    item {
                        AssistChip(
                            onClick = { showTranslatorPanel = !showTranslatorPanel },
                            label = { Text("Translator", style = MaterialTheme.typography.labelSmall) },
                            leadingIcon = { Icon(Icons.Filled.Translate, contentDescription = null, tint = CyberAmber, modifier = Modifier.size(15.dp)) },
                            colors = AssistChipDefaults.assistChipColors(containerColor = CyberSurfaceElevated),
                            modifier = Modifier.testTag("nexvoro_chip_translate")
                        )
                    }
                    item {
                        AssistChip(
                            onClick = { viewModel.runNexvoroAutoEdit("High-Retention Cyberpunk + Memes + Dynamic Zoom") },
                            label = { Text("Auto-Edit Video", style = MaterialTheme.typography.labelSmall) },
                            leadingIcon = { Icon(Icons.Filled.AutoFixHigh, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(15.dp)) },
                            colors = AssistChipDefaults.assistChipColors(containerColor = CyberSurfaceElevated),
                            modifier = Modifier.testTag("nexvoro_chip_auto_edit")
                        )
                    }
                    item {
                        AssistChip(
                            onClick = { viewModel.exportCapturedChatTranscript() },
                            label = { Text("Save Chat Log", style = MaterialTheme.typography.labelSmall) },
                            leadingIcon = { Icon(Icons.Filled.Description, contentDescription = null, tint = CyberAmber, modifier = Modifier.size(15.dp)) },
                            colors = AssistChipDefaults.assistChipColors(containerColor = CyberSurfaceElevated),
                            modifier = Modifier.testTag("nexvoro_chip_export_chat_log")
                        )
                    }
                    item {
                        AssistChip(
                            onClick = { viewModel.navigateTo(AppScreen.EXPORT_CENTER) },
                            label = { Text("Review & Schedule", style = MaterialTheme.typography.labelSmall) },
                            leadingIcon = { Icon(Icons.Filled.Schedule, contentDescription = null, tint = NeonEmerald, modifier = Modifier.size(15.dp)) },
                            colors = AssistChipDefaults.assistChipColors(containerColor = CyberSurfaceElevated),
                            modifier = Modifier.testTag("nexvoro_chip_schedule")
                        )
                    }
                    item {
                        AssistChip(
                            onClick = { viewModel.navigateTo(AppScreen.FLOP_DOCTOR) },
                            label = { Text("Flop Doctor", style = MaterialTheme.typography.labelSmall) },
                            leadingIcon = { Icon(Icons.Filled.Bolt, contentDescription = null, tint = CyberAmber, modifier = Modifier.size(15.dp)) },
                            colors = AssistChipDefaults.assistChipColors(containerColor = CyberSurfaceElevated),
                            modifier = Modifier.testTag("nexvoro_chip_flop_doctor")
                        )
                    }
                    item {
                        AssistChip(
                            onClick = { viewModel.navigateTo(AppScreen.SCRIPT_DOCS) },
                            label = { Text("Scripts & Docs", style = MaterialTheme.typography.labelSmall) },
                            leadingIcon = { Icon(Icons.Filled.Description, contentDescription = null, tint = NeonViolet, modifier = Modifier.size(15.dp)) },
                            colors = AssistChipDefaults.assistChipColors(containerColor = CyberSurfaceElevated),
                            modifier = Modifier.testTag("nexvoro_chip_scripts")
                        )
                    }
                    item {
                        AssistChip(
                            onClick = { viewModel.navigateTo(AppScreen.LIVE_COPILOT) },
                            label = { Text("Live Co-Pilot", style = MaterialTheme.typography.labelSmall) },
                            leadingIcon = { Icon(Icons.Filled.LiveTv, contentDescription = null, tint = CyberMagenta, modifier = Modifier.size(15.dp)) },
                            colors = AssistChipDefaults.assistChipColors(containerColor = CyberSurfaceElevated),
                            modifier = Modifier.testTag("nexvoro_chip_live")
                        )
                    }
                }

                // Live Auto-Edit Progress Bar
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
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CyberBadgePill(label = "AUTO-EDIT READY", accentColor = NeonEmerald)
                            OutlinedButton(
                                onClick = { viewModel.navigateTo(AppScreen.EXPORT_CENTER) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                            ) {
                                Text("Preview & Schedule →", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                            }
                        }
                    }
                    is AutoEditUiState.Error -> {
                        Spacer(Modifier.height(6.dp))
                        Text(ae.message, style = MaterialTheme.typography.labelMedium, color = AlertCrimson)
                    }
                    AutoEditUiState.Idle -> Unit
                }

                // Live AI Image / AI Video Generation Progress Strip
                when (val mg = aiMediaGenState) {
                    is AiMediaGenUiState.Generating -> {
                        Spacer(Modifier.height(8.dp))
                        Text(mg.stage, style = MaterialTheme.typography.labelMedium, color = CyberMagenta)
                        Spacer(Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = { mg.progress.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp)),
                            color = CyberMagenta,
                            trackColor = VoidBlack
                        )
                    }
                    is AiMediaGenUiState.Error -> {
                        Spacer(Modifier.height(6.dp))
                        Text(mg.message, style = MaterialTheme.typography.labelSmall, color = AlertCrimson)
                    }
                    else -> Unit
                }
            }
        }

        // Collapsible AI Image & AI Video Generator Studio Panel
        AnimatedVisibility(visible = showMediaCreatorPanel) {
            CyberGlassCard(
                highlighted = true,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Nexvoro AI Image & Video Creator", style = MaterialTheme.typography.titleMedium, color = CyberMagenta)
                    IconButton(onClick = { showMediaCreatorPanel = false }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Filled.Close, contentDescription = "Close creator", tint = TextSecondary)
                    }
                }
                Text(
                    "Describe any image or cinematic AI video (in English, Bengali, or Hindi), or ask Nexvoro AI directly in chat/voice.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = mediaCreatorPrompt,
                    onValueChange = { mediaCreatorPrompt = it },
                    label = { Text("Prompt (e.g. Cyberpunk warrior in Kolkata neon rain)") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("nexvoro_ai_media_prompt_input")
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            if (mediaCreatorPrompt.isNotBlank()) {
                                viewModel.generateAiImageFromPrompt(mediaCreatorPrompt)
                                showMediaCreatorPanel = false
                            }
                        },
                        enabled = aiMediaGenState !is AiMediaGenUiState.Generating,
                        modifier = Modifier.weight(1f).testTag("nexvoro_generate_ai_image_btn")
                    ) {
                        Icon(Icons.Filled.Image, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Create Image", color = ElectricCyan, style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = {
                            if (mediaCreatorPrompt.isNotBlank()) {
                                viewModel.generateAiVideoFromPrompt(mediaCreatorPrompt)
                                showMediaCreatorPanel = false
                            }
                        },
                        enabled = aiMediaGenState !is AiMediaGenUiState.Generating,
                        modifier = Modifier.weight(1f).testTag("nexvoro_generate_ai_video_btn")
                    ) {
                        Icon(Icons.Filled.Movie, contentDescription = null, tint = CyberMagenta, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Create Video", color = CyberMagenta, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        // Collapsible Universal World-Language Translator Panel
        AnimatedVisibility(visible = showTranslatorPanel) {
            CyberGlassCard(
                highlighted = true,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Universal World Translator", style = MaterialTheme.typography.titleMedium, color = CyberAmber)
                    IconButton(onClick = { showTranslatorPanel = false }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Filled.Close, contentDescription = "Close translator", tint = TextSecondary)
                    }
                }
                OutlinedTextField(
                    value = translateInput,
                    onValueChange = { translateInput = it },
                    label = { Text("Enter text in any language") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("translator_source_input")
                )
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(TRANSLATOR_TARGET_LANGUAGES) { lang ->
                        FilterChip(
                            selected = translateTargetLang == lang,
                            onClick = { translateTargetLang = lang },
                            label = { Text(lang, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                CyberPrimaryButton(
                    text = "Translate to $translateTargetLang",
                    icon = Icons.Filled.Translate,
                    isLoading = translationState is TranslationUiState.Loading,
                    testTag = "translator_run_button",
                    onClick = { viewModel.translateWithNexvoro(translateInput, translateTargetLang) }
                )
                when (val ts = translationState) {
                    is TranslationUiState.Success -> {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Detected: ${ts.result.detectedSourceLanguage} → $translateTargetLang",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricCyan
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(ts.result.translatedText, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    viewModel.speakTextWithNexvoro(ts.result.translatedText, ts.result.voiceLocaleTag)
                                }
                            ) {
                                Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Speak", color = ElectricCyan)
                            }
                            OutlinedButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(ts.result.translatedText))
                                    viewModel.showBanner("Translation copied!")
                                }
                            ) {
                                Text("Copy", color = NeonEmerald)
                            }
                        }
                    }
                    is TranslationUiState.Error -> {
                        Spacer(Modifier.height(6.dp))
                        Text(ts.message, style = MaterialTheme.typography.labelMedium, color = AlertCrimson)
                    }
                    else -> Unit
                }
            }
        }

        // Nexvoro AI Conversation Log
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(messages, key = { it.id }) { msg ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (msg.isUser) Arrangement.End else Arrangement.Start
                ) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(0.9f),
                        shape = RoundedCornerShape(
                            topStart = 18.dp,
                            topEnd = 18.dp,
                            bottomStart = if (msg.isUser) 18.dp else 4.dp,
                            bottomEnd = if (msg.isUser) 4.dp else 18.dp
                        ),
                        color = if (msg.isUser) ElectricBlue.copy(alpha = 0.24f) else CyberSurfaceElevated,
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            if (msg.isUser) ElectricCyan.copy(alpha = 0.6f) else CyberGlassBorder
                        )
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (msg.isUser) "PS PARTHIB" else "NEXVORO AI",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (msg.isUser) ElectricCyan else NeonViolet
                                )
                                if (!msg.isUser) {
                                    IconButton(
                                        onClick = { viewModel.speakTextWithNexvoro(msg.text.take(400), msg.voiceLocaleTag) },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Filled.VolumeUp,
                                            contentDescription = "Speak reply",
                                            tint = ElectricCyan,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }

                            if (!msg.isUser && msg.activeSkillNames.isNotEmpty()) {
                                Spacer(Modifier.height(4.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(msg.activeSkillNames) { skillName ->
                                        Row(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(NeonEmerald.copy(alpha = 0.14f))
                                                .border(1.dp, NeonEmerald.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                                                .padding(horizontal = 7.dp, vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Bolt,
                                                contentDescription = null,
                                                tint = NeonEmerald,
                                                modifier = Modifier.size(11.dp)
                                            )
                                            Spacer(Modifier.width(3.dp))
                                            Text(
                                                text = skillName,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = NeonEmerald,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }

                            if (msg.attachmentBadge.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                CyberBadgePill(label = "File: ${msg.attachmentBadge}", accentColor = CyberAmber)
                            }

                            Spacer(Modifier.height(4.dp))
                            NexvoroFormattedMessageBody(
                                rawText = msg.text,
                                onCopyCode = { code ->
                                    clipboard.setText(AnnotatedString(code))
                                    viewModel.showBanner("Code copied to clipboard!")
                                }
                            )

                            // Inline Generated AI Image / AI Video Preview & Actions
                            if (!msg.generatedImagePath.isNullOrBlank()) {
                                val genBitmap = remember(msg.generatedImagePath) {
                                    SafeBitmapLoader.decodeSampledBitmap(msg.generatedImagePath, 960)?.asImageBitmap()
                                }
                                if (genBitmap != null) {
                                    Spacer(Modifier.height(8.dp))
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .border(1.dp, ElectricCyan.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                                    ) {
                                        Image(
                                            bitmap = genBitmap,
                                            contentDescription = if (msg.generatedVideoPath != null) "AI Video Preview" else "AI Generated Image",
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(max = 260.dp),
                                            contentScale = ContentScale.Crop
                                        )
                                        if (!msg.generatedVideoPath.isNullOrBlank()) {
                                            CyberBadgePill(
                                                label = "AI VIDEO MP4 READY",
                                                accentColor = CyberMagenta,
                                                modifier = Modifier.align(Alignment.TopStart).padding(8.dp)
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (!msg.generatedVideoPath.isNullOrBlank()) {
                                            OutlinedButton(
                                                onClick = { viewModel.openGeneratedVideoInStudio(msg.generatedVideoPath, "Nexvoro AI Video") },
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                            ) {
                                                Icon(Icons.Filled.Movie, contentDescription = null, tint = NeonEmerald, modifier = Modifier.size(15.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Play / Edit in Studio", style = MaterialTheme.typography.labelSmall, color = NeonEmerald)
                                            }
                                            OutlinedButton(
                                                onClick = { viewModel.shareLocalMediaFile(msg.generatedVideoPath, "video/mp4") },
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                            ) {
                                                Icon(Icons.Filled.Share, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(15.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Share MP4", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                                            }
                                        } else {
                                            OutlinedButton(
                                                onClick = { viewModel.shareLocalMediaFile(msg.generatedImagePath, "image/png") },
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                            ) {
                                                Icon(Icons.Filled.Share, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(15.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Share / Save", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                                            }
                                            OutlinedButton(
                                                onClick = { viewModel.saveGeneratedImageToMemeLibrary(msg.generatedImagePath, msg.text) },
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                            ) {
                                                Text("Save to Memes", style = MaterialTheme.typography.labelSmall, color = CyberAmber)
                                            }
                                        }
                                    }
                                }
                            }

                            // Live Weather, News & Web Source Links
                            if (msg.webSources.isNotEmpty()) {
                                Spacer(Modifier.height(8.dp))
                                Text("Live Weather, News & Web Sources", style = MaterialTheme.typography.labelSmall, color = NeonEmerald)
                                Spacer(Modifier.height(4.dp))
                                msg.webSources.forEach { src ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(VoidBlack.copy(alpha = 0.55f))
                                            .clickable {
                                                runCatching {
                                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(src.url)))
                                                }
                                            }
                                            .padding(horizontal = 8.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = src.title,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ElectricCyan,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(Modifier.height(4.dp))
                                }
                            }

                            if (!msg.isUser && msg.action != NexvoroActionType.NONE) {
                                Spacer(Modifier.height(8.dp))
                                OutlinedButton(
                                    onClick = { viewModel.executeNexvoroAction(msg.action, msg.suggestedScheduleHours) },
                                    modifier = Modifier.testTag("nexvoro_execute_${msg.action.name}")
                                ) {
                                    Icon(Icons.Filled.Bolt, contentDescription = null, tint = NeonEmerald, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(msg.actionNote.ifBlank { msg.action.label }, color = NeonEmerald)
                                }
                            }

                            if (!msg.isUser && msg.followUpSuggestions.isNotEmpty()) {
                                Spacer(Modifier.height(8.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(msg.followUpSuggestions) { suggestion ->
                                        AssistChip(
                                            onClick = { viewModel.sendNexvoroCommand(suggestion) },
                                            label = {
                                                Text(
                                                    text = suggestion,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            },
                                            colors = AssistChipDefaults.assistChipColors(
                                                containerColor = VoidBlack.copy(alpha = 0.65f),
                                                labelColor = ElectricCyan
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (isThinking) {
                item {
                    CyberGlassCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = ElectricCyan)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                if (webSearchEnabled) "Nexvoro AI is checking live web & preparing reply..." else "Nexvoro AI is preparing reply...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ElectricCyan
                            )
                        }
                    }
                }
            }
        }

        // Sleek Non-Blocking Background Voice Waveform Ribbon (Zero Google Popup!)
        AnimatedVisibility(visible = isMicListening || wakeNotice.isNotBlank()) {
            NexvoroCompactVoiceRibbon(
                isListening = isMicListening,
                audioLevel = audioLevel,
                statusText = when {
                    partialTranscript.isNotBlank() -> partialTranscript
                    wakeNotice.isNotBlank() -> wakeNotice
                    else -> if (settings.wakeWordOnlyEnabled) "Listening silently — say \"Hey Nexvoro\"..." else "Listening silently — speak anytime to interrupt..."
                },
                onStop = {
                    speechController.stopListening()
                    wakeNotice = ""
                }
            )
        }

        // Queued Attachment Preview Strip + 1-Tap Camera Vision ("Read Text (OCR)" & "Describe Photo")
        if (attachment != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CyberSurfaceElevated)
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (attachment?.bitmap != null) Icons.Filled.Image else Icons.Filled.Description,
                            contentDescription = null,
                            tint = CyberAmber,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Attached: ${attachment?.displayName}",
                            style = MaterialTheme.typography.labelMedium,
                            color = CyberAmber
                        )
                    }
                    IconButton(onClick = { viewModel.clearNexvoroAttachment() }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Filled.Close, contentDescription = "Remove attachment", tint = AlertCrimson, modifier = Modifier.size(16.dp))
                    }
                }
                if (attachment?.bitmap != null) {
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AssistChip(
                            onClick = {
                                viewModel.sendNexvoroCommand("Read and transcribe all text visible in this photo cleanly word-for-word (OCR).")
                            },
                            label = { Text("Read Text (OCR)", style = MaterialTheme.typography.labelSmall) },
                            leadingIcon = { Icon(Icons.Filled.DocumentScanner, contentDescription = null, tint = NeonEmerald, modifier = Modifier.size(14.dp)) },
                            modifier = Modifier.testTag("nexvoro_vision_ocr_btn")
                        )
                        AssistChip(
                            onClick = {
                                viewModel.sendNexvoroCommand("Describe what you see in this photo clearly and point out anything important.")
                            },
                            label = { Text("Describe Photo", style = MaterialTheme.typography.labelSmall) },
                            leadingIcon = { Icon(Icons.Filled.Visibility, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(14.dp)) },
                            modifier = Modifier.testTag("nexvoro_vision_describe_btn")
                        )
                    }
                }
            }
        }

        // Command Input + Camera Vision + Gallery Photo + Doc Reader + Silent Background Animated Mic Button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(CyberSurface)
                .border(0.8.dp, CyberGlassBorder.copy(alpha = 0.5f))
                .padding(horizontal = 6.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            IconButton(
                onClick = { launchCameraVision() },
                modifier = Modifier.size(38.dp).testTag("nexvoro_camera_vision_button")
            ) {
                Icon(Icons.Filled.CameraAlt, contentDescription = "Take camera photo for Vision & OCR", tint = NeonEmerald, modifier = Modifier.size(20.dp))
            }

            IconButton(
                onClick = {
                    imagePickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                modifier = Modifier.size(38.dp).testTag("nexvoro_attach_image_button")
            ) {
                Icon(Icons.Filled.Image, contentDescription = "Attach photo for Nexvoro vision & OCR", tint = ElectricCyan, modifier = Modifier.size(20.dp))
            }

            IconButton(
                onClick = {
                    docPickerLauncher.launch(arrayOf("application/pdf", "text/*"))
                },
                modifier = Modifier.size(38.dp).testTag("nexvoro_attach_doc_button")
            ) {
                Icon(Icons.Filled.AttachFile, contentDescription = "Attach PDF or text document", tint = NeonViolet, modifier = Modifier.size(20.dp))
            }

            // Smooth Inline Background Mic Toggle (Never opens Google Popup Dialog!)
            IconButton(
                onClick = { toggleInlineMic() },
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(if (isMicListening) NeonEmerald.copy(alpha = 0.25f) else NeonViolet.copy(alpha = 0.22f))
                    .border(1.4.dp, if (isMicListening) NeonEmerald else NeonViolet, CircleShape)
                    .testTag("nexvoro_voice_mic_button")
            ) {
                Icon(
                    imageVector = if (isMicListening) Icons.Filled.GraphicEq else Icons.Filled.Mic,
                    contentDescription = if (isMicListening) "Stop silent listening" else "Start silent background mic",
                    tint = if (isMicListening) NeonEmerald else ElectricCyan,
                    modifier = Modifier.size(20.dp)
                )
            }

            OutlinedTextField(
                value = commandInput,
                onValueChange = { commandInput = it },
                placeholder = { Text("Ask Nexvoro AI anything...", style = MaterialTheme.typography.bodySmall) },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("nexvoro_command_input")
            )

            IconButton(
                onClick = {
                    if ((commandInput.isNotBlank() || attachment != null) && !isThinking) {
                        viewModel.sendNexvoroCommand(commandInput)
                        commandInput = ""
                    }
                },
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(ElectricCyan)
                    .testTag("nexvoro_send_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send command", tint = VoidBlack, modifier = Modifier.size(20.dp))
            }
        }
    }
}

/**
 * Slim, lag-free animated waveform ribbon shown cleanly above the input box
 * when background inline mic is active.
 */
@Composable
private fun NexvoroCompactVoiceRibbon(
    isListening: Boolean,
    audioLevel: Float,
    statusText: String,
    onStop: () -> Unit
) {
    val smoothLevel by animateFloatAsState(
        targetValue = if (isListening) audioLevel.coerceIn(0.12f, 1f) else 0.08f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 240f),
        label = "ribbonAudio"
    )
    val infinite = rememberInfiniteTransition(label = "ribbonPhase")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ribbonWave"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(CyberSurfaceElevated.copy(alpha = 0.96f))
            .border(0.8.dp, if (isListening) NeonEmerald.copy(alpha = 0.55f) else CyberAmber.copy(alpha = 0.45f))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Canvas(
            modifier = Modifier
                .width(64.dp)
                .height(26.dp)
        ) {
            val bars = 12
            val step = size.width / bars
            val midY = size.height / 2f
            for (i in 0 until bars) {
                val wave = 0.35f + 0.65f * kotlin.math.abs(sin(phase + i * 0.55f))
                val halfH = (size.height * 0.45f * smoothLevel * wave).coerceAtLeast(2.dp.toPx())
                val x = i * step + step / 2f
                drawLine(
                    color = if (i % 2 == 0) NeonEmerald else ElectricCyan,
                    start = Offset(x, midY - halfH),
                    end = Offset(x, midY + halfH),
                    strokeWidth = 2.6.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }

        Text(
            text = statusText,
            style = MaterialTheme.typography.labelMedium,
            color = if (isListening) NeonEmerald else CyberAmber,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )

        IconButton(
            onClick = onStop,
            modifier = Modifier.size(30.dp)
        ) {
            Icon(Icons.Filled.MicOff, contentDescription = "Stop background mic", tint = AlertCrimson, modifier = Modifier.size(18.dp))
        }
    }
}

private sealed class MsgSegment {
    data class Plain(val text: String) : MsgSegment()
    data class CodeBlock(val language: String, val code: String) : MsgSegment()
}

private fun parseMessageSegments(raw: String): List<MsgSegment> {
    if (!raw.contains("```")) return listOf(MsgSegment.Plain(raw))
    val regex = Regex("```([a-zA-Z0-9_+#.-]*)\\s*\\n([\\s\\S]*?)```")
    val out = mutableListOf<MsgSegment>()
    var cursor = 0
    for (match in regex.findAll(raw)) {
        if (match.range.first > cursor) {
            val before = raw.substring(cursor, match.range.first).trim()
            if (before.isNotEmpty()) out.add(MsgSegment.Plain(before))
        }
        val lang = match.groupValues[1].ifBlank { "code" }
        val code = match.groupValues[2].trimEnd()
        out.add(MsgSegment.CodeBlock(lang, code))
        cursor = match.range.last + 1
    }
    if (cursor < raw.length) {
        val tail = raw.substring(cursor).trim()
        if (tail.isNotEmpty()) out.add(MsgSegment.Plain(tail))
    }
    return out.ifEmpty { listOf(MsgSegment.Plain(raw)) }
}

@Composable
private fun NexvoroFormattedMessageBody(
    rawText: String,
    onCopyCode: (String) -> Unit
) {
    val segments = remember(rawText) { parseMessageSegments(rawText) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        segments.forEach { seg ->
            when (seg) {
                is MsgSegment.Plain -> {
                    Text(
                        text = seg.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary
                    )
                }
                is MsgSegment.CodeBlock -> {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = VoidBlack,
                        border = androidx.compose.foundation.BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.45f))
                    ) {
                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(CyberSurface)
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = seg.language.uppercase(Locale.US),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = ElectricCyan
                                )
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { onCopyCode(seg.code) }
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Filled.ContentCopy, contentDescription = "Copy code", tint = NeonEmerald, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Copy Code", style = MaterialTheme.typography.labelSmall, color = NeonEmerald)
                                }
                            }
                            Text(
                                text = seg.code,
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                color = NeonEmerald,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(10.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
