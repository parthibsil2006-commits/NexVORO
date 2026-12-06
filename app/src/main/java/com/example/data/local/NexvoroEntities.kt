package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class GameCategory(val displayName: String) {
    GAMING_BGMI("BGMI / Action Gaming"),
    GAMING_GTA("GTA / Open World"),
    GAMING_FREE_FIRE("Free Fire / Esports"),
    VLOGS_LIFESTYLE("Vlogs & Lifestyle"),
    TECH_REVIEWS("Tech & AI Reviews"),
    COMEDY_ROAST("Comedy, Memes & Roast"),
    SHORTS_REELS("Shorts & Reels"),
    LIVE_STREAM("YouTube Live Highlights"),
    STORYTELLING("Storytelling & Horror"),
    OTHER("Other Creator Content")
}

enum class ColorGradePreset(
    val displayName: String,
    val contrast: Float,
    val saturation: Float,
    val redScale: Float,
    val greenScale: Float,
    val blueScale: Float
) {
    ORIGINAL("Original", 0f, 0f, 1f, 1f, 1f),
    CYBERPUNK_NEON("Cyberpunk RGB", 0.22f, 22f, 0.96f, 1.04f, 1.18f),
    CINEMATIC_DARK("Cinematic Dark", 0.30f, -8f, 1.04f, 0.98f, 0.94f),
    VIVID_GAMING("Vivid Arcade", 0.18f, 30f, 1.08f, 1.06f, 1.08f),
    HORROR_CHILL("Horror Chill", 0.35f, -35f, 0.88f, 0.95f, 1.12f),
    HIGH_CONTRAST("Clutch Contrast", 0.42f, 10f, 1.05f, 1.02f, 1.02f)
}

enum class TransitionPreset(val displayName: String) {
    NONE("Hard Cut"),
    FADE_BLACK("Fade Dip"),
    CYBER_GLITCH("Glitch Flash"),
    ZOOM_PUNCH("Zoom Punch"),
    DRAMATIC_WHOOSH("Dramatic Slide")
}

enum class AspectRatioMode(val displayName: String, val ratio: Float) {
    LANDSCAPE_16_9("16:9 YouTube", 16f / 9f),
    VERTICAL_9_16("9:16 Shorts", 9f / 16f),
    SQUARE_1_1("1:1 Square", 1f)
}

enum class CommentaryLanguage(val displayName: String, val promptHint: String) {
    HINGLISH("Hindi / Hinglish (Roman)", "Hindi/Hinglish in Roman script (casual Indian gaming creator energy like 'Arre bhai clutch ho gaya!')"),
    BENGALI("Bengali", "Bengali (Bangla or Romanized Banglish gaming creator style)"),
    ENGLISH("English", "Engaging YouTube gaming commentary in English"),
    SPANISH("Spanish", "High-energy Spanish gaming commentary"),
    ARABIC("Arabic", "Engaging Arabic gaming commentary")
}

enum class CommentaryStyle(val displayName: String) {
    FUNNY_REACTION("Funny Gaming Reactions"),
    SUSPENSE_NARRATION("Suspense Narration"),
    FRIENDLY_JOKES("Friendly Roast & Jokes"),
    DRAMATIC_STORY("Dramatic Storytelling"),
    GAMEPLAY_EXPLAINER("Tactical Gameplay Breakdown")
}

@Entity(tableName = "video_projects")
data class VideoProjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val gameCategory: String = GameCategory.GAMING_BGMI.name,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis(),
    val primaryVideoUri: String = "",
    val totalDurationMs: Long = 0L,
    val width: Int = 1280,
    val height: Int = 720,
    val overlayText: String = "",
    val captionText: String = "",
    val overlayPosition: String = "BOTTOM", // TOP, CENTER, BOTTOM
    val colorPreset: String = ColorGradePreset.ORIGINAL.name,
    val customContrast: Float = 0f,
    val customSaturation: Float = 0f,
    val playbackSpeed: Float = 1.0f,
    val zoomScale: Float = 1.0f,
    val transitionPreset: String = TransitionPreset.NONE.name,
    val aspectRatioMode: String = AspectRatioMode.LANDSCAPE_16_9.name,
    val mainVolume: Float = 1.0f,
    val bgMusicUri: String = "",
    val bgMusicLabel: String = "",
    val bgMusicVolume: Float = 0.35f,
    val appliedMemeLabel: String = "",
    val appliedSfxId: String = "",
    val lastExportPath: String = ""
)

@Entity(tableName = "timeline_clips")
data class TimelineClipEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val orderIndex: Int,
    val sourceUri: String,
    val label: String,
    val originalDurationMs: Long,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long,
    val speed: Float = 1.0f,
    val isBoringExcluded: Boolean = false
)

@Entity(tableName = "detected_moments")
data class DetectedMomentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val timestampMs: Long,
    val endTimestampMs: Long,
    val category: String, // HIGHLIGHT, FUNNY, VICTORY, DEFEAT, SUSPENSE, BORING
    val title: String,
    val reason: String,
    val confidence: Float,
    val suggestedMeme: String = "",
    val isApproved: Boolean = true
)

@Entity(tableName = "export_records")
data class ExportRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val projectTitle: String,
    val outputPath: String,
    val formatLabel: String, // e.g., "1080p MP4 (16:9)" or "Shorts 9:16 MP4"
    val fileSizeBytes: Long,
    val durationMs: Long,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "custom_meme_assets")
data class CustomMemeAssetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val category: String,
    val assetType: String, // USER_AUDIO, USER_IMAGE, TEXT_BADGE
    val uriOrText: String,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "saved_documents")
data class SavedDocumentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val docType: String, // VIDEO_SCRIPT, RESEARCH_REPORT, PRODUCTION_BRIEF, FLOP_AUDIT
    val language: String,
    val content: String,
    val filePath: String = "",
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "scheduled_publishes")
data class ScheduledPublishEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String = "",
    val videoFilePath: String,
    val scheduledPublishAtMs: Long,
    val delayLabel: String, // e.g. "Immediate", "+1 Hour", "+6 Hours", "+24 Hours"
    val status: String, // YOUTUBE_SCHEDULED, PUBLISHED_NOW, LOCAL_TIMER_READY
    val youtubeVideoId: String = "",
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "nexvoro_chat_sessions")
data class NexvoroChatSessionEntity(
    @PrimaryKey val sessionId: String,
    val title: String,
    val messageCount: Int = 0,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "nexvoro_chat_logs")
data class NexvoroChatLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: String = "session_default",
    val isUser: Boolean,
    val channel: String = "CHAT", // CHAT, VOICE, LIVE_VISUAL, CODE
    val messageText: String,
    val actionName: String = "NONE",
    val actionNote: String = "",
    val voiceLocaleTag: String = "en-US",
    val attachmentBadge: String = "",
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "nexvoro_memories")
data class NexvoroMemoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val memoryKey: String,
    val category: String = "Preference", // Identity, Preference, Routine, Note
    val memoryValue: String,
    val updatedAtMs: Long = System.currentTimeMillis()
)

