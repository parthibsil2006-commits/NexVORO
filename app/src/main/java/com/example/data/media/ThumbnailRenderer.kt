package com.example.data.media

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ThumbnailGlowTheme(
    val displayName: String,
    val primaryHex: String,
    val secondaryHex: String
) {
    CYBER_NEXVORO("NexVORO Cyan/Purple", "#00E5FF", "#9D4EDD"),
    PLASMA_CLUTCH("Plasma Crimson", "#FF2E93", "#FF9100"),
    TOXIC_ARCADE("Toxic Emerald", "#00E676", "#00E5FF"),
    VOID_HORROR("Horror Violet", "#7B2CBF", "#FF4D6D")
}

data class ThumbnailConfig(
    val sourceImageUri: String = "",
    val headlineText: String = "INSANE 1V4 CLUTCH!",
    val subText: String = "FINAL ZONE • ZERO HP",
    val showNexvoroOpBadge: Boolean = true,
    val glowTheme: ThumbnailGlowTheme = ThumbnailGlowTheme.CYBER_NEXVORO,
    val glowIntensity: Float = 0.65f,
    val textScale: Float = 1.0f,
    val showCyberFrame: Boolean = true
)

class ThumbnailRenderer(private val context: Context) {

    suspend fun extractFrameFromVideo(videoUri: Uri, timestampMs: Long): Bitmap? = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, videoUri)
            retriever.getFrameAtTime(timestampMs * 1000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    suspend fun loadBitmapFromUri(uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            }
        }.getOrNull()
    }

    fun renderThumbnailBitmap(
        config: ThumbnailConfig,
        backgroundPhoto: Bitmap?,
        width: Int = 1280,
        height: Int = 720
    ): Bitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val primaryColor = Color.parseColor(config.glowTheme.primaryHex)
        val secondaryColor = Color.parseColor(config.glowTheme.secondaryHex)

        // 1. Base obsidian background
        canvas.drawColor(Color.parseColor("#060812"))

        // 2. Gameplay screenshot (center-cropped to 16:9)
        if (backgroundPhoto != null) {
            val srcRatio = backgroundPhoto.width.toFloat() / backgroundPhoto.height.toFloat()
            val dstRatio = width.toFloat() / height.toFloat()
            val srcRect = if (srcRatio > dstRatio) {
                val newW = (backgroundPhoto.height * dstRatio).toInt()
                val left = (backgroundPhoto.width - newW) / 2
                Rect(left, 0, left + newW, backgroundPhoto.height)
            } else {
                val newH = (backgroundPhoto.width / dstRatio).toInt()
                val top = (backgroundPhoto.height - newH) / 2
                Rect(0, top, backgroundPhoto.width, top + newH)
            }
            canvas.drawBitmap(backgroundPhoto, srcRect, Rect(0, 0, width, height), Paint(Paint.FILTER_BITMAP_FLAG))
        } else {
            // Cyberpunk geometric backdrop when no screenshot selected yet
            val bgGrad = Paint().apply {
                shader = LinearGradient(
                    0f, 0f, width.toFloat(), height.toFloat(),
                    intArrayOf(Color.parseColor("#090E1E"), Color.parseColor("#180C2E"), Color.parseColor("#05070E")),
                    null,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgGrad)
        }

        // 3. Dramatic cyberpunk rim lighting & vignette for strong text readability
        val glowAlpha = (config.glowIntensity.coerceIn(0.1f, 1f) * 145).toInt()
        val leftGlow = Paint().apply {
            shader = RadialGradient(
                width * 0.12f, height * 0.25f, width * 0.65f,
                intArrayOf(Color.argb(glowAlpha, Color.red(primaryColor), Color.green(primaryColor), Color.blue(primaryColor)), Color.TRANSPARENT),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), leftGlow)

        val rightGlow = Paint().apply {
            shader = RadialGradient(
                width * 0.88f, height * 0.75f, width * 0.6f,
                intArrayOf(Color.argb(glowAlpha, Color.red(secondaryColor), Color.green(secondaryColor), Color.blue(secondaryColor)), Color.TRANSPARENT),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), rightGlow)

        // Bottom dark scrim so title pops on small YouTube mobile feeds
        val scrim = Paint().apply {
            shader = LinearGradient(
                0f, height * 0.38f, 0f, height.toFloat(),
                intArrayOf(Color.TRANSPARENT, Color.argb(225, 5, 7, 14)),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, height * 0.38f, width.toFloat(), height.toFloat(), scrim)

        // 4. Optional cyberpunk RGB frame
        if (config.showCyberFrame) {
            val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 10f
                shader = LinearGradient(
                    0f, 0f, width.toFloat(), height.toFloat(),
                    intArrayOf(primaryColor, secondaryColor),
                    null,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRoundRect(RectF(18f, 18f, width - 18f, height - 18f), 26f, 26f, framePaint)
        }

        // 5. Optional NexVORO OP Badge
        if (config.showNexvoroOpBadge) {
            val badgeRect = RectF(46f, 44f, 360f, 114f)
            val badgeBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    badgeRect.left, badgeRect.top, badgeRect.right, badgeRect.bottom,
                    intArrayOf(primaryColor, secondaryColor),
                    null,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRoundRect(badgeRect, 18f, 18f, badgeBg)

            val badgeText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#05070E")
                textSize = 36f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            val by = badgeRect.centerY() - ((badgeText.descent() + badgeText.ascent()) / 2f)
            canvas.drawText("NEXVORO OP", badgeRect.centerX(), by, badgeText)
        }

        // 6. Bold Gaming Headline Typography (with heavy black stroke + neon glow)
        val headline = config.headlineText.trim().uppercase(Locale.US).take(28)
        if (headline.isNotEmpty()) {
            val baseSize = (102f * config.textScale.coerceIn(0.65f, 1.35f))
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 18f
                color = Color.parseColor("#05070E")
                textSize = baseSize
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.LEFT
            }
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                textSize = baseSize
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.LEFT
                shader = LinearGradient(
                    0f, height * 0.65f, 0f, height * 0.85f,
                    intArrayOf(Color.WHITE, primaryColor),
                    null,
                    Shader.TileMode.CLAMP
                )
                setShadowLayer(18f, 0f, 4f, secondaryColor)
            }
            val textX = 56f
            val textY = height - 148f
            canvas.drawText(headline, textX, textY, strokePaint)
            canvas.drawText(headline, textX, textY, fillPaint)
        }

        // 7. Sub-headline pill
        val sub = config.subText.trim().uppercase(Locale.US).take(38)
        if (sub.isNotEmpty()) {
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#FFF275")
                textSize = 44f * config.textScale.coerceIn(0.7f, 1.2f)
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                setShadowLayer(10f, 0f, 3f, Color.BLACK)
            }
            canvas.drawText(sub, 58f, height - 72f, subPaint)
        }

        return bmp
    }

    suspend fun saveHighResThumbnail(
        config: ThumbnailConfig,
        backgroundPhoto: Bitmap?
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val rendered = renderThumbnailBitmap(config, backgroundPhoto, 1280, 720)
            val dir = File(context.filesDir, "thumbnails").apply { mkdirs() }
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val file = File(dir, "Nexvoro_Thumbnail_$stamp.png")
            FileOutputStream(file).use { out ->
                rendered.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, file.name)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/NexvoroAI")
                }
                context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)?.let { uri ->
                    context.contentResolver.openOutputStream(uri)?.use { os ->
                        file.inputStream().use { it.copyTo(os) }
                    }
                }
            }
            rendered.recycle()
            file
        }
    }
}
