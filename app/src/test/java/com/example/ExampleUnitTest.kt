package com.example

import com.example.data.local.AspectRatioMode
import com.example.data.local.ColorGradePreset
import com.example.data.local.CommentaryLanguage
import com.example.data.local.GameCategory
import com.example.data.local.NexvoroVoiceProfile
import com.example.data.local.UserSettings
import com.example.data.media.BuiltInMemeCatalog
import com.example.data.media.NexvoroWakeWordFilter
import com.example.data.media.SfxWaveType
import com.example.data.media.ThumbnailGlowTheme
import com.example.data.media.WakeWordResult
import com.example.data.media.formatFileSize
import com.example.data.media.formatTimecode
import com.example.ui.AppScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun formatTimecode_handlesSecondsMinutesAndHours() {
        assertEquals("00:00", formatTimecode(0L))
        assertEquals("01:05", formatTimecode(65_000L))
        assertEquals("30:00", formatTimecode(1_800_000L))
        assertEquals("1:00:00", formatTimecode(3_600_000L))
    }

    @Test
    fun formatFileSize_formatsMbAndGb() {
        assertEquals("0 MB", formatFileSize(0L))
        assertEquals("5.0 MB", formatFileSize(5L * 1024L * 1024L))
        assertEquals("2.00 GB", formatFileSize(2L * 1024L * 1024L * 1024L))
    }

    @Test
    fun allAppScreens_areDefinedWithUniqueRoutes() {
        assertEquals(24, AppScreen.entries.size)
        val uniqueRoutes = AppScreen.entries.map { it.routeId }.toSet()
        assertEquals(24, uniqueRoutes.size)
    }

    @Test
    fun builtInMemeCatalog_containsOriginalAnd18PlusPresets() {
        assertTrue(BuiltInMemeCatalog.presets.size >= 11)
        assertTrue(BuiltInMemeCatalog.presets.all { it.licenseNote.contains("Royalty-Free") })
        assertTrue(BuiltInMemeCatalog.presets.any { it.isMature18Plus && it.sfxWaveType == SfxWaveType.CENSOR_BLEEP })
    }

    @Test
    fun nexvoroWakeWordFilter_acceptsNexvoroAndRejectsJarvis() {
        val acceptedEn = NexvoroWakeWordFilter.evaluateSpokenUtterance("Hey Nexvoro what is the latest gaming news?", true)
        assertTrue(acceptedEn is WakeWordResult.Accepted)
        assertEquals("what is the latest gaming news?", (acceptedEn as WakeWordResult.Accepted).cleanedCommand)

        val acceptedBn = NexvoroWakeWordFilter.evaluateSpokenUtterance("নেক্সবোরো আজকের খবর বলো", true)
        assertTrue(acceptedBn is WakeWordResult.Accepted)

        val rejectedJarvis = NexvoroWakeWordFilter.evaluateSpokenUtterance("Hey Jarvis hi", false)
        assertTrue(rejectedJarvis is WakeWordResult.IgnoredOtherName)

        val rejectedJarvisBn = NexvoroWakeWordFilter.evaluateSpokenUtterance("জার্ভিস হ্যালো", true)
        assertTrue(rejectedJarvisBn is WakeWordResult.IgnoredOtherName)

        val ignoredCasual = NexvoroWakeWordFilter.evaluateSpokenUtterance("Hi hello", true)
        assertTrue(ignoredCasual is WakeWordResult.IgnoredNoWakeWord)
    }

    @Test
    fun voiceProfiles_includeMaleNaturalFemaleAndCustom() {
        val profiles = NexvoroVoiceProfile.entries
        assertTrue(profiles.contains(NexvoroVoiceProfile.DEEP_MALE))
        assertTrue(profiles.contains(NexvoroVoiceProfile.NATURAL_FEMALE))
        assertTrue(profiles.contains(NexvoroVoiceProfile.CREATOR_MALE))
        assertTrue(profiles.contains(NexvoroVoiceProfile.CUSTOM))
    }

    @Test
    fun creatorCategoriesAndLanguages_coverRequiredOptions() {
        val niches = GameCategory.entries.map { it.displayName }
        assertTrue(niches.any { it.contains("Vlogs") })
        assertTrue(niches.any { it.contains("Tech") })
        assertTrue(niches.any { it.contains("Shorts & Reels") })
        assertTrue(niches.any { it.contains("YouTube Live") })
        assertTrue(niches.any { it.contains("Comedy") })

        val langs = CommentaryLanguage.entries
        assertTrue(langs.contains(CommentaryLanguage.HINGLISH))
        assertTrue(langs.contains(CommentaryLanguage.BENGALI))
        assertTrue(langs.contains(CommentaryLanguage.ENGLISH))
        assertTrue(langs.contains(CommentaryLanguage.SPANISH))
        assertTrue(langs.contains(CommentaryLanguage.ARABIC))
    }

    @Test
    fun media3PresetsAndFreeTierLimits_areWithinSafeBounds() {
        assertTrue(ColorGradePreset.entries.all { it.contrast in -1f..1f && it.saturation in -100f..100f })
        assertEquals(9f / 16f, AspectRatioMode.VERTICAL_9_16.ratio, 0.001f)
        assertEquals(16f / 9f, AspectRatioMode.LANDSCAPE_16_9.ratio, 0.001f)
        assertTrue(ThumbnailGlowTheme.entries.size >= 4)
        assertTrue(UserSettings.FREE_DAILY_AI_LIMIT > 0)
        assertTrue(UserSettings.FREE_DAILY_SHORTS_LIMIT > 0)
    }
}
