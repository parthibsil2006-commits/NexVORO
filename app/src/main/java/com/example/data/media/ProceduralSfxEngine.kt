package com.example.data.media

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

data class OriginalMemePreset(
    val id: String,
    val title: String,
    val category: String,
    val overlayText: String,
    val description: String,
    val sfxWaveType: SfxWaveType,
    val isMature18Plus: Boolean = false,
    val licenseNote: String = "100% Original NEXVORO Procedural Synth (Royalty-Free)"
)

enum class SfxWaveType {
    VICTORY_FANFARE,
    SUSPENSE_SUB_DROP,
    GLITCH_ZAP,
    CLUTCH_AIRHORN,
    FAIL_WAH,
    BOOM_IMPACT,
    HEADSHOT_DING,
    CYBER_WHOOSH,
    CENSOR_BLEEP,
    ROAST_MIC_DROP
}

object BuiltInMemeCatalog {
    val presets: List<OriginalMemePreset> = listOf(
        OriginalMemePreset(
            id = "sfx_clutch_op",
            title = "CLUTCH OP!",
            category = "Victory & Clutch",
            overlayText = "CLUTCH OP!!",
            description = "High-energy synthesized horn burst for 1v4 wipes and squad clutches.",
            sfxWaveType = SfxWaveType.CLUTCH_AIRHORN
        ),
        OriginalMemePreset(
            id = "sfx_vine_sub",
            title = "DRAMATIC SUB BOOM",
            category = "Funny Reaction",
            overlayText = "WAIT WHAT?!",
            description = "Original punchy sub-bass impact for sudden plot twists and betrayal moments.",
            sfxWaveType = SfxWaveType.BOOM_IMPACT
        ),
        OriginalMemePreset(
            id = "sfx_suspense_drop",
            title = "HORROR TENSION DROP",
            category = "Suspense",
            overlayText = "BEHIND YOU...",
            description = "Deep descending synth tension riser for horror games and sneaky flanks.",
            sfxWaveType = SfxWaveType.SUSPENSE_SUB_DROP
        ),
        OriginalMemePreset(
            id = "sfx_fail_wah",
            title = "RIP / MISSION FAILED",
            category = "Funny Fail",
            overlayText = "MISSION FAILED",
            description = "Comedic descending retro brass glide for falling in lava or accidental nades.",
            sfxWaveType = SfxWaveType.FAIL_WAH
        ),
        OriginalMemePreset(
            id = "sfx_glitch_zap",
            title = "CYBER GLITCH CUT",
            category = "Transition",
            overlayText = "SYSTEM GLITCH",
            description = "Crisp digital FM zap for rapid montage cuts and jump scares.",
            sfxWaveType = SfxWaveType.GLITCH_ZAP
        ),
        OriginalMemePreset(
            id = "sfx_headshot_ding",
            title = "HEADSHOT PING",
            category = "Highlight",
            overlayText = "ONE TAP!",
            description = "Sharp crystalline bell chime for sniper headshots and clean eliminations.",
            sfxWaveType = SfxWaveType.HEADSHOT_DING
        ),
        OriginalMemePreset(
            id = "sfx_victory_chime",
            title = "BOOYAH / VICTORY",
            category = "Victory & Clutch",
            overlayText = "VICTORY ROYALE",
            description = "Uplifting 4-note neon arpeggio fanfare for match wins.",
            sfxWaveType = SfxWaveType.VICTORY_FANFARE
        ),
        OriginalMemePreset(
            id = "sfx_cyber_whoosh",
            title = "SPEED WHOOSH",
            category = "Transition",
            overlayText = "FAST FORWARD",
            description = "Clean swept resonant whoosh for time-lapses and loot rotations.",
            sfxWaveType = SfxWaveType.CYBER_WHOOSH
        ),
        // 18+ Mature Creator Comedy / Roast Presets (Unlocked for Verified 18+ & Founder Admin)
        OriginalMemePreset(
            id = "sfx_censor_bleep_18",
            title = "CENSOR BEEP ROAST",
            category = "18+ Mature Roast",
            overlayText = "[CENSORED!!]",
            description = "Classic broadcast 1000 Hz YouTube censor bleep for spicy adult roast punchlines.",
            sfxWaveType = SfxWaveType.CENSOR_BLEEP,
            isMature18Plus = true
        ),
        OriginalMemePreset(
            id = "sfx_roast_mic_drop_18",
            title = "SAVAGE ROAST DROP",
            category = "18+ Mature Roast",
            overlayText = "EMOTIONAL DAMAGE!",
            description = "Heavy metallic mic-drop + bass thud for brutal 18+ gaming roast moments.",
            sfxWaveType = SfxWaveType.ROAST_MIC_DROP,
            isMature18Plus = true
        ),
        OriginalMemePreset(
            id = "sfx_unfiltered_banter_18",
            title = "18+ UNFILTERED BANTER",
            category = "18+ Mature Roast",
            overlayText = "NO MERCY ROAST",
            description = "Double-hit censor + sub-impact badge crafted for adult comedy edits.",
            sfxWaveType = SfxWaveType.BOOM_IMPACT,
            isMature18Plus = true
        )
    )
}

class ProceduralSfxEngine(private val context: Context) {

    private val sampleRate = 22050

    suspend fun previewSfx(waveType: SfxWaveType) = withContext(Dispatchers.IO) {
        val samples = synthesizeSamples(waveType)
        val bufferSizeBytes = samples.size * 2
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(bufferSizeBytes)

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(minBuf)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()

        try {
            track.write(samples, 0, samples.size)
            track.play()
            val durationMs = (samples.size * 1000L) / sampleRate
            kotlinx.coroutines.delay(durationMs + 80L)
        } finally {
            runCatching { track.stop() }
            runCatching { track.release() }
        }
    }

    suspend fun exportSfxToWavUri(preset: OriginalMemePreset): Uri = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, "sfx").apply { mkdirs() }
        val file = File(dir, "${preset.id}.wav")
        if (!file.exists()) {
            val samples = synthesizeSamples(preset.sfxWaveType)
            writeWavFile(file, samples, sampleRate)
        }
        Uri.fromFile(file)
    }

    private fun synthesizeSamples(type: SfxWaveType): ShortArray {
        val durationSec = when (type) {
            SfxWaveType.HEADSHOT_DING, SfxWaveType.GLITCH_ZAP -> 0.45
            SfxWaveType.CENSOR_BLEEP -> 0.65
            SfxWaveType.BOOM_IMPACT, SfxWaveType.CYBER_WHOOSH, SfxWaveType.ROAST_MIC_DROP -> 0.80
            else -> 1.05
        }
        val total = (sampleRate * durationSec).toInt()
        val pcm = ShortArray(total)

        for (i in 0 until total) {
            val t = i.toDouble() / sampleRate
            val env = exp(-2.8 * t)
            val value: Double = when (type) {
                SfxWaveType.BOOM_IMPACT -> {
                    val freq = 110.0 * exp(-3.5 * t) + 38.0
                    sin(2.0 * PI * freq * t) * exp(-2.6 * t) * 0.95
                }
                SfxWaveType.SUSPENSE_SUB_DROP -> {
                    val freq = 140.0 - 95.0 * (t / durationSec)
                    (sin(2.0 * PI * freq * t) + 0.35 * sin(2.0 * PI * freq * 1.5 * t)) * 0.7 * (1.0 - t / durationSec)
                }
                SfxWaveType.GLITCH_ZAP -> {
                    val mod = sin(2.0 * PI * 65.0 * t) * 280.0
                    sin(2.0 * PI * (520.0 + mod) * t) * exp(-5.0 * t) * 0.85
                }
                SfxWaveType.CLUTCH_AIRHORN -> {
                    val f1 = 440.0
                    val f2 = 554.37
                    val f3 = 659.25
                    val saw = ((sin(2.0 * PI * f1 * t) + sin(2.0 * PI * f2 * t) + sin(2.0 * PI * f3 * t)) / 3.0)
                    val pulse = if (t < 0.16 || (t in 0.22..0.36) || t > 0.42) 1.0 else 0.15
                    (saw * 1.4).coerceIn(-0.95, 0.95) * pulse * (1.0 - (t / durationSec) * 0.4)
                }
                SfxWaveType.FAIL_WAH -> {
                    val noteFreq = when {
                        t < 0.28 -> 311.13
                        t < 0.56 -> 293.66
                        t < 0.80 -> 277.18
                        else -> 261.63 - (t - 0.80) * 90.0
                    }
                    (sin(2.0 * PI * noteFreq * t) + 0.4 * sin(4.0 * PI * noteFreq * t)) * 0.55 * (1.0 - 0.25 * t)
                }
                SfxWaveType.HEADSHOT_DING -> {
                    (sin(2.0 * PI * 1567.98 * t) * 0.7 + sin(2.0 * PI * 3135.96 * t) * 0.3) * exp(-7.5 * t)
                }
                SfxWaveType.VICTORY_FANFARE -> {
                    val freq = when {
                        t < 0.2 -> 523.25
                        t < 0.4 -> 659.25
                        t < 0.6 -> 783.99
                        else -> 1046.50
                    }
                    (sin(2.0 * PI * freq * t) + 0.25 * sin(4.0 * PI * freq * t)) * 0.7 * (1.0 - t * 0.45)
                }
                SfxWaveType.CYBER_WHOOSH -> {
                    val sweep = 180.0 + 950.0 * sin(PI * (t / durationSec))
                    sin(2.0 * PI * sweep * t) * sin(PI * (t / durationSec)) * 0.75 * env.coerceAtLeast(0.4)
                }
                SfxWaveType.CENSOR_BLEEP -> {
                    // Crisp broadcast 1000 Hz censor bleep with smooth 8ms fade in/out
                    val fadeIn = (t / 0.008).coerceIn(0.0, 1.0)
                    val fadeOut = ((durationSec - t) / 0.012).coerceIn(0.0, 1.0)
                    sin(2.0 * PI * 1000.0 * t) * 0.72 * fadeIn * fadeOut
                }
                SfxWaveType.ROAST_MIC_DROP -> {
                    // Punchy sub thump + metallic feedback tail
                    val subFreq = 95.0 * exp(-4.0 * t) + 42.0
                    val sub = sin(2.0 * PI * subFreq * t) * exp(-3.2 * t) * 0.85
                    val ring = sin(2.0 * PI * 1820.0 * t) * exp(-6.5 * t) * 0.30
                    (sub + ring).coerceIn(-0.98, 0.98)
                }
            }
            pcm[i] = (value.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
        return pcm
    }

    private fun writeWavFile(file: File, samples: ShortArray, sampleRate: Int) {
        val dataSize = samples.size * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        header.put("RIFF".toByteArray())
        header.putInt(36 + dataSize)
        header.put("WAVE".toByteArray())
        header.put("fmt ".toByteArray())
        header.putInt(16)
        header.putShort(1)
        header.putShort(1)
        header.putInt(sampleRate)
        header.putInt(sampleRate * 2)
        header.putShort(2)
        header.putShort(16)
        header.put("data".toByteArray())
        header.putInt(dataSize)

        FileOutputStream(file).use { fos ->
            fos.write(header.array())
            val pcmBuf = ByteBuffer.allocate(dataSize).order(ByteOrder.LITTLE_ENDIAN)
            for (s in samples) pcmBuf.putShort(s)
            fos.write(pcmBuf.array())
        }
    }
}
