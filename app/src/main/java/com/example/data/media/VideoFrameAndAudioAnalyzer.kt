package com.example.data.media

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import kotlin.math.abs

data class SampledVideoFrame(
    val timestampMs: Long,
    val bitmap: Bitmap,
    val motionScore: Float, // 0f..1f visual delta from previous sampled frame
    val audioEnergy: Float  // 0f..1f relative audio packet size/energy near timestamp
)

data class OnDeviceAnalysisPayload(
    val totalDurationMs: Long,
    val sampledFrameCount: Int,
    val frames: List<SampledVideoFrame>,
    val audioPeakTimestampsMs: List<Long>,
    val quietSectionRangesMs: List<Pair<Long, Long>>,
    val summaryNote: String
)

class VideoFrameAndAudioAnalyzer(private val context: Context) {

    suspend fun sampleVideoAndAudio(
        uri: Uri,
        sampleCount: Int = 8,
        onProgress: (Float, String) -> Unit
    ): Result<OnDeviceAnalysisPayload> = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            onProgress(0.05f, "Opening video stream...")
            retriever.setDataSource(context, uri)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            if (durationMs <= 0L) {
                return@withContext Result.failure(IllegalStateException("Video duration could not be read."))
            }

            val safeCount = sampleCount.coerceIn(4, 12)
            val audioBuckets = sampleAudioPacketEnergy(uri, durationMs, safeCount)
            onProgress(0.25f, "Analyzing audio energy spikes...")

            val sampledFrames = mutableListOf<SampledVideoFrame>()
            var previousLuma: FloatArray? = null

            for (i in 0 until safeCount) {
                val fraction = (i + 0.5f) / safeCount.toFloat()
                val tsMs = (durationMs * fraction).toLong().coerceIn(0L, durationMs)
                val progress = 0.25f + (0.65f * ((i + 1).toFloat() / safeCount.toFloat()))
                onProgress(progress, "Sampling frame ${i + 1}/$safeCount at ${formatTimecode(tsMs)}...")

                val rawFrame = runCatching {
                    retriever.getFrameAtTime(tsMs * 1000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                }.getOrNull()

                if (rawFrame != null) {
                    val scaled = scaleBitmapForAi(rawFrame, maxWidth = 420)
                    if (scaled !== rawFrame) rawFrame.recycle()

                    val lumaGrid = computeLumaGrid(scaled)
                    val motion = if (previousLuma != null) {
                        computeGridDelta(previousLuma, lumaGrid)
                    } else {
                        0.35f
                    }
                    previousLuma = lumaGrid

                    val audioEnergy = audioBuckets.getOrElse(i) { 0.4f }
                    sampledFrames.add(
                        SampledVideoFrame(
                            timestampMs = tsMs,
                            bitmap = scaled,
                            motionScore = motion,
                            audioEnergy = audioEnergy
                        )
                    )
                }
            }

            val peaks = sampledFrames
                .filter { it.audioEnergy >= 0.7f || it.motionScore >= 0.55f }
                .map { it.timestampMs }

            val quietRanges = mutableListOf<Pair<Long, Long>>()
            val bucketMs = (durationMs / safeCount).coerceAtLeast(1000L)
            sampledFrames.forEach { frame ->
                if (frame.audioEnergy < 0.25f && frame.motionScore < 0.22f) {
                    val start = (frame.timestampMs - bucketMs / 2).coerceAtLeast(0L)
                    val end = (frame.timestampMs + bucketMs / 2).coerceAtMost(durationMs)
                    quietRanges.add(start to end)
                }
            }

            onProgress(0.95f, "Preparing multimodal summary...")
            val note = "Sampled ${sampledFrames.size} keyframes across ${formatTimecode(durationMs)} " +
                "with on-device audio packet energy profiling (not every individual frame)."

            Result.success(
                OnDeviceAnalysisPayload(
                    totalDurationMs = durationMs,
                    sampledFrameCount = sampledFrames.size,
                    frames = sampledFrames,
                    audioPeakTimestampsMs = peaks,
                    quietSectionRangesMs = quietRanges,
                    summaryNote = note
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun sampleAudioPacketEnergy(uri: Uri, durationMs: Long, buckets: Int): List<Float> {
        val extractor = MediaExtractor()
        return try {
            extractor.setDataSource(context, uri, null)
            var audioTrackIndex = -1
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    break
                }
            }
            if (audioTrackIndex < 0) return List(buckets) { 0.3f }

            extractor.selectTrack(audioTrackIndex)
            val sums = DoubleArray(buckets)
            val counts = IntArray(buckets)
            val buffer = ByteBuffer.allocate(32 * 1024)
            var packetsRead = 0
            val maxPackets = 2500

            while (packetsRead < maxPackets) {
                val sampleSize = extractor.readSampleData(buffer, 0)
                if (sampleSize < 0) break
                val timeMs = extractor.sampleTime / 1000L
                val bucketIdx = (((timeMs.toDouble() / durationMs.coerceAtLeast(1L)) * buckets).toInt())
                    .coerceIn(0, buckets - 1)
                sums[bucketIdx] += sampleSize.toDouble()
                counts[bucketIdx] += 1
                packetsRead++
                // Jump slightly ahead on long videos so we sample the whole timeline fast
                if (durationMs > 180_000L && packetsRead % 12 == 0) {
                    val targetUs = ((packetsRead.toDouble() / maxPackets) * durationMs * 1000.0).toLong()
                    extractor.seekTo(targetUs, MediaExtractor.SEEK_TO_NEXT_SYNC)
                } else {
                    extractor.advance()
                }
            }

            val avgs = DoubleArray(buckets) { idx ->
                if (counts[idx] > 0) sums[idx] / counts[idx] else 0.0
            }
            val maxAvg = avgs.maxOrNull()?.coerceAtLeast(1.0) ?: 1.0
            avgs.map { (it / maxAvg).toFloat().coerceIn(0f, 1f) }
        } catch (_: Exception) {
            List(buckets) { 0.4f }
        } finally {
            runCatching { extractor.release() }
        }
    }

    private fun scaleBitmapForAi(source: Bitmap, maxWidth: Int): Bitmap {
        if (source.width <= maxWidth) return source
        val scale = maxWidth.toFloat() / source.width.toFloat()
        val targetH = (source.height * scale).toInt().coerceAtLeast(64)
        return Bitmap.createScaledBitmap(source, maxWidth, targetH, true)
    }

    private fun computeLumaGrid(bitmap: Bitmap): FloatArray {
        val cols = 16
        val rows = 9
        val out = FloatArray(cols * rows)
        val stepX = (bitmap.width / cols).coerceAtLeast(1)
        val stepY = (bitmap.height / rows).coerceAtLeast(1)
        var idx = 0
        for (r in 0 until rows) {
            val y = (r * stepY).coerceAtMost(bitmap.height - 1)
            for (c in 0 until cols) {
                val x = (c * stepX).coerceAtMost(bitmap.width - 1)
                val px = bitmap.getPixel(x, y)
                val red = (px shr 16) and 0xFF
                val green = (px shr 8) and 0xFF
                val blue = px and 0xFF
                out[idx++] = (0.299f * red + 0.587f * green + 0.114f * blue) / 255f
            }
        }
        return out
    }

    private fun computeGridDelta(a: FloatArray, b: FloatArray): Float {
        if (a.size != b.size || a.isEmpty()) return 0.3f
        var diff = 0f
        for (i in a.indices) {
            diff += abs(a[i] - b[i])
        }
        return ((diff / a.size) * 3.0f).coerceIn(0f, 1f)
    }
}
