package com.example.mina.data

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import java.util.Locale

data class VoicePresetConfig(
    val pitch: Float,
    val speed: Float
)

data class TtsVoiceOption(
    val id: String,
    val displayLabel: String,
    val localeLabel: String,
    val isFemaleHint: Boolean,
    val requiresNetwork: Boolean
)

class MinaSpeechEngine(
    private val context: Context,
    private var pitch: Float = DEFAULT_PITCH,
    private var speechRate: Float = DEFAULT_SPEED,
    private var selectedVoiceName: String = "",
    private val onTtsReady: () -> Unit = {},
    private val onSpeakingStateChange: (Boolean) -> Unit = {}
) {
    private val tag = "MinaSpeechEngine"
    private val mainHandler = Handler(Looper.getMainLooper())
    private var textToSpeech: TextToSpeech? = null
    @Volatile
    var isTtsInitialized: Boolean = false
        private set
    private var pendingSpeech: Triple<String, String, (() -> Unit)?>? = null
    private val utteranceDoneCallbacks = java.util.concurrent.ConcurrentHashMap<String, () -> Unit>()
    private var speechRecognizer: SpeechRecognizer? = null
    private var isDestroyed = false

    init {
        initTts()
        initStt()
    }

    private fun postToMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post(block)
        }
    }

    private fun initTts() {
        val engine = TextToSpeech(context.applicationContext) { status ->
            if (isDestroyed) return@TextToSpeech
            if (status == TextToSpeech.SUCCESS) {
                val tts = textToSpeech ?: return@TextToSpeech
                val localePtBr = Locale("pt", "BR")
                val langResult = tts.setLanguage(localePtBr)
                if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                    // Fallback to generic Portuguese if pt-BR pack is missing
                    tts.setLanguage(Locale("pt"))
                }
                // Select voice BEFORE pitch/rate because some OEM engines reset them when voice changes
                applyPreferredVoice(tts)
                applyVoiceParameters(tts)
                isTtsInitialized = true

                val queued = pendingSpeech
                pendingSpeech = null
                postToMain {
                    if (!isDestroyed) {
                        onTtsReady()
                        if (queued != null) {
                            speak(queued.first, queued.second, queued.third)
                        }
                    }
                }
            } else {
                Log.e(tag, "TTS initialization failed with code: $status")
            }
        }
        textToSpeech = engine

        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                postToMain { if (!isDestroyed) onSpeakingStateChange(true) }
            }

            override fun onDone(utteranceId: String?) {
                val callback = utteranceId?.let { utteranceDoneCallbacks.remove(it) }
                postToMain {
                    if (!isDestroyed) {
                        onSpeakingStateChange(false)
                        callback?.invoke()
                    }
                }
            }

            @Suppress("DEPRECATION")
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                val callback = utteranceId?.let { utteranceDoneCallbacks.remove(it) }
                postToMain {
                    if (!isDestroyed) {
                        onSpeakingStateChange(false)
                        callback?.invoke()
                    }
                }
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                val callback = utteranceId?.let { utteranceDoneCallbacks.remove(it) }
                postToMain {
                    if (!isDestroyed) {
                        onSpeakingStateChange(false)
                        callback?.invoke()
                    }
                }
            }
        })
    }

    private fun scoreFemalePtVoice(voice: Voice): Int {
        val locale = voice.locale ?: return Int.MIN_VALUE
        if (!locale.language.equals("pt", ignoreCase = true)) return Int.MIN_VALUE

        val lowerName = voice.name.lowercase(Locale.ROOT)
        val features = voice.features.orEmpty().map { it.lowercase(Locale.ROOT) }
        val isExplicitMale = lowerName.contains("male") && !lowerName.contains("female") ||
            lowerName.contains("homem") ||
            lowerName.contains("masc") ||
            features.any { (it.contains("male") && !it.contains("female")) || it.contains("homem") }
        if (isExplicitMale) return Int.MIN_VALUE

        var score = 0
        if (locale.country.equals("BR", ignoreCase = true)) score += 100
        if (!voice.isNetworkConnectionRequired) score += 25

        val isKnownFemale = lowerName.contains("female") ||
            lowerName.contains("mulher") ||
            lowerName.contains("pt-br-x-yfd") ||
            lowerName.contains("pt-br-x-jab") ||
            lowerName.contains("pt-br-x-jfb") ||
            lowerName.contains("pt-br-x-afs") ||
            lowerName.contains("pt-br-x-pte") ||
            features.any { it.contains("female") }
        if (isKnownFemale) score += 60

        score += when (voice.quality) {
            Voice.QUALITY_VERY_HIGH -> 30
            Voice.QUALITY_HIGH -> 20
            Voice.QUALITY_NORMAL -> 10
            else -> 0
        }
        return score
    }

    private fun selectBestFemaleVoice(tts: TextToSpeech) {
        try {
            val bestVoice = tts.voices
                ?.mapNotNull { voice ->
                    val score = scoreFemalePtVoice(voice)
                    if (score == Int.MIN_VALUE) null else voice to score
                }
                ?.maxByOrNull { it.second }
                ?.first

            if (bestVoice != null) {
                tts.voice = bestVoice
                Log.d(tag, "Selected youthful female voice: ${bestVoice.name} (${bestVoice.locale})")
            }
        } catch (e: Exception) {
            Log.w(tag, "Could not select female voice: ${e.message}")
        }
    }

    private fun applyPreferredVoice(tts: TextToSpeech) {
        if (selectedVoiceName.isNotBlank()) {
            val chosen = runCatching {
                tts.voices?.firstOrNull { it.name == selectedVoiceName }
            }.getOrNull()
            if (chosen != null) {
                runCatching { tts.voice = chosen }
                Log.d(tag, "Applied user-selected voice: ${chosen.name} (${chosen.locale})")
                return
            }
        }
        selectBestFemaleVoice(tts)
    }

    fun getAvailableVoices(): List<TtsVoiceOption> {
        val tts = textToSpeech ?: return emptyList()
        if (!isTtsInitialized) return emptyList()
        return runCatching {
            val rawVoices = tts.voices.orEmpty()
                .filter { it.locale?.language.equals("pt", ignoreCase = true) }
                .sortedWith(
                    compareByDescending<Voice> { it.locale?.country.equals("BR", ignoreCase = true) }
                        .thenByDescending { scoreFemalePtVoice(it) }
                        .thenBy { it.name }
                )
            rawVoices.mapIndexed { index, voice ->
                val lower = voice.name.lowercase(Locale.ROOT)
                val femaleHint = scoreFemalePtVoice(voice) > 0 && (
                    lower.contains("female") ||
                        lower.contains("mulher") ||
                        lower.contains("yfd") ||
                        lower.contains("jab") ||
                        lower.contains("jfb") ||
                        lower.contains("afs") ||
                        lower.contains("pte")
                    )
                val country = if (voice.locale?.country.equals("BR", ignoreCase = true)) "BR" else "PT"
                val shortTag = voice.name.substringAfterLast("-").take(6).uppercase(Locale.ROOT)
                val qualityTag = if (voice.quality >= Voice.QUALITY_HIGH) "Alta" else "Padrão"
                TtsVoiceOption(
                    id = voice.name,
                    displayLabel = "Voz ${index + 1} ($country • $shortTag) • $qualityTag",
                    localeLabel = voice.locale?.displayName ?: country,
                    isFemaleHint = femaleHint,
                    requiresNetwork = voice.isNetworkConnectionRequired
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun applyVoiceParameters(tts: TextToSpeech? = textToSpeech) {
        // Youthful melodic timbre: pitch ~1.22f-1.38f creates a sweet feminine 22-year-old voice
        tts?.setPitch(pitch.coerceIn(MIN_PITCH, MAX_PITCH))
        tts?.setSpeechRate(speechRate.coerceIn(MIN_SPEED, MAX_SPEED))
    }

    fun updateVoiceConfig(newPitch: Float, newRate: Float, newVoiceName: String = selectedVoiceName) {
        pitch = newPitch.coerceIn(MIN_PITCH, MAX_PITCH)
        speechRate = newRate.coerceIn(MIN_SPEED, MAX_SPEED)
        val voiceChanged = selectedVoiceName != newVoiceName
        selectedVoiceName = newVoiceName
        if (isTtsInitialized) {
            if (voiceChanged) {
                textToSpeech?.let { applyPreferredVoice(it) }
            }
            applyVoiceParameters()
        }
    }

    fun applyPreset(presetName: String) {
        val config = presetConfig(presetName)
        updateVoiceConfig(config.pitch, config.speed)
    }

    fun speak(
        text: String,
        utteranceId: String = "mina_${System.currentTimeMillis()}",
        onComplete: (() -> Unit)? = null
    ) {
        if (isDestroyed || text.isBlank()) return
        val speechClean = cleanTextForSpeech(text)
        if (speechClean.isBlank()) {
            onComplete?.invoke()
            return
        }

        if (!isTtsInitialized) {
            pendingSpeech = Triple(speechClean, utteranceId, onComplete)
            return
        }

        utteranceDoneCallbacks.clear()
        if (onComplete != null) {
            utteranceDoneCallbacks[utteranceId] = onComplete
        }
        val maxLen = runCatching { TextToSpeech.getMaxSpeechInputLength() }.getOrDefault(4000)
        val safeText = if (speechClean.length > maxLen) speechClean.take(maxLen) else speechClean
        applyVoiceParameters()
        textToSpeech?.speak(safeText, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
    }

    fun testVoice(sampleText: String = "Oi meu amor! Esta é a minha voz jovem e doce para conversar com você ♡ O que achou?") {
        speak(sampleText, "mina_test_voice_${System.currentTimeMillis()}")
    }

    fun stopSpeaking() {
        pendingSpeech = null
        utteranceDoneCallbacks.clear()
        textToSpeech?.stop()
        postToMain { if (!isDestroyed) onSpeakingStateChange(false) }
    }

    private fun initStt() {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context)
        }
    }

    fun startListening(
        onResult: (String) -> Unit,
        onPartial: (String) -> Unit = {},
        onError: (Int) -> Unit = {},
        onListeningStateChange: (Boolean) -> Unit = {}
    ) {
        if (isDestroyed) return
        if (speechRecognizer == null) {
            initStt()
        }
        if (speechRecognizer == null) {
            onError(SpeechRecognizer.ERROR_CLIENT)
            return
        }
        stopSpeaking()
        runCatching { speechRecognizer?.cancel() }

        speechRecognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                postToMain { if (!isDestroyed) onListeningStateChange(true) }
            }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                postToMain { if (!isDestroyed) onListeningStateChange(false) }
            }
            override fun onError(error: Int) {
                postToMain {
                    if (!isDestroyed) {
                        onListeningStateChange(false)
                        onError(error)
                    }
                }
            }
            override fun onResults(results: Bundle?) {
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val spoken = matches?.firstOrNull().orEmpty()
                postToMain {
                    if (!isDestroyed) {
                        onListeningStateChange(false)
                        if (spoken.isNotBlank()) onResult(spoken)
                    }
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {
                val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val partial = matches?.firstOrNull().orEmpty()
                if (partial.isNotBlank()) {
                    postToMain { if (!isDestroyed) onPartial(partial) }
                }
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra("android.speech.extra.MASK_OFFENSIVE_WORDS", false)
            putExtra("android.speech.extra.PROFANITY_FILTER", false)
        }
        speechRecognizer?.startListening(intent)
    }

    fun stopListening() {
        speechRecognizer?.stopListening()
    }

    fun cancelListening() {
        speechRecognizer?.cancel()
    }

    fun destroy() {
        if (isDestroyed) return
        isDestroyed = true
        pendingSpeech = null
        utteranceDoneCallbacks.clear()
        isTtsInitialized = false
        mainHandler.removeCallbacksAndMessages(null)
        textToSpeech?.stop()
        textToSpeech?.shutdown()
        textToSpeech = null
        speechRecognizer?.cancel()
        speechRecognizer?.destroy()
        speechRecognizer = null
    }

    companion object {
        const val MIN_PITCH = 0.5f
        const val MAX_PITCH = 2.0f
        const val MIN_SPEED = 0.6f
        const val MAX_SPEED = 1.6f
        const val DEFAULT_PITCH = 1.32f
        const val DEFAULT_SPEED = 1.05f

        private val URL_REGEX = Regex("https?://\\S+")
        private val ACTION_REGEX = Regex("\\*[^*]+\\*")
        private val BRACKET_STAGE_REGEX = Regex("\\[[^\\]]+\\]")
        private val MARKDOWN_CHARS_REGEX = Regex("[*_#~`>|]+")
        private val EMOJI_AND_SYMBOLS_REGEX = Regex("[\\p{So}\\p{Cs}\\uFE00-\\uFE0F\\u200D]+")
        private val WHITESPACE_REGEX = Regex("\\s+")
        private val SPACE_BEFORE_PUNCT_REGEX = Regex("\\s+([,.!?;:])")

        fun presetConfig(presetName: String): VoicePresetConfig = when (presetName) {
            "Jovem & Doce" -> VoicePresetConfig(pitch = 1.32f, speed = 1.05f)
            "Suave & Romântica" -> VoicePresetConfig(pitch = 1.22f, speed = 0.98f)
            "Alegre & Atrevida" -> VoicePresetConfig(pitch = 1.38f, speed = 1.10f)
            "Natural" -> VoicePresetConfig(pitch = 1.05f, speed = 1.00f)
            else -> VoicePresetConfig(pitch = DEFAULT_PITCH, speed = DEFAULT_SPEED)
        }

        fun cleanTextForSpeech(raw: String): String {
            return raw
                .replace(URL_REGEX, " ")
                // Unpack bold markdown first so emphasized words are spoken naturally
                .replace("**", " ")
                // Strip roleplay stage directions like *sorri* or [risos]
                .replace(ACTION_REGEX, " ")
                .replace(BRACKET_STAGE_REGEX, " ")
                // Strip emojis, pictographs, hearts, variation selectors, and ZWJ sequences
                .replace(EMOJI_AND_SYMBOLS_REGEX, " ")
                // Strip leftover markdown characters
                .replace(MARKDOWN_CHARS_REGEX, " ")
                // Collapse spaces and tidy punctuation spacing
                .replace(WHITESPACE_REGEX, " ")
                .replace(SPACE_BEFORE_PUNCT_REGEX, "$1")
                .trim()
        }

        fun describeSttError(errorCode: Int): String = when (errorCode) {
            SpeechRecognizer.ERROR_AUDIO -> "Erro ao capturar áudio do microfone."
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Permissão de microfone necessária."
            SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                "Sem conexão para reconhecer a fala. Tente novamente ou digite."
            SpeechRecognizer.ERROR_NO_MATCH -> "Não entendi o que você disse. Pode repetir?"
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Não ouvi nenhuma fala. Toque no microfone e tente de novo."
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "O microfone está ocupado. Aguarde um instante."
            SpeechRecognizer.ERROR_CLIENT ->
                "Reconhecimento de voz indisponível neste aparelho. Use o teclado ao lado."
            else -> "Não consegui captar o áudio (código $errorCode). Tente de novo ou digite."
        }
    }
}
