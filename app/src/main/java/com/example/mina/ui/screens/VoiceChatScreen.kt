package com.example.mina.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.mina.data.AssistantDefaults
import com.example.mina.data.AssistantSheet
import com.example.mina.data.ImageStorageHelper
import com.example.mina.data.MinaCatalog
import com.example.mina.data.MinaSpeechEngine
import com.example.mina.data.UserProfile
import com.example.mina.ui.ChatStreamState
import com.example.mina.ui.components.MinaOutfitImage
import com.example.mina.ui.theme.MinaDangerRed
import com.example.mina.ui.theme.MinaSakuraPink
import com.example.mina.ui.theme.MinaVioletDeep
import com.example.mina.ui.theme.MinaVioletPrimary
import android.graphics.Bitmap
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Tune
import androidx.compose.runtime.rememberCoroutineScope
import com.example.mina.ui.components.ScreenVisionPickerDialog
import com.example.mina.ui.components.VoiceEditorDialog
import com.example.mina.ui.components.rememberScreenVisionActions
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.sin

@Composable
fun VoiceChatScreen(
    profile: UserProfile,
    customOutfitPath: String?,
    streamState: ChatStreamState,
    assistantSheets: Map<String, AssistantSheet> = emptyMap(),
    handsFreeEnabled: Boolean = true,
    onToggleHandsFree: (Boolean) -> Unit = {},
    onSelectAssistantMode: (String, Boolean) -> Unit = { _, _ -> },
    onSaveVoiceSettings: ((Boolean, Float, Float, String, String) -> Unit)? = null,
    onSendVoiceMessage: (String, Bitmap?, onAiReply: (String) -> Unit) -> Unit,
    onHangUp: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val outfit = MinaCatalog.outfitFor(profile.selectedOutfitId)
    val minaSheet = assistantSheets["mina"] ?: AssistantDefaults.defaultMinaSheet()
    val manuSheet = assistantSheets["manu"] ?: AssistantDefaults.defaultManuSheet()

    var isListening by remember { mutableStateOf(false) }
    var isSpeaking by remember { mutableStateOf(false) }
    var localHandsFree by remember(handsFreeEnabled) { mutableStateOf(handsFreeEnabled) }
    var callEnded by remember { mutableStateOf(false) }
    var consecutiveSilences by remember { mutableStateOf(0) }
    var autoListenJob by remember { mutableStateOf<Job?>(null) }
    var transcript by remember { mutableStateOf("") }
    var lastMinaReply by remember {
        mutableStateOf(
            if (!profile.dualModeEnabled && profile.activeAssistant == "manu") {
                "E aí! Pode falar comigo, tô te ouvindo 💜"
            } else {
                "Oi! Pode falar comigo, estou te ouvindo ♡"
            }
        )
    }
    var lastReplySpeaker by remember { mutableStateOf(profile.activeAssistant) }
    var voiceStatusError by remember { mutableStateOf<String?>(null) }
    var showFallbackInput by remember { mutableStateOf(false) }
    var showScreenVisionDialog by remember { mutableStateOf(false) }
    var showVoiceEditorDialog by remember { mutableStateOf(false) }
    var fallbackText by remember { mutableStateOf("") }
    val activeVoiceSheet = if (profile.activeAssistant == "manu" && !profile.dualModeEnabled) manuSheet else minaSheet
    val speechEngine = remember(context) {
        MinaSpeechEngine(
            context = context,
            pitch = activeVoiceSheet.voicePitch,
            speechRate = activeVoiceSheet.voiceSpeed,
            selectedVoiceName = activeVoiceSheet.voiceName,
            onSpeakingStateChange = { isSpeaking = it }
        )
    }

    LaunchedEffect(activeVoiceSheet.voicePitch, activeVoiceSheet.voiceSpeed, activeVoiceSheet.voiceName) {
        speechEngine.updateVoiceConfig(activeVoiceSheet.voicePitch, activeVoiceSheet.voiceSpeed, activeVoiceSheet.voiceName)
    }

    DisposableEffect(speechEngine) {
        onDispose {
            callEnded = true
            autoListenJob?.cancel()
            speechEngine.destroy()
        }
    }

    lateinit var startSpeechListening: () -> Unit

    fun scheduleAutoListenIfAllowed() {
        autoListenJob?.cancel()
        if (!localHandsFree || callEnded) return
        val hasMic = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasMic) return

        autoListenJob = scope.launch {
            delay(650L)
            if (!callEnded && localHandsFree && !isListening && !isSpeaking) {
                startSpeechListening()
            }
        }
    }

    fun speakReply(reply: String) {
        val speaker = if (reply.startsWith("[Manu] ")) "manu" else streamState.activeSpeaker
        val cleanReply = reply.removePrefix("[Manu] ").trimStart()
        lastReplySpeaker = speaker
        lastMinaReply = cleanReply
        if (profile.voiceEnabled && !callEnded) {
            val speakerSheet = if (speaker == "manu") manuSheet else minaSheet
            speechEngine.updateVoiceConfig(
                speakerSheet.voicePitch,
                speakerSheet.voiceSpeed,
                speakerSheet.voiceName
            )
            speechEngine.speak(cleanReply) {
                scheduleAutoListenIfAllowed()
            }
        } else {
            scheduleAutoListenIfAllowed()
        }
    }

    val screenVisionActions = rememberScreenVisionActions(
        onCaptured = { result ->
            voiceStatusError = null
            onSendVoiceMessage(
                "Mina, olha a minha tela agora e me diz o que você está vendo! Dá a sua opinião sincera e comente sobre o que está nela ♡",
                result.bitmap
            ) { reply -> speakReply(reply) }
        },
        onError = { err ->
            voiceStatusError = err
        }
    )

    startSpeechListening = {
        autoListenJob?.cancel()
        voiceStatusError = null
        speechEngine.startListening(
            onResult = { spoken ->
                consecutiveSilences = 0
                transcript = spoken
                onSendVoiceMessage(spoken, null) { reply -> speakReply(reply) }
            },
            onPartial = { partial ->
                transcript = partial
            },
            onError = { code ->
                val isSilence = code == android.speech.SpeechRecognizer.ERROR_NO_MATCH ||
                    code == android.speech.SpeechRecognizer.ERROR_SPEECH_TIMEOUT
                if (isSilence && localHandsFree && !callEnded && consecutiveSilences < 1) {
                    consecutiveSilences += 1
                    voiceStatusError = "Não ouvi nada, tentando ouvir de novo..."
                    scheduleAutoListenIfAllowed()
                } else {
                    consecutiveSilences = 0
                    voiceStatusError = MinaSpeechEngine.describeSttError(code)
                }
            },
            onListeningStateChange = { listening ->
                isListening = listening
            }
        )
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

    val displayedSpeakerKey = if (streamState.isTyping) streamState.activeSpeaker else lastReplySpeaker
    val displayedSpeakerName = if (displayedSpeakerKey == "manu") manuSheet.name else minaSheet.name
    val manuAvatarBitmap = remember(manuSheet.avatarPath) {
        ImageStorageHelper.loadBitmapFromPath(manuSheet.avatarPath)
    }
    val statusText = when {
        isListening -> "Ouvindo..."
        streamState.isTyping -> "$displayedSpeakerName está pensando..."
        isSpeaking -> "$displayedSpeakerName falando • toque no mic p/ falar"
        else -> "Toque no microfone para falar"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF120820))
    ) {
        if (displayedSpeakerKey == "manu" && manuAvatarBitmap != null) {
            Image(
                bitmap = manuAvatarBitmap.asImageBitmap(),
                contentDescription = manuSheet.name,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            MinaOutfitImage(
                outfitId = profile.selectedOutfitId,
                customOutfitPath = customOutfitPath,
                contentDescription = minaSheet.name,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        }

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

        val replyScrollState = rememberScrollState()
        val isNearReplyBottom by remember {
            derivedStateOf {
                replyScrollState.maxValue - replyScrollState.value < 120
            }
        }
        val activeReplyBody = streamState.errorMessage
            ?: voiceStatusError
            ?: if (streamState.streamingText.isNotBlank()) streamState.streamingText else lastMinaReply

        LaunchedEffect(streamState.streamingText) {
            if (streamState.isTyping && isNearReplyBottom) {
                replyScrollState.scrollTo(replyScrollState.maxValue)
            }
        }

        LaunchedEffect(lastMinaReply) {
            if (!streamState.isTyping && isNearReplyBottom) {
                replyScrollState.scrollTo(0)
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top Status Pill & Assistant Switcher
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = Color(0xBB2C164D),
                    modifier = Modifier.border(1.dp, MinaSakuraPink.copy(alpha = 0.5f), RoundedCornerShape(24.dp))
                ) {
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                    )
                }
                if (!streamState.activeProviderLabel.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0x881A0B30)
                    ) {
                        Text(
                            text = streamState.activeProviderLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (streamState.usedFailover) MinaSakuraPink else Color(0xFFD7C6F3),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                        )
                    }
                }

                // Assistant Mode Selector: Mina | Manu | Turnos
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val isMinaOnly = !profile.dualModeEnabled && profile.activeAssistant != "manu"
                    val isManuOnly = !profile.dualModeEnabled && profile.activeAssistant == "manu"
                    val isDual = profile.dualModeEnabled

                    VoiceModeChip(
                        label = "🌸 ${minaSheet.name}",
                        selected = isMinaOnly,
                        testTag = "voice_mode_mina",
                        onClick = { onSelectAssistantMode("mina", false) }
                    )
                    VoiceModeChip(
                        label = "💜 ${manuSheet.name}",
                        selected = isManuOnly,
                        testTag = "voice_mode_manu",
                        onClick = { onSelectAssistantMode("manu", false) }
                    )
                    VoiceModeChip(
                        label = "👥 Turnos",
                        selected = isDual,
                        testTag = "voice_mode_dual",
                        onClick = { onSelectAssistantMode(profile.activeAssistant, true) }
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (localHandsFree) MinaVioletPrimary.copy(alpha = 0.45f) else Color(0x881A0B30),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .border(
                                1.dp,
                                if (localHandsFree) MinaSakuraPink.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.25f),
                                RoundedCornerShape(20.dp)
                            )
                            .clip(RoundedCornerShape(20.dp))
                            .testTag("voice_hands_free_toggle")
                            .clickable {
                                val next = !localHandsFree
                                localHandsFree = next
                                onToggleHandsFree(next)
                                if (!next) autoListenJob?.cancel()
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Hearing,
                                contentDescription = "Modo mãos-livres contínuo",
                                tint = if (localHandsFree) MinaSakuraPink else Color.White.copy(alpha = 0.7f),
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (localHandsFree) "Mãos-livres: Ativo" else "Mãos-livres: Pausado",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    if (onSaveVoiceSettings != null) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = Color(0x881A0B30),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .border(1.dp, MinaSakuraPink.copy(alpha = 0.55f), RoundedCornerShape(20.dp))
                                .clip(RoundedCornerShape(20.dp))
                                .testTag("voice_edit_voice_button")
                                .clickable { showVoiceEditorDialog = true }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Tune,
                                    contentDescription = "Editar voz e tonalidade",
                                    tint = MinaSakuraPink,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Voz / Tom",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }

            // Flexible scrollable middle region so long responses NEVER push the Mic button off screen
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom
            ) {
                if (transcript.isNotBlank()) {
                    Text(
                        text = "Você: \"$transcript\"",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFD7C6F3),
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xCC241240),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(min = 84.dp)
                        .border(
                            1.dp,
                            if (displayedSpeakerKey == "manu") MinaSakuraPink.copy(alpha = 0.65f)
                            else MinaVioletPrimary.copy(alpha = 0.45f),
                            RoundedCornerShape(18.dp)
                        )
                        .testTag("voice_reply_scroll_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(replyScrollState)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (displayedSpeakerKey == "manu") "💜 ${manuSheet.name}" else "🌸 ${minaSheet.name}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MinaSakuraPink,
                                fontWeight = FontWeight.Bold
                            )
                            if (replyScrollState.maxValue > 20) {
                                Text(
                                    text = "Role p/ ler ↕",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFD7C6F3).copy(alpha = 0.8f)
                                )
                            }
                        }
                        Text(
                            text = activeReplyBody,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (streamState.errorMessage != null) MaterialTheme.colorScheme.error else Color.White,
                            textAlign = TextAlign.Start
                        )
                    }
                }
            }

            // Pinned Bottom Waveform and Call Controls (always visible!)
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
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

                // Call Controls: Fallback Keyboard, View Screen, Glowing Mic (always visible!), Red End Call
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
                            contentDescription = "Digitar",
                            tint = Color.White
                        )
                    }

                    IconButton(
                        onClick = { showScreenVisionDialog = true },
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
                            .size(88.dp)
                            .clip(CircleShape)
                            .background(MinaVioletPrimary.copy(alpha = 0.25f))
                            .border(1.5.dp, MinaSakuraPink.copy(alpha = 0.5f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(70.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.radialGradient(
                                        colors = if (isListening) {
                                            listOf(MinaSakuraPink, Color(0xFFFF4D8D), MinaVioletDeep)
                                        } else {
                                            listOf(MinaSakuraPink, MinaVioletPrimary, MinaVioletDeep)
                                        }
                                    )
                                )
                                .border(2.5.dp, Color.White.copy(alpha = 0.8f), CircleShape)
                                .testTag("voice_mic_button")
                                .clickable {
                                    if (isListening) {
                                        autoListenJob?.cancel()
                                        speechEngine.stopListening()
                                        isListening = false
                                    } else {
                                        // Allow interrupting assistant TTS immediately to speak right away
                                        consecutiveSilences = 0
                                        autoListenJob?.cancel()
                                        speechEngine.stopSpeaking()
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
                                contentDescription = if (isSpeaking) "Interromper e falar" else "Falar",
                                tint = Color.White,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(MinaDangerRed)
                            .testTag("voice_hangup_button")
                            .clickable {
                                callEnded = true
                                autoListenJob?.cancel()
                                speechEngine.cancelListening()
                                speechEngine.stopSpeaking()
                                onHangUp()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.CallEnd,
                            contentDescription = "Encerrar chamada",
                            tint = Color.White,
                            modifier = Modifier.size(25.dp)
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

    if (showScreenVisionDialog) {
        ScreenVisionPickerDialog(
            onDismiss = { showScreenVisionDialog = false },
            onCaptureCurrentApp = screenVisionActions.captureInApp,
            onCaptureSystemScreen = screenVisionActions.captureSystemScreen,
            onPickScreenshot = screenVisionActions.pickScreenshot
        )
    }

    if (showVoiceEditorDialog && onSaveVoiceSettings != null) {
        VoiceEditorDialog(
            profile = profile,
            onDismiss = { showVoiceEditorDialog = false },
            onSave = { enabled, pitch, speed, preset, voiceName ->
                onSaveVoiceSettings(enabled, pitch, speed, preset, voiceName)
                speechEngine.updateVoiceConfig(pitch, speed, voiceName)
                showVoiceEditorDialog = false
            }
        )
    }
}

@Composable
private fun VoiceModeChip(
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (selected) MinaVioletPrimary.copy(alpha = 0.72f) else Color(0x881A0B30),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .border(
                1.dp,
                if (selected) MinaSakuraPink else Color.White.copy(alpha = 0.25f),
                RoundedCornerShape(18.dp)
            )
            .clip(RoundedCornerShape(18.dp))
            .testTag(testTag)
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        )
    }
}
