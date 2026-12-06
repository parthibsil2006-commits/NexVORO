package com.example.data.media

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.audio.SpeedProvider
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.Contrast
import androidx.media3.effect.HslAdjustment
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.OverlaySettings
import androidx.media3.effect.Presentation
import androidx.media3.effect.RgbAdjustment
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.effect.TextureOverlay
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.example.data.local.AspectRatioMode
import com.example.data.local.ColorGradePreset
import com.example.data.local.TimelineClipEntity
import com.example.data.local.VideoProjectEntity
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

data class ExportOutcome(
    val outputPath: String,
    val fileSizeBytes: Long,
    val durationMs: Long,
    val formatLabel: String,
    val savedToGallery: Boolean
)

@OptIn(UnstableApi::class)
class VolumeGainAudioProcessor(private val gain: Float) : BaseAudioProcessor() {
    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return
        val out = replaceOutputBuffer(remaining)
        while (inputBuffer.remaining() >= 2) {
            val sample = inputBuffer.short.toInt()
            val scaled = (sample * gain).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            out.putShort(scaled.toShort())
        }
        out.flip()
    }
}

@OptIn(UnstableApi::class)
class Media3VideoExporter(private val context: Context) {

    private var activeTransformer: Transformer? = null
    private var progressJob: Job? = null

    fun cancelExport() {
        progressJob?.cancel()
        activeTransformer?.cancel()
        activeTransformer = null
    }

    suspend fun exportProjectToMp4(
        project: VideoProjectEntity,
        clips: List<TimelineClipEntity>,
        overrideAspectRatio: AspectRatioMode? = null,
        qualityHeight: Int = 720,
        customOverlayText: String? = null,
        onProgress: (Int, String) -> Unit
    ): Result<ExportOutcome> {
        val activeClips = clips.filter { !it.isBoringExcluded && it.trimEndMs > it.trimStartMs }
        if (activeClips.isEmpty()) {
            return Result.failure(IllegalStateException("No active clips to export. Import a gameplay clip first."))
        }

        val aspectMode = overrideAspectRatio ?: runCatching {
            AspectRatioMode.valueOf(project.aspectRatioMode)
        }.getOrDefault(AspectRatioMode.LANDSCAPE_16_9)

        val exportsDir = File(context.filesDir, "exports").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val safeName = project.title.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(24).ifBlank { "Nexvoro" }
        val modeTag = if (aspectMode == AspectRatioMode.VERTICAL_9_16) "Shorts_9x16" else "${qualityHeight}p"
        val outputFile = File(exportsDir, "${safeName}_${modeTag}_$stamp.mp4")

        val colorPreset = runCatching { ColorGradePreset.valueOf(project.colorPreset) }
            .getOrDefault(ColorGradePreset.ORIGINAL)

        val overlayBannerText = (customOverlayText ?: project.overlayText).trim()
        val captionBannerText = project.captionText.trim()
        val memeBadgeText = project.appliedMemeLabel.trim()

        val deferred = CompletableDeferred<Result<ExportOutcome>>()

        withContext(Dispatchers.Main) {
            try {
                onProgress(2, "Building Media3 composition...")

                val editedVideoItems = activeClips.map { clip ->
                    val mediaItem = MediaItem.Builder()
                        .setUri(Uri.parse(clip.sourceUri))
                        .setClippingConfiguration(
                            MediaItem.ClippingConfiguration.Builder()
                                .setStartPositionMs(clip.trimStartMs.coerceAtLeast(0L))
                                .setEndPositionMs(clip.trimEndMs.coerceAtLeast(clip.trimStartMs + 250L))
                                .build()
                        )
                        .build()

                    val videoEffects = mutableListOf<Effect>()
                    val audioProcessors = mutableListOf<AudioProcessor>()

                    // 1. Aspect Ratio / Crop & Resize (16:9 YouTube, 9:16 Shorts, or 1:1)
                    videoEffects.add(
                        Presentation.createForAspectRatio(
                            aspectMode.ratio,
                            Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP
                        )
                    )

                    // 2. Zoom Effect
                    if (abs(project.zoomScale - 1.0f) > 0.02f) {
                        val z = project.zoomScale.coerceIn(1.0f, 2.0f)
                        videoEffects.add(
                            ScaleAndRotateTransformation.Builder()
                                .setScale(z, z)
                                .build()
                        )
                    }

                    // 3. Color Grading & Cinematic Adjustments
                    val totalContrast = (colorPreset.contrast + project.customContrast).coerceIn(-0.8f, 0.8f)
                    if (abs(totalContrast) > 0.02f) {
                        videoEffects.add(Contrast(totalContrast))
                    }
                    val totalSat = (colorPreset.saturation + project.customSaturation).coerceIn(-80f, 80f)
                    if (abs(totalSat) > 1.0f) {
                        videoEffects.add(HslAdjustment.Builder().adjustSaturation(totalSat).build())
                    }
                    if (colorPreset != ColorGradePreset.ORIGINAL) {
                        videoEffects.add(
                            RgbAdjustment.Builder()
                                .setRedScale(colorPreset.redScale)
                                .setGreenScale(colorPreset.greenScale)
                                .setBlueScale(colorPreset.blueScale)
                                .build()
                        )
                    }

                    // 4. Text Overlays, Captions, & Meme Badges burned into frames
                    val overlays = mutableListOf<TextureOverlay>()
                    if (overlayBannerText.isNotEmpty()) {
                        val bmp = renderCyberOverlayBitmap(overlayBannerText, isCaption = false)
                        val yAnchor = when (project.overlayPosition) {
                            "TOP" -> 0.78f
                            "CENTER" -> 0f
                            else -> -0.72f
                        }
                        overlays.add(
                            BitmapOverlay.createStaticBitmapOverlay(
                                bmp,
                                OverlaySettings.Builder()
                                    .setBackgroundFrameAnchor(0f, yAnchor)
                                    .setOverlayFrameAnchor(0f, 0f)
                                    .build()
                            )
                        )
                    }
                    if (captionBannerText.isNotEmpty()) {
                        val capBmp = renderCyberOverlayBitmap(captionBannerText, isCaption = true)
                        overlays.add(
                            BitmapOverlay.createStaticBitmapOverlay(
                                capBmp,
                                OverlaySettings.Builder()
                                    .setBackgroundFrameAnchor(0f, -0.82f)
                                    .setOverlayFrameAnchor(0f, 0f)
                                    .build()
                            )
                        )
                    }
                    if (memeBadgeText.isNotEmpty()) {
                        val memeBmp = renderMemeBadgeBitmap(memeBadgeText)
                        overlays.add(
                            BitmapOverlay.createStaticBitmapOverlay(
                                memeBmp,
                                OverlaySettings.Builder()
                                    .setBackgroundFrameAnchor(0.55f, 0.76f)
                                    .setOverlayFrameAnchor(0.5f, 0.5f)
                                    .build()
                            )
                        )
                    }
                    if (overlays.isNotEmpty()) {
                        videoEffects.add(OverlayEffect(overlays))
                    }

                    // 5. Speed Up / Slow-Motion Effect
                    val effectiveSpeed = (clip.speed * project.playbackSpeed).coerceIn(0.5f, 2.5f)
                    if (abs(effectiveSpeed - 1.0f) > 0.04f) {
                        val speedPair = Effects.createExperimentalSpeedChangingEffect(
                            object : SpeedProvider {
                                override fun getSpeed(timeUs: Long): Float = effectiveSpeed
                                override fun getNextSpeedChangeTimeUs(timeUs: Long): Long = C.TIME_UNSET
                            }
                        )
                        audioProcessors.add(speedPair.first)
                        videoEffects.add(speedPair.second)
                    }

                    // 6. Audio Volume Gain
                    if (abs(project.mainVolume - 1.0f) > 0.04f) {
                        audioProcessors.add(VolumeGainAudioProcessor(project.mainVolume.coerceIn(0f, 2f)))
                    }

                    EditedMediaItem.Builder(mediaItem)
                        .setEffects(Effects(audioProcessors, videoEffects))
                        .build()
                }

                val sequences = mutableListOf(EditedMediaItemSequence.Builder(editedVideoItems).build())

                // Optional Background Music or Synthesized SFX Track Mixing
                if (project.bgMusicUri.isNotBlank()) {
                    val totalClipDurationMs = activeClips.sumOf { (it.trimEndMs - it.trimStartMs).coerceAtLeast(250L) }
                    val bgMediaItem = MediaItem.Builder()
                        .setUri(Uri.parse(project.bgMusicUri))
                        .setClippingConfiguration(
                            MediaItem.ClippingConfiguration.Builder()
                                .setStartPositionMs(0L)
                                .setEndPositionMs(totalClipDurationMs)
                                .build()
                        )
                        .build()
                    val bgAudioProcessors = listOf<AudioProcessor>(
                        VolumeGainAudioProcessor(project.bgMusicVolume.coerceIn(0.05f, 1.5f))
                    )
                    val bgEdited = EditedMediaItem.Builder(bgMediaItem)
                        .setRemoveVideo(true)
                        .setEffects(Effects(bgAudioProcessors, emptyList()))
                        .build()
                    sequences.add(EditedMediaItemSequence.Builder(listOf(bgEdited)).build())
                }

                val composition = Composition.Builder(sequences).build()

                val transformer = Transformer.Builder(context)
                    .addListener(object : Transformer.Listener {
                        override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                            progressJob?.cancel()
                            activeTransformer = null
                            CoroutineScope(Dispatchers.IO).launch {
                                val gallerySaved = copyToMediaStoreGallery(outputFile)
                                val size = outputFile.length()
                                val dur = exportResult.durationMs.takeIf { it > 0L }
                                    ?: activeClips.sumOf { (it.trimEndMs - it.trimStartMs).coerceAtLeast(0L) }
                                deferred.complete(
                                    Result.success(
                                        ExportOutcome(
                                            outputPath = outputFile.absolutePath,
                                            fileSizeBytes = size,
                                            durationMs = dur,
                                            formatLabel = "${aspectMode.displayName} • ${qualityHeight}p MP4",
                                            savedToGallery = gallerySaved
                                        )
                                    )
                                )
                            }
                        }

                        override fun onError(
                            composition: Composition,
                            exportResult: ExportResult,
                            exportException: ExportException
                        ) {
                            progressJob?.cancel()
                            activeTransformer = null
                            outputFile.delete()
                            deferred.complete(Result.failure(exportException))
                        }
                    })
                    .build()

                activeTransformer = transformer
                transformer.start(composition, outputFile.absolutePath)

                val holder = ProgressHolder()
                progressJob = CoroutineScope(Dispatchers.Main).launch {
                    while (isActive && activeTransformer != null) {
                        val state = transformer.getProgress(holder)
                        if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                            onProgress(holder.progress.coerceIn(1, 99), "Rendering MP4 on device (${holder.progress}%)...")
                        }
                        delay(250L)
                    }
                }
            } catch (e: Exception) {
                progressJob?.cancel()
                activeTransformer = null
                deferred.complete(Result.failure(e))
            }
        }

        return deferred.await()
    }

    private fun renderCyberOverlayBitmap(text: String, isCaption: Boolean): Bitmap {
        val width = 960
        val height = if (isCaption) 120 else 150
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isCaption) Color.argb(190, 5, 7, 14) else Color.argb(200, 10, 14, 28)
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4f
            shader = LinearGradient(
                0f, 0f, width.toFloat(), 0f,
                intArrayOf(Color.parseColor("#00E5FF"), Color.parseColor("#9D4EDD")),
                null,
                Shader.TileMode.CLAMP
            )
        }
        val rect = RectF(18f, 14f, width - 18f, height - 14f)
        canvas.drawRoundRect(rect, 22f, 22f, bgPaint)
        canvas.drawRoundRect(rect, 22f, 22f, borderPaint)

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isCaption) Color.parseColor("#FFF275") else Color.WHITE
            textSize = if (isCaption) 42f else 54f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            setShadowLayer(10f, 0f, 2f, Color.parseColor("#00E5FF"))
        }
        val clipped = if (text.length > 42) text.take(40) + "…" else text
        val yPos = (height / 2f) - ((textPaint.descent() + textPaint.ascent()) / 2f)
        canvas.drawText(clipped, width / 2f, yPos, textPaint)
        return bmp
    }

    private fun renderMemeBadgeBitmap(label: String): Bitmap {
        val width = 460
        val height = 100
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                intArrayOf(Color.parseColor("#9D4EDD"), Color.parseColor("#FF2E93")),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(RectF(8f, 8f, width - 8f, height - 8f), 24f, 24f, paint)
        val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 34f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val y = (height / 2f) - ((txt.descent() + txt.ascent()) / 2f)
        canvas.drawText(label.take(24), width / 2f, y, txt)
        return bmp
    }

    private fun copyToMediaStoreGallery(file: File): Boolean {
        if (!file.exists()) return false
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, file.name)
                    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                    put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/NexvoroAI")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
                val uri = context.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                    ?: return false
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    file.inputStream().use { it.copyTo(out) }
                }
                values.clear()
                values.put(MediaStore.Video.Media.IS_PENDING, 0)
                context.contentResolver.update(uri, values, null, null)
                true
            } else {
                false
            }
        }.getOrDefault(false)
    }
}
