package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Context.nexvoroDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "nexvoro_ai_prefs"
)

enum class NexvoroVoiceProfile(
    val displayName: String,
    val subtitle: String,
    val defaultPitch: Float,
    val defaultRate: Float,
    val preferMale: Boolean
) {
    DEEP_MALE(
        displayName = "NEXVORO Deep Male",
        subtitle = "Confident, rich masculine studio voice",
        defaultPitch = 0.84f,
        defaultRate = 1.02f,
        preferMale = true
    ),
    CREATOR_MALE(
        displayName = "Energetic Creator Male",
        subtitle = "Crisp, fast-paced YouTuber tone",
        defaultPitch = 0.96f,
        defaultRate = 1.12f,
        preferMale = true
    ),
    NATURAL_FEMALE(
        displayName = "Natural Female",
        subtitle = "Warm, smooth human-like female voice",
        defaultPitch = 1.02f,
        defaultRate = 0.96f,
        preferMale = false
    ),
    CUSTOM(
        displayName = "Custom / Voice Match",
        subtitle = "Your custom pitch, speed & phone voice",
        defaultPitch = 0.92f,
        defaultRate = 1.00f,
        preferMale = true
    )
}

data class UserSettings(
    val onboardingCompleted: Boolean = false,
    val defaultExportQuality: String = "1080p",
    val preferredLanguage: CommentaryLanguage = CommentaryLanguage.HINGLISH,
    val autoFrameSampleCount: Int = 8,
    val aiAnalysesUsedToday: Int = 0,
    val shortsExportedToday: Int = 0,
    val usageDateStamp: String = "",
    val youtubeAccessToken: String = "",
    val youtubeChannelTitle: String = "",
    val youtubeChannelId: String = "",
    // Custom Voice & Wake-Word settings
    val voiceProfile: NexvoroVoiceProfile = NexvoroVoiceProfile.DEEP_MALE,
    val voicePitch: Float = NexvoroVoiceProfile.DEEP_MALE.defaultPitch,
    val voiceRate: Float = NexvoroVoiceProfile.DEEP_MALE.defaultRate,
    val selectedTtsVoiceName: String = "",
    val wakeWordOnlyEnabled: Boolean = true,
    // Age Verification & 18+ Mature Creator Mode
    val ageVerified: Boolean = false,
    val birthYear: Int = 0,
    val isAdult18Plus: Boolean = false,
    val matureCreatorModeEnabled: Boolean = false,
    // Verified Google Account Session (First-Time Login & Strict Founder Admin Check)
    val signedInEmail: String = "",
    val signedInName: String = "",
    val signedInPhotoUrl: String = "",
    // Safety & Privacy Lock (PIN / Device Fingerprint)
    val appLockEnabled: Boolean = false,
    val appLockPinHash: String = "",
    val appLockUseDeviceCredential: Boolean = true
) {
    companion object {
        const val FREE_DAILY_AI_LIMIT = 5
        const val FREE_DAILY_SHORTS_LIMIT = 3
    }
}

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val EXPORT_QUALITY = stringPreferencesKey("default_export_quality")
        val COMMENTARY_LANG = stringPreferencesKey("commentary_language")
        val FRAME_SAMPLE_COUNT = intPreferencesKey("frame_sample_count")
        val AI_USED_TODAY = intPreferencesKey("ai_used_today")
        val SHORTS_USED_TODAY = intPreferencesKey("shorts_used_today")
        val USAGE_DATE = stringPreferencesKey("usage_date_stamp")
        val YT_CHANNEL_TITLE = stringPreferencesKey("yt_channel_title")
        val YT_CHANNEL_ID = stringPreferencesKey("yt_channel_id")

        val VOICE_PROFILE = stringPreferencesKey("voice_profile")
        val VOICE_PITCH = floatPreferencesKey("voice_pitch")
        val VOICE_RATE = floatPreferencesKey("voice_rate")
        val TTS_VOICE_NAME = stringPreferencesKey("tts_voice_name")
        val WAKE_WORD_ONLY = booleanPreferencesKey("wake_word_only")

        val AGE_VERIFIED = booleanPreferencesKey("age_verified")
        val BIRTH_YEAR = intPreferencesKey("birth_year")
        val IS_ADULT_18_PLUS = booleanPreferencesKey("is_adult_18_plus")
        val MATURE_CREATOR_MODE = booleanPreferencesKey("mature_creator_mode")

        val SIGNED_IN_EMAIL = stringPreferencesKey("signed_in_email")
        val SIGNED_IN_NAME = stringPreferencesKey("signed_in_name")
        val SIGNED_IN_PHOTO = stringPreferencesKey("signed_in_photo")

        val APP_LOCK_ENABLED = booleanPreferencesKey("app_lock_enabled")
        val APP_LOCK_PIN_HASH = stringPreferencesKey("app_lock_pin_hash")
        val APP_LOCK_USE_DEVICE = booleanPreferencesKey("app_lock_use_device")
    }

    private fun todayStamp(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    val settingsFlow: Flow<UserSettings> = context.nexvoroDataStore.data.map { prefs ->
        val today = todayStamp()
        val storedDate = prefs[Keys.USAGE_DATE].orEmpty()
        val sameDay = storedDate == today
        val langName = prefs[Keys.COMMENTARY_LANG] ?: CommentaryLanguage.HINGLISH.name
        val lang = runCatching { CommentaryLanguage.valueOf(langName) }
            .getOrDefault(CommentaryLanguage.HINGLISH)

        val profileName = prefs[Keys.VOICE_PROFILE] ?: NexvoroVoiceProfile.DEEP_MALE.name
        val voiceProfile = runCatching { NexvoroVoiceProfile.valueOf(profileName) }
            .getOrDefault(NexvoroVoiceProfile.DEEP_MALE)

        UserSettings(
            onboardingCompleted = prefs[Keys.ONBOARDING_DONE] ?: false,
            defaultExportQuality = prefs[Keys.EXPORT_QUALITY] ?: "1080p",
            preferredLanguage = lang,
            autoFrameSampleCount = (prefs[Keys.FRAME_SAMPLE_COUNT] ?: 8).coerceIn(4, 14),
            aiAnalysesUsedToday = if (sameDay) prefs[Keys.AI_USED_TODAY] ?: 0 else 0,
            shortsExportedToday = if (sameDay) prefs[Keys.SHORTS_USED_TODAY] ?: 0 else 0,
            usageDateStamp = today,
            youtubeChannelTitle = prefs[Keys.YT_CHANNEL_TITLE].orEmpty(),
            youtubeChannelId = prefs[Keys.YT_CHANNEL_ID].orEmpty(),
            voiceProfile = voiceProfile,
            voicePitch = (prefs[Keys.VOICE_PITCH] ?: voiceProfile.defaultPitch).coerceIn(0.6f, 1.45f),
            voiceRate = (prefs[Keys.VOICE_RATE] ?: voiceProfile.defaultRate).coerceIn(0.7f, 1.45f),
            selectedTtsVoiceName = prefs[Keys.TTS_VOICE_NAME].orEmpty(),
            wakeWordOnlyEnabled = prefs[Keys.WAKE_WORD_ONLY] ?: true,
            ageVerified = prefs[Keys.AGE_VERIFIED] ?: false,
            birthYear = prefs[Keys.BIRTH_YEAR] ?: 0,
            isAdult18Plus = prefs[Keys.IS_ADULT_18_PLUS] ?: false,
            matureCreatorModeEnabled = prefs[Keys.MATURE_CREATOR_MODE] ?: false,
            signedInEmail = prefs[Keys.SIGNED_IN_EMAIL].orEmpty(),
            signedInName = prefs[Keys.SIGNED_IN_NAME].orEmpty(),
            signedInPhotoUrl = prefs[Keys.SIGNED_IN_PHOTO].orEmpty(),
            appLockEnabled = prefs[Keys.APP_LOCK_ENABLED] ?: false,
            appLockPinHash = prefs[Keys.APP_LOCK_PIN_HASH].orEmpty(),
            appLockUseDeviceCredential = prefs[Keys.APP_LOCK_USE_DEVICE] ?: true
        )
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.nexvoroDataStore.edit { it[Keys.ONBOARDING_DONE] = completed }
    }

    suspend fun setDefaultExportQuality(quality: String) {
        context.nexvoroDataStore.edit { it[Keys.EXPORT_QUALITY] = quality }
    }

    suspend fun setPreferredLanguage(language: CommentaryLanguage) {
        context.nexvoroDataStore.edit { it[Keys.COMMENTARY_LANG] = language.name }
    }

    suspend fun setFrameSampleCount(count: Int) {
        context.nexvoroDataStore.edit { it[Keys.FRAME_SAMPLE_COUNT] = count.coerceIn(4, 14) }
    }

    suspend fun setVoiceProfile(profile: NexvoroVoiceProfile) {
        context.nexvoroDataStore.edit { prefs ->
            prefs[Keys.VOICE_PROFILE] = profile.name
            if (profile != NexvoroVoiceProfile.CUSTOM) {
                prefs[Keys.VOICE_PITCH] = profile.defaultPitch
                prefs[Keys.VOICE_RATE] = profile.defaultRate
                prefs[Keys.TTS_VOICE_NAME] = ""
            }
        }
    }

    suspend fun setVoiceTuning(pitch: Float, rate: Float, voiceName: String) {
        context.nexvoroDataStore.edit { prefs ->
            prefs[Keys.VOICE_PROFILE] = NexvoroVoiceProfile.CUSTOM.name
            prefs[Keys.VOICE_PITCH] = pitch.coerceIn(0.6f, 1.45f)
            prefs[Keys.VOICE_RATE] = rate.coerceIn(0.7f, 1.45f)
            prefs[Keys.TTS_VOICE_NAME] = voiceName
        }
    }

    suspend fun setWakeWordOnly(enabled: Boolean) {
        context.nexvoroDataStore.edit { it[Keys.WAKE_WORD_ONLY] = enabled }
    }

    suspend fun saveAgeVerification(birthYear: Int, isAdult: Boolean) {
        context.nexvoroDataStore.edit { prefs ->
            prefs[Keys.AGE_VERIFIED] = true
            prefs[Keys.BIRTH_YEAR] = birthYear
            prefs[Keys.IS_ADULT_18_PLUS] = isAdult
            if (!isAdult) {
                prefs[Keys.MATURE_CREATOR_MODE] = false
            }
        }
    }

    suspend fun setMatureCreatorMode(enabled: Boolean) {
        context.nexvoroDataStore.edit { prefs ->
            prefs[Keys.MATURE_CREATOR_MODE] = enabled
        }
    }

    suspend fun recordAiUsage() {
        val today = todayStamp()
        context.nexvoroDataStore.edit { prefs ->
            val current = if (prefs[Keys.USAGE_DATE] == today) prefs[Keys.AI_USED_TODAY] ?: 0 else 0
            prefs[Keys.USAGE_DATE] = today
            prefs[Keys.AI_USED_TODAY] = current + 1
        }
    }

    suspend fun recordShortsExport() {
        val today = todayStamp()
        context.nexvoroDataStore.edit { prefs ->
            val current = if (prefs[Keys.USAGE_DATE] == today) prefs[Keys.SHORTS_USED_TODAY] ?: 0 else 0
            prefs[Keys.USAGE_DATE] = today
            prefs[Keys.SHORTS_USED_TODAY] = current + 1
        }
    }

    suspend fun saveYouTubeChannelMeta(channelId: String, channelTitle: String) {
        context.nexvoroDataStore.edit { prefs ->
            prefs[Keys.YT_CHANNEL_ID] = channelId
            prefs[Keys.YT_CHANNEL_TITLE] = channelTitle
        }
    }

    suspend fun saveVerifiedGoogleAccount(email: String, displayName: String, photoUrl: String) {
        context.nexvoroDataStore.edit { prefs ->
            prefs[Keys.SIGNED_IN_EMAIL] = email.trim()
            prefs[Keys.SIGNED_IN_NAME] = displayName.trim()
            prefs[Keys.SIGNED_IN_PHOTO] = photoUrl.trim()
        }
    }

    suspend fun clearYouTubeSession() {
        context.nexvoroDataStore.edit { prefs ->
            prefs.remove(Keys.YT_CHANNEL_ID)
            prefs.remove(Keys.YT_CHANNEL_TITLE)
            prefs.remove(Keys.SIGNED_IN_EMAIL)
            prefs.remove(Keys.SIGNED_IN_NAME)
            prefs.remove(Keys.SIGNED_IN_PHOTO)
        }
    }

    suspend fun saveAppLockConfig(enabled: Boolean, pinHash: String, useDeviceCredential: Boolean) {
        context.nexvoroDataStore.edit { prefs ->
            prefs[Keys.APP_LOCK_ENABLED] = enabled
            prefs[Keys.APP_LOCK_PIN_HASH] = pinHash
            prefs[Keys.APP_LOCK_USE_DEVICE] = useDeviceCredential
        }
    }

    suspend fun disableAppLock() {
        context.nexvoroDataStore.edit { prefs ->
            prefs[Keys.APP_LOCK_ENABLED] = false
            prefs.remove(Keys.APP_LOCK_PIN_HASH)
        }
    }
}
