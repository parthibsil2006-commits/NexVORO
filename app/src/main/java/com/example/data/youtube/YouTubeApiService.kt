package com.example.data.youtube

import android.net.Uri
import com.example.BuildConfig
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class YouTubeChannelsResponse(
    val items: List<YouTubeChannelItem> = emptyList()
)

@JsonClass(generateAdapter = true)
data class YouTubeChannelItem(
    val id: String = "",
    val snippet: YouTubeChannelSnippet? = null,
    val statistics: YouTubeChannelStatistics? = null
)

@JsonClass(generateAdapter = true)
data class YouTubeChannelSnippet(
    val title: String = "",
    val customUrl: String = "",
    val thumbnails: YouTubeThumbnails? = null
)

@JsonClass(generateAdapter = true)
data class YouTubeThumbnails(
    val medium: YouTubeThumbnailDetail? = null,
    val default: YouTubeThumbnailDetail? = null
)

@JsonClass(generateAdapter = true)
data class YouTubeThumbnailDetail(
    val url: String = ""
)

@JsonClass(generateAdapter = true)
data class YouTubeChannelStatistics(
    val viewCount: String = "0",
    val subscriberCount: String = "0",
    val videoCount: String = "0",
    val hiddenSubscriberCount: Boolean = false
)

@JsonClass(generateAdapter = true)
data class YouTubeCommentThreadsResponse(
    val items: List<YouTubeCommentThreadItem> = emptyList()
)

@JsonClass(generateAdapter = true)
data class YouTubeCommentThreadItem(
    val id: String = "",
    val snippet: YouTubeCommentThreadSnippet? = null
)

@JsonClass(generateAdapter = true)
data class YouTubeCommentThreadSnippet(
    val topLevelComment: YouTubeTopLevelComment? = null
)

@JsonClass(generateAdapter = true)
data class YouTubeTopLevelComment(
    val id: String = "",
    val snippet: YouTubeCommentSnippet? = null
)

@JsonClass(generateAdapter = true)
data class YouTubeCommentSnippet(
    val authorDisplayName: String = "",
    val textDisplay: String = "",
    val publishedAt: String = ""
)

@JsonClass(generateAdapter = true)
data class YouTubeAnalyticsReportResponse(
    val rows: List<List<Any>> = emptyList()
)

@JsonClass(generateAdapter = true)
data class YouTubeLiveBroadcastsResponse(
    val items: List<YouTubeLiveBroadcastItem> = emptyList()
)

@JsonClass(generateAdapter = true)
data class YouTubeLiveBroadcastItem(
    val id: String = "",
    val snippet: YouTubeLiveBroadcastSnippet? = null
)

@JsonClass(generateAdapter = true)
data class YouTubeLiveBroadcastSnippet(
    val title: String = "",
    val liveChatId: String = ""
)

@JsonClass(generateAdapter = true)
data class YouTubeLiveChatMessagesResponse(
    val items: List<YouTubeLiveChatMessageItem> = emptyList()
)

@JsonClass(generateAdapter = true)
data class YouTubeLiveChatMessageItem(
    val id: String = "",
    val snippet: YouTubeLiveChatMessageSnippet? = null,
    val authorDetails: YouTubeLiveChatAuthorDetails? = null
)

@JsonClass(generateAdapter = true)
data class YouTubeLiveChatMessageSnippet(
    val displayMessage: String = "",
    val publishedAt: String = ""
)

@JsonClass(generateAdapter = true)
data class YouTubeLiveChatAuthorDetails(
    val displayName: String = ""
)

@JsonClass(generateAdapter = true)
data class PostLiveChatMessageBody(
    val snippet: PostLiveChatSnippet
)

@JsonClass(generateAdapter = true)
data class PostLiveChatSnippet(
    val liveChatId: String,
    val type: String = "textMessageEvent",
    val textMessageDetails: PostLiveChatTextDetails
)

@JsonClass(generateAdapter = true)
data class PostLiveChatTextDetails(
    val messageText: String
)

interface YouTubeDataApi {
    @GET("youtube/v3/channels")
    suspend fun getMyChannel(
        @Header("Authorization") bearerToken: String,
        @Query("part") part: String = "snippet,statistics",
        @Query("mine") mine: Boolean = true
    ): YouTubeChannelsResponse

    @GET("youtube/v3/commentThreads")
    suspend fun getChannelComments(
        @Header("Authorization") bearerToken: String,
        @Query("part") part: String = "snippet",
        @Query("allThreadsRelatedToChannelId") channelId: String,
        @Query("maxResults") maxResults: Int = 15
    ): YouTubeCommentThreadsResponse

    @GET("youtube/v3/liveBroadcasts")
    suspend fun getActiveLiveBroadcasts(
        @Header("Authorization") bearerToken: String,
        @Query("part") part: String = "snippet",
        @Query("broadcastStatus") status: String = "active"
    ): YouTubeLiveBroadcastsResponse

    @GET("youtube/v3/liveChat/messages")
    suspend fun getLiveChatMessages(
        @Header("Authorization") bearerToken: String,
        @Query("liveChatId") liveChatId: String,
        @Query("part") part: String = "snippet,authorDetails",
        @Query("maxResults") maxResults: Int = 25
    ): YouTubeLiveChatMessagesResponse

    @retrofit2.http.POST("youtube/v3/liveChat/messages")
    suspend fun postLiveChatMessage(
        @Header("Authorization") bearerToken: String,
        @Query("part") part: String = "snippet",
        @retrofit2.http.Body body: PostLiveChatMessageBody
    ): YouTubeLiveChatMessageItem
}

interface YouTubeAnalyticsApi {
    @GET("v2/reports")
    suspend fun getChannelMetrics(
        @Header("Authorization") bearerToken: String,
        @Query("ids") ids: String = "channel==MINE",
        @Query("startDate") startDate: String,
        @Query("endDate") endDate: String,
        @Query("metrics") metrics: String = "views,estimatedMinutesWatched,averageViewDuration,subscribersGained,subscribersLost"
    ): YouTubeAnalyticsReportResponse
}

data class ConnectedYouTubeChannel(
    val channelId: String,
    val title: String,
    val customUrl: String,
    val avatarUrl: String,
    val subscriberCount: String,
    val totalViews: String,
    val videoCount: String
)

data class AuthorizedYouTubeComment(
    val threadId: String,
    val author: String,
    val text: String,
    val publishedAt: String
)

data class LiveChatEntry(
    val id: String,
    val author: String,
    val message: String,
    val publishedAt: String
)

data class AuthorizedAnalyticsSnapshot(
    val views: Long,
    val watchTimeMinutes: Long,
    val averageViewDurationSec: Long,
    val subscribersGained: Long,
    val subscribersLost: Long,
    val dateRangeLabel: String
)

class YouTubeRepository {

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val okHttp: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .addInterceptor(HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BASIC else HttpLoggingInterceptor.Level.NONE
        })
        .build()

    private val dataApi: YouTubeDataApi = Retrofit.Builder()
        .baseUrl("https://www.googleapis.com/")
        .client(okHttp)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(YouTubeDataApi::class.java)

    private val analyticsApi: YouTubeAnalyticsApi = Retrofit.Builder()
        .baseUrl("https://youtubeanalytics.googleapis.com/")
        .client(okHttp)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(YouTubeAnalyticsApi::class.java)

    fun isOAuthClientConfigured(): Boolean =
        BuildConfig.YOUTUBE_OAUTH_CLIENT_ID.isNotBlank() &&
            !BuildConfig.YOUTUBE_OAUTH_CLIENT_ID.contains("CONFIGURE", ignoreCase = true)

    fun buildOfficialOAuthConsentUri(): Uri? {
        if (!isOAuthClientConfigured()) return null
        val scopes = listOf(
            "https://www.googleapis.com/auth/youtube.readonly",
            "https://www.googleapis.com/auth/youtube.upload",
            "https://www.googleapis.com/auth/youtube.force-ssl",
            "https://www.googleapis.com/auth/yt-analytics.readonly"
        ).joinToString(" ")
        return Uri.Builder()
            .scheme("https")
            .authority("accounts.google.com")
            .path("o/oauth2/v2/auth")
            .appendQueryParameter("client_id", BuildConfig.YOUTUBE_OAUTH_CLIENT_ID)
            .appendQueryParameter("response_type", "code")
            .appendQueryParameter("scope", scopes)
            .appendQueryParameter("access_type", "offline")
            .appendQueryParameter("prompt", "consent")
            .build()
    }

    suspend fun fetchVerifiedGoogleUserInfo(accessToken: String): Result<VerifiedGoogleAccount> =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val req = okhttp3.Request.Builder()
                    .url("https://www.googleapis.com/oauth2/v3/userinfo")
                    .header("Authorization", "Bearer $accessToken")
                    .get()
                    .build()
                okHttp.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful || raw.isBlank()) {
                        error("Could not verify Google account profile (${resp.code}).")
                    }
                    val json = org.json.JSONObject(raw)
                    val email = json.optString("email", "").trim()
                    val verified = json.optBoolean("email_verified", false)
                    val name = json.optString("name", email.substringBefore('@'))
                    val picture = json.optString("picture", "")
                    VerifiedGoogleAccount(
                        email = email,
                        displayName = name,
                        photoUrl = picture,
                        emailVerified = verified,
                        isFounderAdmin = verified && email.equals(FOUNDER_ADMIN_EMAIL, ignoreCase = true)
                    )
                }
            }
        }

    suspend fun fetchAuthorizedChannel(accessToken: String): Result<ConnectedYouTubeChannel> = runCatching {
        val resp = dataApi.getMyChannel("Bearer $accessToken")
        val item = resp.items.firstOrNull()
            ?: error("No YouTube channel found on this authorized Google account.")
        val snippet = item.snippet
        val stats = item.statistics
        val handle = snippet?.customUrl?.takeIf { it.isNotBlank() } ?: item.id
        ConnectedYouTubeChannel(
            channelId = item.id,
            title = snippet?.title ?: "YouTube Channel",
            customUrl = "https://youtube.com/$handle",
            avatarUrl = snippet?.thumbnails?.medium?.url ?: snippet?.thumbnails?.default?.url.orEmpty(),
            subscriberCount = if (stats?.hiddenSubscriberCount == true) "Hidden" else stats?.subscriberCount ?: "0",
            totalViews = stats?.viewCount ?: "0",
            videoCount = stats?.videoCount ?: "0"
        )
    }

    suspend fun fetchAuthorizedComments(
        accessToken: String,
        channelId: String
    ): Result<List<AuthorizedYouTubeComment>> = runCatching {
        val resp = dataApi.getChannelComments("Bearer $accessToken", channelId = channelId)
        resp.items.mapNotNull { thread ->
            val snip = thread.snippet?.topLevelComment?.snippet ?: return@mapNotNull null
            AuthorizedYouTubeComment(
                threadId = thread.id,
                author = snip.authorDisplayName,
                text = snip.textDisplay,
                publishedAt = snip.publishedAt
            )
        }
    }

    suspend fun fetchActiveLiveBroadcast(accessToken: String): Result<Pair<String, String>> = runCatching {
        val resp = dataApi.getActiveLiveBroadcasts("Bearer $accessToken")
        val first = resp.items.firstOrNull()
            ?: error("No active YouTube Live stream found on this channel right now.")
        val chatId = first.snippet?.liveChatId.orEmpty()
        if (chatId.isBlank()) error("Active broadcast does not expose a liveChatId.")
        chatId to (first.snippet?.title ?: "Active YouTube Live")
    }

    suspend fun fetchLiveChatMessages(accessToken: String, liveChatId: String): Result<List<LiveChatEntry>> = runCatching {
        val resp = dataApi.getLiveChatMessages("Bearer $accessToken", liveChatId)
        resp.items.mapNotNull { item ->
            val msg = item.snippet?.displayMessage?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            LiveChatEntry(
                id = item.id,
                author = item.authorDetails?.displayName ?: "Viewer",
                message = msg,
                publishedAt = item.snippet.publishedAt
            )
        }
    }

    suspend fun postLiveChatReply(
        accessToken: String,
        liveChatId: String,
        replyText: String
    ): Result<Unit> = runCatching {
        dataApi.postLiveChatMessage(
            bearerToken = "Bearer $accessToken",
            body = PostLiveChatMessageBody(
                snippet = PostLiveChatSnippet(
                    liveChatId = liveChatId,
                    textMessageDetails = PostLiveChatTextDetails(messageText = replyText.take(200))
                )
            )
        )
    }

    suspend fun fetchAuthorizedAnalytics(
        accessToken: String,
        startDate: String,
        endDate: String
    ): Result<AuthorizedAnalyticsSnapshot> = runCatching {
        val resp = analyticsApi.getChannelMetrics(
            bearerToken = "Bearer $accessToken",
            startDate = startDate,
            endDate = endDate
        )
        val row = resp.rows.firstOrNull()
            ?: error("No authorized analytics rows returned for $startDate to $endDate.")
        fun numAt(i: Int): Long = (row.getOrNull(i) as? Number)?.toLong() ?: 0L
        AuthorizedAnalyticsSnapshot(
            views = numAt(0),
            watchTimeMinutes = numAt(1),
            averageViewDurationSec = numAt(2),
            subscribersGained = numAt(3),
            subscribersLost = numAt(4),
            dateRangeLabel = "$startDate → $endDate"
        )
    }

    /**
     * Real YouTube Data API v3 Resumable Video Upload with optional native YouTube Scheduling (`publishAt`).
     * When `scheduledPublishEpochMs` is provided, YouTube stores the video privately and publishes it
     * automatically at that exact UTC time — even when the Android phone is turned off.
     */
    suspend fun uploadVideoResumable(
        accessToken: String,
        videoFile: java.io.File,
        title: String,
        description: String,
        privacyStatus: String = "public",
        scheduledPublishEpochMs: Long? = null,
        onProgress: (Int, String) -> Unit
    ): Result<String> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        runCatching {
            if (!videoFile.exists() || videoFile.length() <= 0L) {
                error("Exported MP4 file not found on device.")
            }
            onProgress(10, "Initializing YouTube resumable upload session...")

            val statusObj = org.json.JSONObject().apply {
                if (scheduledPublishEpochMs != null && scheduledPublishEpochMs > System.currentTimeMillis() + 60_000L) {
                    put("privacyStatus", "private")
                    put("publishAt", formatRfc3339Utc(scheduledPublishEpochMs))
                } else {
                    put("privacyStatus", privacyStatus)
                }
            }
            val metadataJson = org.json.JSONObject().apply {
                put(
                    "snippet",
                    org.json.JSONObject().apply {
                        put("title", title.take(98).ifBlank { "NEXVORO AI Video" })
                        put("description", description.take(4500))
                        put("categoryId", "20") // Gaming / Creator default
                    }
                )
                put("status", statusObj)
            }.toString()

            val initBody = metadataJson.toRequestBody("application/json; charset=UTF-8".toMediaType())
            val initReq = okhttp3.Request.Builder()
                .url("https://www.googleapis.com/upload/youtube/v3/videos?uploadType=resumable&part=snippet,status")
                .header("Authorization", "Bearer $accessToken")
                .header("X-Upload-Content-Length", videoFile.length().toString())
                .header("X-Upload-Content-Type", "video/mp4")
                .post(initBody)
                .build()

            val uploadUrl = okHttp.newCall(initReq).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val err = resp.body?.string().orEmpty().take(240)
                    error("YouTube upload init rejected (${resp.code}): $err")
                }
                resp.header("Location") ?: error("YouTube did not return a resumable upload Location URL.")
            }

            onProgress(35, "Uploading MP4 bytes to YouTube servers...")

            val uploadClient = okHttp.newBuilder()
                .writeTimeout(10, TimeUnit.MINUTES)
                .readTimeout(10, TimeUnit.MINUTES)
                .build()

            val fileBody = videoFile.asRequestBody("video/mp4".toMediaType())
            val putReq = okhttp3.Request.Builder()
                .url(uploadUrl)
                .header("Authorization", "Bearer $accessToken")
                .header("Content-Type", "video/mp4")
                .put(fileBody)
                .build()

            val uploadedVideoId = uploadClient.newCall(putReq).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    error("YouTube video upload failed (${resp.code}): ${raw.take(240)}")
                }
                org.json.JSONObject(raw).optString("id", "").ifBlank {
                    error("Upload succeeded but YouTube video ID was missing.")
                }
            }

            onProgress(100, if (scheduledPublishEpochMs != null) "Scheduled on YouTube!" else "Published to YouTube!")
            uploadedVideoId
        }
    }

    private fun formatRfc3339Utc(epochMs: Long): String {
        val sdf = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.US)
        sdf.timeZone = java.util.TimeZone.getTimeZone("UTC")
        return sdf.format(java.util.Date(epochMs))
    }
}
