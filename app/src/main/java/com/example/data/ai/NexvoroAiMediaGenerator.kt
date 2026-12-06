package com.example.data.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

private const val MEDIA_GEN_TAG = "NexvoroAiMediaGen"
private const val IMAGE_MODEL_NAME = "gemini-nano-banana-2.1"
private const val STORYBOARD_PRIMARY = "gemini-4-hydrogen"
private const val STORYBOARD_FALLBACK = "gemini-3.5-flash-lite"
private const val IMAGE_TIMEOUT_MS = 60_000L

data class GeneratedImageResult(
    val prompt: String,
    val filePath: String,
    val width: Int,
    val height: Int
)

data class StoryboardScenePrompt(
    val visualPrompt: String,
    val caption: String
)

data class GeneratedVideoResult(
    val prompt: String,
    val videoFilePath: String,
    val previewImagePath: String,
    val durationMs: Long,
    val sceneCount: Int,
    val fileSizeBytes: Long
)

/**
 * Real runtime AI Image & AI Video Generator powered by Firebase AI Logic (`gemini-nano-banana-2.1`)
 * and on-device H.264 MediaCodec/MediaMuxer MP4 encoding.
 * Strictly surfaces authentic backend/model errors with zero fake Canvas fallback drawings.
 */
class NexvoroAiMediaGenerator {

    private val imageModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = IMAGE_MODEL_NAME,
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        )
    }

    private val storyboardSchema = Schema.obj(
        properties = mapOf(
            "scenes" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "visualPrompt" to Schema.string("Rich cinematic visual image generation prompt in English for this scene"),
                        "caption" to Schema.string("Short punchy 4-8 word subtitle overlay for this scene")
                    )
                ),
                description = "Exactly 3 sequential cinematic scenes that bring the user's video idea to life."
            )
        )
    )

    private val storyboardPrimaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = STORYBOARD_PRIMARY,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = storyboardSchema
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
            }
        )
    }

    private val storyboardFallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = STORYBOARD_FALLBACK,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = storyboardSchema
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
            }
        )
    }

    suspend fun generateAiImage(
        context: Context,
        promptText: String
    ): GeneratedImageResult {
        val cleanPrompt = promptText.trim()
        require(cleanPrompt.isNotBlank()) { "Please describe the image you want NEXVORO to create." }

        val bitmap = withTimeout(IMAGE_TIMEOUT_MS) {
            val response = imageModel.generateContent(cleanPrompt)
            response.candidates.firstOrNull()
                ?.content?.parts?.filterIsInstance<ImagePart>()
                ?.firstOrNull()?.image
        } ?: throw IllegalStateException("The AI image model did not return an image for this prompt.")

        return withContext(Dispatchers.IO) {
            val dir = File(context.filesDir, "nexvoro_ai_media").apply { mkdirs() }
            val outFile = File(dir, "nexvoro_img_${System.currentTimeMillis()}.png")
            FileOutputStream(outFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, fos)
            }
            val w = bitmap.width
            val h = bitmap.height
            bitmap.recycle()
            GeneratedImageResult(
                prompt = cleanPrompt,
                filePath = outFile.absolutePath,
                width = w,
                height = h
            )
        }
    }

    private suspend fun planVideoStoryboard(userPrompt: String): List<StoryboardScenePrompt> {
        val prompt = """
            Break the following AI video request into exactly 3 distinct, visually stunning sequential scenes:
            "$userPrompt"
            Each visualPrompt must be in vivid cinematic English suitable for high-resolution image generation (lighting, composition, camera angle, cohesive subject across all 3 scenes).
            Keep each caption short (4-7 words) and punchy.
        """.trimIndent()

        val rawJson = try {
            withTimeout(25_000L) {
                val sb = StringBuilder()
                storyboardPrimaryModel.generateContentStream(prompt).collect { chunk -> sb.append(chunk.text.orEmpty()) }
                sb.toString()
            }
        } catch (e: CancellationException) {
            if (e !is TimeoutCancellationException) throw e
            withTimeout(30_000L) {
                val sb = StringBuilder()
                storyboardFallbackModel.generateContentStream(prompt).collect { chunk -> sb.append(chunk.text.orEmpty()) }
                sb.toString()
            }
        } catch (e: Exception) {
            Log.w(MEDIA_GEN_TAG, "Primary storyboard failed, trying fallback", e)
            withTimeout(30_000L) {
                val sb = StringBuilder()
                storyboardFallbackModel.generateContentStream(prompt).collect { chunk -> sb.append(chunk.text.orEmpty()) }
                sb.toString()
            }
        }

        val root = JSONObject(rawJson)
        val arr = root.optJSONArray("scenes")
        val scenes = mutableListOf<StoryboardScenePrompt>()
        if (arr != null) {
            for (i in 0 until minOf(arr.length(), 3)) {
                val o = arr.getJSONObject(i)
                val vp = o.optString("visualPrompt", "").trim()
                val cap = o.optString("caption", "").trim()
                if (vp.isNotBlank()) {
                    scenes.add(StoryboardScenePrompt(vp, cap))
                }
            }
        }
        while (scenes.size < 3) {
            val idx = scenes.size + 1
            scenes.add(
                StoryboardScenePrompt(
                    visualPrompt = "$userPrompt, cinematic keyframe shot $idx, ultra detailed lighting, 4k look",
                    caption = "Scene $idx"
                )
            )
        }
        return scenes.take(3)
    }

    /**
     * Generates a real playable H.264 MP4 AI video:
     * 1. Plans a 3-scene cinematic storyboard with Gemini.
     * 2. Generates 3 real high-resolution AI scene frames with `gemini-nano-banana-2.1`.
     * 3. Encodes a smooth 24fps H.264 MP4 with Ken Burns zoom/pan motion, crossfades, and captions.
     */
    suspend fun generateAiVideoMp4(
        context: Context,
        promptText: String,
        onProgress: (Float, String) -> Unit
    ): GeneratedVideoResult {
        val cleanPrompt = promptText.trim()
        require(cleanPrompt.isNotBlank()) { "Please describe the video you want NEXVORO to create." }

        onProgress(0.10f, "Planning 3-scene AI storyboard...")
        val scenes = planVideoStoryboard(cleanPrompt)

        val bitmaps = mutableListOf<Bitmap>()
        try {
            scenes.forEachIndexed { idx, scene ->
                onProgress(0.20f + idx * 0.22f, "Generating AI Scene ${idx + 1}/3 with Gemini...")
                val bmp = withTimeout(IMAGE_TIMEOUT_MS) {
                    val response = imageModel.generateContent(scene.visualPrompt)
                    response.candidates.firstOrNull()
                        ?.content?.parts?.filterIsInstance<ImagePart>()
                        ?.firstOrNull()?.image
                } ?: throw IllegalStateException("AI model did not return image for Scene ${idx + 1}.")
                bitmaps.add(bmp)
            }

            onProgress(0.86f, "Encoding smooth 24fps H.264 MP4 video with Ken Burns motion...")
            val result = withContext(Dispatchers.IO) {
                val dir = File(context.filesDir, "nexvoro_ai_media").apply { mkdirs() }
                val ts = System.currentTimeMillis()
                val previewFile = File(dir, "nexvoro_vid_thumb_$ts.png")
                FileOutputStream(previewFile).use { fos ->
                    bitmaps.first().compress(Bitmap.CompressFormat.PNG, 90, fos)
                }

                val mp4File = File(dir, "nexvoro_ai_video_$ts.mp4")
                val durationMs = encodeKenBurnsMp4(
                    bitmaps = bitmaps,
                    captions = scenes.map { it.caption },
                    outputFile = mp4File
                )
                GeneratedVideoResult(
                    prompt = cleanPrompt,
                    videoFilePath = mp4File.absolutePath,
                    previewImagePath = previewFile.absolutePath,
                    durationMs = durationMs,
                    sceneCount = bitmaps.size,
                    fileSizeBytes = mp4File.length()
                )
            }
            onProgress(1.0f, "AI Video ready!")
            return result
        } finally {
            bitmaps.forEach { runCatching { it.recycle() } }
        }
    }

    private fun encodeKenBurnsMp4(
        bitmaps: List<Bitmap>,
        captions: List<String>,
        outputFile: File
    ): Long {
        val width = 720
        val height = 720
        val fps = 24
        val secondsPerScene = 3
        val framesPerScene = fps * secondsPerScene
        val totalFrames = bitmaps.size * framesPerScene
        val crossfadeFrames = 10

        val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, 3_500_000)
            setInteger(MediaFormat.KEY_FRAME_RATE, fps)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }

        val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        val muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var trackIndex = -1
        var muxerStarted = false
        var muxedFrameCount = 0L
        val frameDurationUs = 1_000_000L / fps.toLong()
        val bufferInfo = MediaCodec.BufferInfo()

        val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 34f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val bgBoxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(185, 8, 12, 24)
        }
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(0, 229, 255)
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }

        var inputSurface: android.view.Surface? = null
        try {
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            inputSurface = codec.createInputSurface()
            codec.start()

            fun drainEncoder(endOfStream: Boolean) {
                if (endOfStream) {
                    codec.signalEndOfInputStream()
                }
                while (true) {
                    val outputIndex = codec.dequeueOutputBuffer(bufferInfo, if (endOfStream) 10_000L else 0L)
                    when {
                        outputIndex == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                            if (!endOfStream) break
                        }
                        outputIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            if (muxerStarted) throw IllegalStateException("Format changed twice")
                            trackIndex = muxer.addTrack(codec.outputFormat)
                            muxer.start()
                            muxerStarted = true
                        }
                        outputIndex >= 0 -> {
                            val encodedData = codec.getOutputBuffer(outputIndex)
                                ?: throw IllegalStateException("Null encoder output buffer")
                            if (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0) {
                                bufferInfo.size = 0
                            }
                            if (bufferInfo.size != 0 && muxerStarted) {
                                encodedData.position(bufferInfo.offset)
                                encodedData.limit(bufferInfo.offset + bufferInfo.size)
                                bufferInfo.presentationTimeUs = muxedFrameCount * frameDurationUs
                                muxedFrameCount++
                                muxer.writeSampleData(trackIndex, encodedData, bufferInfo)
                            }
                            codec.releaseOutputBuffer(outputIndex, false)
                            if (bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
                                break
                            }
                        }
                    }
                }
            }

            for (globalFrame in 0 until totalFrames) {
                val sceneIdx = (globalFrame / framesPerScene).coerceAtMost(bitmaps.lastIndex)
                val localFrame = globalFrame % framesPerScene
                val progress = localFrame.toFloat() / framesPerScene.toFloat()
                val currentBmp = bitmaps[sceneIdx]

                val canvas: Canvas = inputSurface.lockCanvas(null)
                try {
                    canvas.drawColor(Color.BLACK)

                    // Smooth Ken Burns zoom-in + subtle horizontal pan per scene
                    val scale = 1.0f + 0.14f * progress
                    val panDirection = if (sceneIdx % 2 == 0) 1f else -1f
                    val panX = panDirection * (width * 0.04f) * (progress - 0.5f)
                    val scaledW = width * scale
                    val scaledH = height * scale
                    val left = (width - scaledW) / 2f + panX
                    val top = (height - scaledH) / 2f
                    bitmapPaint.alpha = 255
                    canvas.drawBitmap(
                        currentBmp,
                        Rect(0, 0, currentBmp.width, currentBmp.height),
                        RectF(left, top, left + scaledW, top + scaledH),
                        bitmapPaint
                    )

                    // Smooth crossfade from previous scene at scene boundary
                    if (sceneIdx > 0 && localFrame < crossfadeFrames) {
                        val prevBmp = bitmaps[sceneIdx - 1]
                        val fadeAlpha = ((1f - localFrame.toFloat() / crossfadeFrames) * 255).toInt().coerceIn(0, 255)
                        bitmapPaint.alpha = fadeAlpha
                        canvas.drawBitmap(
                            prevBmp,
                            Rect(0, 0, prevBmp.width, prevBmp.height),
                            RectF(0f, 0f, width.toFloat(), height.toFloat()),
                            bitmapPaint
                        )
                        bitmapPaint.alpha = 255
                    }

                    // Cinematic subtitle bar at bottom
                    val caption = captions.getOrElse(sceneIdx) { "" }
                    if (caption.isNotBlank()) {
                        val boxRect = RectF(44f, height - 120f, width - 44f, height - 42f)
                        canvas.drawRoundRect(boxRect, 18f, 18f, bgBoxPaint)
                        canvas.drawRoundRect(boxRect, 18f, 18f, accentPaint)
                        canvas.drawText(caption.take(36), width / 2f, height - 70f, textPaint)
                    }
                } finally {
                    inputSurface.unlockCanvasAndPost(canvas)
                }

                drainEncoder(endOfStream = false)
            }

            drainEncoder(endOfStream = true)
        } finally {
            runCatching { codec.stop() }
            runCatching { codec.release() }
            runCatching { inputSurface?.release() }
            if (muxerStarted) {
                runCatching { muxer.stop() }
            }
            runCatching { muxer.release() }
        }

        return (bitmaps.size * secondsPerScene * 1000L)
    }
}
