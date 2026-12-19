package com.example.mina.data

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log

data class WakePhraseMatch(
    val wakePhrase: String,
    val trailingCommand: String
)

enum class WakeListenerMode {
    IDLE,
    LISTENING_WAKE,
    LISTENING_COMMAND,
    PAUSED
}

/**
 * In-app continuous wake-word listener for "Ei Mina" powered by Android SpeechRecognizer.
 * Runs strictly while opt-in is enabled and the app is in the foreground (never records secretly
 * in the background or during active voice calls / TTS playback).
 */
class MinaWakeWordManager(
    context: Context,
    private val onWakeDetected: (trailingCommand: String) -> Unit,
    private val onModeChanged: (WakeListenerMode) -> Unit = {},
    private val onPartialTranscript: (String) -> Unit = {},
    private val onUnavailable: (String) -> Unit = {}
) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var isActive = false
    private var isPaused = false
    private var awaitingCommand = false
    private var consecutiveFatalErrors = 0
    private var isDestroyed = false

    private val restartRunnable = Runnable {
        if (isActive && !isPaused && !isDestroyed) {
            beginListeningCycle()
        }
    }

    fun start() {
        if (isDestroyed) return
        if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
            onUnavailable("Reconhecimento de voz indisponível neste aparelho.")
            onModeChanged(WakeListenerMode.IDLE)
            return
        }
        isActive = true
        isPaused = false
        consecutiveFatalErrors = 0
        if (recognizer == null) {
            recognizer = runCatching { SpeechRecognizer.createSpeechRecognizer(appContext) }.getOrNull()
        }
        if (recognizer == null) {
            isActive = false
            onUnavailable("Não foi possível iniciar o microfone para \"Ei Mina\".")
            onModeChanged(WakeListenerMode.IDLE)
            return
        }
        mainHandler.removeCallbacks(restartRunnable)
        beginListeningCycle()
    }

    fun pause() {
        isPaused = true
        mainHandler.removeCallbacks(restartRunnable)
        runCatching { recognizer?.cancel() }
        if (isActive) {
            onModeChanged(WakeListenerMode.PAUSED)
        }
    }

    fun resume() {
        if (!isActive || isDestroyed) return
        isPaused = false
        awaitingCommand = false
        mainHandler.removeCallbacks(restartRunnable)
        mainHandler.postDelayed(restartRunnable, 450L)
    }

    /**
     * Switches immediately into direct command capture right after Mina greets the user.
     */
    fun listenForFollowUpCommand() {
        if (!isActive || isDestroyed) return
        isPaused = false
        awaitingCommand = true
        mainHandler.removeCallbacks(restartRunnable)
        runCatching { recognizer?.cancel() }
        mainHandler.postDelayed(restartRunnable, 220L)
    }

    fun stop() {
        isActive = false
        isPaused = false
        awaitingCommand = false
        mainHandler.removeCallbacks(restartRunnable)
        runCatching { recognizer?.cancel() }
        onModeChanged(WakeListenerMode.IDLE)
    }

    fun destroy() {
        if (isDestroyed) return
        isDestroyed = true
        isActive = false
        mainHandler.removeCallbacksAndMessages(null)
        runCatching {
            recognizer?.cancel()
            recognizer?.destroy()
        }
        recognizer = null
    }

    private fun beginListeningCycle() {
        val sr = recognizer ?: return
        if (!isActive || isPaused || isDestroyed) return

        val capturingCommand = awaitingCommand
        onModeChanged(
            if (capturingCommand) WakeListenerMode.LISTENING_COMMAND else WakeListenerMode.LISTENING_WAKE
        )

        sr.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                consecutiveFatalErrors = 0
            }

            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onEvent(eventType: Int, params: Bundle?) {}

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                if (partial.isNotBlank() && capturingCommand) {
                    onPartialTranscript(partial)
                }
            }

            override fun onResults(results: Bundle?) {
                val candidates = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    .orEmpty()
                val best = candidates.firstOrNull().orEmpty().trim()
                if (capturingCommand) {
                    awaitingCommand = false
                    if (best.isNotBlank()) {
                        onWakeDetected(best)
                    } else {
                        scheduleRestart(600L)
                    }
                    return
                }

                val match = candidates.firstNotNullOfOrNull { parseWakePhrase(it) }
                if (match != null) {
                    onWakeDetected(match.trailingCommand)
                } else {
                    scheduleRestart(350L)
                }
            }

            override fun onError(error: Int) {
                when (error) {
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                        stop()
                        onUnavailable("Permissão de microfone necessária para o \"Ei Mina\".")
                    }
                    SpeechRecognizer.ERROR_CLIENT -> {
                        consecutiveFatalErrors += 1
                        if (consecutiveFatalErrors >= 4) {
                            stop()
                            onUnavailable("Escuta \"Ei Mina\" pausada: serviço de voz indisponível.")
                        } else {
                            scheduleRestart(1400L)
                        }
                    }
                    SpeechRecognizer.ERROR_NO_MATCH,
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                        if (capturingCommand) {
                            awaitingCommand = false
                        }
                        scheduleRestart(500L)
                    }
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> {
                        scheduleRestart(1200L)
                    }
                    else -> {
                        Log.d(TAG, "Wake listener transient error: $error")
                        scheduleRestart(1100L)
                    }
                }
            }
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra("android.speech.extra.MASK_OFFENSIVE_WORDS", false)
            putExtra("android.speech.extra.PROFANITY_FILTER", false)
        }
        try {
            sr.startListening(intent)
        } catch (e: Exception) {
            Log.w(TAG, "Could not start wake listening: ${e.message}")
            scheduleRestart(1200L)
        }
    }

    private fun scheduleRestart(delayMs: Long) {
        if (!isActive || isPaused || isDestroyed) return
        mainHandler.removeCallbacks(restartRunnable)
        mainHandler.postDelayed(restartRunnable, delayMs)
    }

    companion object {
        private const val TAG = "MinaWakeWord"

        private val wakePatterns: List<Regex> = listOf(
            Regex("^(?:ei|ey|hey|oi|e ai|eai|o)\\s+mina\\b[,.!?\\s]*(.*)$", RegexOption.IGNORE_CASE),
            Regex("\\b(ei mina|hey mina|e ai mina|eai mina)\\b[,.!?\\s]*(.*)$", RegexOption.IGNORE_CASE)
        )

        /**
         * Matches "Ei Mina" (plus natural PT-BR variants like "Hey Mina" / "E aí Mina")
         * and returns the trailing command spoken in the same breath, if any.
         */
        fun parseWakePhrase(rawTranscript: String): WakePhraseMatch? {
            val cleaned = rawTranscript.trim()
            if (cleaned.isBlank()) return null

            val normalized = MinaManualKnowledge.normalize(cleaned)
            val startMatch = wakePatterns[0].find(normalized)
            if (startMatch != null) {
                val trailingNorm = startMatch.groupValues.getOrNull(1).orEmpty().trim()
                val trailingOriginal = extractTrailingPreserveAccents(cleaned, trailingNorm)
                return WakePhraseMatch(
                    wakePhrase = "Ei Mina",
                    trailingCommand = trailingOriginal
                )
            }

            val midMatch = wakePatterns[1].find(normalized)
            if (midMatch != null) {
                val trailingNorm = midMatch.groupValues.getOrNull(2).orEmpty().trim()
                val trailingOriginal = extractTrailingPreserveAccents(cleaned, trailingNorm)
                return WakePhraseMatch(
                    wakePhrase = "Ei Mina",
                    trailingCommand = trailingOriginal
                )
            }

            return null
        }

        private fun extractTrailingPreserveAccents(original: String, trailingNorm: String): String {
            if (trailingNorm.isBlank()) return ""
            val afterKeyword = Regex("(?:ei|ey|hey|oi|e\\s*a[ií]|ô|o)\\s+mina\\b[,.:;!?\\s]*", RegexOption.IGNORE_CASE)
                .split(original, limit = 2)
                .getOrNull(1)
                ?.trim()
                .orEmpty()
            return if (afterKeyword.isNotBlank()) afterKeyword else trailingNorm
        }
    }
}
