package com.example.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice as AndroidTtsVoice
import android.util.Log
import android.util.LruCache
import com.example.character.CharacterState
import com.example.character.MinaExpression
import com.example.character.MinaMode
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.TextPart
import com.google.firebase.ai.type.Voice as GeminiVoice
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.File
import java.security.MessageDigest
import java.util.Locale
import java.util.UUID

private const val TAG = "MinaVoiceEngine"
private val TTS_MODELS_CHAIN = listOf("gemini-3.1-flash-tts-preview", "gemini-3.8-flash-tts")
private const val TTS_TIMEOUT_MS = 25_000L
private const val MAX_DISK_CACHE_FILES = 80

data class GeminiVoicePreset(
    val id: String,
    val label: String,
    val description: String
)

data class VoiceOption(
    val id: String,
    val displayName: String,
    val localeLabel: String,
    val isRecommendedFeminine: Boolean
)

private data class CachedAudio(
    val bytes: ByteArray,
    val mimeType: String
)

class MinaVoiceEngine(
    context: Context,
    private val scope: CoroutineScope
) {
    private val appContext = context.applicationContext
    private var deviceTts: TextToSpeech? = null
    private var activeTrack: AudioTrack? = null
    private var activeMediaPlayer: MediaPlayer? = null
    private var speechJob: Job? = null

    private val memoryCache = LruCache<String, CachedAudio>(24)
    private val diskCacheDir = File(appContext.filesDir, "mina_voice_cache").apply { mkdirs() }

    val neuralPresets: List<GeminiVoicePreset> = listOf(
        GeminiVoicePreset("Leda", "Leda (Padrão da Mina)", "Jovem, gentil, doce e carinhosa"),
        GeminiVoicePreset("Aoede", "Aoede", "Melódica, calorosa e envolvente"),
        GeminiVoicePreset("Zephyr", "Zephyr", "Alegre, leve e expressiva"),
        GeminiVoicePreset("Sulafat", "Sulafat", "Suave, acolhedora e delicada"),
        GeminiVoicePreset("Vindemiatrix", "Vindemiatrix", "Calma, serena e reflexiva"),
        GeminiVoicePreset("Despina", "Despina", "Macia, natural e fluida"),
        GeminiVoicePreset("Kore", "Kore", "Clara, firme e articulada")
    )

    private val _isReady = MutableStateFlow(true)
    val isReady: StateFlow<Boolean> = _isReady.asStateFlow()

    private val _isGenerating = MutableStateFlow(false)
    val isGenerating: StateFlow<Boolean> = _isGenerating.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _speakingMessageId = MutableStateFlow<Long?>(null)
    val speakingMessageId: StateFlow<Long?> = _speakingMessageId.asStateFlow()

    private val _voiceError = MutableStateFlow<String?>(null)
    val voiceError: StateFlow<String?> = _voiceError.asStateFlow()

    private val _cachedClipsCount = MutableStateFlow(0)
    val cachedClipsCount: StateFlow<Int> = _cachedClipsCount.asStateFlow()

    private val _cachedBytesTotal = MutableStateFlow(0L)
    val cachedBytesTotal: StateFlow<Long> = _cachedBytesTotal.asStateFlow()

    private val _availableDeviceVoices = MutableStateFlow<List<VoiceOption>>(emptyList())
    val availableDeviceVoices: StateFlow<List<VoiceOption>> = _availableDeviceVoices.asStateFlow()

    private val _activeDeviceVoiceName = MutableStateFlow<String?>(null)
    val activeDeviceVoiceName: StateFlow<String?> = _activeDeviceVoiceName.asStateFlow()

    private var useNeuralVoice: Boolean = true
    private var neuralVoiceName: String = "Leda"
    private var preferredDeviceVoiceId: String? = null
    private var basePitch: Float = 1.15f
    private var baseRate: Float = 0.94f

    init {
        initDeviceFallbackTts()
        refreshCacheStats()
    }

    private fun refreshCacheStats() {
        val dataFiles = diskCacheDir.listFiles { f -> f.isFile && f.name.endsWith(".aud") }.orEmpty()
        _cachedClipsCount.value = dataFiles.size
        _cachedBytesTotal.value = dataFiles.sumOf { it.length() }
    }

    fun clearDiskCache() {
        memoryCache.evictAll()
        diskCacheDir.listFiles()?.forEach { runCatching { it.delete() } }
        refreshCacheStats()
    }

    private fun hashKey(key: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(key.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }.take(32)
    }

    private fun loadFromDiskCache(cacheKey: String): CachedAudio? {
        val id = hashKey(cacheKey)
        val audioFile = File(diskCacheDir, "$id.aud")
        val metaFile = File(diskCacheDir, "$id.mime")
        if (!audioFile.exists() || !metaFile.exists()) return null
        return runCatching {
            audioFile.setLastModified(System.currentTimeMillis())
            CachedAudio(
                bytes = audioFile.readBytes(),
                mimeType = metaFile.readText().ifBlank { "audio/L16;codec=pcm;rate=24000" }
            )
        }.getOrNull()
    }

    private fun saveToDiskCache(cacheKey: String, audio: CachedAudio) {
        runCatching {
            val id = hashKey(cacheKey)
            File(diskCacheDir, "$id.mime").writeText(audio.mimeType)
            File(diskCacheDir, "$id.aud").writeBytes(audio.bytes)

            val files = diskCacheDir.listFiles { f -> f.isFile && f.name.endsWith(".aud") }
                ?.sortedBy { it.lastModified() }
                .orEmpty()
            if (files.size > MAX_DISK_CACHE_FILES) {
                val toRemove = files.take(files.size - MAX_DISK_CACHE_FILES)
                toRemove.forEach { oldAudio ->
                    val base = oldAudio.nameWithoutExtension
                    oldAudio.delete()
                    File(diskCacheDir, "$base.mime").delete()
                }
            }
            refreshCacheStats()
        }.onFailure {
            Log.w(TAG, "Failed saving audio clip to disk cache", it)
        }
    }

    private fun initDeviceFallbackTts() {
        deviceTts = TextToSpeech(appContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                configureDeviceTtsDefaults()
            } else {
                Log.w(TAG, "Device fallback TextToSpeech init status=$status")
            }
        }
    }

    private fun configureDeviceTtsDefaults() {
        val engine = deviceTts ?: return
        val ptBr = Locale("pt", "BR")
        val langResult = engine.setLanguage(ptBr)
        if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
            engine.setLanguage(Locale("pt"))
        }

        engine.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANT)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
        )

        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                _isSpeaking.value = true
            }

            override fun onDone(utteranceId: String?) {
                _isSpeaking.value = false
                _speakingMessageId.value = null
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                _isSpeaking.value = false
                _speakingMessageId.value = null
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                _isSpeaking.value = false
                _speakingMessageId.value = null
            }

            override fun onStop(utteranceId: String?, interrupted: Boolean) {
                _isSpeaking.value = false
                _speakingMessageId.value = null
            }
        })

        val allVoices = runCatching { engine.voices?.toList().orEmpty() }.getOrElse { emptyList() }
        val ptVoices = allVoices
            .filter { it.locale.language.equals("pt", ignoreCase = true) }
            .sortedByDescending { scoreVoice(it) }

        _availableDeviceVoices.value = ptVoices.map { voice ->
            val region = voice.locale.country.ifBlank { "PT" }
            VoiceOption(
                id = voice.name,
                displayName = voice.name.substringAfterLast("#").take(28),
                localeLabel = "pt-$region • Offline",
                isRecommendedFeminine = scoreVoice(voice) >= 120
            )
        }

        val chosen = preferredDeviceVoiceId?.let { id -> ptVoices.find { it.name == id } } ?: ptVoices.firstOrNull()
        if (chosen != null) {
            runCatching { engine.voice = chosen }
            _activeDeviceVoiceName.value = chosen.name
        }
    }

    private fun scoreVoice(voice: AndroidTtsVoice): Int {
        var score = 0
        if (voice.locale.language.equals("pt", ignoreCase = true)) score += 50
        if (voice.locale.country.equals("BR", ignoreCase = true)) score += 50
        val n = voice.name.lowercase()
        if (listOf("female", "femin", "afs", "ptf", "pte", "sfs").any { it in n }) score += 60
        if (!voice.isNetworkConnectionRequired) score += 20
        return score
    }

    fun updateSettings(
        useNeural: Boolean,
        neuralPreset: String,
        deviceVoiceId: String?,
        pitch: Float,
        rate: Float
    ) {
        useNeuralVoice = useNeural
        neuralVoiceName = neuralPreset.ifBlank { "Leda" }
        preferredDeviceVoiceId = deviceVoiceId
        basePitch = pitch.coerceIn(0.75f, 1.50f)
        baseRate = rate.coerceIn(0.65f, 1.35f)
        val engine = deviceTts ?: return
        if (!deviceVoiceId.isNullOrBlank()) {
            val match = runCatching { engine.voices?.find { it.name == deviceVoiceId } }.getOrNull()
            if (match != null) {
                runCatching { engine.voice = match }
                _activeDeviceVoiceName.value = match.name
            }
        }
    }

    fun clearVoiceError() {
        _voiceError.value = null
    }

    fun speak(
        text: String,
        characterState: CharacterState,
        messageId: Long? = null
    ) {
        val cleaned = sanitizeForSpeech(text)
        if (cleaned.isBlank()) return

        stop()
        _voiceError.value = null
        _speakingMessageId.value = messageId

        if (!useNeuralVoice) {
            speakWithDeviceFallback(cleaned, characterState, messageId)
            return
        }

        speechJob = scope.launch {
            val cacheKey = "${neuralVoiceName}|$cleaned"

            val cached = withContext(Dispatchers.IO) {
                memoryCache.get(cacheKey) ?: loadFromDiskCache(cacheKey)?.also {
                    memoryCache.put(cacheKey, it)
                }
            }

            if (cached != null) {
                currentCoroutineContext().ensureActive()
                _isSpeaking.value = true
                playAudioBytes(cached.bytes, cached.mimeType)
                return@launch
            }

            _isGenerating.value = true
            try {
                val audio = synthesizeWithGeminiTts(
                    text = cleaned,
                    voiceName = neuralVoiceName
                )
                memoryCache.put(cacheKey, audio)
                withContext(Dispatchers.IO) { saveToDiskCache(cacheKey, audio) }

                currentCoroutineContext().ensureActive()
                _isGenerating.value = false
                _isSpeaking.value = true
                playAudioBytes(audio.bytes, audio.mimeType)
            } catch (e: TimeoutCancellationException) {
                Log.w(TAG, "Gemini TTS timed out; falling back to device TTS", e)
                _isGenerating.value = false
                _voiceError.value = "Voz neural demorou a responder; usando voz offline."
                speakWithDeviceFallback(cleaned, characterState, messageId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini TTS failed; falling back to device TTS", e)
                _isGenerating.value = false
                _voiceError.value = "Voz neural indisponível (${e.localizedMessage?.take(60) ?: "erro"}); usando fallback offline."
                speakWithDeviceFallback(cleaned, characterState, messageId)
            } finally {
                _isGenerating.value = false
                if (activeTrack == null && activeMediaPlayer == null && deviceTts?.isSpeaking != true) {
                    _isSpeaking.value = false
                    _speakingMessageId.value = null
                }
            }
        }
    }

    @OptIn(PublicPreviewAPI::class)
    private suspend fun synthesizeWithGeminiTts(
        text: String,
        voiceName: String
    ): CachedAudio = withContext(Dispatchers.IO) {
        var lastException: Exception? = null

        for (modelName in TTS_MODELS_CHAIN) {
            try {
                val model = Firebase.ai.generativeModel(
                    modelName = modelName,
                    generationConfig = generationConfig {
                        responseModalities = listOf(ResponseModality.AUDIO)
                        speechConfig = SpeechConfig(
                            voice = GeminiVoice(voiceName),
                            languageCode = "pt-BR"
                        )
                    }
                )

                val promptContent = Content(
                    role = "user",
                    parts = listOf(
                        TextPart(text = text)
                    )
                )

                val response = withTimeout(TTS_TIMEOUT_MS) {
                    model.generateContent(promptContent)
                }

                val audioPart = response.inlineDataParts.firstOrNull()
                if (audioPart != null && audioPart.inlineData.isNotEmpty()) {
                    return@withContext CachedAudio(
                        bytes = audioPart.inlineData,
                        mimeType = audioPart.mimeType
                    )
                }
            } catch (e: Exception) {
                lastException = e
                Log.w(TAG, "Gemini TTS attempt with $modelName failed: ${e.message}")
            }
        }

        throw lastException ?: IllegalStateException("Nenhum modelo TTS retornou faixa de áudio.")
    }

    private suspend fun playAudioBytes(bytes: ByteArray, mimeType: String) = withContext(Dispatchers.IO) {
        val lowerMime = mimeType.lowercase()
        if ("mp3" in lowerMime || "mpeg" in lowerMime || "ogg" in lowerMime || "aac" in lowerMime || "mp4" in lowerMime) {
            playCompressedWithMediaPlayer(bytes, lowerMime)
            return@withContext
        }

        val sampleRate = parseSampleRate(lowerMime) ?: 24_000
        val pcmBytes = stripWavHeaderIfPresent(bytes)

        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANT)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(minBuf * 2)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        activeTrack = track
        try {
            track.play()
            var offset = 0
            val chunkSize = 4096
            while (offset < pcmBytes.size && isActive) {
                val len = minOf(chunkSize, pcmBytes.size - offset)
                val written = track.write(pcmBytes, offset, len, AudioTrack.WRITE_BLOCKING)
                if (written < 0) break
                offset += written
            }
            if (isActive) {
                runCatching { track.stop() }
            }
        } finally {
            activeTrack = null
            runCatching { track.release() }
        }
    }

    private suspend fun playCompressedWithMediaPlayer(bytes: ByteArray, mimeType: String) = withContext(Dispatchers.IO) {
        val ext = when {
            "mp3" in mimeType || "mpeg" in mimeType -> "mp3"
            "ogg" in mimeType -> "ogg"
            "aac" in mimeType || "mp4" in mimeType -> "m4a"
            else -> "wav"
        }
        val tempFile = File.createTempFile("mina_tts_", ".$ext", appContext.cacheDir)
        tempFile.writeBytes(bytes)
        val player = MediaPlayer()
        activeMediaPlayer = player
        try {
            player.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANT)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            player.setDataSource(tempFile.absolutePath)
            player.prepare()
            player.start()
            while (player.isPlaying && isActive) {
                kotlinx.coroutines.delay(100)
            }
        } finally {
            activeMediaPlayer = null
            runCatching { player.stop() }
            runCatching { player.release() }
            runCatching { tempFile.delete() }
        }
    }

    private fun parseSampleRate(mimeType: String): Int? {
        val match = Regex("rate=(\\d+)").find(mimeType) ?: return null
        return match.groupValues[1].toIntOrNull()
    }

    private fun stripWavHeaderIfPresent(bytes: ByteArray): ByteArray {
        if (bytes.size > 44 &&
            bytes[0] == 'R'.code.toByte() &&
            bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() &&
            bytes[3] == 'F'.code.toByte()
        ) {
            return bytes.copyOfRange(44, bytes.size)
        }
        return bytes
    }

    private fun speakWithDeviceFallback(
        cleanedText: String,
        characterState: CharacterState,
        messageId: Long?
    ) {
        val engine = deviceTts ?: return
        val (pitchOffset, rateOffset) = moodOffsets(characterState)
        engine.setPitch((basePitch + pitchOffset).coerceIn(0.80f, 1.45f))
        engine.setSpeechRate((baseRate + rateOffset).coerceIn(0.70f, 1.30f))
        _speakingMessageId.value = messageId
        _isSpeaking.value = true
        val utteranceId = "mina_${messageId ?: "preview"}_${UUID.randomUUID()}"
        val params = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 0.95f)
        }
        engine.speak(cleanedText, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
    }

    fun stop() {
        speechJob?.cancel()
        speechJob = null
        activeTrack?.let { track ->
            runCatching { track.pause() }
            runCatching { track.flush() }
            runCatching { track.stop() }
            runCatching { track.release() }
        }
        activeTrack = null
        activeMediaPlayer?.let { player ->
            runCatching { player.stop() }
            runCatching { player.release() }
        }
        activeMediaPlayer = null
        deviceTts?.stop()
        _isGenerating.value = false
        _isSpeaking.value = false
        _speakingMessageId.value = null
    }

    fun shutdown() {
        stop()
        deviceTts?.shutdown()
        deviceTts = null
        memoryCache.evictAll()
    }


    private fun moodOffsets(state: CharacterState): Pair<Float, Float> {
        if (state.mode == MinaMode.DORMIR || state.expression == MinaExpression.SONOLENTA) {
            return -0.05f to -0.10f
        }
        return when (state.expression) {
            MinaExpression.FELIZ -> 0.02f to 0.01f
            MinaExpression.BRINCALHONA -> 0.06f to 0.05f
            MinaExpression.PROVOCATIVA -> -0.02f to -0.05f
            MinaExpression.PENSATIVA -> -0.03f to -0.06f
            MinaExpression.SURPRESA -> 0.07f to 0.06f
            MinaExpression.SONOLENTA -> -0.05f to -0.10f
        }
    }

    private fun sanitizeForSpeech(raw: String): String {
        return raw
            .replace(Regex("\\[\\[TOOL:.*?]]", RegexOption.DOT_MATCHES_ALL), "")
            .replace(Regex("```[\\s\\S]*?```"), " ")
            .replace(Regex("[*_`#~♡♪✨🌸★☆•]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
