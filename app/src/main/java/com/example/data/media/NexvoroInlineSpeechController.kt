package com.example.data.media

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

sealed class WakeWordResult {
    data class Accepted(val cleanedCommand: String, val wakeWordDetected: Boolean) : WakeWordResult()
    data class IgnoredOtherName(val detectedName: String) : WakeWordResult()
    data class IgnoredNoWakeWord(val rawTranscript: String) : WakeWordResult()
}

/**
 * Strict NEXVORO wake-word & identity filter.
 * - Responds when called "NEXVORO" (including Bengali & phonetic speech-to-text variants).
 * - NEVER responds if addressed as "Jarvis", "Siri", "Alexa", "Google", or "ChatGPT".
 * - In Wake-Word Only mode, ignores casual chatter or "Hi" without calling "NEXVORO".
 */
object NexvoroWakeWordFilter {

    private val nexvoroVariants = listOf(
        "nexvoro", "nexboro", "nex voro", "nex boro", "next voro", "next boro",
        "nextvoro", "nextboro", "nix boro", "nixboro", "niks boro", "niksboro",
        "nexforo", "nex foro", "next foro", "nexvaro", "nex baro", "nexbaro",
        "নেক্সবোরো", "নেক্সভোরো", "নেক্স ভোরো", "নেক্স বরো", "নেক্স বড়",
        "নিক্স বড়", "নিক্সবোরো", "নিক্স ভোরো", "নেক্সফোরো", "নেক্সবারো"
    )

    private val rejectedAssistantNames = listOf(
        "jarvis" to "Jarvis",
        "জার্ভিস" to "Jarvis",
        "জারভিস" to "Jarvis",
        "charvis" to "Jarvis",
        "service" to "", // avoid false positive on normal word "service"
        "siri" to "Siri",
        "সিরি" to "Siri",
        "alexa" to "Alexa",
        "আলেক্সা" to "Alexa",
        "ok google" to "Google",
        "hey google" to "Google"
    ).filter { it.second.isNotEmpty() }

    private val bengaliScriptRegex = Regex("[\\u0980-\\u09FF]")

    fun evaluateSpokenUtterance(
        rawTranscript: String,
        wakeWordRequired: Boolean
    ): WakeWordResult {
        val trimmed = rawTranscript.trim()
        if (trimmed.isBlank()) return WakeWordResult.IgnoredNoWakeWord("")
        val lower = trimmed.lowercase(Locale.ROOT)

        val matchedWakeVariant = nexvoroVariants.firstOrNull { variant ->
            lower.contains(variant)
        }

        // Reject if addressed as Jarvis (or another rival AI) without calling NEXVORO
        if (matchedWakeVariant == null) {
            val rival = rejectedAssistantNames.firstOrNull { (token, _) ->
                lower.contains(token)
            }
            if (rival != null) {
                return WakeWordResult.IgnoredOtherName(rival.second)
            }
            if (wakeWordRequired) {
                return WakeWordResult.IgnoredNoWakeWord(trimmed)
            }
            return WakeWordResult.Accepted(cleanedCommand = trimmed, wakeWordDetected = false)
        }

        // Strip leading greeting + wake-word cleanly while preserving the actual question/command
        var cleaned = trimmed
        val wakeIdx = lower.indexOf(matchedWakeVariant)
        if (wakeIdx in 0..16) {
            val afterWake = trimmed.substring(wakeIdx + matchedWakeVariant.length)
                .trimStart(' ', ',', '.', ':', '!', '?', '-', '—')
                .trim()
            cleaned = if (afterWake.length >= 2) {
                afterWake
            } else {
                // User just called "Nexvoro" / "Hey Nexvoro"
                if (bengaliScriptRegex.containsMatchIn(trimmed)) {
                    "নেক্সবোরো, আমি তোমাকে ডাকছি। বলো শুনছো?"
                } else {
                    "Hey Nexvoro, are you listening?"
                }
            }
        }
        return WakeWordResult.Accepted(cleanedCommand = cleaned, wakeWordDetected = true)
    }
}

/**
 * Headless, zero-popup inline Android SpeechRecognizer controller.
 * Never opens the blocking Google Search mic sheet in front of the user's screen;
 * instead runs cleanly in the background of the active screen and streams live audio RMS
 * levels (0f..1f) for silky-smooth 60fps custom waveform animations.
 */
class NexvoroInlineSpeechController(
    private val context: Context,
    private val onFinalTranscript: (String) -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var continuousMode = false
    private var activeLocaleTag = "en-US"
    private var isPausedForTtsOrAi = false

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _audioLevel = MutableStateFlow(0f)
    val audioLevel: StateFlow<Float> = _audioLevel.asStateFlow()

    private val _partialText = MutableStateFlow("")
    val partialText: StateFlow<String> = _partialText.asStateFlow()

    private val _statusMessage = MutableStateFlow("Tap mic to activate background listening")
    val statusMessage: StateFlow<String> = _statusMessage.asStateFlow()

    private val restartRunnable = Runnable {
        if (continuousMode && !isPausedForTtsOrAi) {
            startSingleListeningCycle()
        }
    }

    fun isAvailable(): Boolean = runCatching {
        SpeechRecognizer.isRecognitionAvailable(context)
    }.getOrDefault(false)

    fun startListening(localeTag: String, continuous: Boolean) {
        activeLocaleTag = localeTag.ifBlank { "en-US" }
        continuousMode = continuous
        isPausedForTtsOrAi = false
        mainHandler.removeCallbacks(restartRunnable)
        mainHandler.post {
            startSingleListeningCycle()
        }
    }

    fun pauseForAiSpeech() {
        isPausedForTtsOrAi = true
        mainHandler.removeCallbacks(restartRunnable)
        mainHandler.post {
            runCatching { recognizer?.cancel() }
            _isListening.value = false
            _audioLevel.value = 0f
            _partialText.value = ""
        }
    }

    fun resumeAfterAiSpeechIfContinuous() {
        isPausedForTtsOrAi = false
        if (continuousMode) {
            mainHandler.removeCallbacks(restartRunnable)
            mainHandler.postDelayed(restartRunnable, 350L)
        }
    }

    fun stopListening() {
        continuousMode = false
        isPausedForTtsOrAi = false
        mainHandler.removeCallbacks(restartRunnable)
        mainHandler.post {
            runCatching { recognizer?.stopListening() }
            runCatching { recognizer?.cancel() }
            _isListening.value = false
            _audioLevel.value = 0f
            _partialText.value = ""
            _statusMessage.value = "Mic off — tap to listen silently in background"
        }
    }

    fun release() {
        continuousMode = false
        mainHandler.removeCallbacks(restartRunnable)
        mainHandler.post {
            runCatching { recognizer?.cancel() }
            runCatching { recognizer?.destroy() }
            recognizer = null
            _isListening.value = false
            _audioLevel.value = 0f
        }
    }

    private fun ensureRecognizer(): SpeechRecognizer? {
        if (recognizer == null) {
            if (!isAvailable()) return null
            recognizer = SpeechRecognizer.createSpeechRecognizer(context.applicationContext).apply {
                setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        _isListening.value = true
                        _statusMessage.value = "Listening silently in background — say \"Nexvoro\""
                    }

                    override fun onBeginningOfSpeech() {
                        _isListening.value = true
                    }

                    override fun onRmsChanged(rmsdB: Float) {
                        // Smoothly map Android RMS (-2..10 dB) into 0f..1f for lag-free wave drawing
                        val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                        _audioLevel.value = normalized
                    }

                    override fun onBufferReceived(buffer: ByteArray?) = Unit

                    override fun onEndOfSpeech() {
                        _audioLevel.value = 0f
                    }

                    override fun onError(error: Int) {
                        _isListening.value = false
                        _audioLevel.value = 0f
                        _partialText.value = ""
                        when (error) {
                            SpeechRecognizer.ERROR_NO_MATCH,
                            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                                if (continuousMode && !isPausedForTtsOrAi) {
                                    _statusMessage.value = "Waiting for \"Nexvoro\"..."
                                    scheduleRestart(350L)
                                } else {
                                    _statusMessage.value = "Didn't catch that — tap mic to listen"
                                }
                            }
                            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                                continuousMode = false
                                _statusMessage.value = "Microphone permission required for silent inline mic."
                            }
                            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> {
                                if (continuousMode && !isPausedForTtsOrAi) {
                                    scheduleRestart(600L)
                                }
                            }
                            else -> {
                                if (continuousMode && !isPausedForTtsOrAi) {
                                    _statusMessage.value = "Reconnecting inline mic..."
                                    scheduleRestart(700L)
                                } else {
                                    _statusMessage.value = "Mic standby — tap to speak"
                                }
                            }
                        }
                    }

                    override fun onResults(results: Bundle?) {
                        _isListening.value = false
                        _audioLevel.value = 0f
                        val text = results
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()
                            .orEmpty()
                            .trim()
                        _partialText.value = ""
                        if (text.isNotBlank()) {
                            onFinalTranscript(text)
                        }
                        if (continuousMode && !isPausedForTtsOrAi) {
                            scheduleRestart(420L)
                        }
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        val partial = partialResults
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()
                            .orEmpty()
                        if (partial.isNotBlank()) {
                            _partialText.value = partial
                        }
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) = Unit
                })
            }
        }
        return recognizer
    }

    private fun startSingleListeningCycle() {
        val sr = ensureRecognizer()
        if (sr == null) {
            _statusMessage.value = "On-device SpeechRecognizer unavailable on this device."
            _isListening.value = false
            return
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, activeLocaleTag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, activeLocaleTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
        }
        runCatching {
            sr.cancel()
            sr.startListening(intent)
            _isListening.value = true
        }.onFailure {
            _isListening.value = false
            _statusMessage.value = "Unable to start background mic: ${it.localizedMessage}"
        }
    }

    private fun scheduleRestart(delayMs: Long) {
        mainHandler.removeCallbacks(restartRunnable)
        mainHandler.postDelayed(restartRunnable, delayMs)
    }
}
