package com.example.data.media

import android.app.ActivityManager
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Environment
import android.os.StatFs
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

data class DeviceHealthReport(
    val totalRamGb: Double,
    val availableRamGb: Double,
    val freeStorageGb: Double,
    val cpuCores: Int,
    val maxRecommendedLengthMinutes: Int,
    val tierLabel: String,
    val warnings: List<String>
)

data class ImportedVideoInfo(
    val uri: String,
    val displayName: String,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val bitrateBps: Long,
    val mimeType: String,
    val fileSizeBytes: Long,
    val compatibilityNotes: List<String>,
    val canProcessSafely: Boolean,
    val previewThumbnail: Bitmap? = null
)

class DeviceCapabilityInspector(private val context: Context) {

    fun inspectDevice(): DeviceHealthReport {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        activityManager?.getMemoryInfo(memInfo)

        val totalRamGb = memInfo.totalMem / (1024.0 * 1024.0 * 1024.0)
        val availRamGb = memInfo.availMem / (1024.0 * 1024.0 * 1024.0)

        val storageDir = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: context.filesDir
        val statFs = StatFs(storageDir.absolutePath)
        val freeStorageGb = statFs.availableBytes / (1024.0 * 1024.0 * 1024.0)
        val cpuCores = Runtime.getRuntime().availableProcessors()

        val warnings = mutableListOf<String>()
        if (freeStorageGb < 2.0) {
            warnings.add("Low free storage (${formatGb(freeStorageGb)}). Exporting 20–60 min videos needs 2–6 GB free space.")
        }
        if (availRamGb < 1.2) {
            warnings.add("Available RAM is tight (${formatGb(availRamGb)}). Prefer 720p export or trim long clips in chunks.")
        }

        val maxMins = when {
            totalRamGb >= 7.0 && freeStorageGb >= 6.0 -> 60
            totalRamGb >= 4.0 && freeStorageGb >= 3.0 -> 30
            freeStorageGb >= 1.5 -> 20
            else -> 10
        }

        val tier = when {
            maxMins >= 60 -> "High Capacity (Up to 60 min)"
            maxMins >= 30 -> "Standard Capacity (Up to 30 min)"
            maxMins >= 20 -> "Moderate Capacity (Up to 20 min)"
            else -> "Storage Constrained (Short Clips)"
        }

        return DeviceHealthReport(
            totalRamGb = totalRamGb,
            availableRamGb = availRamGb,
            freeStorageGb = freeStorageGb,
            cpuCores = cpuCores,
            maxRecommendedLengthMinutes = maxMins,
            tierLabel = tier,
            warnings = warnings
        )
    }

    suspend fun inspectVideo(uri: Uri): Result<ImportedVideoInfo> = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            val rawWidth = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull() ?: 1280
            val rawHeight = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull() ?: 720
            val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                ?.toIntOrNull() ?: 0
            val width = if (rotation == 90 || rotation == 270) rawHeight else rawWidth
            val height = if (rotation == 90 || rotation == 270) rawWidth else rawHeight

            val bitrate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                ?.toLongOrNull() ?: 0L
            val mime = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)
                ?: "video/mp4"

            var displayName = "Gameplay_Recording.mp4"
            var fileSizeBytes = 0L
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) displayName = cursor.getString(nameIdx) ?: displayName
                    if (sizeIdx >= 0) fileSizeBytes = cursor.getLong(sizeIdx)
                }
            }

            val previewBitmap = runCatching {
                val frameTimeUs = (durationMs * 1000L / 4L).coerceAtLeast(0L)
                retriever.getFrameAtTime(frameTimeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            }.getOrNull()

            val device = inspectDevice()
            val notes = mutableListOf<String>()
            val durationMinutes = durationMs / 60_000.0
            val estimatedExportGb = ((fileSizeBytes.coerceAtLeast(50_000_000L) * 1.35) / (1024.0 * 1024.0 * 1024.0))

            if (durationMs <= 0L) {
                notes.add("Could not read video duration. File may be corrupted or an unsupported codec.")
            }
            if (durationMinutes >= 20.0) {
                notes.add(
                    String.format(
                        Locale.US,
                        "Long gameplay video (%.1f min). On-device rendering will take several minutes; keep screen awake and charger connected.",
                        durationMinutes
                    )
                )
            }
            if (estimatedExportGb > device.freeStorageGb) {
                notes.add(
                    String.format(
                        Locale.US,
                        "Estimated export needs ~%.2f GB, but only %.2f GB is free. Free up storage or trim shorter highlights.",
                        estimatedExportGb,
                        device.freeStorageGb
                    )
                )
            }
            if (width >= 3840) {
                notes.add("4K source detected. Exporting at 1080p is recommended on mobile hardware to prevent thermal throttling.")
            }
            if (notes.isEmpty()) {
                notes.add("Format ($mime, ${width}x${height}) is ready for hardware-accelerated on-device Media3 editing.")
            }

            val canSafelyProcess = durationMs > 0L && (device.freeStorageGb > 0.35)

            Result.success(
                ImportedVideoInfo(
                    uri = uri.toString(),
                    displayName = displayName,
                    durationMs = durationMs,
                    width = width,
                    height = height,
                    bitrateBps = bitrate,
                    mimeType = mime,
                    fileSizeBytes = fileSizeBytes,
                    compatibilityNotes = notes,
                    canProcessSafely = canSafelyProcess,
                    previewThumbnail = previewBitmap
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            runCatching { retriever.release() }
        }
    }

    fun getCacheSizeBytes(): Long {
        return folderSize(context.cacheDir)
    }

    fun clearAppCache(): Long {
        val before = getCacheSizeBytes()
        context.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
        return before
    }

    private fun folderSize(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    private fun formatGb(value: Double): String = String.format(Locale.US, "%.1f GB", value)
}

fun formatTimecode(ms: Long): String {
    val totalSec = (ms.coerceAtLeast(0L) / 1000L)
    val hrs = totalSec / 3600
    val mins = (totalSec % 3600) / 60
    val secs = totalSec % 60
    return if (hrs > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hrs, mins, secs)
    } else {
        String.format(Locale.US, "%02d:%02d", mins, secs)
    }
}

fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "0 MB"
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1024.0) {
        String.format(Locale.US, "%.2f GB", mb / 1024.0)
    } else {
        String.format(Locale.US, "%.1f MB", mb)
    }
}
