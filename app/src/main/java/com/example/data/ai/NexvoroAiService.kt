package com.example.data.ai

import android.util.Log
import com.example.data.local.CommentaryLanguage
import com.example.data.local.CommentaryStyle
import com.example.data.local.DetectedMomentEntity
import com.example.data.media.OnDeviceAnalysisPayload
import com.example.data.media.formatTimecode
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "NexvoroAiService"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

data class SeoMetadataPack(
    val title: String,
    val description: String,
    val tags: List<String>,
    val hashtags: List<String>,
    val chapters: List<String>,
    val pinnedComment: String,
    val shortsTitles: List<String>,
    val thumbnailTexts: List<String>
)

data class MemeSuggestionItem(
    val timestampLabel: String,
    val gameplayContext: String,
    val recommendedPresetTitle: String,
    val overlayText: String,
    val reason: String
)

class NexvoroAiService {

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; switching to fallback", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; switching to fallback", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    // 1. General streaming text models (Commentary, Comment Replies, Analytics Coach)
    private fun buildTextModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            }
        )

    private val primaryTextModel by lazy { buildTextModel(PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val fallbackTextModel by lazy { buildTextModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL) }

    // 2. Structured JSON Schema for Multimodal Gameplay Analysis
    private val analysisSchema = Schema.obj(
        properties = mapOf(
            "honestScopeNote" to Schema.string("Short honest note stating how many sampled frames were analyzed."),
            "moments" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "timestampMs" to Schema.integer("Start timestamp in milliseconds"),
                        "endTimestampMs" to Schema.integer("End timestamp in milliseconds"),
                        "category" to Schema.enumeration(
                            listOf("HIGHLIGHT", "FUNNY", "VICTORY", "DEFEAT", "SUSPENSE", "BORING"),
                            "Detected moment category"
                        ),
                        "title" to Schema.string("Short punchy moment title"),
                        "reason" to Schema.string("Why this sampled timestamp was selected based on actual visuals/audio energy"),
                        "confidence" to Schema.double("Confidence between 0.3 and 0.95"),
                        "suggestedMeme" to Schema.string("Optional original meme reaction text or SFX idea")
                    )
                )
            )
        )
    )

    private fun buildAnalysisModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = analysisSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            }
        )

    private val primaryAnalysisModel by lazy { buildAnalysisModel(PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val fallbackAnalysisModel by lazy { buildAnalysisModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL) }

    // 3. Structured JSON Schema for YouTube SEO Assistant
    private val seoSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string("Honest, high-CTR gaming YouTube title matching the real gameplay"),
            "description" to Schema.string("Clean, engaging YouTube description without keyword stuffing"),
            "tags" to Schema.array(Schema.string(), "8 to 12 relevant tags"),
            "hashtags" to Schema.array(Schema.string(), "4 to 6 relevant hashtags starting with #"),
            "chapters" to Schema.array(Schema.string(), "Timestamped chapters based on real video timestamps"),
            "pinnedComment" to Schema.string("Friendly pinned comment question to engage viewers"),
            "shortsTitles" to Schema.array(Schema.string(), "3 catchy vertical Shorts titles"),
            "thumbnailTexts" to Schema.array(Schema.string(), "3 short 2-to-4 word thumbnail text hooks")
        )
    )

    private fun buildSeoModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = seoSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            }
        )

    private val primarySeoModel by lazy { buildSeoModel(PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val fallbackSeoModel by lazy { buildSeoModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL) }

    // 4. Structured JSON Schema for Contextual Meme Suggestions
    private val memeSchema = Schema.obj(
        properties = mapOf(
            "suggestions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "timestampLabel" to Schema.string("Timestamp e.g. 01:24"),
                        "gameplayContext" to Schema.string("What happened in the gameplay"),
                        "recommendedPresetTitle" to Schema.enumeration(
                            listOf(
                                "CLUTCH OP!", "DRAMATIC SUB BOOM", "HORROR TENSION DROP",
                                "RIP / MISSION FAILED", "CYBER GLITCH CUT", "HEADSHOT PING",
                                "BOOYAH / VICTORY", "SPEED WHOOSH"
                            )
                        ),
                        "overlayText" to Schema.string("Short funny Hinglish/English reaction caption"),
                        "reason" to Schema.string("Why this effect fits the moment")
                    )
                )
            )
        )
    )

    private fun buildMemeModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = memeSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            }
        )

    private val primaryMemeModel by lazy { buildMemeModel(PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val fallbackMemeModel by lazy { buildMemeModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL) }

    suspend fun analyzeSampledGameplay(
        projectId: Long,
        gameName: String,
        videoTitle: String,
        payload: OnDeviceAnalysisPayload
    ): Pair<String, List<DetectedMomentEntity>> {
        val prompt: Content = content {
            text(
                """
                You are NEXVORO AI, an honest gaming video editor analyzing sampled keyframes from a $gameName gameplay video titled "$videoTitle".
                Total duration: ${formatTimecode(payload.totalDurationMs)} (${payload.totalDurationMs} ms).
                IMPORTANT HONESTY RULE: You are ONLY seeing ${payload.frames.size} sampled keyframes plus on-device motion & audio energy metrics.
                Never claim you watched every single frame. Only describe what is visibly supported by the sampled frames and audio/motion metrics.
                Identify important gameplay moments, highlights, funny/surprising moments, suspense, victory/defeat, and boring low-energy sections.
                Keep timestamps strictly inside 0..${payload.totalDurationMs}.
                """.trimIndent()
            )
            payload.frames.forEachIndexed { idx, frame ->
                text(
                    "Frame #${idx + 1} at ${formatTimecode(frame.timestampMs)} (${frame.timestampMs} ms) | " +
                        "Visual motion delta: ${(frame.motionScore * 100).toInt()}% | " +
                        "Audio energy: ${(frame.audioEnergy * 100).toInt()}%"
                )
                image(frame.bitmap)
            }
        }

        val rawJson = runWithFallback(primaryAnalysisModel, fallbackAnalysisModel) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                sb.append(chunk.text.orEmpty())
            }
            sb.toString()
        }

        val json = JSONObject(rawJson)
        val scopeNote = json.optString(
            "honestScopeNote",
            "Analyzed ${payload.sampledFrameCount} sampled keyframes + audio energy profile."
        )
        val arr = json.optJSONArray("moments")
        val moments = mutableListOf<DetectedMomentEntity>()
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val start = obj.optLong("timestampMs", 0L).coerceIn(0L, payload.totalDurationMs)
                val end = obj.optLong("endTimestampMs", (start + 12_000L))
                    .coerceIn((start + 2_000L).coerceAtMost(payload.totalDurationMs), payload.totalDurationMs)
                moments.add(
                    DetectedMomentEntity(
                        projectId = projectId,
                        timestampMs = start,
                        endTimestampMs = end,
                        category = obj.optString("category", "HIGHLIGHT"),
                        title = obj.optString("title", "Gameplay Moment ${i + 1}"),
                        reason = obj.optString("reason", "Detected from sampled keyframe & audio dynamics."),
                        confidence = obj.optDouble("confidence", 0.72).toFloat().coerceIn(0.1f, 0.99f),
                        suggestedMeme = obj.optString("suggestedMeme", ""),
                        isApproved = obj.optString("category", "") != "BORING"
                    )
                )
            }
        }
        return scopeNote to moments
    }

    suspend fun streamCommentary(
        gameName: String,
        videoTitle: String,
        moments: List<DetectedMomentEntity>,
        customContext: String,
        language: CommentaryLanguage,
        style: CommentaryStyle,
        onChunk: (String) -> Unit
    ): String {
        val momentLines = if (moments.isEmpty()) {
            "No AI moments detected yet. User notes: ${customContext.ifBlank { "General $gameName gameplay highlights." }}"
        } else {
            moments.filter { it.isApproved }.joinToString("\n") {
                "- [${formatTimecode(it.timestampMs)}] (${it.category}) ${it.title}: ${it.reason}"
            }
        }

        val prompt = """
            You are NEXVORO AI Commentary Studio for gaming creators.
            Game: $gameName
            Video Title: $videoTitle
            Language: ${language.promptHint}
            Style: ${style.displayName}
            
            ACTUAL DETECTED / PROVIDED GAMEPLAY EVENTS:
            $momentLines
            
            Extra creator note: ${customContext.ifBlank { "None" }}
            
            RULES:
            1. Write entertaining, natural timestamped gaming commentary lines that the creator can record as voiceover or place as captions.
            2. If Hindi/Hinglish is chosen, write strictly in natural Roman script (Hinglish).
            3. NEVER invent kills, wins, or events that contradict the provided gameplay events.
            4. Format cleanly with [MM:SS] cues and short punchy creator delivery tips.
        """.trimIndent()

        return runWithFallback(primaryTextModel, fallbackTextModel) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    sb.append(delta)
                    onChunk(sb.toString())
                }
            }
            sb.toString()
        }
    }

    suspend fun generateSeoPack(
        gameName: String,
        videoTitle: String,
        durationMs: Long,
        moments: List<DetectedMomentEntity>,
        language: CommentaryLanguage,
        extraTopic: String
    ): SeoMetadataPack {
        val momentsSummary = if (moments.isEmpty()) {
            "Duration ${formatTimecode(durationMs)}. Creator topic: ${extraTopic.ifBlank { videoTitle }}"
        } else {
            moments.joinToString("\n") {
                "${formatTimecode(it.timestampMs)} - ${it.title} (${it.category}): ${it.reason}"
            }
        }

        val prompt = """
            Generate honest, high-quality YouTube gaming SEO metadata for a $gameName video.
            Working title: "$videoTitle"
            Duration: ${formatTimecode(durationMs)}
            Target audience language: ${language.promptHint}
            Actual gameplay events:
            $momentsSummary
            Extra context: ${extraTopic.ifBlank { "None" }}
            
            RULES:
            - No misleading clickbait promising events absent from the video.
            - No spammy keyword stuffing.
            - Chapters must start at 00:00 and align with real video duration.
        """.trimIndent()

        val rawJson = runWithFallback(primarySeoModel, fallbackSeoModel) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                sb.append(chunk.text.orEmpty())
            }
            sb.toString()
        }

        val json = JSONObject(rawJson)
        fun readList(key: String): List<String> {
            val arr = json.optJSONArray(key) ?: return emptyList()
            return (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }
        }

        return SeoMetadataPack(
            title = json.optString("title", videoTitle),
            description = json.optString("description", ""),
            tags = readList("tags"),
            hashtags = readList("hashtags"),
            chapters = readList("chapters"),
            pinnedComment = json.optString("pinnedComment", ""),
            shortsTitles = readList("shortsTitles"),
            thumbnailTexts = readList("thumbnailTexts")
        )
    }

    suspend fun suggestContextualMemes(
        gameName: String,
        moments: List<DetectedMomentEntity>,
        userNote: String
    ): List<MemeSuggestionItem> {
        val contextText = if (moments.isNotEmpty()) {
            moments.joinToString("\n") { "${formatTimecode(it.timestampMs)} (${it.category}): ${it.title} - ${it.reason}" }
        } else {
            userNote.ifBlank { "Fast-paced $gameName clutch & funny fail moments." }
        }

        val prompt = """
            Suggest 4 to 6 context-matched meme reactions and original NEXVORO sound effects for this $gameName gameplay:
            $contextText
            
            Only map to the allowed original royalty-free preset titles in the schema. Keep overlay text punchy (Hinglish/English gaming slang).
        """.trimIndent()

        val rawJson = runWithFallback(primaryMemeModel, fallbackMemeModel) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk -> sb.append(chunk.text.orEmpty()) }
            sb.toString()
        }

        val json = JSONObject(rawJson)
        val arr = json.optJSONArray("suggestions") ?: return emptyList()
        return (0 until arr.length()).map { i ->
            val obj = arr.getJSONObject(i)
            MemeSuggestionItem(
                timestampLabel = obj.optString("timestampLabel", "00:15"),
                gameplayContext = obj.optString("gameplayContext", ""),
                recommendedPresetTitle = obj.optString("recommendedPresetTitle", "CLUTCH OP!"),
                overlayText = obj.optString("overlayText", "OP BHAI!"),
                reason = obj.optString("reason", "")
            )
        }
    }

    suspend fun streamCommentReply(
        viewerComment: String,
        gameName: String,
        language: CommentaryLanguage,
        onChunk: (String) -> Unit
    ): String {
        val prompt = """
            Draft 3 friendly, authentic YouTube creator replies to this viewer comment on a $gameName gaming video.
            Viewer comment: "$viewerComment"
            Language preference: ${language.promptHint}
            No spam, no sub4sub, no fake promises. Number them 1, 2, 3.
        """.trimIndent()

        return runWithFallback(primaryTextModel, fallbackTextModel) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    sb.append(delta)
                    onChunk(sb.toString())
                }
            }
            sb.toString()
        }
    }

    suspend fun streamAnalyticsAdvice(
        metricsSummary: String,
        onChunk: (String) -> Unit
    ): String {
        val prompt = """
            You are NEXVORO AI YouTube Growth Advisor for gaming creators.
            Analyze the creator's situation or real authorized metrics below and provide clear, honest, actionable suggestions (packaging, thumbnails, pacing, retention hooks).
            NEVER guarantee views, subscribers, or monetization. NEVER invent fake analytics numbers.
            
            Input:
            $metricsSummary
        """.trimIndent()

        return runWithFallback(primaryTextModel, fallbackTextModel) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    sb.append(delta)
                    onChunk(sb.toString())
                }
            }
            sb.toString()
        }
    }
}
