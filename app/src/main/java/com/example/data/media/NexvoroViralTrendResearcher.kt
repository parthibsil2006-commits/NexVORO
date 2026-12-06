package com.example.data.media

import android.content.Context
import android.util.Log
import com.example.data.local.ColorGradePreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

private const val TREND_TAG = "NexvoroViralResearcher"

data class TrendingVideoReference(
    val title: String,
    val source: String,
    val editingStyleNote: String,
    val url: String
)

enum class WebMemeMood(
    val displayLabel: String,
    val openMojiHex: String,
    val overlayBadge: String,
    val defaultSfxTitle: String
) {
    FIRE_HYPE("Viral Fire Hype", "1F525", "INSANE PLAY!", "CLUTCH OP!"),
    SKULL_LAUGH("Dead Laughing Meme", "1F480", "BRO WHAT?!", "RIP / MISSION FAILED"),
    MIND_BLOWN("Mind Blown Reaction", "1F92F", "WAIT FOR IT...", "DRAMATIC SUB BOOM"),
    CLUTCH_CROWN("Clutch King Crown", "1F451", "PRO CLUTCH", "BOOYAH / VICTORY"),
    SHOCK_OMG("Shocked OMG Moment", "1F631", "NO WAY!!", "HORROR TENSION DROP"),
    ROAST_CLOWN("Savage Roast Clown", "1F921", "ROASTED!", "CYBER GLITCH CUT"),
    GG_TROPHY("Victory Trophy GG", "1F3C6", "GG EZ WIN!", "HEADSHOT PING"),
    EXPLOSION_BOOM("Boom Impact Drop", "1F4A5", "BOOM!!", "SPEED WHOOSH")
}

data class DownloadedWebAssetPack(
    val memeMood: WebMemeMood,
    val memeFilePath: String?,
    val memeSourceUrl: String,
    val memeDownloadedFromWeb: Boolean,
    val filterName: String,
    val filterColorPreset: ColorGradePreset,
    val filterRecipeFilePath: String?,
    val filterDescription: String
)

/**
 * Real live YouTube & Web Viral Editing Researcher + Royalty-Free Web Meme & Filter LUT Downloader.
 * - Searches public web/YouTube trend feeds (Google News YouTube RSS, Reddit public search JSON, DuckDuckGo)
 *   with zero hardcoded mock results.
 * - Downloads legal CC0 / OpenMoji high-resolution reaction sticker PNGs directly from public CDN into
 *   app-private storage (`filesDir/nexvoro_web_assets/`) and writes synced color-filter LUT JSON recipes.
 */
class NexvoroViralTrendResearcher {

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(9, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    private val rssItemRegex = Regex("<item>(.*?)</item>", RegexOption.DOT_MATCHES_ALL)
    private val rssTitleRegex = Regex("<title>(?:<!\\[CDATA\\[)?(.*?)(?:\\]\\]>)?</title>", RegexOption.DOT_MATCHES_ALL)
    private val rssLinkRegex = Regex("<link>(.*?)</link>", RegexOption.DOT_MATCHES_ALL)

    suspend fun researchYouTubeAndWebTrends(
        nicheName: String,
        videoTitle: String
    ): List<TrendingVideoReference> = withContext(Dispatchers.IO) {
        val cleanTopic = "$nicheName ${videoTitle.take(40)}".trim()
        val results = mutableListOf<TrendingVideoReference>()

        // 1. Live Google News RSS targeting public YouTube & viral editing trends in this niche
        runCatching {
            val query = URLEncoder.encode("$cleanTopic YouTube viral video editing memes OR montage", "UTF-8")
            val req = Request.Builder()
                .url("https://news.google.com/rss/search?q=$query&hl=en-IN&gl=IN&ceid=IN:en")
                .header("User-Agent", "NexvoroAI/2.1 (Android)")
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val xml = resp.body?.string().orEmpty()
                    rssItemRegex.findAll(xml).take(4).forEach { match ->
                        val block = match.groupValues[1]
                        val title = rssTitleRegex.find(block)?.groupValues?.get(1)
                            ?.replace("&amp;", "&")
                            ?.replace("&quot;", "\"")
                            ?.replace("&#39;", "'")
                            ?.trim().orEmpty()
                        val link = rssLinkRegex.find(block)?.groupValues?.get(1)?.trim().orEmpty()
                        if (title.isNotBlank() && link.isNotBlank()) {
                            results.add(
                                TrendingVideoReference(
                                    title = title.take(90),
                                    source = "YouTube & Web Trends",
                                    editingStyleNote = "Active trending topic & creator format in $nicheName",
                                    url = link
                                )
                            )
                        }
                    }
                }
            }
        }.onFailure { Log.w(TREND_TAG, "Trend RSS search skipped: ${it.message}") }

        // 2. Live public Reddit creator & editing trend search (real community high-upvote posts)
        runCatching {
            val q = URLEncoder.encode("$nicheName youtube editing style OR viral memes", "UTF-8")
            val req = Request.Builder()
                .url("https://www.reddit.com/search.json?q=$q&sort=top&t=year&limit=4")
                .header("User-Agent", "android:com.aistudio.nexvorolauncher:v2.1")
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val root = JSONObject(resp.body?.string().orEmpty())
                    val children = root.optJSONObject("data")?.optJSONArray("children")
                    if (children != null) {
                        for (i in 0 until minOf(children.length(), 3)) {
                            val post = children.optJSONObject(i)?.optJSONObject("data") ?: continue
                            val title = post.optString("title", "").trim()
                            val subreddit = post.optString("subreddit_name_prefixed", "r/YouTube")
                            val score = post.optInt("score", 0)
                            val permalink = post.optString("permalink", "")
                            if (title.isNotBlank() && permalink.isNotBlank()) {
                                results.add(
                                    TrendingVideoReference(
                                        title = title.take(90),
                                        source = "$subreddit ($score upvotes)",
                                        editingStyleNote = "High-engagement viewer discussion on pacing, hooks & memes",
                                        url = "https://www.reddit.com$permalink"
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }.onFailure { Log.w(TREND_TAG, "Reddit trend search skipped: ${it.message}") }

        // 3. Live DuckDuckGo Instant Answer for niche viral editing conventions
        runCatching {
            val q = URLEncoder.encode("$nicheName YouTube montage editing style", "UTF-8")
            val req = Request.Builder()
                .url("https://api.duckduckgo.com/?q=$q&format=json&no_html=1&skip_disambig=1")
                .header("User-Agent", "NexvoroAI/2.1 (Android)")
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string().orEmpty()
                    if (body.isNotBlank()) {
                        val json = JSONObject(body)
                        val abstractText = json.optString("AbstractText", "").trim()
                        val url = json.optString("AbstractURL", "").trim()
                        val heading = json.optString("Heading", "$nicheName Trends").trim()
                        if (abstractText.isNotBlank() && url.isNotBlank()) {
                            results.add(
                                TrendingVideoReference(
                                    title = heading.take(80),
                                    source = "Web Knowledge Graph",
                                    editingStyleNote = abstractText.take(160),
                                    url = url
                                )
                            )
                        }
                    }
                }
            }
        }.onFailure { Log.w(TREND_TAG, "DuckDuckGo trend search skipped: ${it.message}") }

        results.distinctBy { it.url }.take(6)
    }

    /**
     * Downloads a real, royalty-free (CC-BY-SA 4.0 OpenMoji CDN) high-res reaction meme sticker PNG
     * matching the detected video mood and generates a synced color-filter LUT JSON profile on disk.
     */
    suspend fun downloadWebMemeAndFilterPack(
        context: Context,
        memeMood: WebMemeMood,
        filterName: String,
        colorPreset: ColorGradePreset,
        filterDescription: String
    ): DownloadedWebAssetPack = withContext(Dispatchers.IO) {
        val memeDir = File(context.filesDir, "nexvoro_web_assets/memes").apply { mkdirs() }
        val filterDir = File(context.filesDir, "nexvoro_web_assets/filters").apply { mkdirs() }

        val memeUrl = "https://cdn.jsdelivr.net/npm/openmoji@15.0.0/color/618x618/${memeMood.openMojiHex}.png"
        val memeFile = File(memeDir, "web_meme_${memeMood.name.lowercase()}.png")
        var downloaded = memeFile.exists() && memeFile.length() > 1024L

        if (!downloaded) {
            runCatching {
                val req = Request.Builder()
                    .url(memeUrl)
                    .header("User-Agent", "NexvoroAI/2.1 (Android)")
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val bytes = resp.body?.bytes()
                        if (bytes != null && bytes.size > 1024) {
                            memeFile.writeBytes(bytes)
                            downloaded = true
                        }
                    }
                }
            }.onFailure { Log.w(TREND_TAG, "Web meme sticker download failed: ${it.message}") }
        }

        // Persist the AI-researched Color Filter / LUT recipe JSON alongside the preset
        val safeFilterSlug = filterName.lowercase().replace(Regex("[^a-z0-9]+"), "_").take(32).ifBlank { "viral_lut" }
        val filterFile = File(filterDir, "filter_${safeFilterSlug}.json")
        runCatching {
            val lutJson = JSONObject().apply {
                put("filterName", filterName)
                put("baseColorPreset", colorPreset.name)
                put("description", filterDescription)
                put("syncedAtMs", System.currentTimeMillis())
                put("source", "NEXVORO Viral Trend Engine")
            }
            filterFile.writeText(lutJson.toString(2))
        }

        DownloadedWebAssetPack(
            memeMood = memeMood,
            memeFilePath = if (downloaded && memeFile.exists()) memeFile.absolutePath else null,
            memeSourceUrl = memeUrl,
            memeDownloadedFromWeb = downloaded,
            filterName = filterName,
            filterColorPreset = colorPreset,
            filterRecipeFilePath = if (filterFile.exists()) filterFile.absolutePath else null,
            filterDescription = filterDescription
        )
    }
}
