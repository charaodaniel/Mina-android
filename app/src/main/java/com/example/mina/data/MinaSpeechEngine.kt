package com.example.mina.data

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import java.util.Locale

class MinaSpeechEngine(
    private val context: Context,
    private val onTtsReady: () -> Unit = {},
    private val onSpeakingStateChange: (Boolean) -> Unit = {}
) {
    private val tag = "MinaSpeechEngine"
    private var textToSpeech: TextToSpeech? = null
    private var isTtsInitialized = false
    private var speechRecognizer: SpeechRecognizer? = null

    init {
        initTts()
        initStt()
    }

    private fun initTts() {
        textToSpeech = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val localePtBr = Locale("pt", "BR")
                val langResult = textToSpeech?.setLanguage(localePtBr)
                if (langResult != TextToSpeech.LANG_MISSING_DATA && langResult != TextToSpeech.LANG_NOT_SUPPORTED) {
                    // Youthful and feminine melodic pitch and rate
                    textToSpeech?.setPitch(1.28f)
                    textToSpeech?.setSpeechRate(1.05f)

                    // Find and select female Portuguese voice if installed on device
                    try {
                        val availableVoices = textToSpeech?.voices
                        val femaleVoice = availableVoices?.firstOrNull { voice ->
                            voice.locale.language == "pt" &&
                                (voice.name.contains("female", ignoreCase = true) ||
                                    voice.name.contains("pt-br-x-", ignoreCase = true) ||
                                    voice.features.any { it.contains("female", ignoreCase = true) })
                        }
                        if (femaleVoice != null) {
                            textToSpeech?.voice = femaleVoice
                        }
                    } catch (e: Exception) {
                        Log.w(tag, "Could not set custom voice: ${e.message}")
                    }

                    isTtsInitialized = true
                    onTtsReady()
                }
            } else {
                Log.e(tag, "TTS initialization failed with code: $status")
            }
        }

        textToSpeech?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                onSpeakingStateChange(true)
            }

            override fun onDone(utteranceId: String?) {
                onSpeakingStateChange(false)
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                onSpeakingStateChange(false)
            }
        })
    }

    private fun initStt() {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context)
        }
    }

    fun speak(text: String, utteranceId: String = "mina_${System.currentTimeMillis()}") {
        if (!isTtsInitialized || text.isBlank()) return
        textToSpeech?.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
    }

    fun stopSpeaking() {
        textToSpeech?.stop()
        onSpeakingStateChange(false)
    }

    fun startListening(
        onResult: (String) -> Unit,
        onPartial: (String) -> Unit = {},
        onError: (Int) -> Unit = {},
        onListeningStateChange: (Boolean) -> Unit = {}
    ) {
        if (speechRecognizer == null) {
            onError(SpeechRecognizer.ERROR_CLIENT)
            return
        }
        stopSpeaking()

        speechRecognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                onListeningStateChange(true)
            }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                onListeningStateChange(false)
            }
            override fun onError(error: Int) {
                onListeningStateChange(false)
                onError(error)
            }
            override fun onResults(results: Bundle?) {
                onListeningStateChange(false)
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val spoken = matches?.firstOrNull().orEmpty()
                if (spoken.isNotBlank()) {
                    onResult(spoken)
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {
                val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val partial = matches?.firstOrNull().orEmpty()
                if (partial.isNotBlank()) {
                    onPartial(partial)
                }
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }
        speechRecognizer?.startListening(intent)
    }

    fun stopListening() {
        speechRecognizer?.stopListening()
    }

    fun destroy() {
        textToSpeech?.stop()
        textToSpeech?.shutdown()
        speechRecognizer?.destroy()
    }
}
