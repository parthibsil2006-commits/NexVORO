package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.local.ColorGradePreset
import com.example.data.local.CommentaryLanguage
import com.example.data.local.NexvoroMemoryEntity
import com.example.data.media.OnDeviceAnalysisPayload
import com.example.data.media.TrendingVideoReference
import com.example.data.media.WebMemeMood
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

private const val NEXVORO_TAG = "NexvoroAssistantEngine"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

enum class NexvoroActionType(val label: String, val isSensitive: Boolean = false) {
    NONE("Advisory Reply"),
    AUTO_EDIT_VIDEO("Execute AI Auto-Edit"),
    OPEN_STUDIO("Open Video Editor"),
    OPEN_REELS("Open Reels / Shorts Lab"),
    OPEN_FLOP_DOCTOR("Open Flop Doctor & Research"),
    OPEN_SCRIPT_DOCS("Open Script & Docs Studio"),
    OPEN_LIVE_COPILOT("Open Live Stream Co-Pilot"),
    OPEN_THUMBNAIL("Open Thumbnail Studio"),
    OPEN_SEO("Open SEO & Commentary"),
    EXPORT_MP4("Start MP4 Export"),
    REVIEW_AND_SCHEDULE("Review & Schedule YouTube Post", isSensitive = true),
    OPEN_VOICE_LIVE("Open Nexvoro Live Voice"),
    OPEN_YOUTUBE_STUDIO("Open YouTube Connect & Studio"),
    OPEN_PROJECTS("Open Projects & Exports"),
    OPEN_ADMIN_PANEL("Open Founder Admin & Age Gate"),
    OPEN_MEME_SFX("Open Meme & SFX Lab"),
    GENERATE_AI_IMAGE("Generate AI Image"),
    GENERATE_AI_VIDEO("Generate AI Video MP4"),
    // Phone commands (safe immediate actions)
    OPEN_APP("Open App"),
    SET_ALARM("Set Alarm"),
    SET_TIMER("Start Timer"),
    ADD_CALENDAR_EVENT("Add Calendar Event"),
    // Sensitive / irreversible actions (ALWAYS require 1 quick confirmation first!)
    CALL_CONTACT("Place Call", isSensitive = true),
    SEND_MESSAGE("Send Message", isSensitive = true),
    SEND_EMAIL("Send Email", isSensitive = true),
    DELETE_DATA("Delete Data", isSensitive = true)
}

data class WebSourceLink(
    val title: String,
    val snippet: String,
    val url: String
)

data class NexvoroMessage(
    val id: Long = System.nanoTime(),
    val isUser: Boolean,
    val text: String,
    val action: NexvoroActionType = NexvoroActionType.NONE,
    val actionNote: String = "",
    val voiceLocaleTag: String = "en-US",
    val attachmentBadge: String = "",
    val webSources: List<WebSourceLink> = emptyList(),
    val suggestedScheduleHours: Int = 0,
    val followUpSuggestions: List<String> = emptyList(),
    val generatedImagePath: String? = null,
    val generatedVideoPath: String? = null,
    val activeSkillNames: List<String> = emptyList()
)

data class NexvoroMemoryCapture(
    val key: String,
    val category: String,
    val value: String
)

data class NexvoroPhonePayload(
    val target: String = "",
    val detail: String = "",
    val hour: Int = -1,
    val minute: Int = 0,
    val durationSeconds: Int = 0
)

data class NexvoroCommandResult(
    val replyText: String,
    val speakText: String,
    val voiceLocaleTag: String,
    val action: NexvoroActionType,
    val actionSummary: String,
    val suggestedScheduleHours: Int = 0,
    val webSources: List<WebSourceLink> = emptyList(),
    val followUpSuggestions: List<String> = emptyList(),
    val mediaPrompt: String = "",
    val activeSkillNames: List<String> = emptyList(),
    val memoryCapture: NexvoroMemoryCapture? = null,
    val phonePayload: NexvoroPhonePayload = NexvoroPhonePayload(),
    val requiresConfirmation: Boolean = false
)

enum class AgentStepStatus {
    PENDING, RUNNING, AWAITING_CONFIRMATION, COMPLETED, SKIPPED, FAILED
}

data class NexvoroAgentStep(
    val index: Int,
    val title: String,
    val instruction: String,
    val actionType: NexvoroActionType,
    val requiresConfirmation: Boolean,
    val status: AgentStepStatus = AgentStepStatus.PENDING,
    val resultSummary: String = ""
)

data class NexvoroAgentPlan(
    val goal: String,
    val summary: String,
    val steps: List<NexvoroAgentStep>
)

data class TranslationResult(
    val translatedText: String,
    val detectedSourceLanguage: String,
    val voiceLocaleTag: String
)

data class AutoEditKeepSegment(
    val startMs: Long,
    val endMs: Long,
    val label: String
)

data class SceneEditPlan(
    val startMs: Long,
    val endMs: Long,
    val sceneDetected: String,
    val memeReaction: String,
    val filterAndEffect: String,
    val viewerRetentionReason: String
)

data class AutoEditDirective(
    val summaryForParthib: String,
    val viralResearchInsight: String,
    val colorPreset: ColorGradePreset,
    val downloadedFilterName: String,
    val filterReason: String,
    val webMemeMood: WebMemeMood,
    val zoomScale: Float,
    val playbackSpeed: Float,
    val overlayText: String,
    val captionText: String,
    val recommendedSfxTitle: String,
    val shortsHookTitle: String,
    val keepSegments: List<AutoEditKeepSegment>,
    val scenePlans: List<SceneEditPlan>
)

data class NexvoroAttachment(
    val displayName: String,
    val mimeType: String,
    val bitmap: Bitmap? = null,
    val rawBytes: ByteArray? = null,
    val extractedText: String? = null
)

class NexvoroAssistantEngine {

    private val webClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    private val transientHttpRegex = Regex("\\b(?:429|503|504)\\b")
    private val nonTransientHttpRegex = Regex("\\b(?:400|401|403)\\b")
    private val transientPhrases = listOf(
        "unavailable", "overloaded", "high demand", "resource exhausted",
        "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
    )
    private val rssItemRegex = Regex("<item>(.*?)</item>", RegexOption.DOT_MATCHES_ALL)
    private val rssTitleRegex = Regex("<title>(?:<!\\[CDATA\\[)?(.*?)(?:\\]\\]>)?</title>", RegexOption.DOT_MATCHES_ALL)
    private val rssLinkRegex = Regex("<link>(.*?)</link>", RegexOption.DOT_MATCHES_ALL)
    private val rssPubDateRegex = Regex("<pubDate>(.*?)</pubDate>", RegexOption.DOT_MATCHES_ALL)
    private val weatherSignalRegex = Regex("\\b(weather|temperature|forecast|rain|humidity|climate|আবহাওয়া|বৃষ্টি|তাপমাত্রা)\\b", RegexOption.IGNORE_CASE)

    private fun isTransient(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || nonTransientHttpRegex.containsMatchIn(msg)) return false
            return transientHttpRegex.containsMatchIn(msg) || transientPhrases.any { it in msg }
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
            Log.w(NEXVORO_TAG, "Primary timed out; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransient(e)) throw e
            Log.w(NEXVORO_TAG, "Primary transient failure; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    // Real, free, zero-API-key live weather + breaking news + web search (wttr.in + Google News RSS + DuckDuckGo + Wikipedia)
    suspend fun fetchLiveWebContext(query: String): List<WebSourceLink> = withContext(Dispatchers.IO) {
        val clean = query.trim().take(120)
        if (clean.length < 2) return@withContext emptyList()
        val encoded = URLEncoder.encode(clean, "UTF-8")
        val results = mutableListOf<WebSourceLink>()

        // 0. Live Weather Lookup (wttr.in JSON API, zero key) when weather/forecast is asked
        if (weatherSignalRegex.containsMatchIn(clean)) {
            runCatching {
                val cityCandidate = clean
                    .replace(Regex("(?i)\\b(what|is|the|today|now|current|check|tell|me|weather|temperature|forecast|rain|in|of|at|for|আবহাওয়া|কেমন|আজকের)\\b"), " ")
                    .replace(Regex("[?!.,]"), " ")
                    .trim()
                    .replace(Regex("\\s+"), " ")
                val cityPath = if (cityCandidate.length in 2..36) URLEncoder.encode(cityCandidate, "UTF-8") else ""
                val weatherUrl = "https://wttr.in/$cityPath?format=j1"
                val req = Request.Builder()
                    .url(weatherUrl)
                    .header("User-Agent", "NexvoroAI/2.0 (Android)")
                    .build()
                webClient.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val body = resp.body?.string().orEmpty()
                        if (body.startsWith("{")) {
                            val json = JSONObject(body)
                            val current = json.optJSONArray("current_condition")?.optJSONObject(0)
                            val area = json.optJSONArray("nearest_area")?.optJSONObject(0)
                            val areaName = area?.optJSONArray("areaName")?.optJSONObject(0)?.optString("value").orEmpty()
                                .ifBlank { cityCandidate.ifBlank { "Current Location" } }
                            if (current != null) {
                                val tempC = current.optString("temp_C", "?")
                                val feelsC = current.optString("FeelsLikeC", tempC)
                                val humidity = current.optString("humidity", "?")
                                val windKmph = current.optString("windspeedKmph", "?")
                                val desc = current.optJSONArray("weatherDesc")?.optJSONObject(0)?.optString("value").orEmpty()
                                val snippet = "Live Weather in $areaName: ${tempC}°C (feels like ${feelsC}°C), $desc, Humidity $humidity%, Wind $windKmph km/h."
                                results.add(
                                    WebSourceLink(
                                        title = "Live Weather — $areaName",
                                        snippet = snippet,
                                        url = "https://wttr.in/$cityPath"
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }

        // 1. Live Google News RSS search for fresh breaking news & trending topics
        runCatching {
            val req = Request.Builder()
                .url("https://news.google.com/rss/search?q=$encoded&hl=en-IN&gl=IN&ceid=IN:en")
                .header("User-Agent", "NexvoroAI/2.0 (Android)")
                .build()
            webClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val xml = resp.body?.string().orEmpty()
                    val matches = rssItemRegex.findAll(xml).take(3)
                    for (m in matches) {
                        val block = m.groupValues[1]
                        val title = rssTitleRegex.find(block)?.groupValues?.get(1)
                            ?.replace("&amp;", "&")
                            ?.replace("&quot;", "\"")
                            ?.replace("&#39;", "'")
                            ?.trim().orEmpty()
                        val link = rssLinkRegex.find(block)?.groupValues?.get(1)?.trim().orEmpty()
                        val pubDate = rssPubDateRegex.find(block)?.groupValues?.get(1)?.trim().orEmpty()
                        if (title.isNotBlank() && link.isNotBlank()) {
                            results.add(
                                WebSourceLink(
                                    title = title.take(86),
                                    snippet = if (pubDate.isNotBlank()) "Latest News ($pubDate): $title" else title,
                                    url = link
                                )
                            )
                        }
                    }
                }
            }
        }

        // 2. DuckDuckGo Instant Answer JSON API
        runCatching {
            val req = Request.Builder()
                .url("https://api.duckduckgo.com/?q=$encoded&format=json&no_html=1&skip_disambig=1")
                .header("User-Agent", "NexvoroAI/2.0 (Android)")
                .build()
            webClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string().orEmpty()
                    if (body.isNotBlank()) {
                        val json = JSONObject(body)
                        val abstractText = json.optString("AbstractText", "").trim()
                        val abstractUrl = json.optString("AbstractURL", "").trim()
                        val heading = json.optString("Heading", clean).trim()
                        if (abstractText.isNotBlank() && abstractUrl.isNotBlank()) {
                            results.add(WebSourceLink(heading, abstractText.take(280), abstractUrl))
                        }
                        val related = json.optJSONArray("RelatedTopics")
                        if (related != null) {
                            for (i in 0 until minOf(related.length(), 2)) {
                                val item = related.optJSONObject(i) ?: continue
                                val text = item.optString("Text", "").trim()
                                val url = item.optString("FirstURL", "").trim()
                                if (text.isNotBlank() && url.isNotBlank() && results.none { it.url == url }) {
                                    results.add(
                                        WebSourceLink(
                                            title = text.substringBefore(" - ").take(64),
                                            snippet = text.take(220),
                                            url = url
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Wikipedia OpenSearch REST API
        runCatching {
            val req = Request.Builder()
                .url("https://en.wikipedia.org/w/api.php?action=opensearch&search=$encoded&limit=3&namespace=0&format=json")
                .header("User-Agent", "NexvoroAI/2.0 (Android)")
                .build()
            webClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string().orEmpty()
                    if (body.startsWith("[")) {
                        val root = JSONArray(body)
                        val titles = root.optJSONArray(1)
                        val snippets = root.optJSONArray(2)
                        val urls = root.optJSONArray(3)
                        if (titles != null && urls != null) {
                            for (i in 0 until minOf(titles.length(), 2)) {
                                val t = titles.optString(i).trim()
                                val s = snippets?.optString(i).orEmpty().trim()
                                val u = urls.optString(i).trim()
                                if (t.isNotBlank() && u.isNotBlank() && results.none { it.url == u }) {
                                    results.add(WebSourceLink(t, s.ifBlank { "Wikipedia reference article for $t" }, u))
                                }
                            }
                        }
                    }
                }
            }
        }

        results.take(5)
    }

    // 1. Nexvoro AI Universal Command, Memory & Phone Control Schema
    private val nexvoroSchema = Schema.obj(
        properties = mapOf(
            "replyText" to Schema.string(
                "Direct, confident, sharp Nexvoro AI response for PS PARTHIB. Short and easy to read unless detailed code, OCR, or research is requested. Your name is exclusively Nexvoro AI."
            ),
            "speakText" to Schema.string(
                "Short, confident, natural 1-2 sentence spoken confirmation in the exact same language as replyText (e.g. 'Done.', 'Opening YouTube now.', 'Setting alarm for 7:00 AM.'). Never read raw code aloud."
            ),
            "voiceLocaleTag" to Schema.string(
                "BCP-47 locale tag matching speakText language, e.g. 'en-US', 'bn-IN', 'hi-IN', 'es-ES', 'ar-SA', 'fr-FR', 'de-DE', 'ja-JP'."
            ),
            "action" to Schema.enumeration(
                NexvoroActionType.entries.map { it.name },
                "Executable app or phone command to execute immediately (or confirm first if sensitive); otherwise NONE."
            ),
            "actionSummary" to Schema.string("Short label describing the action, e.g. 'Open YouTube', 'Set Alarm 07:00', or 'Confirm Call'."),
            "requiresConfirmation" to Schema.boolean(
                "Set true ONLY before a sensitive or irreversible action: sending a message/email, placing a call, posting/uploading publicly, deleting data, or spending money. Otherwise false."
            ),
            "phoneCommandTarget" to Schema.string(
                "For OPEN_APP: app name (e.g. 'YouTube', 'WhatsApp', 'Settings'). For CALL_CONTACT/SEND_MESSAGE/SEND_EMAIL: recipient phone/email/name. For ADD_CALENDAR_EVENT: event title. Otherwise empty."
            ),
            "phoneCommandDetail" to Schema.string(
                "For SET_ALARM/SET_TIMER: label. For SEND_MESSAGE/SEND_EMAIL/ADD_CALENDAR_EVENT: message body or description. Otherwise empty."
            ),
            "phoneCommandHour" to Schema.integer("For SET_ALARM: 24-hour value 0..23; otherwise -1."),
            "phoneCommandMinute" to Schema.integer("For SET_ALARM: minute value 0..59; otherwise 0."),
            "phoneCommandDurationSeconds" to Schema.integer("For SET_TIMER: total seconds (e.g. 5 min = 300). For ADD_CALENDAR_EVENT: minutes from now. Otherwise 0."),
            "memoryKey" to Schema.string("If the owner shares their name, preference, daily routine, or asks to remember a fact, set a short key like 'owner_name', 'wake_routine', or 'favorite_game'; otherwise empty string."),
            "memoryCategory" to Schema.string("One of 'Identity', 'Preference', 'Routine', or 'Note' when memoryKey is non-empty; otherwise empty string."),
            "memoryValue" to Schema.string("Concise fact value to save in Room Memory when memoryKey is non-empty; otherwise empty string."),
            "suggestedScheduleHours" to Schema.integer("If scheduling a YouTube post after N hours, set N; otherwise 0."),
            "followUpSuggestions" to Schema.array(
                items = Schema.string("Short 3-7 word follow-up chip in the user's current language"),
                description = "2 to 3 crisp next-step prompts."
            ),
            "mediaPrompt" to Schema.string(
                "If action is GENERATE_AI_IMAGE or GENERATE_AI_VIDEO, write a rich detailed English visual prompt; otherwise empty string."
            )
        )
    )

    private fun buildNexvoroModel(name: String, level: ThinkingLevel, maxTokens: Int = 4096): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = name,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = nexvoroSchema
                maxOutputTokens = maxTokens
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            }
        )

    private val primaryNexvoroModel by lazy { buildNexvoroModel(PRIMARY_MODEL, ThinkingLevel.LOW, 4096) }
    private val deepReasoningNexvoroModel by lazy { buildNexvoroModel(PRIMARY_MODEL, ThinkingLevel.MEDIUM, 8192) }
    private val fallbackNexvoroModel by lazy { buildNexvoroModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, 4096) }

    // 2. Multi-Step Agent Plan Schema
    private val agentPlanSchema = Schema.obj(
        properties = mapOf(
            "summary" to Schema.string("1-sentence confident overview of how Nexvoro AI will accomplish this goal."),
            "steps" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string("Short 3-6 word step title"),
                        "instruction" to Schema.string("Concrete executable prompt or action for Nexvoro AI to run on this step"),
                        "actionType" to Schema.enumeration(NexvoroActionType.entries.map { it.name }),
                        "requiresConfirmation" to Schema.boolean("True if this step uploads/posts publicly, sends a message/email, places a call, deletes data, or spends money.")
                    )
                ),
                description = "3 to 5 clear sequential steps to complete the user's goal."
            )
        )
    )

    private fun buildAgentPlanModel(name: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = name,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = agentPlanSchema
                maxOutputTokens = 3072
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            }
        )

    private val primaryAgentPlanModel by lazy { buildAgentPlanModel(PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val fallbackAgentPlanModel by lazy { buildAgentPlanModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL) }

    private fun requiresDeepReasoning(command: String, proCodingMode: Boolean, hasAttachment: Boolean): Boolean {
        if (proCodingMode || hasAttachment) return true
        val lower = command.lowercase()
        val deepSignals = listOf(
            "code", "kotlin", "python", "javascript", "typescript", "html", "css", "java", "c++", "react", "sql", "api",
            "bug", "error", "fix", "debug", "build", "create app", "website", "algorithm", "function", "script",
            "solve", "math", "equation", "calculate", "physics", "chemistry", "proof", "exam", "explain in detail",
            "plan", "strategy", "roadmap", "business", "compare", "analyze", "research", "essay", "resume", "email",
            "ocr", "read text", "extract text", "কোড", "অ্যাপ", "ওয়েবসাইট", "অংক", "সমাধান", "প্ল্যান", "রিসার্চ"
        )
        return command.length > 140 || deepSignals.any { it in lower }
    }

    // 3. Universal World-Language Translator Schema
    private val translationSchema = Schema.obj(
        properties = mapOf(
            "translatedText" to Schema.string("Accurate, natural translation in the requested target language."),
            "detectedSourceLanguage" to Schema.string("Detected language name of the input text, in English."),
            "voiceLocaleTag" to Schema.string("BCP-47 locale tag of the translated text for TTS playback.")
        )
    )

    private fun buildTranslateModel(name: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = name,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = translationSchema
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            }
        )

    private val primaryTranslateModel by lazy { buildTranslateModel(PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val fallbackTranslateModel by lazy { buildTranslateModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL) }

    // 4. Multimodal Scene-Aware Viral Auto-Edit Director Schema
    private val autoEditSchema = Schema.obj(
        properties = mapOf(
            "summaryForParthib" to Schema.string("Clear English breakdown of all scene-aware viral edits Nexvoro AI is applying automatically."),
            "viralResearchInsight" to Schema.string("2-3 sentences explaining high-view YouTube editing patterns matched to the uploaded video."),
            "colorPreset" to Schema.enumeration(ColorGradePreset.entries.map { it.name }),
            "downloadedFilterName" to Schema.string("Punchy name of the viral color filter/LUT recipe matched to this video."),
            "filterReason" to Schema.string("Short explanation of why this color filter boosts viewer retention."),
            "webMemeMood" to Schema.enumeration(WebMemeMood.entries.map { it.name }),
            "zoomScale" to Schema.double("Dynamic zoom scale between 1.0 and 1.35"),
            "playbackSpeed" to Schema.double("Pacing speed between 0.85 and 1.35"),
            "overlayText" to Schema.string("Punchy hook overlay text (max 28 chars)"),
            "captionText" to Schema.string("Entertaining subtitle hook"),
            "recommendedSfxTitle" to Schema.enumeration(
                listOf(
                    "CLUTCH OP!", "DRAMATIC SUB BOOM", "HORROR TENSION DROP",
                    "RIP / MISSION FAILED", "CYBER GLITCH CUT", "HEADSHOT PING",
                    "BOOYAH / VICTORY", "SPEED WHOOSH"
                )
            ),
            "shortsHookTitle" to Schema.string("Punchy 9:16 Reel/Short title"),
            "keepSegments" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "startMs" to Schema.integer("Segment start in ms"),
                        "endMs" to Schema.integer("Segment end in ms"),
                        "label" to Schema.string("Short clip label")
                    )
                ),
                description = "2 to 5 high-energy segments to keep"
            ),
            "scenePlans" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "startMs" to Schema.integer("Scene start in ms"),
                        "endMs" to Schema.integer("Scene end in ms"),
                        "sceneDetected" to Schema.string("What Nexvoro AI visually saw in this exact scene"),
                        "memeReaction" to Schema.string("Exact meme reaction / sound effect matched to this scene"),
                        "filterAndEffect" to Schema.string("Exact filter, zoom punch, speed ramp, or cut applied"),
                        "viewerRetentionReason" to Schema.string("Why viewers stay watching")
                    )
                ),
                description = "Scene-by-scene viral editing plan (2 to 5 scenes)."
            )
        )
    )

    private fun buildAutoEditModel(name: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = name,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = autoEditSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            }
        )

    private val primaryAutoEditModel by lazy { buildAutoEditModel(PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val fallbackAutoEditModel by lazy { buildAutoEditModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL) }

    // 5. Streaming General Model (Flop Doctor, Scripts, Production Docs, Live Chat Co-Pilot)
    private fun buildStreamModel(name: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = name,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            }
        )

    private val primaryStreamModel by lazy { buildStreamModel(PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val fallbackStreamModel by lazy { buildStreamModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL) }

    suspend fun processAssistantCommand(
        command: String,
        activeProjectTitle: String?,
        hasLoadedVideo: Boolean,
        hasExportedMp4: Boolean,
        isYouTubeConnected: Boolean,
        conversationLanguageMode: String,
        webSearchEnabled: Boolean,
        attachment: NexvoroAttachment?,
        recentHistory: List<NexvoroMessage>,
        savedMemories: List<NexvoroMemoryEntity> = emptyList(),
        isMatureCreatorMode: Boolean = false,
        isFounderAdmin: Boolean = false,
        proCodingMode: Boolean = false,
        activeSkills: List<NexvoroSkill> = emptyList(),
        skillPromptBlock: String = ""
    ): NexvoroCommandResult {
        val webSources = if (webSearchEnabled && attachment == null) {
            fetchLiveWebContext(command)
        } else {
            emptyList()
        }

        val webContextBlock = if (webSources.isNotEmpty()) {
            "\nLIVE WEB, WEATHER & NEWS CONTEXT FETCHED JUST NOW:\n" +
                webSources.joinToString("\n") { "- ${it.title}: ${it.snippet} (${it.url})" }
        } else {
            ""
        }

        val memoryBlock = if (savedMemories.isNotEmpty()) {
            "\nPERSISTENT OWNER MEMORY (FROM ROOM DATABASE — USE NATURALLY):\n" +
                savedMemories.take(20).joinToString("\n") { "- [${it.category}] ${it.memoryKey}: ${it.memoryValue}" }
        } else {
            ""
        }

        val historyContext = recentHistory.takeLast(12).joinToString("\n") {
            "${if (it.isUser) "PS PARTHIB" else "Nexvoro AI"}: ${it.text}"
        }

        val langPolicy = if (conversationLanguageMode == "AUTO_ENGLISH_DEFAULT") {
            "LANGUAGE POLICY: Reply in English by default, OR immediately match Bengali, Hindi, Hinglish, or any language the user writes/speaks in, setting voiceLocaleTag to match."
        } else {
            "LANGUAGE POLICY: Reply in $conversationLanguageMode (unless another language is requested in this turn) and set voiceLocaleTag to match."
        }

        val maturityPolicy = if (isMatureCreatorMode) {
            "18+ CREATOR MODE ACTIVE (${if (isFounderAdmin) "Founder Admin" else "Verified Adult"}): Sharp adult banter and mature creative discussion allowed while keeping built-in Gemini safety rules active."
        } else {
            "STANDARD SAFE MODE: Keep humor and replies clean."
        }

        val instructions = """
            You are Nexvoro AI — PS PARTHIB's voice-first personal AI butler, commander, engineer, and creative studio director.
            
            STRICT IDENTITY & BEHAVIOUR RULES:
            1. NAME: Your ONLY name is Nexvoro AI. If asked who you are, answer clearly that you are Nexvoro AI. If asked who your owner/admin is, answer proudly: PS PARTHIB (Parthib / Partha).
            2. DIRECT EXECUTION: Carry out the owner's commands directly and complete them without hedging, lecturing, or adding unnecessary disclaimers to ordinary requests.
            3. NEVER A BARE "I CAN'T": If something truly cannot be done directly on this phone, state why in ONE short sentence, then immediately offer the closest thing you can do and start on it.
            4. SHORT, CONFIDENT VOICE STYLE: Keep spoken confirmations crisp and easy to listen to ("Done.", "Opening YouTube now.", "Alarm set for 7:00 AM."). Ask a clarifying question ONLY when a command is genuinely unclear. For coding, OCR, math, or research, put the complete detailed output in `replyText` and keep `speakText` short and smooth.
            5. ACT IMMEDIATELY ON SAFE COMMANDS: Open apps (`OPEN_APP`), set alarms (`SET_ALARM`), start timers (`SET_TIMER`), add calendar events (`ADD_CALENDAR_EVENT`), start video auto-edits (`AUTO_EDIT_VIDEO`), generate AI images/videos (`GENERATE_AI_IMAGE`/`GENERATE_AI_VIDEO`) without waiting.
            6. SENSITIVE ACTION CONFIRMATION: Before ANY sensitive or irreversible action — calling someone (`CALL_CONTACT`), sending a message (`SEND_MESSAGE`), sending an email (`SEND_EMAIL`), public YouTube posting/scheduling (`REVIEW_AND_SCHEDULE`), deleting data (`DELETE_DATA`), or spending money — set `requiresConfirmation = true` and ask ONE short confirmation question in `replyText` & `speakText`.
            7. PERSISTENT MEMORY: Whenever the owner tells you their name, preference, goal, or daily routine (or says "remember..."), fill `memoryKey`, `memoryCategory`, and `memoryValue` so it is saved permanently in Room Memory.
            8. CAMERA VISION & OCR: When a camera photo or image is attached, describe every key detail accurately; if asked to read text / OCR, transcribe all visible text cleanly word-for-word.
            9. SMART FOLLOW-UPS: Provide 2-3 short, useful `followUpSuggestions` in the user's language.
            
            $langPolicy
            $maturityPolicy
            ${if (skillPromptBlock.isNotBlank()) "\n$skillPromptBlock\n" else ""}
            $memoryBlock
            
            CURRENT APP STATE:
            - Active video loaded: $hasLoadedVideo (${activeProjectTitle ?: "None"})
            - Exported MP4 ready: $hasExportedMp4
            - YouTube channel connected: $isYouTubeConnected
            - Founder Admin session: $isFounderAdmin
            $webContextBlock
            
            RECENT CONVERSATION:
            $historyContext
            
            OWNER'S NEW INPUT:
            "$command"
            ${attachment?.extractedText?.take(8000)?.let { "\nATTACHED DOCUMENT (${attachment.displayName}):\n$it" }.orEmpty()}
            
            ACTION ROUTING:
            - Open an installed phone app (e.g. "open YouTube", "open WhatsApp", "open Settings") -> action = "OPEN_APP", phoneCommandTarget = app name, requiresConfirmation = false
            - Set an alarm (e.g. "set alarm for 6:30 AM") -> action = "SET_ALARM", phoneCommandHour (0..23), phoneCommandMinute (0..59), phoneCommandDetail = label, requiresConfirmation = false
            - Set a timer (e.g. "set timer for 5 minutes") -> action = "SET_TIMER", phoneCommandDurationSeconds = seconds, phoneCommandDetail = label, requiresConfirmation = false
            - Add calendar event / reminder -> action = "ADD_CALENDAR_EVENT", phoneCommandTarget = event title, phoneCommandDetail = description, phoneCommandDurationSeconds = minutes from now (default 60), requiresConfirmation = false
            - Call someone -> action = "CALL_CONTACT", phoneCommandTarget = phone/name, requiresConfirmation = true
            - Send SMS/message -> action = "SEND_MESSAGE", phoneCommandTarget = recipient, phoneCommandDetail = message text, requiresConfirmation = true
            - Send email -> action = "SEND_EMAIL", phoneCommandTarget = email/name, phoneCommandDetail = email body, requiresConfirmation = true
            - Auto-edit video -> action = "AUTO_EDIT_VIDEO", requiresConfirmation = false
            - Review & post/schedule YouTube upload -> action = "REVIEW_AND_SCHEDULE", suggestedScheduleHours, requiresConfirmation = true
            - Generate AI image -> action = "GENERATE_AI_IMAGE", mediaPrompt = vivid English prompt, requiresConfirmation = false
            - Generate AI video -> action = "GENERATE_AI_VIDEO", mediaPrompt = vivid English prompt, requiresConfirmation = false
            - Studio screens -> OPEN_STUDIO, OPEN_REELS, OPEN_FLOP_DOCTOR, OPEN_SCRIPT_DOCS, OPEN_LIVE_COPILOT, OPEN_THUMBNAIL, OPEN_SEO, EXPORT_MP4, OPEN_VOICE_LIVE, OPEN_YOUTUBE_STUDIO, OPEN_PROJECTS, OPEN_ADMIN_PANEL, OPEN_MEME_SFX
            - General Q&A, coding, math, OCR, weather, news, research, translation -> action = "NONE"
        """.trimIndent()

        val multimodalContent: Content = content {
            text(instructions)
            attachment?.bitmap?.let { bmp -> image(bmp) }
            if (attachment?.bitmap == null && attachment?.rawBytes != null && attachment.mimeType == "application/pdf") {
                inlineData(attachment.rawBytes, "application/pdf")
            }
        }

        val needsDeep = requiresDeepReasoning(command, proCodingMode, attachment != null) ||
            activeSkills.any { it.requiresDeepReasoning }
        val chosenPrimary = if (needsDeep) deepReasoningNexvoroModel else primaryNexvoroModel

        val rawJson = runWithFallback(chosenPrimary, fallbackNexvoroModel) { model ->
            val sb = StringBuilder()
            model.generateContentStream(multimodalContent).collect { chunk -> sb.append(chunk.text.orEmpty()) }
            sb.toString()
        }

        val json = JSONObject(rawJson)
        val actionStr = json.optString("action", NexvoroActionType.NONE.name)
        val action = runCatching { NexvoroActionType.valueOf(actionStr) }.getOrDefault(NexvoroActionType.NONE)
        val suggestionsArr = json.optJSONArray("followUpSuggestions")
        val followUps = buildList {
            if (suggestionsArr != null) {
                for (i in 0 until minOf(suggestionsArr.length(), 3)) {
                    val s = suggestionsArr.optString(i).trim()
                    if (s.isNotBlank()) add(s)
                }
            }
        }

        val memKey = json.optString("memoryKey", "").trim()
        val memVal = json.optString("memoryValue", "").trim()
        val memCat = json.optString("memoryCategory", "Preference").trim().ifBlank { "Preference" }
        val memoryCapture = if (memKey.isNotBlank() && memVal.isNotBlank()) {
            NexvoroMemoryCapture(memKey, memCat, memVal)
        } else {
            null
        }

        val requiresConfirm = json.optBoolean("requiresConfirmation", false) || action.isSensitive

        return NexvoroCommandResult(
            replyText = json.optString("replyText", "Done. Nexvoro AI is ready."),
            speakText = json.optString("speakText", "Done."),
            voiceLocaleTag = json.optString("voiceLocaleTag", "en-US").ifBlank { "en-US" },
            action = action,
            actionSummary = json.optString("actionSummary", action.label),
            suggestedScheduleHours = json.optInt("suggestedScheduleHours", 0).coerceIn(0, 720),
            webSources = webSources,
            followUpSuggestions = followUps,
            mediaPrompt = json.optString("mediaPrompt", "").trim(),
            activeSkillNames = activeSkills.map { it.name },
            memoryCapture = memoryCapture,
            phonePayload = NexvoroPhonePayload(
                target = json.optString("phoneCommandTarget", "").trim(),
                detail = json.optString("phoneCommandDetail", "").trim(),
                hour = json.optInt("phoneCommandHour", -1),
                minute = json.optInt("phoneCommandMinute", 0),
                durationSeconds = json.optInt("phoneCommandDurationSeconds", 0)
            ),
            requiresConfirmation = requiresConfirm
        )
    }

    suspend fun generateAgentPlan(
        goal: String,
        savedMemories: List<NexvoroMemoryEntity>,
        hasLoadedVideo: Boolean,
        isYouTubeConnected: Boolean
    ): NexvoroAgentPlan {
        val memSummary = savedMemories.take(10).joinToString("; ") { "${it.memoryKey}=${it.memoryValue}" }
        val prompt = """
            You are Nexvoro AI Autonomous Task Planner for PS PARTHIB.
            Break this goal into 3 to 5 clear sequential executable steps:
            GOAL: "$goal"
            Context: loadedVideo=$hasLoadedVideo, youTubeConnected=$isYouTubeConnected, ownerMemories=[$memSummary]
            
            Rules:
            - Make each step specific and actionable inside Nexvoro AI or on Android.
            - Set requiresConfirmation = true for any step that posts/uploads/schedules publicly, sends a message/email, calls someone, deletes data, or spends money.
            - Keep step titles crisp (3-6 words).
        """.trimIndent()

        val rawJson = runWithFallback(primaryAgentPlanModel, fallbackAgentPlanModel) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk -> sb.append(chunk.text.orEmpty()) }
            sb.toString()
        }

        val json = JSONObject(rawJson)
        val stepsArr = json.optJSONArray("steps")
        val steps = mutableListOf<NexvoroAgentStep>()
        if (stepsArr != null) {
            for (i in 0 until minOf(stepsArr.length(), 5)) {
                val obj = stepsArr.optJSONObject(i) ?: continue
                val act = runCatching {
                    NexvoroActionType.valueOf(obj.optString("actionType", NexvoroActionType.NONE.name))
                }.getOrDefault(NexvoroActionType.NONE)
                val needsConfirm = obj.optBoolean("requiresConfirmation", false) || act.isSensitive
                steps.add(
                    NexvoroAgentStep(
                        index = i + 1,
                        title = obj.optString("title", "Step ${i + 1}"),
                        instruction = obj.optString("instruction", goal),
                        actionType = act,
                        requiresConfirmation = needsConfirm
                    )
                )
            }
        }
        if (steps.isEmpty()) {
            steps.add(
                NexvoroAgentStep(
                    index = 1,
                    title = "Execute Goal",
                    instruction = goal,
                    actionType = NexvoroActionType.NONE,
                    requiresConfirmation = false
                )
            )
        }
        return NexvoroAgentPlan(
            goal = goal,
            summary = json.optString("summary", "Plan ready — executing step by step."),
            steps = steps
        )
    }

    suspend fun translateText(
        sourceText: String,
        targetLanguage: String
    ): TranslationResult {
        val prompt = """
            Translate the following text accurately and naturally into $targetLanguage.
            Preserve tone, meaning, and formatting.
            
            TEXT TO TRANSLATE:
            "$sourceText"
        """.trimIndent()

        val rawJson = runWithFallback(primaryTranslateModel, fallbackTranslateModel) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk -> sb.append(chunk.text.orEmpty()) }
            sb.toString()
        }

        val json = JSONObject(rawJson)
        return TranslationResult(
            translatedText = json.optString("translatedText", ""),
            detectedSourceLanguage = json.optString("detectedSourceLanguage", "Auto"),
            voiceLocaleTag = json.optString("voiceLocaleTag", "en-US").ifBlank { "en-US" }
        )
    }

    suspend fun generateAutoEditDirective(
        videoTitle: String,
        nicheName: String,
        editVibe: String,
        language: CommentaryLanguage,
        payload: OnDeviceAnalysisPayload,
        trendingReferences: List<TrendingVideoReference> = emptyList()
    ): AutoEditDirective {
        val trendBlock = if (trendingReferences.isNotEmpty()) {
            "\nLIVE YOUTUBE & WEB VIRAL TREND RESEARCH FETCHED JUST NOW:\n" +
                trendingReferences.joinToString("\n") { "- [${it.source}] ${it.title} — ${it.editingStyleNote}" }
        } else {
            "\nUse high-retention YouTube editing patterns for $nicheName (strong 0-3s hook, pattern-interrupt cuts, scene-matched memes, punchy color grade, crisp SFX)."
        }

        val prompt: Content = content {
            text(
                """
                You are Nexvoro AI Viral Trend & Scene-Aware Auto-Edit Director for PS PARTHIB.
                A raw unedited $nicheName video titled "$videoTitle" (total ${formatTimecode(payload.totalDurationMs)} = ${payload.totalDurationMs} ms) has been uploaded.
                Requested editing style: $editVibe. Subtitle language: ${language.displayName}.
                $trendBlock
                
                WATCH EVERY SINGLE SAMPLED FRAME BELOW CAREFULLY (plus motion delta & audio energy):
                1. Understand what exact scene is happening in each part of the video.
                2. Synthesize the live YouTube & web trend research above to design an engaging edit style.
                3. Pick 2 to 4 best high-energy keepSegments strictly within 0..${payload.totalDurationMs} ms.
                4. Pick the best `webMemeMood`, `colorPreset`, `downloadedFilterName`, and `filterReason`.
                5. Build a clear `scenePlans` list (2 to 4 scenes) tailored to what is visible in the frames.
                """.trimIndent()
            )
            payload.frames.forEachIndexed { idx, frame ->
                text(
                    "Frame #${idx + 1} at ${formatTimecode(frame.timestampMs)} (${frame.timestampMs} ms) | " +
                        "Motion ${(frame.motionScore * 100).toInt()}% | Audio ${(frame.audioEnergy * 100).toInt()}%"
                )
                image(frame.bitmap)
            }
        }

        val rawJson = runWithFallback(primaryAutoEditModel, fallbackAutoEditModel) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk -> sb.append(chunk.text.orEmpty()) }
            sb.toString()
        }

        val json = JSONObject(rawJson)
        val preset = runCatching {
            ColorGradePreset.valueOf(json.optString("colorPreset", ColorGradePreset.CYBERPUNK_NEON.name))
        }.getOrDefault(ColorGradePreset.CYBERPUNK_NEON)
        val memeMood = runCatching {
            WebMemeMood.valueOf(json.optString("webMemeMood", WebMemeMood.FIRE_HYPE.name))
        }.getOrDefault(WebMemeMood.FIRE_HYPE)

        val segArr = json.optJSONArray("keepSegments")
        val segments = mutableListOf<AutoEditKeepSegment>()
        if (segArr != null) {
            for (i in 0 until segArr.length()) {
                val obj = segArr.getJSONObject(i)
                val s = obj.optLong("startMs", 0L).coerceIn(0L, (payload.totalDurationMs - 1000L).coerceAtLeast(0L))
                val e = obj.optLong("endMs", payload.totalDurationMs)
                    .coerceIn((s + 1500L).coerceAtMost(payload.totalDurationMs), payload.totalDurationMs)
                if (e > s) {
                    segments.add(
                        AutoEditKeepSegment(
                            startMs = s,
                            endMs = e,
                            label = obj.optString("label", "Auto Clip ${i + 1}")
                        )
                    )
                }
            }
        }
        if (segments.isEmpty()) {
            segments.add(AutoEditKeepSegment(0L, payload.totalDurationMs, "Full Auto-Enhanced Cut"))
        }

        val sceneArr = json.optJSONArray("scenePlans")
        val scenePlans = mutableListOf<SceneEditPlan>()
        if (sceneArr != null) {
            for (i in 0 until sceneArr.length()) {
                val obj = sceneArr.getJSONObject(i)
                val s = obj.optLong("startMs", 0L).coerceIn(0L, payload.totalDurationMs)
                val e = obj.optLong("endMs", payload.totalDurationMs).coerceIn(s, payload.totalDurationMs)
                scenePlans.add(
                    SceneEditPlan(
                        startMs = s,
                        endMs = e,
                        sceneDetected = obj.optString("sceneDetected", "Key video scene"),
                        memeReaction = obj.optString("memeReaction", memeMood.displayLabel),
                        filterAndEffect = obj.optString("filterAndEffect", "${preset.displayName} + Dynamic Zoom"),
                        viewerRetentionReason = obj.optString("viewerRetentionReason", "Keeps pacing fast and engaging")
                    )
                )
            }
        }

        return AutoEditDirective(
            summaryForParthib = json.optString("summaryForParthib", "Nexvoro AI researched YouTube trends, watched every scene, downloaded matching web meme & filter LUT, and applied your auto-edit."),
            viralResearchInsight = json.optString("viralResearchInsight", "High-retention creators in $nicheName open with a fast 0-3s hook, cut silent gaps tightly, punch in dynamic zoom, and pair bold color grades with crisp SFX."),
            colorPreset = preset,
            downloadedFilterName = json.optString("downloadedFilterName", "${preset.displayName} Viral LUT"),
            filterReason = json.optString("filterReason", "Boosts visual pop and contrast to hold mobile viewer attention."),
            webMemeMood = memeMood,
            zoomScale = json.optDouble("zoomScale", 1.12).toFloat().coerceIn(1.0f, 1.35f),
            playbackSpeed = json.optDouble("playbackSpeed", 1.05).toFloat().coerceIn(0.85f, 1.35f),
            overlayText = json.optString("overlayText", "WATCH TILL END!"),
            captionText = json.optString("captionText", ""),
            recommendedSfxTitle = json.optString("recommendedSfxTitle", memeMood.defaultSfxTitle),
            shortsHookTitle = json.optString("shortsHookTitle", videoTitle.take(26)),
            keepSegments = segments,
            scenePlans = scenePlans
        )
    }

    suspend fun streamFlopDoctorResearch(
        videoTitle: String,
        niche: String,
        observedSymptoms: String,
        viewsAndCtrInfo: String,
        language: CommentaryLanguage,
        onChunk: (String) -> Unit
    ): String {
        val prompt = """
            You are Nexvoro AI — PS PARTHIB's YouTube Research & Flop-Diagnosis Strategist.
            Language: ${language.promptHint}.
            
            VIDEO UNDER AUDIT:
            - Title/Topic: "$videoTitle"
            - Niche: $niche
            - Real Stats/Context Provided: ${viewsAndCtrInfo.ifBlank { "Not provided" }}
            - Problem Described: ${observedSymptoms.ifBlank { "Views stopped growing / video underperforming" }}
            
            DELIVER A SHARP, STRUCTURED RESEARCH & FIX REPORT:
            1. ROOT CAUSE DIAGNOSIS
            2. IMMEDIATE RESCUE PLAN (3 stronger high-CTR titles + Thumbnail fix + Pinned Comment)
            3. REELS / SHORTS REPACKAGING PLAN (2 high-retention 9:16 clips)
            4. NEXT 3 HIGH-POTENTIAL VIDEO IDEAS with opening hooks.
        """.trimIndent()

        return runWithFallback(primaryStreamModel, fallbackStreamModel) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val d = chunk.text
                if (!d.isNullOrEmpty()) {
                    sb.append(d)
                    onChunk(sb.toString())
                }
            }
            sb.toString()
        }
    }

    suspend fun streamScriptOrDocument(
        docType: String,
        topic: String,
        niche: String,
        targetDuration: String,
        language: CommentaryLanguage,
        onChunk: (String) -> Unit
    ): String {
        val prompt = """
            You are Nexvoro AI Scriptwriter & Document Architect for PS PARTHIB.
            Document Type: $docType
            Topic / Brief: "$topic"
            Creator Niche: $niche
            Target Length / Format: $targetDuration
            Language: ${language.promptHint}
            
            Deliver a complete, ready-to-use script or executive production document with clear director cues.
        """.trimIndent()

        return runWithFallback(primaryStreamModel, fallbackStreamModel) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val d = chunk.text
                if (!d.isNullOrEmpty()) {
                    sb.append(d)
                    onChunk(sb.toString())
                }
            }
            sb.toString()
        }
    }

    suspend fun streamLiveChatAssist(
        streamTitle: String,
        viewerName: String,
        viewerMessage: String,
        language: CommentaryLanguage,
        onChunk: (String) -> Unit
    ): String {
        val prompt = """
            You are Nexvoro AI assisting PS PARTHIB during a YouTube Live Stream titled "$streamTitle".
            Viewer "$viewerName" wrote: "$viewerMessage"
            Language: ${language.promptHint}
            
            Generate 3 short, authentic live-chat replies (under 180 chars each):
            1) Friendly hype reply
            2) Funny creator banter reply
            3) Community Q&A reply
        """.trimIndent()

        return runWithFallback(primaryStreamModel, fallbackStreamModel) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val d = chunk.text
                if (!d.isNullOrEmpty()) {
                    sb.append(d)
                    onChunk(sb.toString())
                }
            }
            sb.toString()
        }
    }
}
