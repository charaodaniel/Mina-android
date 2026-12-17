package com.example.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

private const val TAG = "MinaSpeechRecognizer"

class MinaSpeechRecognizer(
    private val context: Context,
    private val onFinalText: (String) -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _rmsAmplitude = MutableStateFlow(0f)
    val rmsAmplitude: StateFlow<Float> = _rmsAmplitude.asStateFlow()

    private val _partialText = MutableStateFlow("")
    val partialText: StateFlow<String> = _partialText.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _isSupported = MutableStateFlow(SpeechRecognizer.isRecognitionAvailable(context))
    val isSupported: StateFlow<Boolean> = _isSupported.asStateFlow()

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            _isListening.value = true
            _errorMessage.value = null
        }

        override fun onBeginningOfSpeech() {
            _isListening.value = true
        }

        override fun onRmsChanged(rmsdB: Float) {
            // Normalize dB (-2 to 10) into 0f..1f range for visualizer wave
            val norm = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
            _rmsAmplitude.value = norm
        }

        override fun onBufferReceived(buffer: ByteArray?) {}

        override fun onEndOfSpeech() {
            _isListening.value = false
            _rmsAmplitude.value = 0f
        }

        override fun onError(error: Int) {
            _isListening.value = false
            _rmsAmplitude.value = 0f
            val msg = when (error) {
                SpeechRecognizer.ERROR_AUDIO -> "Erro de captura de áudio."
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Permissão de microfone necessária."
                SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Falha de conexão no reconhecimento."
                SpeechRecognizer.ERROR_NO_MATCH -> null // Silêncio normal / sem fala
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> null // Silêncio atingido
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> {
                    resetRecognizer()
                    null
                }
                else -> "Reconhecimento encerrado ($error)."
            }
            if (msg != null) {
                Log.w(TAG, "SpeechRecognizer error: $msg ($error)")
                _errorMessage.value = msg
            }
        }

        override fun onResults(results: Bundle?) {
            _isListening.value = false
            _rmsAmplitude.value = 0f
            val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            val recognized = matches?.firstOrNull()?.trim().orEmpty()
            if (recognized.isNotBlank()) {
                _partialText.value = recognized
                onFinalText(recognized)
            }
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            val partial = matches?.firstOrNull()?.trim().orEmpty()
            if (partial.isNotBlank()) {
                _partialText.value = partial
            }
        }

        override fun onEvent(eventType: Int, params: Bundle?) {}
    }

    private fun ensureRecognizer() {
        if (recognizer == null && SpeechRecognizer.isRecognitionAvailable(context)) {
            recognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
                setRecognitionListener(listener)
            }
        }
    }

    fun startListening() {
        mainHandler.post {
            try {
                ensureRecognizer()
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR")
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "pt-BR")
                    putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, "pt-BR")
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                }
                _partialText.value = ""
                _errorMessage.value = null
                recognizer?.startListening(intent)
                _isListening.value = true
            } catch (e: Exception) {
                Log.e(TAG, "Failed to start listening", e)
                _isListening.value = false
                _errorMessage.value = "Não foi possível iniciar o microfone."
            }
        }
    }

    fun stopListening() {
        mainHandler.post {
            try {
                recognizer?.stopListening()
                _isListening.value = false
                _rmsAmplitude.value = 0f
            } catch (e: Exception) {
                Log.w(TAG, "Error stopping listener", e)
            }
        }
    }

    fun cancel() {
        mainHandler.post {
            try {
                recognizer?.cancel()
                _isListening.value = false
                _rmsAmplitude.value = 0f
                _partialText.value = ""
            } catch (e: Exception) {
                Log.w(TAG, "Error cancelling listener", e)
            }
        }
    }

    private fun resetRecognizer() {
        mainHandler.post {
            runCatching {
                recognizer?.destroy()
                recognizer = null
                ensureRecognizer()
            }
        }
    }

    fun destroy() {
        mainHandler.post {
            runCatching {
                recognizer?.destroy()
                recognizer = null
            }
        }
    }
}
