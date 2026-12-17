package com.example.mina.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.mina.data.MinaCatalog
import com.example.mina.data.UserProfile
import com.example.mina.ui.ChatStreamState
import com.example.mina.ui.components.MinaOutfitImage
import com.example.mina.ui.theme.MinaDangerRed
import com.example.mina.ui.theme.MinaSakuraPink
import com.example.mina.ui.theme.MinaVioletDeep
import com.example.mina.ui.theme.MinaVioletPrimary
import android.graphics.Bitmap
import androidx.activity.result.PickVisualMediaRequest
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.runtime.rememberCoroutineScope
import com.example.mina.data.ImageStorageHelper
import kotlinx.coroutines.launch
import kotlin.math.sin

@Composable
fun VoiceChatScreen(
    profile: UserProfile,
    customOutfitPath: String?,
    streamState: ChatStreamState,
    onSendVoiceMessage: (String, Bitmap?, onAiReply: (String) -> Unit) -> Unit,
    onHangUp: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val outfit = MinaCatalog.outfitFor(profile.selectedOutfitId)

    var isListening by remember { mutableStateOf(false) }
    var isSpeaking by remember { mutableStateOf(false) }
    var transcript by remember { mutableStateOf("") }
    var lastMinaReply by remember { mutableStateOf("Oi! Pode falar comigo, estou te ouvindo ♡") }
    var voiceStatusError by remember { mutableStateOf<String?>(null) }
    var showFallbackInput by remember { mutableStateOf(false) }
    var fallbackText by remember { mutableStateOf("") }

    var ttsReady by remember { mutableStateOf(false) }
    val tts = remember(context) {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                engine?.language = Locale("pt", "BR")
                // Youthful, sweet, melodic feminine voice parameters
                engine?.setPitch(1.28f)
                engine?.setSpeechRate(1.05f)
                try {
                    val femaleVoice = engine?.voices?.firstOrNull { v ->
                        v.locale.language == "pt" && (
                            v.name.contains("female", ignoreCase = true) ||
                                v.name.contains("pt-br-x-", ignoreCase = true) ||
                                v.features.any { it.contains("female", ignoreCase = true) }
                        )
                    }
                    if (femaleVoice != null) {
                        engine?.voice = femaleVoice
                    }
                } catch (_: Exception) {}
                ttsReady = true
            }
        }
        engine
    }

    DisposableEffect(tts) {
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                isSpeaking = true
            }
            override fun onDone(utteranceId: String?) {
                isSpeaking = false
            }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                isSpeaking = false
            }
        })
        onDispose {
            tts.stop()
            tts.shutdown()
        }
    }

    fun speakReply(reply: String) {
        lastMinaReply = reply
        if (profile.voiceEnabled && ttsReady) {
            tts.speak(reply, TextToSpeech.QUEUE_FLUSH, null, "mina_voice_${System.currentTimeMillis()}")
        }
    }

    val screenPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                ImageStorageHelper.savePickedImage(context, uri, subfolder = "screen_shares")
                    .onSuccess { (_, bitmap) ->
                        onSendVoiceMessage(
                            "Mina, olha a minha tela agora e me diz o que você está vendo! Dá a sua opinião sincera e comente sobre o que está nela ♡",
                            bitmap
                        ) { reply -> speakReply(reply) }
                    }
                    .onFailure {
                        voiceStatusError = "Não foi possível carregar a imagem da tela."
                    }
            }
        }
    }

    val speechRecognizer = remember(context) {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            SpeechRecognizer.createSpeechRecognizer(context)
        } else null
    }

    DisposableEffect(speechRecognizer) {
        speechRecognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                voiceStatusError = null
                isListening = true
            }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                isListening = false
            }
            override fun onError(error: Int) {
                isListening = false
                voiceStatusError = "Não consegui captar o áudio (código $error). Você pode tentar de novo ou digitar."
            }
            override fun onResults(results: Bundle?) {
                isListening = false
                val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                if (spoken.isNotBlank()) {
                    transcript = spoken
                    onSendVoiceMessage(spoken, null) { reply -> speakReply(reply) }
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!partial.isNullOrBlank()) transcript = partial
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        onDispose {
            speechRecognizer?.destroy()
        }
    }

    fun startSpeechListening() {
        if (speechRecognizer == null) {
            voiceStatusError = "Reconhecimento de voz não disponível neste dispositivo. Use o teclado ao lado para falar com a Mina."
            showFallbackInput = true
            return
        }
        tts.stop()
        isSpeaking = false
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }
        speechRecognizer.startListening(intent)
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startSpeechListening()
        } else {
            voiceStatusError = "Permissão de microfone negada. Use o botão de teclado para enviar mensagem."
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "wave")
    val wavePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wavePhase"
    )

    val statusText = when {
        isListening -> "Ouvindo..."
        streamState.isTyping -> "Mina está pensando..."
        isSpeaking -> "Mina está falando..."
        else -> "Toque no microfone para falar"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF120820))
    ) {
        MinaOutfitImage(
            outfitId = profile.selectedOutfitId,
            customOutfitPath = customOutfitPath,
            contentDescription = "Mina",
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xAA160928),
                            Color(0x44160928),
                            Color(0xE6120820),
                            Color(0xFF120820)
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Status Pill
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color(0xBB2C164D),
                modifier = Modifier.border(1.dp, MinaSakuraPink.copy(alpha = 0.5f), RoundedCornerShape(24.dp))
            ) {
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 10.dp)
                )
            }

            // Bottom waveform, captions, and call controls
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (transcript.isNotBlank()) {
                    Text(
                        text = "Você: \"$transcript\"",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFD7C6F3),
                        textAlign = TextAlign.Center
                    )
                }

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xBB241240),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MinaVioletPrimary.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
                ) {
                    Text(
                        text = streamState.errorMessage
                            ?: voiceStatusError
                            ?: if (streamState.streamingText.isNotBlank()) streamState.streamingText else lastMinaReply,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (streamState.errorMessage != null) MaterialTheme.colorScheme.error else Color.White,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(14.dp)
                    )
                }

                // Symmetrical Glowing Waveform Canvas matching reference UI
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(60.dp)
                ) {
                    val barCount = 29
                    val centerIndex = barCount / 2
                    val spacing = size.width / barCount
                    val active = isListening || isSpeaking || streamState.isTyping
                    for (i in 0 until barCount) {
                        val distFromCenter = kotlin.math.abs(i - centerIndex).toFloat() / centerIndex
                        val envelope = (1f - distFromCenter * 0.65f).coerceIn(0.2f, 1f)
                        val wave = if (active) {
                            (sin(wavePhase + i * 0.6f) + 1f) / 2f
                        } else {
                            0.22f + 0.14f * ((sin(i * 0.85f) + 1f) / 2f)
                        }
                        val barHeight = (size.height * envelope * (0.22f + wave * 0.78f)).coerceAtLeast(8f)
                        val x = i * spacing + spacing * 0.25f
                        val y = (size.height - barHeight) / 2f
                        drawRoundRect(
                            color = if (i % 3 == 0) Color.White.copy(alpha = 0.9f)
                            else if (i % 2 == 0) MinaSakuraPink
                            else MinaVioletPrimary,
                            topLeft = Offset(x, y),
                            size = Size(spacing * 0.45f, barHeight),
                            cornerRadius = CornerRadius(10f, 10f)
                        )
                    }
                }

                // Call Controls: Fallback Keyboard, Glowing Mic, Red End Call
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { showFallbackInput = true },
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(Color(0x99311B52))
                            .testTag("voice_keyboard_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Keyboard,
                            contentDescription = "Digitar para Mina",
                            tint = Color.White
                        )
                    }

                    IconButton(
                        onClick = {
                            screenPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(Color(0x99311B52))
                            .border(1.dp, MinaSakuraPink.copy(alpha = 0.5f), CircleShape)
                            .testTag("voice_view_screen_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.PhoneAndroid,
                            contentDescription = "Ver Tela",
                            tint = MinaSakuraPink
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(92.dp)
                            .clip(CircleShape)
                            .background(MinaVioletPrimary.copy(alpha = 0.25f))
                            .border(1.5.dp, MinaSakuraPink.copy(alpha = 0.5f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(74.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.radialGradient(
                                        colors = listOf(MinaSakuraPink, MinaVioletPrimary, MinaVioletDeep)
                                    )
                                )
                                .border(2.5.dp, Color.White.copy(alpha = 0.75f), CircleShape)
                                .testTag("voice_mic_button")
                                .clickable {
                                    if (isListening) {
                                        speechRecognizer?.stopListening()
                                        isListening = false
                                    } else {
                                        val granted = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.RECORD_AUDIO
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (granted) {
                                            startSpeechListening()
                                        } else {
                                            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        }
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Mic,
                                contentDescription = "Falar",
                                tint = Color.White,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(MinaDangerRed)
                            .testTag("voice_hangup_button")
                            .clickable {
                                speechRecognizer?.cancel()
                                tts.stop()
                                onHangUp()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.CallEnd,
                            contentDescription = "Encerrar chamada",
                            tint = Color.White,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }
        }
    }

    if (showFallbackInput) {
        AlertDialog(
            onDismissRequest = { showFallbackInput = false },
            title = { Text("Falar por Texto") },
            text = {
                OutlinedTextField(
                    value = fallbackText,
                    onValueChange = { fallbackText = it },
                    label = { Text("O que você quer dizer para a Mina?") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (fallbackText.isNotBlank()) {
                            val spoken = fallbackText.trim()
                            transcript = spoken
                            fallbackText = ""
                            showFallbackInput = false
                            onSendVoiceMessage(spoken, null) { reply -> speakReply(reply) }
                        }
                    }
                ) {
                    Text("Enviar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showFallbackInput = false }) {
                    Text("Cancelar")
                }
            }
        )
    }
}
