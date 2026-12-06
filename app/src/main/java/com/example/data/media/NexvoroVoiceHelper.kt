package com.example.data.media

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import com.example.data.local.NexvoroVoiceProfile
import com.example.data.local.UserSettings
import java.io.File
import java.util.Locale

data class TtsVoiceOption(
    val voiceName: String,
    val label: String,
    val localeTag: String
)

/**
 * Memory-safe downsampled bitmap loader that prevents UI lag and OutOfMemoryError
 * when previewing high-resolution AI images, screenshots, or downloaded web memes.
 */
object SafeBitmapLoader {
    fun decodeSampledBitmap(filePath: String?, maxDimensionPx: Int = 960): Bitmap? {
        if (filePath.isNullOrBlank()) return null
        val file = File(filePath)
        if (!file.exists() || file.length() <= 0L) return null
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(filePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sampleSize = 1
            while ((bounds.outWidth / sampleSize) > maxDimensionPx ||
                (bounds.outHeight / sampleSize) > maxDimensionPx
            ) {
                sampleSize *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            BitmapFactory.decodeFile(filePath, opts)
        }.getOrNull()
    }
}

/**
 * Selects high-quality distinctive Deep Smart Male / Creator Male / Natural Female / Custom voices
 * from Android's installed TextToSpeech engines (Google TTS neural IDs, Samsung TTS, AOSP) and
 * applies smooth, lag-free pitch & cadence tuning so NEXVORO sounds confident, heavy, and natural.
 */
object NexvoroVoiceHelper {

    private val maleHints = listOf(
        "male", "baritone", "man",
        "-iom-", "-iol-", "-iog-", "-tpd-", "-tpf-", "-gbb-", "-gbd-", "-rjs-", "-fis-",
        "-end-", "-ene-", "-ahp-", "-aud-", "-bnc-", "-bne-", "-bnf-", "-bng-", "-bnx-",
        "-hid-", "-hie-", "-x-iol", "-x-iom", "-x-iog", "-x-tpd", "-x-tpf", "-x-gbb",
        "-x-gbd", "-x-rjs", "-x-fis", "-x-end", "-x-ene", "-x-ahp", "-x-aud",
        "-x-bnc", "-x-bne", "-x-bnf", "-x-bng", "-x-bnx", "-x-hid", "-x-hie",
        "#male", "_m_", "-m-"
    )

    private val femaleHints = listOf(
        "female", "woman",
        "-sfg-", "-iob-", "-gba-", "-gbc-", "-tpc-", "-tpg-", "-ena-", "-enc-", "-aha-",
        "-bna-", "-bnb-", "-hia-", "-hic-",
        "-x-sfg", "-x-iob", "-x-gba", "-x-gbc", "-x-tpc", "-x-tpg", "-x-ena", "-x-enc",
        "-x-bna", "-x-bnb", "-x-hia", "-x-hic",
        "#female", "_f_", "-f-"
    )

    fun applyVoiceSettings(
        tts: TextToSpeech?,
        settings: UserSettings,
        localeTag: String
    ) {
        if (tts == null) return
        val targetLocale = Locale.forLanguageTag(localeTag.ifBlank { "en-US" })
        val res = runCatching { tts.setLanguage(targetLocale) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
        val effectiveLocale = if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
            runCatching { tts.language = Locale.US }
            Locale.US
        } else {
            targetLocale
        }

        var chosenVoiceLooksMale = false
        val allVoices = runCatching { tts.voices?.toList().orEmpty() }.getOrDefault(emptyList())
        if (allVoices.isNotEmpty()) {
            val explicit = settings.selectedTtsVoiceName.takeIf { it.isNotBlank() }?.let { chosen ->
                allVoices.firstOrNull { it.name == chosen }
            }
            if (explicit != null && explicit.locale.language.equals(effectiveLocale.language, ignoreCase = true)) {
                runCatching { tts.voice = explicit }
                val lower = explicit.name.lowercase(Locale.US)
                chosenVoiceLooksMale = maleHints.any { it in lower }
            } else {
                val langVoices = allVoices.filter {
                    it.locale.language.equals(effectiveLocale.language, ignoreCase = true)
                }.ifEmpty {
                    allVoices.filter { it.locale.language.equals("en", ignoreCase = true) }
                }

                val preferMale = settings.voiceProfile.preferMale
                val best = langVoices.maxByOrNull { v ->
                    scoreVoice(v, effectiveLocale, preferMale)
                }
                if (best != null) {
                    runCatching { tts.voice = best }
                    val lower = best.name.lowercase(Locale.US)
                    chosenVoiceLooksMale = maleHints.any { it in lower }
                }
            }
        }

        // Smooth, deep, smart commander tuning: if device only had a neutral/female voice installed
        // for this language while Male profile is selected, compensate pitch cleanly so it still
        // delivers a deep, smooth masculine voice.
        val pitch = when (settings.voiceProfile) {
            NexvoroVoiceProfile.CUSTOM -> settings.voicePitch
            NexvoroVoiceProfile.DEEP_MALE -> if (chosenVoiceLooksMale) 0.86f else 0.74f
            NexvoroVoiceProfile.CREATOR_MALE -> if (chosenVoiceLooksMale) 0.96f else 0.80f
            NexvoroVoiceProfile.NATURAL_FEMALE -> 1.02f
        }.coerceIn(0.65f, 1.40f)

        val rate = when (settings.voiceProfile) {
            NexvoroVoiceProfile.CUSTOM -> settings.voiceRate
            NexvoroVoiceProfile.DEEP_MALE -> 0.97f
            NexvoroVoiceProfile.CREATOR_MALE -> 1.06f
            NexvoroVoiceProfile.NATURAL_FEMALE -> 0.96f
        }.coerceIn(0.75f, 1.40f)

        runCatching {
            tts.setPitch(pitch)
            tts.setSpeechRate(rate)
        }
    }

    private fun scoreVoice(voice: Voice, targetLocale: Locale, preferMale: Boolean): Int {
        var score = 0
        val lower = voice.name.lowercase(Locale.US)
        if (voice.locale.country.equals(targetLocale.country, ignoreCase = true)) score += 25
        if (!voice.isNetworkConnectionRequired) score += 22 // Instant zero-lag offline neural voice
        if (voice.quality >= Voice.QUALITY_HIGH) score += 22
        if ("local" in lower || "network" !in lower) score += 8

        val looksMale = maleHints.any { it in lower }
        val looksFemale = femaleHints.any { it in lower }

        if (preferMale) {
            if (looksMale) score += 60
            if (looksFemale) score -= 35
        } else {
            if (looksFemale) score += 60
            if (looksMale) score -= 35
            if ("-x-" in lower || "sfg" in lower || "tpc" in lower) score += 10
        }
        return score
    }

    fun listInstalledVoicesForLocale(tts: TextToSpeech?, localeTag: String): List<TtsVoiceOption> {
        val voices = runCatching { tts?.voices?.toList().orEmpty() }.getOrDefault(emptyList())
        if (voices.isEmpty()) return emptyList()
        val lang = Locale.forLanguageTag(localeTag.ifBlank { "en-US" }).language
        val filtered = voices.filter {
            it.locale.language.equals(lang, ignoreCase = true) ||
                it.locale.language.equals("en", ignoreCase = true)
        }.sortedWith(
            compareByDescending<Voice> { it.locale.language.equals(lang, ignoreCase = true) }
                .thenByDescending { !it.isNetworkConnectionRequired }
                .thenByDescending { it.quality }
        ).take(12)

        return filtered.mapIndexed { idx, v ->
            val lower = v.name.lowercase(Locale.US)
            val genderTag = when {
                maleHints.any { it in lower } -> "Male"
                femaleHints.any { it in lower } -> "Female"
                else -> "Studio"
            }
            val mode = if (v.isNetworkConnectionRequired) "HD Net" else "Fast Local"
            TtsVoiceOption(
                voiceName = v.name,
                label = "${v.locale.displayLanguage} $genderTag #${idx + 1} ($mode)",
                localeTag = v.locale.toLanguageTag()
            )
        }
    }
}
