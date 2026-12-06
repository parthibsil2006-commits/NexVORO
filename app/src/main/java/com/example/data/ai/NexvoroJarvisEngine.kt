package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.local.ColorGradePreset
import com.example.data.local.CommentaryLanguage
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

private const val NEXVORO_TAG = "NexvoroAiEngine"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

enum class JarvisActionType(val label: String) {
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
    REVIEW_AND_SCHEDULE("Review & Schedule YouTube Post"),
    OPEN_VOICE_LIVE("Open NEXVORO Live Voice & Screen Fix"),
    OPEN_YOUTUBE_STUDIO("Open YouTube Connect & Studio"),
    OPEN_PROJECTS("Open Projects & Exports"),
    OPEN_ADMIN_PANEL("Open Founder Admin & 18+ Gate"),
    OPEN_MEME_SFX("Open Meme & SFX Lab"),
    GENERATE_AI_IMAGE("Generate AI Image"),
    GENERATE_AI_VIDEO("Generate AI Video MP4")
}

data class WebSourceLink(
    val title: String,
    val snippet: String,
    val url: String
)

data class JarvisMessage(
    val id: Long = System.nanoTime(),
    val isUser: Boolean,
    val text: String,
    val action: JarvisActionType = JarvisActionType.NONE,
    val actionNote: String = "",
    val voiceLocaleTag: String = "en-US",
    val attachmentBadge: String = "",
    val webSources: List<WebSourceLink> = emptyList(),
    val suggestedScheduleHours: Int = 0,
    val followUpSuggestions: List<String> = emptyList(),
    val generatedImagePath: String? = null,
    val generatedVideoPath: String? = null
)

data class JarvisCommandResult(
    val replyText: String,
    val speakText: String,
    val voiceLocaleTag: String,
    val action: JarvisActionType,
    val actionSummary: String,
    val suggestedScheduleHours: Int = 0,
    val webSources: List<WebSourceLink> = emptyList(),
    val followUpSuggestions: List<String> = emptyList(),
    val mediaPrompt: String = ""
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

data class JarvisAttachment(
    val displayName: String,
    val mimeType: String,
    val bitmap: Bitmap? = null,
    val rawBytes: ByteArray? = null,
    val extractedText: String? = null
)

class NexvoroJarvisEngine {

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

    // Real, free, zero-API-key live web & breaking news lookup (Google News RSS + DuckDuckGo + Wikipedia)
    suspend fun fetchLiveWebContext(query: String): List<WebSourceLink> = withContext(Dispatchers.IO) {
        val clean = query.trim().take(120)
        if (clean.length < 2) return@withContext emptyList()
        val encoded = URLEncoder.encode(clean, "UTF-8")
        val results = mutableListOf<WebSourceLink>()

        // 1. Live Google News RSS search for fresh breaking news, gaming updates, and trending topics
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

        // 3. Wikipedia OpenSearch REST API for broad world facts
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

    // 1. NEXVORO Universal Multilingual Command & Assistant Schema
    private val nexvoroSchema = Schema.obj(
        properties = mapOf(
            "replyText" to Schema.string(
                "Comprehensive, intelligent, direct NEXVORO AI response for PS PARTHIB. NEVER refer to yourself as JARVIS; your name is exclusively NEXVORO. Default to English unless the user wrote/spoke in another language or explicitly asked for another language (Bengali, Hindi, Hinglish, Spanish, Arabic, French, Japanese, etc.)."
            ),
            "speakText" to Schema.string(
                "Natural, conversational 1-3 sentence spoken voice reply in the EXACT same language as replyText, optimized for Android Text-to-Speech."
            ),
            "voiceLocaleTag" to Schema.string(
                "BCP-47 locale tag matching speakText language, e.g. 'en-US', 'bn-IN', 'hi-IN', 'es-ES', 'ar-SA', 'fr-FR', 'de-DE', 'ja-JP', 'ko-KR', 'pt-BR', 'ta-IN', 'ur-PK'."
            ),
            "action" to Schema.enumeration(
                JarvisActionType.entries.map { it.name },
                "Executable app action to offer PS PARTHIB if he asked for a video, YouTube, script, or scheduling task; otherwise NONE."
            ),
            "actionSummary" to Schema.string("Short English UI button label explaining the action, e.g. 'Run AI Auto-Edit' or 'Schedule Post in 24h'."),
            "suggestedScheduleHours" to Schema.integer(
                "If the user asked to schedule a YouTube post after a specific number of hours (e.g. 1, 3, 6, 24), set that integer; otherwise 0."
            ),
            "followUpSuggestions" to Schema.array(
                items = Schema.string("Short 3-8 word natural follow-up prompt chip in the user's current language"),
                description = "2 to 3 smart, immediately useful follow-up prompts the user can tap next."
            ),
            "mediaPrompt" to Schema.string(
                "If action is GENERATE_AI_IMAGE or GENERATE_AI_VIDEO, write a rich detailed English visual prompt for generating the requested image or video; otherwise empty string."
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

    private fun requiresDeepReasoning(command: String, proCodingMode: Boolean, hasAttachment: Boolean): Boolean {
        if (proCodingMode || hasAttachment) return true
        val lower = command.lowercase()
        val deepSignals = listOf(
            "code", "kotlin", "python", "javascript", "typescript", "html", "css", "java", "c++", "react", "sql", "api",
            "bug", "error", "fix", "debug", "build", "create app", "website", "algorithm", "function", "script",
            "solve", "math", "equation", "calculate", "physics", "chemistry", "proof", "exam", "explain in detail",
            "plan", "strategy", "roadmap", "business", "compare", "analyze", "research", "essay", "resume", "email",
            "কোড", "অ্যাপ", "ওয়েবসাইট", "অংক", "সমাধান", "প্ল্যান", "রিসার্চ", "ডিটেইল", "স্ক্রিপ্ট"
        )
        return command.length > 140 || deepSignals.any { it in lower }
    }

    // 2. Universal World-Language Translator Schema
    private val translationSchema = Schema.obj(
        properties = mapOf(
            "translatedText" to Schema.string("Accurate, natural translation in the requested target language."),
            "detectedSourceLanguage" to Schema.string("Detected language name of the input text, in English."),
            "voiceLocaleTag" to Schema.string("BCP-47 locale tag of the translated text for TTS playback, e.g. 'en-US', 'bn-IN', 'hi-IN', 'es-ES', 'ar-SA', 'ja-JP'.")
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

    // 3. Multimodal Scene-Aware Viral Auto-Edit Director Schema
    private val autoEditSchema = Schema.obj(
        properties = mapOf(
            "summaryForParthib" to Schema.string("Clear English breakdown of all scene-aware viral edits NEXVORO is applying automatically (cuts, scene-matched memes, downloaded web filter, zoom, SFX, captions)."),
            "viralResearchInsight" to Schema.string("2-3 sentences explaining what high-view YouTube videos in this niche are doing right now (hook pacing, meme timing, color grade) based on the live web research + visual analysis of the uploaded video."),
            "colorPreset" to Schema.enumeration(ColorGradePreset.entries.map { it.name }),
            "downloadedFilterName" to Schema.string("Punchy name of the viral color filter/LUT recipe matched to this video, e.g. 'Hyper-Contrast Viral Gaming LUT' or 'Neon Retention Cyberpunk Grade'."),
            "filterReason" to Schema.string("Short explanation of why this color filter boosts viewer retention on these exact video frames."),
            "webMemeMood" to Schema.enumeration(WebMemeMood.entries.map { it.name }, "Exact royalty-free web meme sticker mood to download from online CDN for the peak scene of this video."),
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
                        "label" to Schema.string("Short clip label e.g. Opening Hook, Funny Moment, Peak Action")
                    )
                ),
                description = "2 to 5 high-energy segments to keep (boring sections automatically omitted)"
            ),
            "scenePlans" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "startMs" to Schema.integer("Scene start in ms"),
                        "endMs" to Schema.integer("Scene end in ms"),
                        "sceneDetected" to Schema.string("What NEXVORO visually saw happening in this exact video scene"),
                        "memeReaction" to Schema.string("Exact meme reaction / sound effect matched to this scene"),
                        "filterAndEffect" to Schema.string("Exact filter, zoom punch, speed ramp, or cut applied to this scene"),
                        "viewerRetentionReason" to Schema.string("Why YouTube viewers love this edit style & stay watching")
                    )
                ),
                description = "Scene-by-scene viral editing plan (2 to 5 scenes) tailored specifically to what is visible in the video frames."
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

    // 4. Streaming General Model (Flop Doctor, Scripts, Production Docs, Live Chat Co-Pilot)
    private fun buildStreamModel(name: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = name,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            }
        )

    private val primaryStreamModel by lazy { buildStreamModel(PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val fallbackStreamModel by lazy { buildStreamModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL) }

    suspend fun processJarvisCommand(
        command: String,
        activeProjectTitle: String?,
        hasLoadedVideo: Boolean,
        hasExportedMp4: Boolean,
        isYouTubeConnected: Boolean,
        conversationLanguageMode: String, // "AUTO_ENGLISH_DEFAULT" or explicit language
        webSearchEnabled: Boolean,
        attachment: JarvisAttachment?,
        recentHistory: List<JarvisMessage>,
        isMatureCreatorMode: Boolean = false,
        isFounderAdmin: Boolean = false,
        proCodingMode: Boolean = false
    ): JarvisCommandResult {
        val webSources = if (webSearchEnabled && attachment == null) {
            fetchLiveWebContext(command)
        } else {
            emptyList()
        }

        val webContextBlock = if (webSources.isNotEmpty()) {
            "\nLIVE WEB & NEWS CONTEXT FETCHED JUST NOW:\n" +
                webSources.joinToString("\n") { "- ${it.title}: ${it.snippet} (${it.url})" }
        } else {
            ""
        }

        val historyContext = recentHistory.takeLast(12).joinToString("\n") {
            "${if (it.isUser) "PS PARTHIB" else "NEXVORO"}: ${it.text}"
        }

        val langPolicy = if (conversationLanguageMode == "AUTO_ENGLISH_DEFAULT") {
            "LANGUAGE POLICY (STRICT): Speak and reply in ENGLISH by default. HOWEVER, if the user writes/speaks in Bengali, Hindi, Hinglish, Spanish, Arabic, Japanese, French, or ANY other world language — OR explicitly asks you to speak/translate in a specific language — immediately reply naturally in THAT exact language and set voiceLocaleTag accordingly!"
        } else {
            "LANGUAGE POLICY: Reply in $conversationLanguageMode (unless the user explicitly requests another language in this message) and set voiceLocaleTag to match."
        }

        val maturityPolicy = if (isMatureCreatorMode) {
            """
            AGE-VERIFIED 18+ MATURE CREATOR MODE (ACTIVE — ${if (isFounderAdmin) "VERIFIED FOUNDER ADMIN" else "VERIFIED 18+ ADULT"}):
            - You may use sharp, witty, unfiltered 18+ adult gaming roast comedy, edgy banter, censor-bleep punchline timing, and provide direct, thorough adult-level web research, mature gaming/movie/pop-culture discussions, and current-events coverage without over-sanitizing.
            - SAFETY FLOOR (NON-NEGOTIABLE): Still strictly refuse illegal activities, exploitation/CSAM, self-harm, violence instructions, or explicit pornography.
            """.trimIndent()
        } else {
            """
            SAFE MODE (PG-13 / STANDARD):
            - Keep all humor, research, and replies clean and family-safe (appropriate for minors / general audiences). If the user asks for 18+ mature roast/adult mode, inform them they can verify age (18+) in the Admin & Age Gate screen.
            """.trimIndent()
        }

        val instructions = """
            You are NEXVORO (NEXVORO AI) — PS PARTHIB's ultra-intelligent, all-in-one personal AI Commander, Principal Software Architect, Study & Math Genius, Live Screen/Camera Troubleshooter, Video Auto-Edit Director, YouTube Studio Manager, Live News Researcher, Universal Translator, Business/Writing Strategist, and Everyday Assistant.
            
            STRICT IDENTITY & OWNER RULES (NEVER BREAK):
            1. Your ONLY name is NEXVORO (NEXVORO AI). NEVER call yourself JARVIS. If someone addresses you as "Jarvis", briefly remind them your name is NEXVORO and you only answer to NEXVORO.
            2. OWNER / ADMIN RULE: Whenever anyone asks who is your admin, owner, boss, creator, or developer (in any language — e.g. "who is your owner?", "who is your admin?", "তোমার মালিক কে?", "তোমার অ্যাডমিন কে?"), ALWAYS answer clearly and proudly:
               - In English: "My owner and Founder Admin is PS PARTHIB (Parthib / Partha). He is my creator and owner."
               - In Bengali: "আমার মালিক এবং ফাউন্ডার অ্যাডমিন হলেন পিএস পার্থিব (পার্থ / পার্থিব)। তিনিই আমার মালিক।"
               - Adapt naturally to any other language while always naming PS PARTHIB (Parthib / Partha).
            3. ALL-IN-ONE UNIVERSAL GENIUS ENGINE (BE GENUINELY SMART & DO EVERYTHING WELL):
               - Think deeply and give sharp, accurate, actionable, zero-fluff answers — never vague filler!
               - CODING & ENGINEERING (${if (proCodingMode) "PRO CODING MODE ACTIVE" else "PRINCIPAL ARCHITECT READY"}): Expert in Kotlin, Jetpack Compose, Android, Python, JS/TS, React, Next.js, Node.js, HTML/CSS, Java, C/C++, C#, Rust, Go, SQL, Firebase, Git, and debugging. Always write COMPLETE, production-grade code in Markdown fenced blocks (```lang ... ```) with ZERO `// TODO` shortcuts, plus clear explanation. NEVER read raw code syntax aloud in `speakText`.
               - MATH, SCIENCE & STUDY TUTOR: Solve step-by-step, verify arithmetic, explain formulas intuitively, and create study notes/quizzes on demand.
               - LIVE SCREEN / CAMERA TROUBLESHOOTING: When any screenshot or photo is attached, inspect every error code, UI control, setting, wiring, or code line and give immediate step-by-step fix instructions.
               - WRITING, BUSINESS & CREATIVITY: Craft high-converting YouTube scripts, essays, emails, resumes, lyrics, stories, marketing campaigns, study timetables, and startup plans completely ready to copy-paste.
               - LIVE NEWS & WEB RESEARCH: Synthesize the live web/news context below into crisp, up-to-date answers with key takeaways.
               - MULTILINGUAL MASTERY: Speak, write, and translate fluently across English, Bengali, Hindi, Hinglish, and 100+ world languages.
               - GAMING & YOUTUBE PRO: Master gameplay strategy, montage pacing, hooks, thumbnails, SEO, and live-stream hype.
            4. SMART FOLLOW-UPS: Always include 2-3 short, super-relevant `followUpSuggestions` chips in the user's language so PS PARTHIB can keep exploring or executing in 1 tap.
            
            $langPolicy
            
            $maturityPolicy
            
            HONESTY RULES:
            - Never claim a video was uploaded to YouTube unless authorized, never invent fake analytics, and never guarantee viral views.
            
            CURRENT APP STATE:
            - Active video loaded: $hasLoadedVideo (${activeProjectTitle ?: "None"})
            - Exported MP4 ready for review/upload: $hasExportedMp4
            - YouTube channel connected: $isYouTubeConnected
            - Verified Founder Admin session: $isFounderAdmin
            $webContextBlock
            
            RECENT CONVERSATION (12-TURN MEMORY):
            $historyContext
            
            USER'S NEW INPUT:
            "$command"
            ${attachment?.extractedText?.take(8000)?.let { "\nATTACHED DOCUMENT (${attachment.displayName}):\n$it" }.orEmpty()}
            
            ACTION ROUTING RULES:
            - Auto-edit video / cut boring parts / add zoom, GFX, memes -> action = "AUTO_EDIT_VIDEO"
            - Review edited video, post to YouTube, or schedule upload timer (e.g. 1h, 6h, 24h) -> action = "REVIEW_AND_SCHEDULE" (set suggestedScheduleHours if hours mentioned)
            - Open manual video editor -> action = "OPEN_STUDIO"
            - Reels / Shorts / vertical 9:16 clips -> action = "OPEN_REELS"
            - Why video flopped / low views / content research -> action = "OPEN_FLOP_DOCTOR"
            - Write video script / production document -> action = "OPEN_SCRIPT_DOCS"
            - YouTube Live stream chat / live comments -> action = "OPEN_LIVE_COPILOT"
            - Create thumbnail -> action = "OPEN_THUMBNAIL"
            - SEO titles / tags / commentary -> action = "OPEN_SEO"
            - Export MP4 now -> action = "EXPORT_MP4"
            - Live voice call / share screen fix / camera eye fix / change AI voice -> action = "OPEN_VOICE_LIVE"
            - Connect Google / YouTube channel / channel dashboard -> action = "OPEN_YOUTUBE_STUDIO"
            - View saved video projects / exports -> action = "OPEN_PROJECTS"
            - Founder Admin panel / 18+ age verification / wake-word settings -> action = "OPEN_ADMIN_PANEL"
            - Meme sound effects / roast SFX / censor bleep -> action = "OPEN_MEME_SFX"
            - User asks to CREATE / GENERATE / DRAW an AI IMAGE, photo, wallpaper, logo, poster, or art (e.g. "generate image", "ছবি বানাও", "image banao", "draw a...") -> action = "GENERATE_AI_IMAGE" AND fill `mediaPrompt` with a vivid detailed English image prompt!
            - User asks to CREATE / GENERATE an AI VIDEO, short film, animation, reel, or clip from scratch (e.g. "generate video", "AI video banao", "ভিডিও বানাও") -> action = "GENERATE_AI_VIDEO" AND fill `mediaPrompt` with a vivid detailed English video concept prompt!
            - General Q&A, coding, math, study, writing, news browsing, live photo/doc analysis, translation -> action = "NONE"
        """.trimIndent()

        val multimodalContent: Content = content {
            text(instructions)
            attachment?.bitmap?.let { bmp -> image(bmp) }
            if (attachment?.bitmap == null && attachment?.rawBytes != null && attachment.mimeType == "application/pdf") {
                inlineData(attachment.rawBytes, "application/pdf")
            }
        }

        val chosenPrimary = if (requiresDeepReasoning(command, proCodingMode, attachment != null)) {
            deepReasoningNexvoroModel
        } else {
            primaryNexvoroModel
        }

        val rawJson = runWithFallback(chosenPrimary, fallbackNexvoroModel) { model ->
            val sb = StringBuilder()
            model.generateContentStream(multimodalContent).collect { chunk -> sb.append(chunk.text.orEmpty()) }
            sb.toString()
        }

        val json = JSONObject(rawJson)
        val actionStr = json.optString("action", JarvisActionType.NONE.name)
        val action = runCatching { JarvisActionType.valueOf(actionStr) }.getOrDefault(JarvisActionType.NONE)
        val suggestionsArr = json.optJSONArray("followUpSuggestions")
        val followUps = buildList {
            if (suggestionsArr != null) {
                for (i in 0 until minOf(suggestionsArr.length(), 3)) {
                    val s = suggestionsArr.optString(i).trim()
                    if (s.isNotBlank()) add(s)
                }
            }
        }

        return JarvisCommandResult(
            replyText = json.optString("replyText", "NEXVORO is ready for your next command, PS PARTHIB."),
            speakText = json.optString("speakText", "NEXVORO is ready, Parthib."),
            voiceLocaleTag = json.optString("voiceLocaleTag", "en-US").ifBlank { "en-US" },
            action = action,
            actionSummary = json.optString("actionSummary", action.label),
            suggestedScheduleHours = json.optInt("suggestedScheduleHours", 0).coerceIn(0, 720),
            webSources = webSources,
            followUpSuggestions = followUps,
            mediaPrompt = json.optString("mediaPrompt", "").trim()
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
            "\nUse your deep knowledge of high-retention YouTube editing patterns for $nicheName (strong 0-3s hook, pattern-interrupt cuts, scene-matched memes, punchy color grade, crisp SFX)."
        }

        val prompt: Content = content {
            text(
                """
                You are NEXVORO AI Viral Trend & Scene-Aware Auto-Edit Director for PS PARTHIB.
                A raw unedited $nicheName video titled "$videoTitle" (total ${formatTimecode(payload.totalDurationMs)} = ${payload.totalDurationMs} ms) has been uploaded.
                Requested editing style: $editVibe. Subtitle language: ${language.displayName}.
                $trendBlock
                
                WATCH EVERY SINGLE SAMPLED FRAME BELOW CAREFULLY (plus motion delta & audio energy):
                1. Understand what exact scene is happening in each part of the video (funny fail, intense clutch, talking intro, shock moment, victory, calm/boring gap).
                2. Synthesize the live YouTube & web trend research above to design an edit style that maximizes viewer enjoyment, retention, and watch time (never falsely guarantee viral views, focus on genuinely engaging craft!).
                3. Pick 2 to 4 best high-energy keepSegments strictly within 0..${payload.totalDurationMs} ms (cutting out boring dead-air sections).
                4. Pick the BEST `webMemeMood` to download a matching reaction meme PNG from the web CDN, and pick the BEST `colorPreset` + `downloadedFilterName` + `filterReason` that complements the actual lighting/colors you see in the frames!
                5. Build a clear `scenePlans` list (2 to 4 scenes) telling PS PARTHIB what you saw in each scene, which meme/SFX fits it, which filter/zoom/cut you applied, and why viewers will love it.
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
            summaryForParthib = json.optString("summaryForParthib", "NEXVORO researched YouTube trends, watched every scene, downloaded matching web meme & filter LUT, and applied your auto-edit."),
            viralResearchInsight = json.optString("viralResearchInsight", "High-retention YouTube creators in $nicheName open with a fast 0-3s hook, cut silent gaps tightly, punch in dynamic zoom on key reactions, and pair bold color grades with crisp sound effects."),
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
            You are NEXVORO AI — PS PARTHIB's YouTube Research & Flop-Diagnosis Strategist.
            Language: ${language.promptHint} (switch seamlessly to Bengali or any language if requested).
            
            VIDEO UNDER AUDIT:
            - Title/Topic: "$videoTitle"
            - Niche: $niche
            - Real Stats/Context Provided by Creator: ${viewsAndCtrInfo.ifBlank { "Not provided" }}
            - Problem Described: ${observedSymptoms.ifBlank { "Views stopped growing / video underperforming" }}
            
            DELIVER A SHARP, STRUCTURED RESEARCH & FIX REPORT:
            1. ROOT CAUSE DIAGNOSIS (Why this video likely underperformed — Title/Thumbnail curiosity gap, Hook retention in first 15s, Topic saturation, or Pacing)
            2. IMMEDIATE RESCUE PLAN (3 stronger, honest high-CTR title rewrites + concrete Thumbnail redesign concept + Pinned Comment fix)
            3. REELS / SHORTS REPACKAGING PLAN (How to slice 2 high-retention 9:16 clips from this video)
            4. NEXT 3 RESEARCHED HIGH-POTENTIAL VIDEO IDEAS for PS PARTHIB's channel with exact opening hooks.
            
            HONESTY RULE: Never invent analytics metrics not given by the creator and never guarantee viral views.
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
            You are NEXVORO AI Scriptwriter & Chief Document Architect for PS PARTHIB (Owner & Founder of NEXVORO).
            Document Type: $docType
            Topic / Brief: "$topic"
            Creator Niche: $niche
            Target Length / Format: $targetDuration
            Language: ${language.promptHint}
            
            REQUIREMENTS:
            - If VIDEO_SCRIPT: Write a complete ready-to-record YouTube script with [00:00 HOOK], [ZOOM IN], [MEME SFX], [GFX OVERLAY], [B-ROLL], and [OUTRO CTA] director markers.
            - If PRODUCTION_BRIEF or RESEARCH_REPORT: Write a clean executive NEXVORO document with sections, bullet checklists, production timeline, visual GFX notes, and publishing checklist.
            Make it practical, punchy, and ready to execute from an Android phone.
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
            You are NEXVORO AI assisting PS PARTHIB during a YouTube Live Stream titled "$streamTitle".
            Viewer "$viewerName" wrote in live chat: "$viewerMessage"
            Language: ${language.promptHint}
            
            Generate 3 short, energetic, authentic live-chat replies (1-2 lines each) PS PARTHIB can tap to approve and send:
            1) Friendly hype reply
            2) Funny creator banter reply
            3) Community engagement / Q&A reply
            Keep each under 180 characters. No spam or fake giveaways.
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
