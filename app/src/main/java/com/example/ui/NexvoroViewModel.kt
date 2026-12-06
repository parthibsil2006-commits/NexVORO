package com.example.ui

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.AgentStepStatus
import com.example.data.ai.MemeSuggestionItem
import com.example.data.ai.NexvoroActionType
import com.example.data.ai.NexvoroAgentPlan
import com.example.data.ai.NexvoroAgentStep
import com.example.data.ai.NexvoroAiMediaGenerator
import com.example.data.ai.NexvoroAiService
import com.example.data.ai.NexvoroAssistantEngine
import com.example.data.ai.NexvoroAttachment
import com.example.data.ai.NexvoroMessage
import com.example.data.ai.NexvoroPhonePayload
import com.example.data.ai.SceneEditPlan
import com.example.data.ai.SeoMetadataPack
import com.example.data.ai.TranslationResult
import com.example.data.local.AspectRatioMode
import com.example.data.local.ColorGradePreset
import com.example.data.local.CommentaryLanguage
import com.example.data.local.CommentaryStyle
import com.example.data.local.CustomMemeAssetEntity
import com.example.data.local.DetectedMomentEntity
import com.example.data.local.ExportRecordEntity
import com.example.data.local.GameCategory
import com.example.data.local.NexvoroDatabase
import com.example.data.local.NexvoroMemoryEntity
import com.example.data.local.SavedDocumentEntity
import com.example.data.local.ScheduledPublishEntity
import com.example.data.local.TimelineClipEntity
import com.example.data.local.TransitionPreset
import com.example.data.local.UserPreferencesRepository
import com.example.data.local.UserSettings
import com.example.data.local.VideoProjectEntity
import com.example.data.media.BuiltInMemeCatalog
import com.example.data.media.DeviceCapabilityInspector
import com.example.data.media.DeviceHealthReport
import com.example.data.media.ImportedVideoInfo
import com.example.data.media.Media3VideoExporter
import com.example.data.media.NexvoroPhoneController
import com.example.data.media.NexvoroViralTrendResearcher
import com.example.data.media.OriginalMemePreset
import com.example.data.media.ProceduralSfxEngine
import com.example.data.media.ThumbnailConfig
import com.example.data.media.ThumbnailGlowTheme
import com.example.data.media.ThumbnailRenderer
import com.example.data.media.TrendingVideoReference
import com.example.data.media.VideoFrameAndAudioAnalyzer
import com.example.ui.components.PendingSensitiveAction
import com.example.data.youtube.AuthorizedAnalyticsSnapshot
import com.example.data.youtube.AuthorizedYouTubeComment
import com.example.data.youtube.ConnectedYouTubeChannel
import com.example.data.youtube.GoogleYouTubeAuthManager
import com.example.data.youtube.LiveChatEntry
import com.example.data.youtube.VerifiedGoogleAccount
import com.example.data.youtube.YouTubeAuthFlowResult
import com.example.data.youtube.YouTubeRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private const val TAG = "NexvoroViewModel"

enum class AppScreen(val routeId: String, val title: String) {
    SPLASH("splash", "Splash"),
    ONBOARDING("onboarding", "Onboarding"),
    HOME("home", "Home Dashboard"),
    IMPORT_GAMEPLAY("import_gameplay", "Import Gameplay"),
    VIDEO_ANALYSIS("video_analysis", "AI Video Analysis"),
    EDITING_STUDIO("editing_studio", "AI Editing Studio"),
    MEME_LIBRARY("meme_library", "Meme Library"),
    SHORTS_GENERATOR("shorts_generator", "Shorts Generator"),
    THUMBNAIL_STUDIO("thumbnail_studio", "Thumbnail Studio"),
    SEO_ASSISTANT("seo_assistant", "SEO & Commentary"),
    YOUTUBE_CONNECT("youtube_connect", "YouTube Connect"),
    CHANNEL_DASHBOARD("channel_dashboard", "Channel Dashboard"),
    ANALYTICS("analytics", "YouTube Analytics"),
    PROJECTS("projects", "Projects"),
    EXPORT_CENTER("export_center", "Export Center"),
    SUBSCRIPTION("subscription", "Free & Pro Plans"),
    SETTINGS("settings", "Settings"),
    HELP_SUPPORT("help_support", "Help & Support"),
    NEXVORO_HUB("nexvoro_hub", "Nexvoro AI"),
    FLOP_DOCTOR("flop_doctor", "Flop Doctor & Research"),
    SCRIPT_DOCS("script_docs", "Scripts & Docs Studio"),
    LIVE_COPILOT("live_copilot", "Live Stream Co-Pilot"),
    ADMIN_PANEL("admin_panel", "Founder Admin Panel"),
    VOICE_STUDIO("voice_studio", "NEXVORO Live")
}

sealed interface AutoEditUiState {
    data object Idle : AutoEditUiState
    data class Running(val progress: Float, val stage: String) : AutoEditUiState
    data class Completed(
        val summary: String,
        val viralResearchInsight: String = "",
        val downloadedMemePath: String? = null,
        val downloadedMemeLabel: String = "",
        val downloadedFilterName: String = "",
        val filterReason: String = "",
        val trendingSources: List<TrendingVideoReference> = emptyList(),
        val scenePlans: List<SceneEditPlan> = emptyList()
    ) : AutoEditUiState
    data class Error(val message: String) : AutoEditUiState
}

sealed interface TranslationUiState {
    data object Idle : TranslationUiState
    data object Loading : TranslationUiState
    data class Success(val result: TranslationResult) : TranslationUiState
    data class Error(val message: String) : TranslationUiState
}

sealed interface YouTubeUploadUiState {
    data object Idle : YouTubeUploadUiState
    data class Uploading(val progressPercent: Int, val stage: String) : YouTubeUploadUiState
    data class Success(val message: String, val youtubeVideoId: String = "") : YouTubeUploadUiState
    data class Error(val message: String) : YouTubeUploadUiState
}

sealed interface AiMediaGenUiState {
    data object Idle : AiMediaGenUiState
    data class Generating(val progress: Float, val stage: String, val isVideo: Boolean) : AiMediaGenUiState
    data class SuccessImage(val filePath: String, val prompt: String) : AiMediaGenUiState
    data class SuccessVideo(
        val videoFilePath: String,
        val previewImagePath: String,
        val prompt: String,
        val durationMs: Long
    ) : AiMediaGenUiState
    data class Error(val message: String) : AiMediaGenUiState
}

data class NexvoroSpeakEvent(
    val text: String,
    val localeTag: String = "en-US",
    val id: Long = System.nanoTime()
)

sealed interface AiTextState {
    data object Idle : AiTextState
    data object Loading : AiTextState
    data class Streaming(val text: String) : AiTextState
    data class Success(val text: String) : AiTextState
    data class Error(val message: String) : AiTextState
}

sealed interface AnalysisUiState {
    data object Idle : AnalysisUiState
    data class Running(val progress: Float, val stage: String) : AnalysisUiState
    data class Completed(val scopeNote: String, val framesSampled: Int) : AnalysisUiState
    data class Error(val message: String) : AnalysisUiState
}

sealed interface ExportUiState {
    data object Idle : ExportUiState
    data class Exporting(val progressPercent: Int, val stage: String) : ExportUiState
    data class Success(val outputPath: String, val formatLabel: String, val savedToGallery: Boolean) : ExportUiState
    data class Error(val message: String) : ExportUiState
}

sealed interface SeoUiState {
    data object Idle : SeoUiState
    data object Loading : SeoUiState
    data class Success(val pack: SeoMetadataPack) : SeoUiState
    data class Error(val message: String) : SeoUiState
}

sealed interface MemeSuggestUiState {
    data object Idle : MemeSuggestUiState
    data object Loading : MemeSuggestUiState
    data class Success(val items: List<MemeSuggestionItem>) : MemeSuggestUiState
    data class Error(val message: String) : MemeSuggestUiState
}

data class YouTubeUiState(
    val isOAuthClientConfigured: Boolean = false,
    val isLoading: Boolean = false,
    val channel: ConnectedYouTubeChannel? = null,
    val comments: List<AuthorizedYouTubeComment> = emptyList(),
    val analytics: AuthorizedAnalyticsSnapshot? = null,
    val activeLiveChatId: String = "",
    val activeLiveTitle: String = "",
    val liveChatMessages: List<LiveChatEntry> = emptyList(),
    val statusMessage: String = "",
    val errorMessage: String = ""
)

@OptIn(ExperimentalCoroutinesApi::class)
class NexvoroViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val dao = NexvoroDatabase.getInstance(appContext).nexvoroDao()
    private val prefsRepo = UserPreferencesRepository(appContext)
    private val deviceInspector = DeviceCapabilityInspector(appContext)
    private val frameAnalyzer = VideoFrameAndAudioAnalyzer(appContext)
    private val videoExporter = Media3VideoExporter(appContext)
    private val sfxEngine = ProceduralSfxEngine(appContext)
    private val thumbnailRenderer = ThumbnailRenderer(appContext)
    private val aiService = NexvoroAiService()
    private val assistantEngine = NexvoroAssistantEngine()
    private val phoneController = NexvoroPhoneController(appContext)
    private val skillRegistry = com.example.data.ai.NexvoroSkillRegistry(appContext)
    private val aiMediaGenerator = NexvoroAiMediaGenerator()
    private val viralTrendResearcher = NexvoroViralTrendResearcher()
    private val youtubeRepo = YouTubeRepository()
    private val googleAuthManager = GoogleYouTubeAuthManager(appContext)
    private var lastYouTubeBearerToken: String = ""
    private val autoRepliedLiveIds = mutableSetOf<String>()

    // Navigation backstack across all 18 screens
    private val _backStack = MutableStateFlow<List<AppScreen>>(listOf(AppScreen.SPLASH))
    val backStack: StateFlow<List<AppScreen>> = _backStack.asStateFlow()

    val currentScreen: AppScreen
        get() = _backStack.value.lastOrNull() ?: AppScreen.HOME

    // Active project selection
    private val _activeProjectId = MutableStateFlow<Long?>(null)
    val activeProjectId: StateFlow<Long?> = _activeProjectId.asStateFlow()

    // Room reactive flows
    val projects: StateFlow<List<VideoProjectEntity>> = dao.observeProjects()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeProject: StateFlow<VideoProjectEntity?> = _activeProjectId
        .flatMapLatest { id -> if (id == null) flowOf(null) else dao.observeProjectById(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val activeClips: StateFlow<List<TimelineClipEntity>> = _activeProjectId
        .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else dao.observeClipsForProject(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeMoments: StateFlow<List<DetectedMomentEntity>> = _activeProjectId
        .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else dao.observeMomentsForProject(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val exports: StateFlow<List<ExportRecordEntity>> = dao.observeExports()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val customMemes: StateFlow<List<CustomMemeAssetEntity>> = dao.observeCustomMemes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val savedDocuments: StateFlow<List<SavedDocumentEntity>> = dao.observeDocuments()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val scheduledPublishes: StateFlow<List<ScheduledPublishEntity>> = dao.observeScheduledPublishes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val savedMemories: StateFlow<List<NexvoroMemoryEntity>> = dao.observeMemories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val userSettings: StateFlow<UserSettings> = prefsRepo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserSettings())

    // Device & Import state
    private val _deviceHealth = MutableStateFlow(deviceInspector.inspectDevice())
    val deviceHealth: StateFlow<DeviceHealthReport> = _deviceHealth.asStateFlow()

    private val _inspectedImport = MutableStateFlow<ImportedVideoInfo?>(null)
    val inspectedImport: StateFlow<ImportedVideoInfo?> = _inspectedImport.asStateFlow()

    private val _importError = MutableStateFlow<String?>(null)
    val importError: StateFlow<String?> = _importError.asStateFlow()

    private val _cacheSizeBytes = MutableStateFlow(deviceInspector.getCacheSizeBytes())
    val cacheSizeBytes: StateFlow<Long> = _cacheSizeBytes.asStateFlow()

    // AI & Media states
    private val _analysisState = MutableStateFlow<AnalysisUiState>(AnalysisUiState.Idle)
    val analysisState: StateFlow<AnalysisUiState> = _analysisState.asStateFlow()

    private val _exportState = MutableStateFlow<ExportUiState>(ExportUiState.Idle)
    val exportState: StateFlow<ExportUiState> = _exportState.asStateFlow()

    private val _commentaryState = MutableStateFlow<AiTextState>(AiTextState.Idle)
    val commentaryState: StateFlow<AiTextState> = _commentaryState.asStateFlow()

    private val _seoState = MutableStateFlow<SeoUiState>(SeoUiState.Idle)
    val seoState: StateFlow<SeoUiState> = _seoState.asStateFlow()

    private val _memeSuggestState = MutableStateFlow<MemeSuggestUiState>(MemeSuggestUiState.Idle)
    val memeSuggestState: StateFlow<MemeSuggestUiState> = _memeSuggestState.asStateFlow()

    private val _commentReplyState = MutableStateFlow<AiTextState>(AiTextState.Idle)
    val commentReplyState: StateFlow<AiTextState> = _commentReplyState.asStateFlow()

    private val _analyticsAdviceState = MutableStateFlow<AiTextState>(AiTextState.Idle)
    val analyticsAdviceState: StateFlow<AiTextState> = _analyticsAdviceState.asStateFlow()

    // Nexvoro AI HUD, Voice, Memory, Phone Commands, Agent Tasks & Vision states
    private val _nexvoroMessages = MutableStateFlow(
        listOf(
            NexvoroMessage(
                isUser = false,
                text = "Online and ready, PS PARTHIB. Say \"Hey Nexvoro\" or type a command — open apps, set alarms, search live weather & news, scan photos with OCR, run multi-step agent tasks, or code and edit videos.",
                action = NexvoroActionType.OPEN_STUDIO,
                actionNote = "Open Editing Studio",
                voiceLocaleTag = "en-US",
                followUpSuggestions = listOf(
                    "Set an alarm for 7:00 AM",
                    "Today's weather & top news",
                    "Remember my daily routine"
                )
            )
        )
    )
    val nexvoroMessages: StateFlow<List<NexvoroMessage>> = _nexvoroMessages.asStateFlow()

    val chatSessions: StateFlow<List<com.example.data.local.NexvoroChatSessionEntity>> = dao.observeChatSessions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _activeChatSessionId = MutableStateFlow("session_default")
    val activeChatSessionId: StateFlow<String> = _activeChatSessionId.asStateFlow()

    private val _proCodingModeEnabled = MutableStateFlow(false)
    val proCodingModeEnabled: StateFlow<Boolean> = _proCodingModeEnabled.asStateFlow()

    private val _nexvoroThinking = MutableStateFlow(false)
    val nexvoroThinking: StateFlow<Boolean> = _nexvoroThinking.asStateFlow()

    private val _nexvoroSpeakEvent = MutableStateFlow<NexvoroSpeakEvent?>(null)
    val nexvoroSpeakEvent: StateFlow<NexvoroSpeakEvent?> = _nexvoroSpeakEvent.asStateFlow()

    private val _nexvoroLanguageMode = MutableStateFlow("AUTO_ENGLISH_DEFAULT")
    val nexvoroLanguageMode: StateFlow<String> = _nexvoroLanguageMode.asStateFlow()

    private val _nexvoroWebSearchEnabled = MutableStateFlow(true)
    val nexvoroWebSearchEnabled: StateFlow<Boolean> = _nexvoroWebSearchEnabled.asStateFlow()

    private val _nexvoroAttachment = MutableStateFlow<NexvoroAttachment?>(null)
    val nexvoroAttachment: StateFlow<NexvoroAttachment?> = _nexvoroAttachment.asStateFlow()

    private val _pendingConfirmation = MutableStateFlow<PendingSensitiveAction?>(null)
    val pendingConfirmation: StateFlow<PendingSensitiveAction?> = _pendingConfirmation.asStateFlow()

    private val _activeAgentPlan = MutableStateFlow<NexvoroAgentPlan?>(null)
    val activeAgentPlan: StateFlow<NexvoroAgentPlan?> = _activeAgentPlan.asStateFlow()

    private val _isAgentPlanning = MutableStateFlow(false)
    val isAgentPlanning: StateFlow<Boolean> = _isAgentPlanning.asStateFlow()

    private val _isAppUnlocked = MutableStateFlow(false)
    val isAppUnlocked: StateFlow<Boolean> = _isAppUnlocked.asStateFlow()

    private val _translationState = MutableStateFlow<TranslationUiState>(TranslationUiState.Idle)
    val translationState: StateFlow<TranslationUiState> = _translationState.asStateFlow()

    private val _youtubeUploadState = MutableStateFlow<YouTubeUploadUiState>(YouTubeUploadUiState.Idle)
    val youtubeUploadState: StateFlow<YouTubeUploadUiState> = _youtubeUploadState.asStateFlow()

    private val _preferredScheduleHours = MutableStateFlow(0)
    val preferredScheduleHours: StateFlow<Int> = _preferredScheduleHours.asStateFlow()

    private val _autoEditState = MutableStateFlow<AutoEditUiState>(AutoEditUiState.Idle)
    val autoEditState: StateFlow<AutoEditUiState> = _autoEditState.asStateFlow()

    private val _aiMediaGenState = MutableStateFlow<AiMediaGenUiState>(AiMediaGenUiState.Idle)
    val aiMediaGenState: StateFlow<AiMediaGenUiState> = _aiMediaGenState.asStateFlow()

    private val _flopDoctorState = MutableStateFlow<AiTextState>(AiTextState.Idle)
    val flopDoctorState: StateFlow<AiTextState> = _flopDoctorState.asStateFlow()

    private val _scriptDocState = MutableStateFlow<AiTextState>(AiTextState.Idle)
    val scriptDocState: StateFlow<AiTextState> = _scriptDocState.asStateFlow()

    private val _liveReplyState = MutableStateFlow<AiTextState>(AiTextState.Idle)
    val liveReplyState: StateFlow<AiTextState> = _liveReplyState.asStateFlow()

    // Thumbnail Studio state
    private val _thumbnailConfig = MutableStateFlow(ThumbnailConfig())
    val thumbnailConfig: StateFlow<ThumbnailConfig> = _thumbnailConfig.asStateFlow()

    private val _thumbnailBgBitmap = MutableStateFlow<Bitmap?>(null)
    private val _thumbnailPreview = MutableStateFlow<Bitmap?>(null)
    val thumbnailPreview: StateFlow<Bitmap?> = _thumbnailPreview.asStateFlow()

    private val _thumbnailSavedPath = MutableStateFlow<String?>(null)
    val thumbnailSavedPath: StateFlow<String?> = _thumbnailSavedPath.asStateFlow()

    // Verified Google Account + Founder Admin state
    private val _signedInGoogleAccount = MutableStateFlow<VerifiedGoogleAccount?>(null)
    val signedInGoogleAccount: StateFlow<VerifiedGoogleAccount?> = _signedInGoogleAccount.asStateFlow()

    val isFounderAdmin: Boolean
        get() = _signedInGoogleAccount.value?.isFounderAdmin == true

    val isAgeAdultOrFounder: StateFlow<Boolean> = combine(userSettings, signedInGoogleAccount) { settings, acct ->
        settings.isAdult18Plus || (acct?.isFounderAdmin == true)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val effectiveMatureModeEnabled: StateFlow<Boolean> = combine(userSettings, signedInGoogleAccount) { settings, acct ->
        (settings.isAdult18Plus || (acct?.isFounderAdmin == true)) && settings.matureCreatorModeEnabled
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    private val _liveAutoPilotEnabled = MutableStateFlow(false)
    val liveAutoPilotEnabled: StateFlow<Boolean> = _liveAutoPilotEnabled.asStateFlow()

    // YouTube state
    private val _youtubeState = MutableStateFlow(
        YouTubeUiState(isOAuthClientConfigured = true)
    )
    val youtubeState: StateFlow<YouTubeUiState> = _youtubeState.asStateFlow()

    // Modular 16+ SKILL.md Playbook System (Claude-style dynamic skills)
    private val _allSkills = MutableStateFlow<List<com.example.data.ai.NexvoroSkill>>(emptyList())
    val allSkills: StateFlow<List<com.example.data.ai.NexvoroSkill>> = _allSkills.asStateFlow()

    private val _disabledSkillIds = MutableStateFlow<Set<String>>(emptySet())
    val disabledSkillIds: StateFlow<Set<String>> = _disabledSkillIds.asStateFlow()

    private val _pinnedSkillIds = MutableStateFlow<Set<String>>(emptySet())
    val pinnedSkillIds: StateFlow<Set<String>> = _pinnedSkillIds.asStateFlow()

    private val _lastActivatedSkills = MutableStateFlow<List<String>>(emptyList())
    val lastActivatedSkills: StateFlow<List<String>> = _lastActivatedSkills.asStateFlow()

    // Toast / Snackbar banner
    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    init {
        refreshThumbnailPreview()
        viewModelScope.launch(Dispatchers.IO) {
            _allSkills.value = skillRegistry.loadAllSkills()
        }
        viewModelScope.launch {
            runCatching {
                val allLogs = dao.getAllChatLogs()
                if (allLogs.isNotEmpty()) {
                    val latestSessionId = allLogs.last().sessionId
                    _activeChatSessionId.value = latestSessionId
                    loadMessagesForSessionInternal(latestSessionId)
                }
            }
        }
        viewModelScope.launch {
            userSettings.collect { s ->
                if (s.signedInEmail.isNotBlank() && _signedInGoogleAccount.value == null) {
                    _signedInGoogleAccount.value = VerifiedGoogleAccount(
                        email = s.signedInEmail,
                        displayName = s.signedInName.ifBlank { s.signedInEmail.substringBefore("@") },
                        photoUrl = s.signedInPhotoUrl,
                        emailVerified = true,
                        isFounderAdmin = s.signedInEmail.equals(
                            com.example.data.youtube.FOUNDER_ADMIN_EMAIL,
                            ignoreCase = true
                        )
                    )
                }
            }
        }
    }

    private fun defaultWelcomeMessage() = NexvoroMessage(
        isUser = false,
        text = "Online and ready, PS PARTHIB. Say \"Hey Nexvoro\" or type a command — open apps, set alarms, search live weather & news, scan photos with OCR, run multi-step agent tasks, or code and edit videos.",
        action = NexvoroActionType.OPEN_STUDIO,
        actionNote = "Open Editing Studio",
        voiceLocaleTag = "en-US",
        followUpSuggestions = listOf(
            "Set an alarm for 7:00 AM",
            "Today's weather & top news",
            "Remember my daily routine"
        )
    )

    private suspend fun loadMessagesForSessionInternal(sessionId: String) {
        val saved = dao.getChatLogsForSession(sessionId)
        _nexvoroMessages.value = if (saved.isNotEmpty()) {
            saved.map { log ->
                NexvoroMessage(
                    id = log.id,
                    isUser = log.isUser,
                    text = log.messageText,
                    action = runCatching { NexvoroActionType.valueOf(log.actionName) }
                        .getOrDefault(NexvoroActionType.NONE),
                    actionNote = log.actionNote,
                    voiceLocaleTag = log.voiceLocaleTag,
                    attachmentBadge = log.attachmentBadge
                )
            }
        } else {
            listOf(defaultWelcomeMessage())
        }
    }

    fun toggleProCodingMode() {
        val next = !_proCodingModeEnabled.value
        _proCodingModeEnabled.value = next
        showBanner(
            if (next) "Pro Coding Mode ON — Principal Engineer code blocks active."
            else "Pro Coding Mode OFF — Standard Nexvoro AI active."
        )
    }

    fun startNewChatSession() {
        val newId = "session_${System.currentTimeMillis()}"
        _activeChatSessionId.value = newId
        _nexvoroMessages.value = listOf(defaultWelcomeMessage())
        showBanner("Started a new Nexvoro AI chat thread.")
    }

    fun openChatSession(sessionId: String) {
        _activeChatSessionId.value = sessionId
        viewModelScope.launch {
            loadMessagesForSessionInternal(sessionId)
        }
    }

    fun deleteChatSession(sessionId: String) {
        viewModelScope.launch {
            dao.deleteChatLogsForSession(sessionId)
            dao.deleteChatSession(sessionId)
            if (_activeChatSessionId.value == sessionId) {
                startNewChatSession()
            }
            showBanner("Deleted chat history thread.")
        }
    }

    fun clearBanner() {
        _bannerMessage.value = null
    }

    fun showBanner(message: String) {
        _bannerMessage.value = message
    }

    // --- Navigation ---
    fun navigateTo(screen: AppScreen, replaceTop: Boolean = false) {
        _backStack.update { stack ->
            if (replaceTop && stack.isNotEmpty()) {
                stack.dropLast(1) + screen
            } else if (stack.lastOrNull() == screen) {
                stack
            } else {
                (stack + screen).takeLast(12)
            }
        }
    }

    fun navigateToRootTab(tab: AppScreen) {
        _backStack.value = listOf(tab)
    }

    fun navigateBack(): Boolean {
        val current = _backStack.value
        return if (current.size > 1) {
            _backStack.value = current.dropLast(1)
            true
        } else if (current.lastOrNull() != AppScreen.HOME && current.lastOrNull() != AppScreen.SPLASH && current.lastOrNull() != AppScreen.ONBOARDING) {
            _backStack.value = listOf(AppScreen.HOME)
            true
        } else {
            false
        }
    }

    fun finishSplash() {
        val hasVerifiedLogin = _signedInGoogleAccount.value != null || userSettings.value.signedInEmail.isNotBlank()
        val next = if (userSettings.value.onboardingCompleted && hasVerifiedLogin) AppScreen.HOME else AppScreen.ONBOARDING
        _backStack.value = listOf(next)
    }

    fun completeOnboarding() {
        viewModelScope.launch {
            prefsRepo.setOnboardingCompleted(true)
            _backStack.value = listOf(AppScreen.HOME)
        }
    }

    // --- Device Diagnostics & Import ---
    fun refreshDeviceHealth() {
        _deviceHealth.value = deviceInspector.inspectDevice()
        _cacheSizeBytes.value = deviceInspector.getCacheSizeBytes()
    }

    fun inspectPickedVideo(uri: Uri) {
        viewModelScope.launch {
            _importError.value = null
            // Attempt persistable URI permission when granted via SAF OpenDocument
            runCatching {
                appContext.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val res = deviceInspector.inspectVideo(uri)
            res.onSuccess { info ->
                _inspectedImport.value = info
            }.onFailure { err ->
                _importError.value = err.localizedMessage ?: "Failed to inspect selected video."
            }
        }
    }

    fun createProjectFromImport(
        title: String,
        gameCategory: GameCategory,
        autoRunNexvoroEdit: Boolean = false
    ) {
        val info = _inspectedImport.value ?: return
        viewModelScope.launch {
            val cleanTitle = title.trim().ifBlank { info.displayName.substringBeforeLast('.') }
            val projectId = dao.insertProject(
                VideoProjectEntity(
                    title = cleanTitle,
                    gameCategory = gameCategory.name,
                    primaryVideoUri = info.uri,
                    totalDurationMs = info.durationMs,
                    width = info.width,
                    height = info.height
                )
            )
            dao.insertClip(
                TimelineClipEntity(
                    projectId = projectId,
                    orderIndex = 0,
                    sourceUri = info.uri,
                    label = "Clip 1 • ${info.displayName.take(18)}",
                    originalDurationMs = info.durationMs,
                    trimStartMs = 0L,
                    trimEndMs = info.durationMs.coerceAtLeast(1000L)
                )
            )
            _activeProjectId.value = projectId
            _inspectedImport.value = null
            _analysisState.value = AnalysisUiState.Idle
            navigateTo(AppScreen.EDITING_STUDIO)
            if (autoRunNexvoroEdit) {
                showBanner("Project created — launching Nexvoro Auto-Edit now.")
                kotlinx.coroutines.delay(180L)
                runNexvoroAutoEdit("High-Retention Cyberpunk + Funny Memes + Dynamic Zoom")
            } else {
                showBanner("Project \"$cleanTitle\" ready in AI Editing Studio.")
            }
        }
    }

    fun openProject(projectId: Long, destination: AppScreen = AppScreen.EDITING_STUDIO) {
        _activeProjectId.value = projectId
        _analysisState.value = AnalysisUiState.Idle
        navigateTo(destination)
    }

    fun deleteProject(projectId: Long) {
        viewModelScope.launch {
            dao.deleteClipsForProject(projectId)
            dao.deleteMomentsForProject(projectId)
            dao.deleteProject(projectId)
            if (_activeProjectId.value == projectId) {
                _activeProjectId.value = null
            }
            showBanner("Project deleted.")
        }
    }

    fun duplicateProject(project: VideoProjectEntity) {
        viewModelScope.launch {
            val clips = dao.getClipsForProject(project.id)
            val newId = dao.insertProject(
                project.copy(
                    id = 0,
                    title = "${project.title} (Copy)",
                    createdAtMs = System.currentTimeMillis(),
                    updatedAtMs = System.currentTimeMillis()
                )
            )
            if (clips.isNotEmpty()) {
                dao.insertClips(clips.map { it.copy(id = 0, projectId = newId) })
            }
            showBanner("Duplicated project.")
        }
    }

    // --- Real Video Editing Operations (Trim, Cut, Join, Reorder, Effects, Audio) ---
    fun appendClipToActiveProject(uri: Uri) {
        val projectId = _activeProjectId.value ?: return
        viewModelScope.launch {
            runCatching {
                appContext.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            deviceInspector.inspectVideo(uri).onSuccess { info ->
                val existing = dao.getClipsForProject(projectId)
                dao.insertClip(
                    TimelineClipEntity(
                        projectId = projectId,
                        orderIndex = existing.size,
                        sourceUri = info.uri,
                        label = "Clip ${existing.size + 1} • ${info.displayName.take(16)}",
                        originalDurationMs = info.durationMs,
                        trimStartMs = 0L,
                        trimEndMs = info.durationMs.coerceAtLeast(1000L)
                    )
                )
                recomputeProjectDuration(projectId)
                showBanner("Joined new clip onto timeline.")
            }.onFailure {
                showBanner("Could not read clip: ${it.localizedMessage}")
            }
        }
    }

    fun updateClipTrim(clip: TimelineClipEntity, newStartMs: Long, newEndMs: Long) {
        viewModelScope.launch {
            val safeStart = newStartMs.coerceIn(0L, (clip.originalDurationMs - 500L).coerceAtLeast(0L))
            val safeEnd = newEndMs.coerceIn((safeStart + 500L).coerceAtMost(clip.originalDurationMs), clip.originalDurationMs)
            dao.updateClip(clip.copy(trimStartMs = safeStart, trimEndMs = safeEnd))
            recomputeProjectDuration(clip.projectId)
        }
    }

    fun splitClipAtMidpoint(clip: TimelineClipEntity) {
        viewModelScope.launch {
            val span = clip.trimEndMs - clip.trimStartMs
            if (span < 1500L) {
                showBanner("Clip is too short to split.")
                return@launch
            }
            val mid = clip.trimStartMs + (span / 2L)
            val all = dao.getClipsForProject(clip.projectId).toMutableList()
            val idx = all.indexOfFirst { it.id == clip.id }
            if (idx < 0) return@launch

            val firstHalf = clip.copy(trimEndMs = mid, label = "${clip.label.take(14)} A")
            val secondHalf = clip.copy(id = 0, trimStartMs = mid, label = "${clip.label.take(14)} B")

            dao.updateClip(firstHalf)
            val insertedId = dao.insertClip(secondHalf)
            val reordered = mutableListOf<TimelineClipEntity>()
            all.forEachIndexed { i, item ->
                if (i == idx) {
                    reordered.add(firstHalf)
                    reordered.add(secondHalf.copy(id = insertedId))
                } else {
                    reordered.add(item)
                }
            }
            reordered.forEachIndexed { order, item ->
                dao.updateClip(item.copy(orderIndex = order))
            }
            recomputeProjectDuration(clip.projectId)
            showBanner("Split clip cleanly into two segments.")
        }
    }

    fun toggleClipBoringExcluded(clip: TimelineClipEntity) {
        viewModelScope.launch {
            dao.updateClip(clip.copy(isBoringExcluded = !clip.isBoringExcluded))
            recomputeProjectDuration(clip.projectId)
        }
    }

    fun moveClipOrder(clip: TimelineClipEntity, delta: Int) {
        viewModelScope.launch {
            val all = dao.getClipsForProject(clip.projectId).toMutableList()
            val index = all.indexOfFirst { it.id == clip.id }
            val target = (index + delta).coerceIn(0, all.lastIndex)
            if (index < 0 || index == target) return@launch
            val moved = all.removeAt(index)
            all.add(target, moved)
            all.forEachIndexed { idx, item ->
                dao.updateClip(item.copy(orderIndex = idx))
            }
        }
    }

    fun deleteClip(clip: TimelineClipEntity) {
        viewModelScope.launch {
            dao.deleteClip(clip.id)
            recomputeProjectDuration(clip.projectId)
        }
    }

    fun updateActiveProject(transform: (VideoProjectEntity) -> VideoProjectEntity) {
        val current = activeProject.value ?: return
        viewModelScope.launch {
            dao.updateProject(transform(current).copy(updatedAtMs = System.currentTimeMillis()))
        }
    }

    fun attachBackgroundAudio(uri: Uri, label: String) {
        runCatching {
            appContext.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        updateActiveProject { it.copy(bgMusicUri = uri.toString(), bgMusicLabel = label) }
        showBanner("Attached background track: $label")
    }

    fun removeBackgroundAudio() {
        updateActiveProject { it.copy(bgMusicUri = "", bgMusicLabel = "") }
    }

    private suspend fun recomputeProjectDuration(projectId: Long) {
        val clips = dao.getClipsForProject(projectId)
        val total = clips.filter { !it.isBoringExcluded }.sumOf { (it.trimEndMs - it.trimStartMs).coerceAtLeast(0L) }
        dao.getProjectById(projectId)?.let { proj ->
            dao.updateProject(proj.copy(totalDurationMs = total, updatedAtMs = System.currentTimeMillis()))
        }
    }

    // --- Real On-Device Frame/Audio Sampling + Gemini Multimodal Video Analysis ---
    fun runSmartVideoAnalysis() {
        val project = activeProject.value
        if (project == null || project.primaryVideoUri.isBlank()) {
            _analysisState.value = AnalysisUiState.Error("Import or open a gameplay project before running analysis.")
            return
        }
        val settings = userSettings.value
        if (!isFounderAdmin && settings.aiAnalysesUsedToday >= UserSettings.FREE_DAILY_AI_LIMIT) {
            _analysisState.value = AnalysisUiState.Error(
                "Free daily AI analysis limit (${UserSettings.FREE_DAILY_AI_LIMIT}/${UserSettings.FREE_DAILY_AI_LIMIT}) reached. Resets tomorrow."
            )
            return
        }

        viewModelScope.launch {
            _analysisState.value = AnalysisUiState.Running(0.05f, "Inspecting video & audio tracks...")
            try {
                val sampleRes = frameAnalyzer.sampleVideoAndAudio(
                    uri = Uri.parse(project.primaryVideoUri),
                    sampleCount = settings.autoFrameSampleCount
                ) { progress, stage ->
                    _analysisState.value = AnalysisUiState.Running(progress * 0.65f, stage)
                }

                val payload = sampleRes.getOrElse { err ->
                    _analysisState.value = AnalysisUiState.Error(
                        err.localizedMessage ?: "Failed to sample video frames on device."
                    )
                    return@launch
                }

                _analysisState.value = AnalysisUiState.Running(
                    0.75f,
                    "Sending ${payload.sampledFrameCount} sampled keyframes to Gemini AI..."
                )

                val gameName = runCatching { GameCategory.valueOf(project.gameCategory).displayName }
                    .getOrDefault("Gaming")

                val (scopeNote, moments) = aiService.analyzeSampledGameplay(
                    projectId = project.id,
                    gameName = gameName,
                    videoTitle = project.title,
                    payload = payload
                )

                // Recycle bitmaps immediately after inference to keep RAM clean
                payload.frames.forEach { runCatching { it.bitmap.recycle() } }

                dao.deleteMomentsForProject(project.id)
                if (moments.isNotEmpty()) {
                    dao.insertMoments(moments)
                }
                prefsRepo.recordAiUsage()
                _analysisState.value = AnalysisUiState.Completed(
                    scopeNote = scopeNote,
                    framesSampled = payload.sampledFrameCount
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI analysis timed out", e)
                _analysisState.value = AnalysisUiState.Error("Gemini AI analysis timed out. Check internet and try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI analysis failed", e)
                _analysisState.value = AnalysisUiState.Error(
                    e.localizedMessage ?: "AI video analysis failed. Verify internet connection."
                )
            }
        }
    }

    fun toggleMomentApproved(moment: DetectedMomentEntity) {
        viewModelScope.launch {
            dao.updateMoment(moment.copy(isApproved = !moment.isApproved))
        }
    }

    fun adjustMomentTimestamps(moment: DetectedMomentEntity, startMs: Long, endMs: Long) {
        viewModelScope.launch {
            val safeStart = startMs.coerceAtLeast(0L)
            val safeEnd = endMs.coerceAtLeast(safeStart + 2000L)
            dao.updateMoment(moment.copy(timestampMs = safeStart, endTimestampMs = safeEnd))
        }
    }

    fun deleteMoment(momentId: Long) {
        viewModelScope.launch { dao.deleteMoment(momentId) }
    }

    fun applyApprovedMomentsToTimeline() {
        val project = activeProject.value ?: return
        val approved = activeMoments.value.filter { it.isApproved && it.category != "BORING" }
        if (approved.isEmpty()) {
            showBanner("Approve at least one non-boring moment first.")
            return
        }
        viewModelScope.launch {
            dao.deleteClipsForProject(project.id)
            val newClips = approved.mapIndexed { idx, moment ->
                TimelineClipEntity(
                    projectId = project.id,
                    orderIndex = idx,
                    sourceUri = project.primaryVideoUri,
                    label = "${moment.category} • ${moment.title.take(16)}",
                    originalDurationMs = project.totalDurationMs.coerceAtLeast(moment.endTimestampMs),
                    trimStartMs = moment.timestampMs,
                    trimEndMs = moment.endTimestampMs
                )
            }
            dao.insertClips(newClips)
            recomputeProjectDuration(project.id)
            showBanner("Built ${newClips.size}-clip highlight timeline (boring parts excluded).")
            navigateTo(AppScreen.EDITING_STUDIO)
        }
    }

    // --- Real Media3 Transformer MP4 Export & 9:16 Shorts Export ---
    fun exportActiveProject(
        qualityHeight: Int = 720,
        overrideAspectRatio: AspectRatioMode? = null,
        customOverlayText: String? = null,
        isShortsExport: Boolean = false
    ) {
        val project = activeProject.value
        val clips = activeClips.value
        if (project == null || clips.isEmpty()) {
            _exportState.value = ExportUiState.Error("Open a project with at least one video clip to export.")
            return
        }
        if (!isFounderAdmin && isShortsExport && userSettings.value.shortsExportedToday >= UserSettings.FREE_DAILY_SHORTS_LIMIT) {
            _exportState.value = ExportUiState.Error(
                "Free daily Shorts limit (${UserSettings.FREE_DAILY_SHORTS_LIMIT}/${UserSettings.FREE_DAILY_SHORTS_LIMIT}) reached."
            )
            return
        }

        viewModelScope.launch {
            _exportState.value = ExportUiState.Exporting(1, "Initializing Media3 Transformer...")
            val result = videoExporter.exportProjectToMp4(
                project = project,
                clips = clips,
                overrideAspectRatio = overrideAspectRatio,
                qualityHeight = qualityHeight,
                customOverlayText = customOverlayText
            ) { pct, stage ->
                _exportState.value = ExportUiState.Exporting(pct, stage)
            }

            result.onSuccess { outcome ->
                dao.insertExport(
                    ExportRecordEntity(
                        projectId = project.id,
                        projectTitle = project.title,
                        outputPath = outcome.outputPath,
                        formatLabel = outcome.formatLabel,
                        fileSizeBytes = outcome.fileSizeBytes,
                        durationMs = outcome.durationMs
                    )
                )
                dao.updateProject(project.copy(lastExportPath = outcome.outputPath, updatedAtMs = System.currentTimeMillis()))
                if (isShortsExport) prefsRepo.recordShortsExport()
                refreshDeviceHealth()
                _exportState.value = ExportUiState.Success(
                    outputPath = outcome.outputPath,
                    formatLabel = outcome.formatLabel,
                    savedToGallery = outcome.savedToGallery
                )
            }.onFailure { err ->
                Log.e(TAG, "Media3 export error", err)
                _exportState.value = ExportUiState.Error(
                    err.localizedMessage ?: "Export failed on device. Try 720p or a shorter clip."
                )
            }
        }
    }

    fun exportShortClip(
        startMs: Long,
        endMs: Long,
        captionText: String,
        shortsTitle: String
    ) {
        val project = activeProject.value
        if (project == null || project.primaryVideoUri.isBlank()) {
            _exportState.value = ExportUiState.Error("Select or import a gameplay video first.")
            return
        }
        if (!isFounderAdmin && userSettings.value.shortsExportedToday >= UserSettings.FREE_DAILY_SHORTS_LIMIT) {
            _exportState.value = ExportUiState.Error("Free daily Shorts limit reached.")
            return
        }

        val singleShortClip = TimelineClipEntity(
            projectId = project.id,
            orderIndex = 0,
            sourceUri = project.primaryVideoUri,
            label = shortsTitle.ifBlank { "Short Highlight" },
            originalDurationMs = project.totalDurationMs.coerceAtLeast(endMs),
            trimStartMs = startMs.coerceAtLeast(0L),
            trimEndMs = endMs.coerceAtLeast(startMs + 1500L)
        )

        viewModelScope.launch {
            _exportState.value = ExportUiState.Exporting(2, "Rendering 9:16 Vertical Short...")
            val result = videoExporter.exportProjectToMp4(
                project = project.copy(captionText = captionText),
                clips = listOf(singleShortClip),
                overrideAspectRatio = AspectRatioMode.VERTICAL_9_16,
                qualityHeight = 1080,
                customOverlayText = shortsTitle.take(28)
            ) { pct, stage ->
                _exportState.value = ExportUiState.Exporting(pct, stage)
            }

            result.onSuccess { outcome ->
                dao.insertExport(
                    ExportRecordEntity(
                        projectId = project.id,
                        projectTitle = shortsTitle.ifBlank { "${project.title} Short" },
                        outputPath = outcome.outputPath,
                        formatLabel = "Shorts 9:16 • MP4",
                        fileSizeBytes = outcome.fileSizeBytes,
                        durationMs = outcome.durationMs
                    )
                )
                prefsRepo.recordShortsExport()
                _exportState.value = ExportUiState.Success(
                    outputPath = outcome.outputPath,
                    formatLabel = "Shorts 9:16 MP4",
                    savedToGallery = outcome.savedToGallery
                )
                showBanner("Vertical 9:16 Short exported successfully!")
            }.onFailure { err ->
                _exportState.value = ExportUiState.Error(err.localizedMessage ?: "Shorts export failed.")
            }
        }
    }

    fun cancelActiveExport() {
        videoExporter.cancelExport()
        _exportState.value = ExportUiState.Idle
        showBanner("Export cancelled.")
    }

    fun deleteExportRecord(record: ExportRecordEntity) {
        viewModelScope.launch {
            runCatching { File(record.outputPath).delete() }
            dao.deleteExport(record.id)
            refreshDeviceHealth()
            showBanner("Export file removed.")
        }
    }

    fun buildShareFileIntent(filePath: String, mimeType: String): Intent? {
        val file = File(filePath)
        if (!file.exists()) return null
        return runCatching {
            val contentUri = FileProvider.getUriForFile(
                appContext,
                "${appContext.packageName}.fileprovider",
                file
            )
            Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, contentUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }.getOrNull()
    }

    // --- Procedural SFX & Meme Library ---
    fun previewMemeSfx(preset: OriginalMemePreset) {
        viewModelScope.launch {
            runCatching { sfxEngine.previewSfx(preset.sfxWaveType) }
                .onFailure { showBanner("Audio preview unavailable: ${it.localizedMessage}") }
        }
    }

    fun applyMemePresetToProject(preset: OriginalMemePreset) {
        if (activeProject.value == null) {
            showBanner("Open a project first to attach meme SFX & reaction badge.")
            return
        }
        viewModelScope.launch {
            val wavUri = sfxEngine.exportSfxToWavUri(preset)
            updateActiveProject {
                it.copy(
                    appliedMemeLabel = preset.overlayText,
                    appliedSfxId = preset.id,
                    bgMusicUri = wavUri.toString(),
                    bgMusicLabel = "SFX: ${preset.title}"
                )
            }
            showBanner("Applied \"${preset.title}\" reaction badge & original SFX to active project.")
        }
    }

    fun addUserCustomMeme(title: String, category: String, assetType: String, uriOrText: String) {
        if (title.isBlank() || uriOrText.isBlank()) return
        viewModelScope.launch {
            dao.insertCustomMeme(
                CustomMemeAssetEntity(
                    title = title.trim(),
                    category = category,
                    assetType = assetType,
                    uriOrText = uriOrText
                )
            )
            showBanner("Added custom meme asset \"$title\".")
        }
    }

    fun deleteCustomMeme(id: Long) {
        viewModelScope.launch { dao.deleteCustomMeme(id) }
    }

    fun requestAiMemeSuggestions(userNote: String) {
        val project = activeProject.value
        val gameName = project?.let {
            runCatching { GameCategory.valueOf(it.gameCategory).displayName }.getOrDefault("Gaming")
        } ?: "Gaming"

        viewModelScope.launch {
            _memeSuggestState.value = MemeSuggestUiState.Loading
            try {
                val items = aiService.suggestContextualMemes(
                    gameName = gameName,
                    moments = activeMoments.value,
                    userNote = userNote
                )
                _memeSuggestState.value = MemeSuggestUiState.Success(items)
            } catch (e: TimeoutCancellationException) {
                _memeSuggestState.value = MemeSuggestUiState.Error("Meme suggestion timed out. Try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Meme suggestions failed", e)
                _memeSuggestState.value = MemeSuggestUiState.Error(e.localizedMessage ?: "Failed to suggest memes.")
            }
        }
    }

    // --- Hindi/Hinglish & Multilingual AI Commentary ---
    fun generateCommentary(
        language: CommentaryLanguage,
        style: CommentaryStyle,
        customContext: String
    ) {
        val project = activeProject.value
        val gameName = project?.let {
            runCatching { GameCategory.valueOf(it.gameCategory).displayName }.getOrDefault("Gaming")
        } ?: "Gaming"
        val title = project?.title ?: "Gameplay Highlights"

        viewModelScope.launch {
            _commentaryState.value = AiTextState.Loading
            try {
                val full = aiService.streamCommentary(
                    gameName = gameName,
                    videoTitle = title,
                    moments = activeMoments.value,
                    customContext = customContext,
                    language = language,
                    style = style
                ) { partial ->
                    _commentaryState.value = AiTextState.Streaming(partial)
                }
                if (full.isNotBlank()) {
                    _commentaryState.value = AiTextState.Success(full)
                } else {
                    _commentaryState.value = AiTextState.Error("AI returned an empty commentary script.")
                }
            } catch (e: TimeoutCancellationException) {
                _commentaryState.value = AiTextState.Error("Commentary generation timed out. Try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Commentary failed", e)
                _commentaryState.value = AiTextState.Error(e.localizedMessage ?: "Commentary generation failed.")
            }
        }
    }

    // --- YouTube SEO Assistant ---
    fun generateSeoPack(language: CommentaryLanguage, extraTopic: String) {
        val project = activeProject.value
        val gameName = project?.let {
            runCatching { GameCategory.valueOf(it.gameCategory).displayName }.getOrDefault("Gaming")
        } ?: "Gaming"
        val title = project?.title ?: extraTopic.ifBlank { "Gaming Highlights" }
        val durationMs = project?.totalDurationMs ?: 600_000L

        viewModelScope.launch {
            _seoState.value = SeoUiState.Loading
            try {
                val pack = aiService.generateSeoPack(
                    gameName = gameName,
                    videoTitle = title,
                    durationMs = durationMs,
                    moments = activeMoments.value,
                    language = language,
                    extraTopic = extraTopic
                )
                _seoState.value = SeoUiState.Success(pack)
            } catch (e: TimeoutCancellationException) {
                _seoState.value = SeoUiState.Error("SEO generation timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "SEO generation failed", e)
                _seoState.value = SeoUiState.Error(e.localizedMessage ?: "SEO generation failed.")
            }
        }
    }

    // --- Thumbnail Studio ---
    fun updateThumbnailConfig(transform: (ThumbnailConfig) -> ThumbnailConfig) {
        _thumbnailConfig.update(transform)
        refreshThumbnailPreview()
    }

    fun loadThumbnailScreenshot(uri: Uri) {
        viewModelScope.launch {
            val bmp = thumbnailRenderer.loadBitmapFromUri(uri)
            if (bmp != null) {
                _thumbnailBgBitmap.value = bmp
                _thumbnailConfig.update { it.copy(sourceImageUri = uri.toString()) }
                refreshThumbnailPreview()
                showBanner("Loaded gameplay screenshot into Thumbnail Studio.")
            } else {
                showBanner("Could not decode selected screenshot.")
            }
        }
    }

    fun grabFrameFromActiveVideoForThumbnail(timestampMs: Long) {
        val uriStr = activeProject.value?.primaryVideoUri.orEmpty()
        if (uriStr.isBlank()) {
            showBanner("Import a gameplay video first to grab a frame.")
            return
        }
        viewModelScope.launch {
            val bmp = thumbnailRenderer.extractFrameFromVideo(Uri.parse(uriStr), timestampMs)
            if (bmp != null) {
                _thumbnailBgBitmap.value = bmp
                refreshThumbnailPreview()
                showBanner("Extracted gameplay frame for thumbnail.")
            } else {
                showBanner("Could not extract frame from video.")
            }
        }
    }

    private fun refreshThumbnailPreview() {
        val cfg = _thumbnailConfig.value
        val bg = _thumbnailBgBitmap.value
        _thumbnailPreview.value = thumbnailRenderer.renderThumbnailBitmap(cfg, bg, 640, 360)
    }

    fun exportHighResThumbnail() {
        viewModelScope.launch {
            val res = thumbnailRenderer.saveHighResThumbnail(_thumbnailConfig.value, _thumbnailBgBitmap.value)
            res.onSuccess { file ->
                _thumbnailSavedPath.value = file.absolutePath
                showBanner("Exported 1280×720 HD Thumbnail to Pictures/NexvoroAI!")
            }.onFailure { err ->
                showBanner("Thumbnail export failed: ${err.localizedMessage}")
            }
        }
    }

    // --- Official One-Tap Google Sign-In + YouTube Data API v3 & Analytics API v2 ---
    fun getYouTubeOAuthConsentUri(): Uri? = youtubeRepo.buildOfficialOAuthConsentUri()

    fun startOneTapGoogleYouTubeConnect(
        activity: android.app.Activity,
        onNeedsConsent: (android.content.IntentSender) -> Unit
    ) {
        viewModelScope.launch {
            _youtubeState.update {
                it.copy(
                    isLoading = true,
                    errorMessage = "",
                    statusMessage = "Opening Google Sign-In & YouTube permissions..."
                )
            }
            when (val res = googleAuthManager.startOneTapGoogleYouTubeConnect(activity)) {
                is YouTubeAuthFlowResult.AccessTokenReady -> {
                    connectYouTubeWithBearerToken(res.accessToken)
                }
                is YouTubeAuthFlowResult.NeedsConsentDialog -> {
                    _youtubeState.update { it.copy(isLoading = false, statusMessage = "Tick Allow on Google permissions popup...") }
                    onNeedsConsent(res.intentSender)
                }
                is YouTubeAuthFlowResult.SignedInAccountOnly -> {
                    _signedInGoogleAccount.value = res.account
                    prefsRepo.saveVerifiedGoogleAccount(res.account.email, res.account.displayName, res.account.photoUrl)
                    _youtubeState.update { it.copy(isLoading = false, statusMessage = res.reason, errorMessage = "") }
                    if (currentScreen == AppScreen.ONBOARDING) {
                        prefsRepo.setOnboardingCompleted(true)
                        _backStack.value = listOf(AppScreen.HOME)
                    }
                    if (res.account.isFounderAdmin) {
                        showBanner("Verified Founder PS PARTHIB (${res.account.email}) — Free Unlimited Admin Panel unlocked!")
                    } else {
                        showBanner("Signed in as ${res.account.email}. Founder Admin Panel is restricted to owner Gmail only.")
                    }
                }
                is YouTubeAuthFlowResult.Failure -> {
                    _youtubeState.update { it.copy(isLoading = false, errorMessage = res.message) }
                }
            }
        }
    }

    fun onGoogleConsentResult(activity: android.app.Activity, data: Intent?) {
        googleAuthManager.extractAccessTokenFromConsentResult(activity, data)
            .onSuccess { token ->
                connectYouTubeWithBearerToken(token)
            }
            .onFailure { err ->
                _youtubeState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = err.localizedMessage ?: "YouTube permission consent was cancelled."
                    )
                }
            }
    }

    fun connectYouTubeWithBearerToken(accessToken: String) {
        val clean = accessToken.trim()
        if (clean.isBlank()) {
            _youtubeState.update { it.copy(errorMessage = "Enter a valid Google OAuth 2.0 access token.") }
            return
        }
        viewModelScope.launch {
            _youtubeState.update { it.copy(isLoading = true, errorMessage = "", statusMessage = "Verifying Google account & YouTube channel...") }

            // 1. Cryptographically verify Google Account email via OAuth userinfo endpoint (for strict Founder Admin check)
            val verifiedProfile = youtubeRepo.fetchVerifiedGoogleUserInfo(clean).getOrNull()
            if (verifiedProfile != null) {
                _signedInGoogleAccount.value = verifiedProfile
                prefsRepo.saveVerifiedGoogleAccount(verifiedProfile.email, verifiedProfile.displayName, verifiedProfile.photoUrl)
                if (currentScreen == AppScreen.ONBOARDING) {
                    prefsRepo.setOnboardingCompleted(true)
                    _backStack.value = listOf(AppScreen.HOME)
                }
                if (verifiedProfile.isFounderAdmin) {
                    showBanner("Verified Founder PS PARTHIB (${verifiedProfile.email}) — Free Unlimited Admin Panel unlocked!")
                } else {
                    showBanner("Verified Google account: ${verifiedProfile.email}")
                }
            }

            // 2. Fetch authorized YouTube Channel, Comments, Live Chat & Analytics
            val channelRes = youtubeRepo.fetchAuthorizedChannel(clean)
            channelRes.onSuccess { channel ->
                lastYouTubeBearerToken = clean
                prefsRepo.saveYouTubeChannelMeta(channel.channelId, channel.title)
                val comments = youtubeRepo.fetchAuthorizedComments(clean, channel.channelId).getOrDefault(emptyList())
                val liveInfo = youtubeRepo.fetchActiveLiveBroadcast(clean).getOrNull()
                val liveMsgs = if (liveInfo != null) {
                    youtubeRepo.fetchLiveChatMessages(clean, liveInfo.first).getOrDefault(emptyList())
                } else emptyList()

                val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                val cal = Calendar.getInstance()
                val endDate = fmt.format(cal.time)
                cal.add(Calendar.DAY_OF_YEAR, -28)
                val startDate = fmt.format(cal.time)
                val analytics = youtubeRepo.fetchAuthorizedAnalytics(clean, startDate, endDate).getOrNull()

                _youtubeState.update {
                    it.copy(
                        isLoading = false,
                        channel = channel,
                        comments = comments,
                        analytics = analytics,
                        activeLiveChatId = liveInfo?.first.orEmpty(),
                        activeLiveTitle = liveInfo?.second.orEmpty(),
                        liveChatMessages = liveMsgs,
                        statusMessage = "Connected to ${channel.title}",
                        errorMessage = ""
                    )
                }
            }.onFailure { err ->
                val note = if (verifiedProfile != null) {
                    "Signed in as ${verifiedProfile.email}. YouTube channel sync note: ${err.localizedMessage}"
                } else {
                    err.localizedMessage ?: "YouTube API authorization failed."
                }
                _youtubeState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = note
                    )
                }
            }
        }
    }

    fun disconnectYouTube() {
        viewModelScope.launch {
            lastYouTubeBearerToken = ""
            _liveAutoPilotEnabled.value = false
            _signedInGoogleAccount.value = null
            googleAuthManager.clearGoogleSignInState()
            prefsRepo.clearYouTubeSession()
            prefsRepo.setOnboardingCompleted(false)
            _youtubeState.value = YouTubeUiState(isOAuthClientConfigured = true)
            _backStack.value = listOf(AppScreen.ONBOARDING)
            showBanner("Signed out of Google. Sign in with Google to continue.")
        }
    }

    fun draftCommentReply(viewerComment: String) {
        if (viewerComment.isBlank()) return
        val gameName = activeProject.value?.let {
            runCatching { GameCategory.valueOf(it.gameCategory).displayName }.getOrDefault("Gaming")
        } ?: "Gaming"
        viewModelScope.launch {
            _commentReplyState.value = AiTextState.Loading
            try {
                val res = aiService.streamCommentReply(
                    viewerComment = viewerComment,
                    gameName = gameName,
                    language = userSettings.value.preferredLanguage
                ) { partial ->
                    _commentReplyState.value = AiTextState.Streaming(partial)
                }
                _commentReplyState.value = AiTextState.Success(res)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _commentReplyState.value = AiTextState.Error(e.localizedMessage ?: "Reply draft failed.")
            }
        }
    }

    fun requestAnalyticsAiCoaching(creatorQuestion: String) {
        val snap = _youtubeState.value.analytics
        val summary = if (snap != null) {
            "Real authorized metrics (${snap.dateRangeLabel}): Views=${snap.views}, WatchTimeMins=${snap.watchTimeMinutes}, " +
                "AvgViewDurationSec=${snap.averageViewDurationSec}, SubsGained=${snap.subscribersGained}, SubsLost=${snap.subscribersLost}. " +
                "Creator question: ${creatorQuestion.ifBlank { "How can I improve CTR and retention?" }}"
        } else {
            "No YouTube Analytics account connected yet (do NOT invent numbers). Creator question: " +
                creatorQuestion.ifBlank { "How should a gaming channel diagnose high impressions with low CTR or early drop-offs?" }
        }
        viewModelScope.launch {
            _analyticsAdviceState.value = AiTextState.Loading
            try {
                val full = aiService.streamAnalyticsAdvice(summary) { partial ->
                    _analyticsAdviceState.value = AiTextState.Streaming(partial)
                }
                _analyticsAdviceState.value = AiTextState.Success(full)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _analyticsAdviceState.value = AiTextState.Error(e.localizedMessage ?: "AI coaching failed.")
            }
        }
    }

    // --- Settings, Voice Customizer & 18+ Age Verification ---
    fun updateDefaultExportQuality(quality: String) {
        viewModelScope.launch { prefsRepo.setDefaultExportQuality(quality) }
    }

    fun updatePreferredLanguage(lang: CommentaryLanguage) {
        viewModelScope.launch { prefsRepo.setPreferredLanguage(lang) }
    }

    fun updateFrameSampleCount(count: Int) {
        viewModelScope.launch { prefsRepo.setFrameSampleCount(count) }
    }

    fun updateVoiceProfile(profile: com.example.data.local.NexvoroVoiceProfile) {
        viewModelScope.launch {
            prefsRepo.setVoiceProfile(profile)
            showBanner("NEXVORO voice switched to ${profile.displayName}.")
        }
    }

    fun updateVoiceTuning(pitch: Float, rate: Float, voiceName: String) {
        viewModelScope.launch {
            prefsRepo.setVoiceTuning(pitch, rate, voiceName)
        }
    }

    fun setWakeWordOnly(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setWakeWordOnly(enabled)
            showBanner(
                if (enabled) "Wake-Word Guard ON — Nexvoro AI wakes when you say \"Hey Nexvoro\"."
                else "Direct Voice Mode ON — Nexvoro AI responds directly to voice commands."
            )
        }
    }

    fun submitBirthYearAgeVerification(birthYear: Int) {
        val currentYear = Calendar.getInstance().get(Calendar.YEAR)
        if (birthYear !in 1920..currentYear) {
            showBanner("Please enter a valid 4-digit birth year (e.g., 2006).")
            return
        }
        val age = currentYear - birthYear
        val isAdult = age >= 18
        viewModelScope.launch {
            prefsRepo.saveAgeVerification(birthYear, isAdult)
            if (isAdult) {
                showBanner("Age verified ($age years) — 18+ Mature Creator Mode is now available.")
            } else {
                showBanner("Account verified as under 18 — Safe Mode is strictly locked for your protection.")
            }
        }
    }

    fun setMatureCreatorMode(enabled: Boolean) {
        if (enabled && !isAgeAdultOrFounder.value) {
            showBanner("Complete 18+ Age Verification or sign in as Founder Admin first.")
            return
        }
        viewModelScope.launch {
            prefsRepo.setMatureCreatorMode(enabled)
            showBanner(
                if (enabled) "18+ Mature Creator & Roast Mode ENABLED."
                else "Safe Mode ENABLED."
            )
        }
    }

    fun handleSpokenVoiceUtterance(rawTranscript: String): com.example.data.media.WakeWordResult {
        val wakeRequired = userSettings.value.wakeWordOnlyEnabled
        val result = com.example.data.media.NexvoroWakeWordFilter.evaluateSpokenUtterance(
            rawTranscript = rawTranscript,
            wakeWordRequired = wakeRequired
        )
        if (result is com.example.data.media.WakeWordResult.Accepted) {
            sendNexvoroCommand(result.cleanedCommand, channel = "VOICE")
        }
        return result
    }

    fun sendLiveVisualFixCommand(bitmap: Bitmap, spokenPrompt: String, sourceLabel: String) {
        clearNexvoroAttachment()
        _nexvoroAttachment.value = NexvoroAttachment(
            displayName = sourceLabel,
            mimeType = "image/jpeg",
            bitmap = bitmap
        )
        val prompt = spokenPrompt.trim().ifBlank {
            "Inspect this live $sourceLabel carefully. Describe what you see, read any visible text, and fix any error shown."
        }
        sendNexvoroCommand(prompt, channel = "LIVE_VISUAL")
    }

    fun exportCapturedChatTranscript() {
        viewModelScope.launch {
            val logs = dao.getAllChatLogs()
            if (logs.isEmpty()) {
                showBanner("No captured chat or voice logs yet.")
                return@launch
            }
            val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
            val transcript = buildString {
                appendLine("=== NEXVORO AI — CAPTURED CHAT & VOICE TRANSCRIPT ===")
                appendLine("Owner: PS PARTHIB")
                appendLine("Entries: ${logs.size}")
                appendLine()
                logs.forEach { entry ->
                    val speaker = if (entry.isUser) "PS PARTHIB (${entry.channel})" else "NEXVORO AI"
                    appendLine("[${fmt.format(Date(entry.createdAtMs))}] $speaker:")
                    appendLine(entry.messageText)
                    if (entry.attachmentBadge.isNotBlank()) {
                        appendLine("  [Attachment: ${entry.attachmentBadge}]")
                    }
                    appendLine()
                }
            }
            saveTextAsDocument(
                title = "NEXVORO Transcript (${logs.size} msgs)",
                docType = "VOICE_CHAT_CAPTURE",
                language = "Multi-Language",
                content = transcript
            )
        }
    }

    fun clearCache() {
        val freed = deviceInspector.clearAppCache()
        refreshDeviceHealth()
        showBanner("Cleared ${com.example.data.media.formatFileSize(freed)} of temporary cache.")
    }

    // --- Nexvoro AI Command Core, Memory, Vision/OCR, Phone Control, Agent Planner & Safety Lock ---
    fun consumeNexvoroSpeakEvent() {
        _nexvoroSpeakEvent.value = null
    }

    fun speakTextWithNexvoro(text: String, localeTag: String = "en-US") {
        if (text.isNotBlank()) {
            _nexvoroSpeakEvent.value = NexvoroSpeakEvent(text, localeTag)
        }
    }

    fun setNexvoroLanguageMode(mode: String) {
        _nexvoroLanguageMode.value = mode
    }

    fun toggleNexvoroWebSearch() {
        _nexvoroWebSearchEnabled.update { !it }
    }

    fun clearNexvoroAttachment() {
        _nexvoroAttachment.value?.bitmap?.let { runCatching { it.recycle() } }
        _nexvoroAttachment.value = null
    }

    fun attachImageForNexvoro(uri: Uri) {
        viewModelScope.launch {
            val bmp = thumbnailRenderer.loadBitmapFromUri(uri)
            if (bmp != null) {
                clearNexvoroAttachment()
                _nexvoroAttachment.value = NexvoroAttachment(
                    displayName = uri.lastPathSegment?.takeLast(24) ?: "Attached Photo",
                    mimeType = "image/jpeg",
                    bitmap = bmp
                )
                showBanner("Photo attached — tap Read Text (OCR), Describe Photo, or ask a question.")
            } else {
                showBanner("Could not read selected image.")
            }
        }
    }

    fun attachBitmapForNexvoro(bitmap: Bitmap, label: String = "Camera Photo") {
        clearNexvoroAttachment()
        _nexvoroAttachment.value = NexvoroAttachment(
            displayName = label,
            mimeType = "image/jpeg",
            bitmap = bitmap
        )
        showBanner("Camera photo captured — tap Describe Photo, Read Text (OCR), or ask anything.")
    }

    fun attachDocumentForNexvoro(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val mime = appContext.contentResolver.getType(uri) ?: "text/plain"
                val name = uri.lastPathSegment?.substringAfterLast('/')?.take(28) ?: "Attached Document"
                val bytes = appContext.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: error("Unable to open selected document.")
                if (bytes.size > 15 * 1024 * 1024) {
                    error("File exceeds 15 MB mobile AI limit.")
                }
                clearNexvoroAttachment()
                if (mime == "application/pdf") {
                    _nexvoroAttachment.value = NexvoroAttachment(
                        displayName = name,
                        mimeType = "application/pdf",
                        rawBytes = bytes
                    )
                } else {
                    val decoded = bytes.toString(Charsets.UTF_8)
                    _nexvoroAttachment.value = NexvoroAttachment(
                        displayName = name,
                        mimeType = mime,
                        extractedText = decoded
                    )
                }
                showBanner("Document \"$name\" ready for Nexvoro AI.")
            }.onFailure { err ->
                showBanner("Could not read document: ${err.localizedMessage}")
            }
        }
    }

    fun translateWithNexvoro(sourceText: String, targetLanguage: String) {
        val clean = sourceText.trim()
        if (clean.isBlank()) return
        viewModelScope.launch {
            _translationState.value = TranslationUiState.Loading
            try {
                val res = assistantEngine.translateText(clean, targetLanguage)
                _translationState.value = TranslationUiState.Success(res)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _translationState.value = TranslationUiState.Error(e.localizedMessage ?: "Translation failed.")
            }
        }
    }

    // --- Skill 1: Persistent Personal Memory (Room DB) ---
    fun saveMemory(key: String, category: String, value: String, silent: Boolean = false) {
        val cleanKey = key.trim().ifBlank { category.trim().ifBlank { "Note" } }
        val cleanVal = value.trim()
        if (cleanVal.isBlank()) return
        val cleanCat = category.trim().ifBlank { "Preference" }
        viewModelScope.launch {
            val existing = dao.findMemoryByKey(cleanKey)
            dao.upsertMemory(
                NexvoroMemoryEntity(
                    id = existing?.id ?: 0L,
                    category = cleanCat,
                    memoryKey = cleanKey,
                    memoryValue = cleanVal,
                    updatedAtMs = System.currentTimeMillis()
                )
            )
            if (!silent) {
                showBanner("Saved to Memory: $cleanKey")
            }
        }
    }

    fun deleteMemory(id: Long) {
        viewModelScope.launch {
            dao.deleteMemory(id)
            showBanner("Removed memory entry.")
        }
    }

    fun clearMemories() {
        viewModelScope.launch {
            dao.clearMemories()
            showBanner("Cleared all personal memories.")
        }
    }

    // --- Skill 6: Safety PIN / Fingerprint Lock & Private Data Controls ---
    fun enableAppLock(pin: String, useDeviceCredential: Boolean) {
        val clean = pin.filter { it.isDigit() }
        if (clean.length !in 4..6) {
            showBanner("Enter a 4 to 6 digit PIN.")
            return
        }
        viewModelScope.launch {
            val hash = NexvoroPhoneController.sha256Pin(clean)
            prefsRepo.saveAppLockConfig(enabled = true, pinHash = hash, useDeviceCredential = useDeviceCredential)
            _isAppUnlocked.value = true
            showBanner("Safety PIN & Fingerprint Lock enabled.")
        }
    }

    fun disableAppLock() {
        viewModelScope.launch {
            prefsRepo.disableAppLock()
            _isAppUnlocked.value = true
            showBanner("Safety Lock disabled.")
        }
    }

    fun verifyAppLockPin(pin: String): Boolean {
        val savedHash = userSettings.value.appLockPinHash
        if (savedHash.isBlank()) return true
        return NexvoroPhoneController.sha256Pin(pin.trim()) == savedHash
    }

    fun unlockAppSession() {
        _isAppUnlocked.value = true
    }

    fun lockAppNow() {
        if (userSettings.value.appLockEnabled) {
            _isAppUnlocked.value = false
        }
    }

    fun clearAllPrivateMemoryAndChats() {
        viewModelScope.launch {
            dao.clearMemories()
            dao.clearChatLogs()
            chatSessions.value.forEach { dao.deleteChatSession(it.sessionId) }
            startNewChatSession()
            showBanner("Cleared all private memories and chat history.")
        }
    }

    private fun buildSensitiveActionDetail(
        action: NexvoroActionType,
        payload: NexvoroPhonePayload,
        scheduleHours: Int
    ): String = when (action) {
        NexvoroActionType.CALL_CONTACT -> "Open Phone dialer for: ${payload.target.ifBlank { "selected contact" }}"
        NexvoroActionType.SEND_MESSAGE -> "Draft SMS to ${payload.target.ifBlank { "recipient" }}: ${payload.detail.take(80)}"
        NexvoroActionType.SEND_EMAIL -> "Draft email to ${payload.target.ifBlank { "recipient" }}: ${payload.detail.take(80)}"
        NexvoroActionType.REVIEW_AND_SCHEDULE -> if (scheduleHours > 0) "Open Export Center to review & schedule YouTube post (+${scheduleHours}h)." else "Open Export Center to review before public YouTube upload."
        NexvoroActionType.DELETE_DATA -> payload.detail.ifBlank { "Confirm before deleting saved private data." }
        else -> payload.detail
    }

    fun confirmPendingSensitiveAction() {
        val pending = _pendingConfirmation.value ?: return
        _pendingConfirmation.value = null
        executeNexvoroAction(
            action = pending.action,
            suggestedScheduleHours = pending.suggestedScheduleHours,
            phonePayload = pending.phonePayload,
            bypassConfirmation = true
        )
    }

    fun cancelPendingSensitiveAction() {
        _pendingConfirmation.value = null
        showBanner("Cancelled sensitive action.")
        _nexvoroSpeakEvent.value = NexvoroSpeakEvent("Cancelled.", "en-US")
    }

    // --- Skill 5: Autonomous Multi-Step Agent Tasks ---
    fun startAgentGoal(goal: String) {
        val clean = goal.trim()
        if (clean.isBlank()) return
        viewModelScope.launch {
            _isAgentPlanning.value = true
            try {
                val plan = assistantEngine.generateAgentPlan(
                    goal = clean,
                    savedMemories = savedMemories.value,
                    hasLoadedVideo = activeProject.value != null,
                    isYouTubeConnected = _youtubeState.value.channel != null
                )
                _activeAgentPlan.value = plan
                _nexvoroSpeakEvent.value = NexvoroSpeakEvent("Plan ready. Starting step 1.", "en-US")
                advanceAgentPlanFrom(0)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showBanner("Agent planner error: ${e.localizedMessage ?: "Check internet connection."}")
            } finally {
                _isAgentPlanning.value = false
            }
        }
    }

    private fun updateAgentStep(indexOneBased: Int, transform: (NexvoroAgentStep) -> NexvoroAgentStep) {
        _activeAgentPlan.update { plan ->
            plan?.copy(steps = plan.steps.map { s -> if (s.index == indexOneBased) transform(s) else s })
        }
    }

    private suspend fun advanceAgentPlanFrom(startIdx: Int) {
        val plan = _activeAgentPlan.value ?: return
        for (i in startIdx until plan.steps.size) {
            val currentStep = _activeAgentPlan.value?.steps?.getOrNull(i) ?: break
            if (currentStep.status == AgentStepStatus.COMPLETED || currentStep.status == AgentStepStatus.SKIPPED) {
                continue
            }
            if (currentStep.requiresConfirmation || currentStep.actionType.isSensitive) {
                updateAgentStep(currentStep.index) {
                    it.copy(
                        status = AgentStepStatus.AWAITING_CONFIRMATION,
                        resultSummary = "Waiting for your confirmation before executing."
                    )
                }
                _nexvoroSpeakEvent.value = NexvoroSpeakEvent(
                    "Step ${currentStep.index} needs your approval: ${currentStep.title}.",
                    "en-US"
                )
                showBanner("Agent paused at Step ${currentStep.index} — tap Approve Step to continue.")
                return
            }
            executeAgentStepInternal(currentStep)
        }
        showBanner("Agent goal finished.")
        _nexvoroSpeakEvent.value = NexvoroSpeakEvent("All agent steps complete.", "en-US")
    }

    private suspend fun executeAgentStepInternal(step: NexvoroAgentStep) {
        updateAgentStep(step.index) { it.copy(status = AgentStepStatus.RUNNING, resultSummary = "Executing...") }
        runCatching {
            if (step.actionType != NexvoroActionType.NONE) {
                executeNexvoroAction(step.actionType, bypassConfirmation = true)
            }
            val stepRes = assistantEngine.processAssistantCommand(
                command = "Execute agent step ${step.index} (${step.title}): ${step.instruction}",
                activeProjectTitle = activeProject.value?.title,
                hasLoadedVideo = activeProject.value != null,
                hasExportedMp4 = exports.value.isNotEmpty(),
                isYouTubeConnected = _youtubeState.value.channel != null,
                conversationLanguageMode = _nexvoroLanguageMode.value,
                webSearchEnabled = _nexvoroWebSearchEnabled.value,
                attachment = null,
                recentHistory = _nexvoroMessages.value,
                savedMemories = savedMemories.value,
                isMatureCreatorMode = effectiveMatureModeEnabled.value,
                isFounderAdmin = isFounderAdmin,
                proCodingMode = _proCodingModeEnabled.value
            )
            _nexvoroMessages.update {
                it + NexvoroMessage(
                    isUser = false,
                    text = "Agent Step ${step.index} (${step.title}):\n${stepRes.replyText}",
                    action = stepRes.action,
                    actionNote = stepRes.actionSummary,
                    voiceLocaleTag = stepRes.voiceLocaleTag,
                    webSources = stepRes.webSources
                )
            }
            updateAgentStep(step.index) {
                it.copy(status = AgentStepStatus.COMPLETED, resultSummary = stepRes.replyText.take(140))
            }
        }.onFailure { err ->
            updateAgentStep(step.index) {
                it.copy(status = AgentStepStatus.FAILED, resultSummary = err.localizedMessage ?: "Step failed.")
            }
        }
    }

    fun approveAgentStep(stepIndex: Int) {
        val plan = _activeAgentPlan.value ?: return
        val idx = plan.steps.indexOfFirst { it.index == stepIndex }
        if (idx < 0) return
        val step = plan.steps[idx]
        viewModelScope.launch {
            executeAgentStepInternal(step)
            advanceAgentPlanFrom(idx + 1)
        }
    }

    fun skipAgentStep(stepIndex: Int) {
        val plan = _activeAgentPlan.value ?: return
        val idx = plan.steps.indexOfFirst { it.index == stepIndex }
        if (idx < 0) return
        updateAgentStep(stepIndex) { it.copy(status = AgentStepStatus.SKIPPED, resultSummary = "Skipped by user.") }
        viewModelScope.launch {
            advanceAgentPlanFrom(idx + 1)
        }
    }

    fun clearAgentPlan() {
        _activeAgentPlan.value = null
    }

    fun sendNexvoroCommand(rawCommand: String, channel: String = "CHAT") {
        val clean = rawCommand.trim()
        val currentAttachment = _nexvoroAttachment.value
        if (clean.isBlank() && currentAttachment == null) return
        val promptText = clean.ifBlank { "Describe this attached photo or document and read any visible text." }
        val badge = currentAttachment?.displayName.orEmpty()
        val sessionId = _activeChatSessionId.value
        val effectiveChannel = if (_proCodingModeEnabled.value && channel == "CHAT") "CODE" else channel

        _nexvoroMessages.update {
            it + NexvoroMessage(
                isUser = true,
                text = promptText,
                attachmentBadge = badge
            )
        }

        viewModelScope.launch {
            runCatching {
                val existingLogs = dao.getChatLogsForSession(sessionId)
                dao.insertChatLog(
                    com.example.data.local.NexvoroChatLogEntity(
                        sessionId = sessionId,
                        isUser = true,
                        channel = effectiveChannel,
                        messageText = promptText,
                        attachmentBadge = badge
                    )
                )
                val existingSession = chatSessions.value.firstOrNull { it.sessionId == sessionId }
                val sessionTitle = existingSession?.title?.ifBlank { promptText.take(44) }
                    ?: promptText.take(44)
                dao.upsertChatSession(
                    com.example.data.local.NexvoroChatSessionEntity(
                        sessionId = sessionId,
                        title = sessionTitle,
                        messageCount = existingLogs.size + 1,
                        createdAtMs = existingSession?.createdAtMs ?: System.currentTimeMillis(),
                        updatedAtMs = System.currentTimeMillis()
                    )
                )
            }
            _nexvoroThinking.value = true
            try {
                val selectedSkills = withContext(Dispatchers.IO) {
                    skillRegistry.selectActiveSkills(
                        query = promptText,
                        disabledSkillIds = _disabledSkillIds.value,
                        pinnedSkillIds = _pinnedSkillIds.value,
                        proCodingMode = _proCodingModeEnabled.value,
                        hasAttachment = currentAttachment != null
                    )
                }
                val skillPromptBlock = skillRegistry.buildPromptInjectionBlock(selectedSkills)
                _lastActivatedSkills.value = selectedSkills.map { it.name }

                val res = assistantEngine.processAssistantCommand(
                    command = promptText,
                    activeProjectTitle = activeProject.value?.title,
                    hasLoadedVideo = activeProject.value != null,
                    hasExportedMp4 = exports.value.isNotEmpty(),
                    isYouTubeConnected = _youtubeState.value.channel != null,
                    conversationLanguageMode = _nexvoroLanguageMode.value,
                    webSearchEnabled = _nexvoroWebSearchEnabled.value,
                    attachment = currentAttachment,
                    recentHistory = _nexvoroMessages.value,
                    savedMemories = savedMemories.value,
                    isMatureCreatorMode = effectiveMatureModeEnabled.value,
                    isFounderAdmin = isFounderAdmin,
                    proCodingMode = _proCodingModeEnabled.value,
                    activeSkills = selectedSkills,
                    skillPromptBlock = skillPromptBlock
                )
                if (res.suggestedScheduleHours > 0) {
                    _preferredScheduleHours.value = res.suggestedScheduleHours
                }
                res.memoryCapture?.let { cap ->
                    saveMemory(cap.key, cap.category, cap.value, silent = true)
                    showBanner("Remembered: ${cap.key}")
                }
                _nexvoroMessages.update {
                    it + NexvoroMessage(
                        isUser = false,
                        text = res.replyText,
                        action = res.action,
                        actionNote = res.actionSummary,
                        voiceLocaleTag = res.voiceLocaleTag,
                        webSources = res.webSources,
                        suggestedScheduleHours = res.suggestedScheduleHours,
                        followUpSuggestions = res.followUpSuggestions,
                        activeSkillNames = res.activeSkillNames
                    )
                }
                runCatching {
                    dao.insertChatLog(
                        com.example.data.local.NexvoroChatLogEntity(
                            sessionId = sessionId,
                            isUser = false,
                            channel = effectiveChannel,
                            messageText = res.replyText,
                            actionName = res.action.name,
                            actionNote = res.actionSummary,
                            voiceLocaleTag = res.voiceLocaleTag
                        )
                    )
                    val existingSession = chatSessions.value.firstOrNull { it.sessionId == sessionId }
                    val updatedCount = dao.getChatLogsForSession(sessionId).size
                    dao.upsertChatSession(
                        com.example.data.local.NexvoroChatSessionEntity(
                            sessionId = sessionId,
                            title = existingSession?.title ?: promptText.take(44),
                            messageCount = updatedCount,
                            createdAtMs = existingSession?.createdAtMs ?: System.currentTimeMillis(),
                            updatedAtMs = System.currentTimeMillis()
                        )
                    )
                }
                _nexvoroSpeakEvent.value = NexvoroSpeakEvent(res.speakText, res.voiceLocaleTag)
                clearNexvoroAttachment()

                // Butler execution policy: act immediately on safe commands; ask 1 confirmation before sensitive actions!
                when {
                    res.requiresConfirmation || res.action.isSensitive -> {
                        if (res.action != NexvoroActionType.NONE) {
                            _pendingConfirmation.value = PendingSensitiveAction(
                                action = res.action,
                                title = res.actionSummary.ifBlank { res.action.label },
                                detail = buildSensitiveActionDetail(res.action, res.phonePayload, res.suggestedScheduleHours),
                                phonePayload = res.phonePayload,
                                suggestedScheduleHours = res.suggestedScheduleHours
                            )
                        }
                    }
                    res.action == NexvoroActionType.GENERATE_AI_IMAGE -> {
                        val imgPrompt = res.mediaPrompt.ifBlank { promptText }
                        generateAiImageFromPrompt(imgPrompt, appendUserEcho = false)
                    }
                    res.action == NexvoroActionType.GENERATE_AI_VIDEO -> {
                        val vidPrompt = res.mediaPrompt.ifBlank { promptText }
                        generateAiVideoFromPrompt(vidPrompt, appendUserEcho = false)
                    }
                    res.action in setOf(
                        NexvoroActionType.OPEN_APP,
                        NexvoroActionType.SET_ALARM,
                        NexvoroActionType.SET_TIMER,
                        NexvoroActionType.ADD_CALENDAR_EVENT,
                        NexvoroActionType.AUTO_EDIT_VIDEO
                    ) -> {
                        executeNexvoroAction(
                            action = res.action,
                            suggestedScheduleHours = res.suggestedScheduleHours,
                            phonePayload = res.phonePayload,
                            bypassConfirmation = true
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Nexvoro AI command failed", e)
                _nexvoroMessages.update {
                    it + NexvoroMessage(
                        isUser = false,
                        text = "Network or AI error: ${e.localizedMessage ?: "Check internet connection and retry."}"
                    )
                }
            } finally {
                _nexvoroThinking.value = false
            }
        }
    }

    fun toggleSkillEnabled(skillId: String) {
        _disabledSkillIds.update { current ->
            if (skillId in current) current - skillId else current + skillId
        }
    }

    fun toggleSkillPinned(skillId: String) {
        _pinnedSkillIds.update { current ->
            when {
                skillId in current -> current - skillId
                current.size >= 2 -> (current.drop(1) + skillId).toSet()
                else -> current + skillId
            }
        }
        // Automatically ensure pinned skill is enabled
        _disabledSkillIds.update { it - skillId }
    }

    fun createCustomSkill(
        name: String,
        category: String,
        tagline: String,
        triggersCsv: String,
        instructionsBody: String
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            skillRegistry.saveCustomSkill(
                name = name,
                category = category,
                tagline = tagline,
                triggersCsv = triggersCsv,
                instructionsBody = instructionsBody
            ).onSuccess { created ->
                _allSkills.value = skillRegistry.loadAllSkills(forceReload = true)
                _pinnedSkillIds.update { (it.toList().takeLast(1) + created.id).toSet() }
                showBanner("Saved & pinned custom SKILL.md: ${created.name}")
            }.onFailure { err ->
                showBanner(err.message ?: "Could not save custom skill.")
            }
        }
    }

    fun deleteCustomSkill(skillId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            if (skillRegistry.deleteCustomSkill(skillId)) {
                _pinnedSkillIds.update { it - skillId }
                _disabledSkillIds.update { it - skillId }
                _allSkills.value = skillRegistry.loadAllSkills(forceReload = true)
                showBanner("Deleted custom SKILL.md")
            }
        }
    }

    fun generateAiImageFromPrompt(prompt: String, appendUserEcho: Boolean = true) {
        val clean = prompt.trim()
        if (clean.isBlank()) {
            _aiMediaGenState.value = AiMediaGenUiState.Error("Enter a prompt describing the AI image to create.")
            return
        }
        viewModelScope.launch {
            if (appendUserEcho) {
                _nexvoroMessages.update {
                    it + NexvoroMessage(isUser = true, text = "Generate AI Image: $clean")
                }
            }
            _aiMediaGenState.value = AiMediaGenUiState.Generating(
                progress = 0.35f,
                stage = "Creating AI image with Gemini (may take 30-60s)...",
                isVideo = false
            )
            try {
                val res = aiMediaGenerator.generateAiImage(appContext, clean)
                _aiMediaGenState.value = AiMediaGenUiState.SuccessImage(res.filePath, res.prompt)
                _nexvoroMessages.update {
                    it + NexvoroMessage(
                        isUser = false,
                        text = "Here is your AI-generated image (${res.width}×${res.height}) for: \"${res.prompt}\"",
                        generatedImagePath = res.filePath,
                        followUpSuggestions = listOf(
                            "Turn this idea into an AI video",
                            "Create another version in cyberpunk neon style"
                        )
                    )
                }
                prefsRepo.recordAiUsage()
                _nexvoroSpeakEvent.value = NexvoroSpeakEvent("Done. Your AI image is ready.", "en-US")
                showBanner("AI Image created and saved!")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI image generation failed", e)
                val errMsg = e.localizedMessage ?: "AI image generation failed. Check network or Firebase Blaze quota."
                _aiMediaGenState.value = AiMediaGenUiState.Error(errMsg)
                _nexvoroMessages.update {
                    it + NexvoroMessage(isUser = false, text = "AI Image error: $errMsg")
                }
            }
        }
    }

    fun generateAiVideoFromPrompt(prompt: String, appendUserEcho: Boolean = true) {
        val clean = prompt.trim()
        if (clean.isBlank()) {
            _aiMediaGenState.value = AiMediaGenUiState.Error("Enter a prompt describing the AI video to create.")
            return
        }
        viewModelScope.launch {
            if (appendUserEcho) {
                _nexvoroMessages.update {
                    it + NexvoroMessage(isUser = true, text = "Generate AI Video: $clean")
                }
            }
            _aiMediaGenState.value = AiMediaGenUiState.Generating(
                progress = 0.08f,
                stage = "Starting AI Video Studio (3 scenes + H.264 MP4)...",
                isVideo = true
            )
            try {
                val res = aiMediaGenerator.generateAiVideoMp4(appContext, clean) { p, stage ->
                    _aiMediaGenState.value = AiMediaGenUiState.Generating(p, stage, isVideo = true)
                }
                _aiMediaGenState.value = AiMediaGenUiState.SuccessVideo(
                    videoFilePath = res.videoFilePath,
                    previewImagePath = res.previewImagePath,
                    prompt = res.prompt,
                    durationMs = res.durationMs
                )
                runCatching {
                    dao.insertExport(
                        ExportRecordEntity(
                            projectId = activeProject.value?.id ?: 0L,
                            projectTitle = "Nexvoro AI Video • ${clean.take(24)}",
                            outputPath = res.videoFilePath,
                            formatLabel = "AI Video MP4 (720p • ${res.sceneCount} Scenes)",
                            fileSizeBytes = res.fileSizeBytes,
                            durationMs = res.durationMs
                        )
                    )
                }
                _nexvoroMessages.update {
                    it + NexvoroMessage(
                        isUser = false,
                        text = "Your AI Video MP4 (${res.durationMs / 1000}s, ${res.sceneCount} cinematic scenes) is ready! Tap below to play, share, or edit it in Studio.",
                        generatedImagePath = res.previewImagePath,
                        generatedVideoPath = res.videoFilePath,
                        followUpSuggestions = listOf(
                            "Write a viral YouTube title & description for this video",
                            "Generate a matching thumbnail image"
                        )
                    )
                }
                prefsRepo.recordAiUsage()
                _nexvoroSpeakEvent.value = NexvoroSpeakEvent("Done. Your AI video is ready.", "en-US")
                showBanner("AI Video MP4 created & saved to Export Center!")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI video generation failed", e)
                val errMsg = e.localizedMessage ?: "AI video generation failed. Check network or Firebase Blaze quota."
                _aiMediaGenState.value = AiMediaGenUiState.Error(errMsg)
                _nexvoroMessages.update {
                    it + NexvoroMessage(isUser = false, text = "AI Video error: $errMsg")
                }
            }
        }
    }

    fun openGeneratedVideoInStudio(videoFilePath: String, title: String) {
        viewModelScope.launch {
            val file = File(videoFilePath)
            if (!file.exists()) {
                showBanner("Generated video file not found.")
                return@launch
            }
            val uriStr = Uri.fromFile(file).toString()
            val projectId = dao.insertProject(
                VideoProjectEntity(
                    title = title.take(36).ifBlank { "NEXVORO AI Video" },
                    gameCategory = GameCategory.SHORTS_REELS.name,
                    primaryVideoUri = uriStr,
                    totalDurationMs = 9000L,
                    width = 720,
                    height = 720
                )
            )
            dao.insertClip(
                TimelineClipEntity(
                    projectId = projectId,
                    orderIndex = 0,
                    sourceUri = uriStr,
                    label = "AI Generated Clip",
                    originalDurationMs = 9000L,
                    trimStartMs = 0L,
                    trimEndMs = 9000L
                )
            )
            _activeProjectId.value = projectId
            navigateTo(AppScreen.EDITING_STUDIO)
            showBanner("AI Video loaded in Editing Studio!")
        }
    }

    fun shareLocalMediaFile(filePath: String, mimeType: String) {
        val file = File(filePath)
        if (!file.exists()) {
            showBanner("Media file not found on device.")
            return
        }
        runCatching {
            val uri = FileProvider.getUriForFile(appContext, "${appContext.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(
                Intent.createChooser(intent, "Share NEXVORO AI Media").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }.onFailure {
            showBanner("Unable to share file: ${it.localizedMessage}")
        }
    }

    fun saveGeneratedImageToMemeLibrary(filePath: String, label: String) {
        viewModelScope.launch {
            dao.insertCustomMeme(
                CustomMemeAssetEntity(
                    title = "AI Image: ${label.take(26)}",
                    category = "AI_GENERATED",
                    assetType = "USER_IMAGE",
                    uriOrText = filePath
                )
            )
            showBanner("Saved AI image to your Meme Library!")
        }
    }

    fun executeNexvoroAction(
        action: NexvoroActionType,
        suggestedScheduleHours: Int = 0,
        phonePayload: NexvoroPhonePayload = NexvoroPhonePayload(),
        bypassConfirmation: Boolean = false
    ) {
        if (suggestedScheduleHours > 0) {
            _preferredScheduleHours.value = suggestedScheduleHours
        }
        if (!bypassConfirmation && action.isSensitive) {
            _pendingConfirmation.value = PendingSensitiveAction(
                action = action,
                title = action.label,
                detail = buildSensitiveActionDetail(action, phonePayload, suggestedScheduleHours),
                phonePayload = phonePayload,
                suggestedScheduleHours = suggestedScheduleHours
            )
            return
        }
        when (action) {
            NexvoroActionType.NONE -> Unit
            NexvoroActionType.AUTO_EDIT_VIDEO -> {
                if (activeProject.value == null) {
                    showBanner("Import a raw video first, then Nexvoro AI will auto-edit it.")
                    navigateTo(AppScreen.IMPORT_GAMEPLAY)
                } else {
                    runNexvoroAutoEdit("Viral YouTube High-Retention + Scene-Matched Web Memes & Filters")
                }
            }
            NexvoroActionType.OPEN_STUDIO -> navigateTo(AppScreen.EDITING_STUDIO)
            NexvoroActionType.OPEN_REELS -> navigateTo(AppScreen.SHORTS_GENERATOR)
            NexvoroActionType.OPEN_FLOP_DOCTOR -> navigateTo(AppScreen.FLOP_DOCTOR)
            NexvoroActionType.OPEN_SCRIPT_DOCS -> navigateTo(AppScreen.SCRIPT_DOCS)
            NexvoroActionType.OPEN_LIVE_COPILOT -> navigateTo(AppScreen.LIVE_COPILOT)
            NexvoroActionType.OPEN_THUMBNAIL -> navigateTo(AppScreen.THUMBNAIL_STUDIO)
            NexvoroActionType.OPEN_SEO -> navigateTo(AppScreen.SEO_ASSISTANT)
            NexvoroActionType.EXPORT_MP4 -> {
                navigateTo(AppScreen.EXPORT_CENTER)
                exportActiveProject()
            }
            NexvoroActionType.REVIEW_AND_SCHEDULE -> navigateTo(AppScreen.EXPORT_CENTER)
            NexvoroActionType.OPEN_VOICE_LIVE -> navigateTo(AppScreen.VOICE_STUDIO)
            NexvoroActionType.OPEN_YOUTUBE_STUDIO -> navigateTo(AppScreen.YOUTUBE_CONNECT)
            NexvoroActionType.OPEN_PROJECTS -> navigateTo(AppScreen.PROJECTS)
            NexvoroActionType.OPEN_ADMIN_PANEL -> navigateTo(AppScreen.ADMIN_PANEL)
            NexvoroActionType.OPEN_MEME_SFX -> navigateTo(AppScreen.MEME_LIBRARY)
            NexvoroActionType.GENERATE_AI_IMAGE -> showBanner("Use the AI Image prompt box or tell Nexvoro AI what image to create.")
            NexvoroActionType.GENERATE_AI_VIDEO -> showBanner("Use the AI Video prompt box or tell Nexvoro AI what video to create.")
            NexvoroActionType.OPEN_APP -> {
                phoneController.openAppByName(phonePayload.target)
                    .onSuccess { showBanner(it) }
                    .onFailure { showBanner(it.message ?: "App not found.") }
            }
            NexvoroActionType.SET_ALARM -> {
                val h = if (phonePayload.hour in 0..23) phonePayload.hour else 7
                val m = phonePayload.minute.coerceIn(0, 59)
                phoneController.setAlarm(h, m, phonePayload.detail)
                    .onSuccess { showBanner(it) }
                    .onFailure { showBanner(it.message ?: "Could not open Clock app.") }
            }
            NexvoroActionType.SET_TIMER -> {
                val secs = if (phonePayload.durationSeconds > 0) phonePayload.durationSeconds else 300
                phoneController.setTimer(secs, phonePayload.detail)
                    .onSuccess { showBanner(it) }
                    .onFailure { showBanner(it.message ?: "Could not start timer.") }
            }
            NexvoroActionType.ADD_CALENDAR_EVENT -> {
                val delayMins = if (phonePayload.durationSeconds > 0) phonePayload.durationSeconds else 60
                phoneController.addCalendarEvent(phonePayload.target, phonePayload.detail, delayMins)
                    .onSuccess { showBanner(it) }
                    .onFailure { showBanner(it.message ?: "Could not open Calendar.") }
            }
            NexvoroActionType.CALL_CONTACT -> {
                phoneController.openDialer(phonePayload.target)
                    .onSuccess { showBanner(it) }
                    .onFailure { showBanner(it.message ?: "Could not open Phone dialer.") }
            }
            NexvoroActionType.SEND_MESSAGE -> {
                phoneController.openSmsComposer(phonePayload.target, phonePayload.detail)
                    .onSuccess { showBanner(it) }
                    .onFailure { showBanner(it.message ?: "Could not open Messages app.") }
            }
            NexvoroActionType.SEND_EMAIL -> {
                phoneController.openEmailComposer(phonePayload.target, "Message from Nexvoro AI", phonePayload.detail)
                    .onSuccess { showBanner(it) }
                    .onFailure { showBanner(it.message ?: "Could not open Email app.") }
            }
            NexvoroActionType.DELETE_DATA -> {
                clearMemories()
            }
        }
    }

    fun setPreferredScheduleHours(hours: Int) {
        _preferredScheduleHours.value = hours.coerceIn(0, 720)
    }

    /**
     * Publishes an approved MP4 to YouTube immediately OR schedules it with a timer (1h, 3h, 6h, 24h, custom).
     * - If YouTube OAuth is connected: performs real YouTube Data API v3 Resumable Upload with native `publishAt`
     *   scheduling so YouTube's own servers auto-publish at the exact timer even if the phone is offline.
     * - If YouTube OAuth is not connected yet: saves a local scheduled publish timer entry in Room DB so the user
     *   can track the countdown and connect/share with one tap.
     */
    fun publishOrScheduleVideoToYouTube(
        videoFilePath: String,
        title: String,
        description: String,
        delayHours: Int
    ) {
        val file = File(videoFilePath)
        if (!file.exists()) {
            _youtubeUploadState.value = YouTubeUploadUiState.Error("Exported MP4 file not found on device.")
            return
        }
        val safeTitle = title.trim().ifBlank { "NEXVORO AI Edited Video" }
        val scheduledEpochMs = if (delayHours > 0) {
            System.currentTimeMillis() + (delayHours * 3_600_000L)
        } else {
            System.currentTimeMillis()
        }
        val delayLabel = if (delayHours > 0) "+${delayHours}h Timer" else "Immediate Publish"
        val token = lastYouTubeBearerToken

        viewModelScope.launch {
            if (token.isNotBlank() && _youtubeState.value.channel != null) {
                _youtubeUploadState.value = YouTubeUploadUiState.Uploading(5, "Preparing YouTube Data API v3 upload...")
                val res = youtubeRepo.uploadVideoResumable(
                    accessToken = token,
                    videoFile = file,
                    title = safeTitle,
                    description = description.ifBlank { "Edited with NEXVORO AI by PS PARTHIB" },
                    privacyStatus = "public",
                    scheduledPublishEpochMs = if (delayHours > 0) scheduledEpochMs else null
                ) { pct, stage ->
                    _youtubeUploadState.value = YouTubeUploadUiState.Uploading(pct, stage)
                }

                res.onSuccess { ytId ->
                    dao.insertScheduledPublish(
                        ScheduledPublishEntity(
                            title = safeTitle,
                            description = description,
                            videoFilePath = videoFilePath,
                            scheduledPublishAtMs = scheduledEpochMs,
                            delayLabel = delayLabel,
                            status = if (delayHours > 0) "YOUTUBE_SCHEDULED" else "PUBLISHED_NOW",
                            youtubeVideoId = ytId
                        )
                    )
                    val msg = if (delayHours > 0) {
                        "Uploaded & Scheduled on YouTube for +${delayHours}h (Video ID: $ytId). YouTube will auto-publish even if your phone is off!"
                    } else {
                        "Published live to YouTube! (Video ID: $ytId)"
                    }
                    _youtubeUploadState.value = YouTubeUploadUiState.Success(msg, ytId)
                    _nexvoroSpeakEvent.value = NexvoroSpeakEvent(
                        if (delayHours > 0) "Done. Scheduled on YouTube for $delayHours hours from now."
                        else "Done. Published to YouTube.",
                        "en-US"
                    )
                    showBanner(msg)
                }.onFailure { err ->
                    _youtubeUploadState.value = YouTubeUploadUiState.Error(err.localizedMessage ?: "YouTube upload failed.")
                }
            } else {
                // Save honest local timer schedule when OAuth is not connected yet
                dao.insertScheduledPublish(
                    ScheduledPublishEntity(
                        title = safeTitle,
                        description = description,
                        videoFilePath = videoFilePath,
                        scheduledPublishAtMs = scheduledEpochMs,
                        delayLabel = delayLabel,
                        status = "LOCAL_TIMER_READY",
                        youtubeVideoId = ""
                    )
                )
                val msg = if (delayHours > 0) {
                    "Saved +${delayHours}h publish timer locally. Connect YouTube OAuth to upload directly to YouTube's auto-publish scheduler, or share to the YouTube app."
                } else {
                    "YouTube OAuth not linked yet — saved to publish queue. Tap Share to open directly in YouTube app or connect OAuth."
                }
                _youtubeUploadState.value = YouTubeUploadUiState.Success(msg)
                showBanner(msg)
            }
        }
    }

    fun deleteScheduledPublish(id: Long) {
        viewModelScope.launch {
            dao.deleteScheduledPublish(id)
            showBanner("Removed scheduled publish item.")
        }
    }

    fun runNexvoroAutoEdit(vibe: String = "Viral YouTube High-Retention + Scene-Matched Web Memes & Filters") {
        val project = activeProject.value
        if (project == null || project.primaryVideoUri.isBlank()) {
            _autoEditState.value = AutoEditUiState.Error("Import a raw unedited video first so Nexvoro AI can watch scenes, research YouTube trends, and auto-edit it.")
            showBanner("Import a raw video first.")
            return
        }
        viewModelScope.launch {
            _autoEditState.value = AutoEditUiState.Running(0.08f, "Stage 1/5: Watching your video scenes & analyzing audio energy...")
            try {
                val sampleRes = frameAnalyzer.sampleVideoAndAudio(
                    uri = Uri.parse(project.primaryVideoUri),
                    sampleCount = userSettings.value.autoFrameSampleCount.coerceAtMost(8)
                ) { p, stage ->
                    _autoEditState.value = AutoEditUiState.Running(0.08f + p * 0.24f, "Stage 1/5: $stage")
                }
                val payload = sampleRes.getOrElse { err ->
                    _autoEditState.value = AutoEditUiState.Error(err.localizedMessage ?: "Video sampling failed.")
                    return@launch
                }

                val nicheName = runCatching { GameCategory.valueOf(project.gameCategory).displayName }
                    .getOrDefault("YouTube Video")

                _autoEditState.value = AutoEditUiState.Running(0.38f, "Stage 2/5: Searching YouTube & web for high-view viral editing styles...")
                val trendingRefs = viralTrendResearcher.researchYouTubeAndWebTrends(
                    nicheName = nicheName,
                    videoTitle = project.title
                )

                _autoEditState.value = AutoEditUiState.Running(0.58f, "Stage 3/5: Nexvoro AI Director matching memes, filters & cuts to each scene...")
                val directive = assistantEngine.generateAutoEditDirective(
                    videoTitle = project.title,
                    nicheName = nicheName,
                    editVibe = vibe,
                    language = userSettings.value.preferredLanguage,
                    payload = payload,
                    trendingReferences = trendingRefs
                )
                payload.frames.forEach { runCatching { it.bitmap.recycle() } }

                _autoEditState.value = AutoEditUiState.Running(0.76f, "Stage 4/5: Downloading royalty-free web meme & filter LUT pack...")
                val webPack = viralTrendResearcher.downloadWebMemeAndFilterPack(
                    context = appContext,
                    memeMood = directive.webMemeMood,
                    filterName = directive.downloadedFilterName,
                    colorPreset = directive.colorPreset,
                    filterDescription = directive.filterReason
                )

                // Register downloaded web meme in Room DB Meme Library so PS PARTHIB can reuse it anytime
                if (webPack.memeFilePath != null) {
                    runCatching {
                        dao.insertCustomMeme(
                            CustomMemeAssetEntity(
                                title = "Web Meme: ${webPack.memeMood.displayLabel}",
                                category = "WEB_TREND",
                                assetType = "USER_IMAGE",
                                uriOrText = webPack.memeFilePath
                            )
                        )
                    }
                }

                _autoEditState.value = AutoEditUiState.Running(0.90f, "Stage 5/5: Applying scene cuts, downloaded filter, meme & SFX to timeline...")

                // 1. Replace timeline with AI-selected high-energy segments (boring gaps removed!)
                dao.deleteClipsForProject(project.id)
                val newClips = directive.keepSegments.mapIndexed { idx, seg ->
                    TimelineClipEntity(
                        projectId = project.id,
                        orderIndex = idx,
                        sourceUri = project.primaryVideoUri,
                        label = "NEXVORO • ${seg.label.take(16)}",
                        originalDurationMs = project.totalDurationMs.coerceAtLeast(seg.endMs),
                        trimStartMs = seg.startMs,
                        trimEndMs = seg.endMs
                    )
                }
                dao.insertClips(newClips)

                // 2. Attach original synthesized royalty-free SFX WAV + web meme badge
                val matchedSfx = BuiltInMemeCatalog.presets.firstOrNull {
                    it.title.equals(directive.recommendedSfxTitle, ignoreCase = true)
                } ?: BuiltInMemeCatalog.presets.first()
                val sfxUri = sfxEngine.exportSfxToWavUri(matchedSfx)

                // 3. Apply downloaded Web Filter Color Grade, Dynamic Zoom, Pacing Speed, Overlay Text & Captions
                val updatedTotalMs = newClips.sumOf { (it.trimEndMs - it.trimStartMs).coerceAtLeast(0L) }
                dao.updateProject(
                    project.copy(
                        totalDurationMs = updatedTotalMs,
                        colorPreset = directive.colorPreset.name,
                        zoomScale = directive.zoomScale,
                        playbackSpeed = directive.playbackSpeed,
                        overlayText = directive.overlayText,
                        captionText = directive.captionText,
                        appliedMemeLabel = webPack.memeMood.overlayBadge,
                        appliedSfxId = matchedSfx.id,
                        bgMusicUri = sfxUri.toString(),
                        bgMusicLabel = "NEXVORO SFX: ${matchedSfx.title} • LUT: ${directive.downloadedFilterName.take(24)}",
                        updatedAtMs = System.currentTimeMillis()
                    )
                )

                prefsRepo.recordAiUsage()
                _autoEditState.value = AutoEditUiState.Completed(
                    summary = directive.summaryForParthib,
                    viralResearchInsight = directive.viralResearchInsight,
                    downloadedMemePath = webPack.memeFilePath,
                    downloadedMemeLabel = webPack.memeMood.displayLabel,
                    downloadedFilterName = directive.downloadedFilterName,
                    filterReason = directive.filterReason,
                    trendingSources = trendingRefs,
                    scenePlans = directive.scenePlans
                )
                _nexvoroSpeakEvent.value = NexvoroSpeakEvent(
                    "Done. Auto-edit applied with ${directive.downloadedFilterName}.",
                    "en-US"
                )
                showBanner("Viral Trend Auto-Edit complete! Web meme & filter applied.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Nexvoro Auto-Edit failed", e)
                _autoEditState.value = AutoEditUiState.Error(e.localizedMessage ?: "Auto-Edit failed. Check internet.")
            }
        }
    }

    fun runFlopDoctorAudit(
        videoTitle: String,
        niche: String,
        symptoms: String,
        stats: String,
        language: CommentaryLanguage
    ) {
        viewModelScope.launch {
            _flopDoctorState.value = AiTextState.Loading
            try {
                val res = assistantEngine.streamFlopDoctorResearch(
                    videoTitle = videoTitle,
                    niche = niche,
                    observedSymptoms = symptoms,
                    viewsAndCtrInfo = stats,
                    language = language
                ) { partial ->
                    _flopDoctorState.value = AiTextState.Streaming(partial)
                }
                _flopDoctorState.value = AiTextState.Success(res)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _flopDoctorState.value = AiTextState.Error(e.localizedMessage ?: "Flop audit failed.")
            }
        }
    }

    fun generateScriptOrDocument(
        docType: String,
        topic: String,
        targetLength: String,
        language: CommentaryLanguage
    ) {
        val niche = activeProject.value?.let {
            runCatching { GameCategory.valueOf(it.gameCategory).displayName }.getOrDefault("YouTube Creator")
        } ?: "YouTube Creator"
        viewModelScope.launch {
            _scriptDocState.value = AiTextState.Loading
            try {
                val full = assistantEngine.streamScriptOrDocument(
                    docType = docType,
                    topic = topic,
                    niche = niche,
                    targetDuration = targetLength,
                    language = language
                ) { partial ->
                    _scriptDocState.value = AiTextState.Streaming(partial)
                }
                _scriptDocState.value = AiTextState.Success(full)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _scriptDocState.value = AiTextState.Error(e.localizedMessage ?: "Document generation failed.")
            }
        }
    }

    fun saveTextAsDocument(title: String, docType: String, language: String, content: String) {
        viewModelScope.launch {
            val docsDir = File(appContext.filesDir, "docs").apply { mkdirs() }
            val safe = title.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(26).ifBlank { "Nexvoro_Doc" }
            val file = File(docsDir, "${safe}_${System.currentTimeMillis()}.txt")
            runCatching { file.writeText(content) }
            dao.insertDocument(
                SavedDocumentEntity(
                    title = title,
                    docType = docType,
                    language = language,
                    content = content,
                    filePath = file.absolutePath
                )
            )
            showBanner("Saved document \"$title\" to NEXVORO Docs!")
        }
    }

    fun deleteSavedDocument(docId: Long, filePath: String) {
        viewModelScope.launch {
            if (filePath.isNotBlank()) runCatching { File(filePath).delete() }
            dao.deleteDocument(docId)
            showBanner("Document deleted.")
        }
    }

    fun refreshActiveYouTubeLiveChat() {
        val token = lastYouTubeBearerToken
        if (token.isBlank()) {
            showBanner("Connect your YouTube channel first to sync active Live Chat.")
            return
        }
        viewModelScope.launch {
            youtubeRepo.fetchActiveLiveBroadcast(token).onSuccess { (chatId, title) ->
                val msgs = youtubeRepo.fetchLiveChatMessages(token, chatId).getOrDefault(emptyList())
                _youtubeState.update {
                    it.copy(
                        activeLiveChatId = chatId,
                        activeLiveTitle = title,
                        liveChatMessages = msgs
                    )
                }
                showBanner("Synced ${msgs.size} live chat messages from \"$title\".")
            }.onFailure { err ->
                showBanner(err.localizedMessage ?: "No active YouTube Live broadcast detected.")
            }
        }
    }

    fun draftLiveChatReply(streamTitle: String, viewerName: String, viewerMsg: String) {
        if (viewerMsg.isBlank()) {
            showBanner("Enter or tap a viewer's live comment first.")
            return
        }
        viewModelScope.launch {
            _liveReplyState.value = AiTextState.Loading
            try {
                val res = assistantEngine.streamLiveChatAssist(
                    streamTitle = streamTitle,
                    viewerName = viewerName,
                    viewerMessage = viewerMsg,
                    language = userSettings.value.preferredLanguage
                ) { partial ->
                    _liveReplyState.value = AiTextState.Streaming(partial)
                }
                _liveReplyState.value = AiTextState.Success(res)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _liveReplyState.value = AiTextState.Error(e.localizedMessage ?: "Live reply generation failed.")
            }
        }
    }

    fun approveAndPostLiveChatReply(replyText: String) {
        val token = lastYouTubeBearerToken
        val chatId = _youtubeState.value.activeLiveChatId
        if (token.isBlank() || chatId.isBlank()) {
            showBanner("No active authorized YouTube Live chat session.")
            return
        }
        viewModelScope.launch {
            youtubeRepo.postLiveChatReply(token, chatId, replyText).onSuccess {
                showBanner("Reply posted to YouTube Live Chat!")
                refreshActiveYouTubeLiveChat()
            }.onFailure { err ->
                showBanner("Failed to post live chat message: ${err.localizedMessage}")
            }
        }
    }

    fun setLiveAutoPilotEnabled(enabled: Boolean) {
        if (enabled && (lastYouTubeBearerToken.isBlank() || _youtubeState.value.activeLiveChatId.isBlank())) {
            showBanner("Connect YouTube & start an active Live Stream before enabling Live Auto-Reply.")
            _liveAutoPilotEnabled.value = false
            return
        }
        _liveAutoPilotEnabled.value = enabled
        showBanner(
            if (enabled) "Live Chat Auto-Reply ON — Nexvoro AI will greet & reply to new viewer messages while active."
            else "Live Chat Auto-Reply STOPPED."
        )
    }

    suspend fun pollAndAutoReplyLiveChatOnce() {
        if (!_liveAutoPilotEnabled.value) return
        val token = lastYouTubeBearerToken
        val chatId = _youtubeState.value.activeLiveChatId
        val streamTitle = _youtubeState.value.activeLiveTitle.ifBlank { "PS PARTHIB Live Stream" }
        val myChannelName = _youtubeState.value.channel?.title.orEmpty()
        if (token.isBlank() || chatId.isBlank()) return

        val msgs = youtubeRepo.fetchLiveChatMessages(token, chatId).getOrDefault(emptyList())
        _youtubeState.update { it.copy(liveChatMessages = msgs) }

        // Find the newest unanswered viewer message (skip own channel messages & already answered IDs)
        val candidate = msgs.lastOrNull { entry ->
            entry.id !in autoRepliedLiveIds &&
                !entry.author.equals(myChannelName, ignoreCase = true)
        } ?: return

        autoRepliedLiveIds.add(candidate.id)
        runCatching {
            val rawDraft = assistantEngine.streamLiveChatAssist(
                streamTitle = streamTitle,
                viewerName = candidate.author,
                viewerMessage = candidate.message,
                language = userSettings.value.preferredLanguage
            ) {}
            // Pick first clean reply line under 160 chars
            val cleanReply = rawDraft.lines()
                .map { it.trim().removePrefix("1)").removePrefix("1.").removePrefix("-").trim().trim('"') }
                .firstOrNull { it.length in 3..160 }
                ?: "Hey ${candidate.author}! Welcome to the stream!"
            youtubeRepo.postLiveChatReply(token, chatId, cleanReply)
        }
    }
}
