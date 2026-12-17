package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.database.ChatMessageEntity
import com.example.ui.components.VoiceSettingsSheet
import com.example.ui.theme.*
import com.example.viewmodel.MinaViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.sin

/**
 * Tela Conversas & Chamada por Voz (Screens 2 & 3 da prancha de design):
 * - Conversa: header com foto da Mina, status "Online", botão de chamada 📞 e menu.
 * - Balões de mensagem personalizados: usuário à direita em roxo escuro com check duplo (✓✓),
 *   Mina à esquerda com avatar circular e balão em vidro violeta escuro.
 * - Indicador de digitação: "••• Mina está digitando...".
 * - Barra inferior: anexo 📎, campo de texto, microfone 🎙️ e botão de envio gradiente ➤.
 * - Modo Chamada por Voz (Screen 3): visual imersivo, "Ouvindo...", forma de onda central,
 *   botão central de microfone e botão vermelho de encerrar chamada.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    viewModel: MinaViewModel,
    onBack: () -> Unit,
    onOpenStudio: () -> Unit
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val messages by viewModel.messages.collectAsState()
    val isProcessing by viewModel.isProcessing.collectAsState()
    val streamingText by viewModel.streamingText.collectAsState()
    val aiError by viewModel.aiError.collectAsState()
    val isSpeaking by viewModel.isSpeaking.collectAsState()
    val isGeneratingVoice by viewModel.isGeneratingVoice.collectAsState()
    val speakingMessageId by viewModel.speakingMessageId.collectAsState()
    val voiceError by viewModel.voiceError.collectAsState()
    val isListening by viewModel.isListening.collectAsState()
    val speechAmplitude by viewModel.speechAmplitude.collectAsState()
    val partialSpeechText by viewModel.partialSpeechText.collectAsState()

    var inputText by remember { mutableStateOf("") }
    var attachedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isVoiceCallMode by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var showVoiceSheet by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()

    LaunchedEffect(voiceError) {
        voiceError?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearVoiceError()
        }
    }

    LaunchedEffect(partialSpeechText) {
        if (partialSpeechText.isNotBlank() && !isVoiceCallMode) {
            inputText = partialSpeechText
        }
    }

    LaunchedEffect(messages.size, streamingText) {
        val total = messages.size + (if (streamingText.isNotEmpty()) 1 else 0)
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                val bmp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val src = ImageDecoder.createSource(context.contentResolver, uri)
                    ImageDecoder.decodeBitmap(src) { decoder, _, _ -> decoder.isMutableRequired = true }
                } else {
                    @Suppress("DEPRECATION")
                    MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                }
                val maxDim = maxOf(bmp.width, bmp.height)
                attachedBitmap = if (maxDim > 1024) {
                    val scale = 1024f / maxDim
                    Bitmap.createScaledBitmap(bmp, (bmp.width * scale).toInt(), (bmp.height * scale).toInt(), true)
                } else bmp
            }
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            if (isVoiceCallMode) viewModel.startVoiceInput()
            else viewModel.toggleVoiceInput()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NightVoid)
    ) {
        // Se estiver no Modo Chamada por Voz (Screen 3 da prancha)
        if (isVoiceCallMode) {
            VoiceCallOverlay(
                isListening = isListening,
                isSpeaking = isSpeaking,
                amplitude = speechAmplitude,
                onClose = {
                    isVoiceCallMode = false
                    viewModel.stopVoiceInput()
                },
                onMicToggle = {
                    val hasPerm = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    if (hasPerm) viewModel.toggleVoiceInput()
                    else audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            )
        } else {
            // MODO CONVERSA PADRÃO (Screen 2 da prancha)
            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                topBar = {
                    // TOP BAR: "<", Avatar Mina + "• Online", Botão 📞 e Menu
                    Surface(
                        color = GlassFillDark,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, GlassBorder, RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .statusBarsPadding()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                IconButton(
                                    onClick = onBack,
                                    modifier = Modifier.size(36.dp).testTag("chat_back_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "Voltar",
                                        tint = Color.White
                                    )
                                }

                                // Avatar da Mina com indicador Online
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clickable(onClick = onOpenStudio)
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.mina_avatar_face),
                                        contentDescription = "Mina",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .border(1.5.dp, SakuraPink, CircleShape)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(MinaOnlineGreen)
                                            .border(1.5.dp, NightVoid, CircleShape)
                                            .align(Alignment.BottomEnd)
                                    )
                                }

                                Column {
                                    Text(
                                        text = "Mina",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(MinaOnlineGreen)
                                        )
                                        Text(
                                            text = "Online",
                                            fontSize = 12.sp,
                                            color = TextSecondary
                                        )
                                    }
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                // Botão 📞 de Chamada por Voz
                                IconButton(
                                    onClick = {
                                        val hasPerm = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.RECORD_AUDIO
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (hasPerm) {
                                            isVoiceCallMode = true
                                            viewModel.startVoiceInput()
                                        } else {
                                            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        }
                                    },
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(NightPlum)
                                        .testTag("chat_voice_call_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Call,
                                        contentDescription = "Chamada por Voz",
                                        tint = SakuraPinkBright,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }

                                // Menu ☰
                                Box {
                                    IconButton(
                                        onClick = { showMenu = true },
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Menu,
                                            contentDescription = "Mais opções",
                                            tint = Color.White
                                        )
                                    }
                                    DropdownMenu(
                                        expanded = showMenu,
                                        onDismissRequest = { showMenu = false },
                                        containerColor = NightCard
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text("Configurar Voz") },
                                            onClick = {
                                                showMenu = false
                                                showVoiceSheet = true
                                            },
                                            leadingIcon = {
                                                Icon(Icons.Default.RecordVoiceOver, contentDescription = null, tint = SakuraPink)
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Limpar Histórico") },
                                            onClick = {
                                                showMenu = false
                                                viewModel.clearChat()
                                            },
                                            leadingIcon = {
                                                Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = CoralAlert)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                },
                bottomBar = {
                    // BARRA INFERIOR: 📎 + Campo de Texto + 🎙️ + Botão Enviar ➤
                    Surface(
                        color = GlassFillDark,
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .imePadding()
                            .border(1.dp, GlassBorder, RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            // Imagem anexada prévia
                            attachedBitmap?.let { bmp ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = "Anexo",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .border(1.dp, SakuraPink, RoundedCornerShape(8.dp))
                                    )
                                    Text(
                                        text = "Imagem anexada",
                                        fontSize = 12.sp,
                                        color = SakuraPinkBright,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(onClick = { attachedBitmap = null }) {
                                        Icon(Icons.Default.Close, contentDescription = "Remover", tint = Color.White)
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                // Ícone Anexo 📎
                                IconButton(
                                    onClick = {
                                        photoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AttachFile,
                                        contentDescription = "Anexar imagem",
                                        tint = TextSecondary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }

                                // Campo de Texto com Cantos Arredondados
                                Surface(
                                    shape = RoundedCornerShape(24.dp),
                                    color = NightCard,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(46.dp)
                                        .border(1.dp, GlassBorder, RoundedCornerShape(24.dp))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 14.dp),
                                        contentAlignment = Alignment.CenterStart
                                    ) {
                                        if (inputText.isEmpty()) {
                                            Text(
                                                text = "Digite sua mensagem...",
                                                color = TextTertiary,
                                                fontSize = 14.sp
                                            )
                                        }
                                        BasicTextField(
                                            value = inputText,
                                            onValueChange = { inputText = it },
                                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = Color.White),
                                            cursorBrush = SolidColor(SakuraPink),
                                            singleLine = true,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("chat_input_field")
                                        )
                                    }
                                }

                                // Botão de Microfone 🎙️
                                IconButton(
                                    onClick = {
                                        val hasPerm = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.RECORD_AUDIO
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (hasPerm) viewModel.toggleVoiceInput()
                                        else audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isListening) Icons.Default.Mic else Icons.Default.MicNone,
                                        contentDescription = "Falar",
                                        tint = if (isListening) SakuraPinkBright else TextSecondary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }

                                // Botão de Enviar ➤ com Degradê
                                Surface(
                                    shape = CircleShape,
                                    color = Color.Transparent,
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            if ((inputText.isNotBlank() || attachedBitmap != null) && !isProcessing) {
                                                val textToSend = inputText
                                                val bmp = attachedBitmap
                                                inputText = ""
                                                attachedBitmap = null
                                                viewModel.sendMessage(textToSend, bmp)
                                            }
                                        }
                                        .testTag("chat_send_btn")
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(MinaButtonGradient),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Send,
                                            contentDescription = "Enviar",
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    // Erro se houver
                    if (aiError != null) {
                        Surface(
                            color = CoralAlert.copy(alpha = 0.2f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                                .border(1.dp, CoralAlert, RoundedCornerShape(12.dp)),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                text = aiError ?: "",
                                color = Color.White,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    // Feed de Mensagens
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(vertical = 12.dp)
                    ) {
                        items(messages, key = { it.id }) { msg ->
                            val isMsgSpeaking = isSpeaking && speakingMessageId == msg.id
                            CanonicalChatBubble(
                                msg = msg,
                                isSpeakingThis = isMsgSpeaking,
                                onSpeak = {
                                    if (isMsgSpeaking) viewModel.stopSpeaking()
                                    else viewModel.speakText(msg.content, msg.id)
                                },
                                onCopy = { text ->
                                    clipboardManager.setText(AnnotatedString(text))
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar("Copiado!")
                                    }
                                }
                            )
                        }

                        // Mensagem em streaming da Mina
                        if (streamingText.isNotEmpty()) {
                            item(key = "streaming_msg") {
                                CanonicalChatBubble(
                                    msg = ChatMessageEntity(
                                        role = "mina",
                                        content = streamingText,
                                        modelUsed = "Gemini"
                                    ),
                                    isSpeakingThis = false,
                                    onSpeak = null,
                                    onCopy = {}
                                )
                            }
                        }

                        // Indicador de digitação: "••• Mina está digitando..."
                        if (isProcessing && streamingText.isEmpty()) {
                            item(key = "typing_indicator") {
                                TypingIndicatorBubble()
                            }
                        }
                    }
                }
            }
        }
    }

    if (showVoiceSheet) {
        VoiceSettingsSheet(
            viewModel = viewModel,
            onDismiss = { showVoiceSheet = false }
        )
    }
}

/**
 * Balão de mensagem estilizado exatamente como no design showcase:
 * - Usuário: à direita, card roxo elegante `#381C65` com horário + check duplo ✓✓.
 * - Mina: à esquerda, avatar circular `#mina_avatar_face` + card de vidro escuro `#1E1236`.
 */
@Composable
private fun CanonicalChatBubble(
    msg: ChatMessageEntity,
    isSpeakingThis: Boolean,
    onSpeak: (() -> Unit)?,
    onCopy: (String) -> Unit
) {
    val isUser = msg.role == "user"
    val timeFormat = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val formattedTime = remember(msg.timestamp) { timeFormat.format(Date(msg.timestamp)) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom
    ) {
        // Se for a Mina, renderiza o avatar dela à esquerda
        if (!isUser) {
            Image(
                painter = painterResource(id = R.drawable.mina_avatar_face),
                contentDescription = "Mina",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .border(1.dp, SakuraPink, CircleShape)
            )
            Spacer(modifier = Modifier.width(8.dp))
        }

        Surface(
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isUser) 18.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 18.dp
            ),
            color = if (isUser) Color(0xFF381C65) else Color(0xFF1E1236),
            modifier = Modifier
                .widthIn(max = 280.dp)
                .border(
                    1.dp,
                    if (isSpeakingThis) SakuraPink else if (isUser) Color(0xFF5B2E9E) else GlassBorder,
                    RoundedCornerShape(
                        topStart = 18.dp,
                        topEnd = 18.dp,
                        bottomStart = if (isUser) 18.dp else 4.dp,
                        bottomEnd = if (isUser) 4.dp else 18.dp
                    )
                )
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                SelectionContainer {
                    Text(
                        text = msg.content,
                        fontSize = 14.sp,
                        color = Color.White,
                        lineHeight = 20.sp
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Linha de timestamp + status de envio
                Row(
                    modifier = Modifier.align(Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (!isUser && onSpeak != null) {
                        Icon(
                            imageVector = if (isSpeakingThis) Icons.Default.StopCircle else Icons.Default.VolumeUp,
                            contentDescription = "Ouvir",
                            tint = SakuraPinkBright,
                            modifier = Modifier
                                .size(14.dp)
                                .clickable(onClick = onSpeak)
                        )
                    }

                    Text(
                        text = formattedTime,
                        fontSize = 10.sp,
                        color = TextTertiary
                    )

                    if (isUser) {
                        Text(
                            text = "✓✓",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = LavenderGlow
                        )
                    }
                }
            }
        }
    }
}

/**
 * Indicador de Digitação ("••• Mina está digitando...")
 */
@Composable
private fun TypingIndicatorBubble() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Image(
            painter = painterResource(id = R.drawable.mina_avatar_face),
            contentDescription = "Mina",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .border(1.dp, SakuraPink, CircleShape)
        )
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color(0xFF1E1236),
            modifier = Modifier.border(1.dp, GlassBorder, RoundedCornerShape(18.dp))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "•••",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = SakuraPinkBright
                )
                Text(
                    text = "Mina está digitando...",
                    fontSize = 12.sp,
                    color = TextSecondary
                )
            }
        }
    }
}

/**
 * Overlay da Chamada por Voz (Screen 3 da prancha de design):
 * - Status superior: "Ouvindo...".
 * - Forma de onda sonora central reativa à voz.
 * - Controles inferiores: fechar, botão central de microfone com pulso e botão vermelho de desligar.
 */
@Composable
private fun VoiceCallOverlay(
    isListening: Boolean,
    isSpeaking: Boolean,
    amplitude: Float,
    onClose: () -> Unit,
    onMicToggle: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "pulse_wave")
    val wavePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 6.28f,
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "phase"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NightVoid)
    ) {
        // Imagem da Mina ao fundo
        Image(
            painter = painterResource(id = R.drawable.mina_hero_lingerie),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 120.dp)
        )

        // Degradê escuro sobre a imagem
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            NightVoid.copy(alpha = 0.5f),
                            Color.Transparent,
                            NightVoid.copy(alpha = 0.85f),
                            NightVoid
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(24.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Status Pill
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = GlassFillDark,
                modifier = Modifier.border(1.dp, GlassBorder, RoundedCornerShape(20.dp))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (isSpeaking) SakuraPink else MinaOnlineGreen)
                    )
                    Text(
                        text = if (isSpeaking) "Mina falando..." else if (isListening) "Ouvindo..." else "Pressione o microfone",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White
                    )
                }
            }

            // Centro: Forma de Onda Sonora Fluida
            Canvas(
                modifier = Modifier
                    .fillMaxWidth(0.7f)
                    .height(60.dp)
            ) {
                val barCount = 14
                val barWidth = 4.dp.toPx()
                val totalWidth = size.width
                val spacing = (totalWidth - (barCount * barWidth)) / (barCount - 1)

                for (i in 0 until barCount) {
                    val s = (sin((wavePhase + i * 0.5).toDouble()).toFloat() + 1f) / 2f
                    val dynAmp = if (isListening || isSpeaking) (0.2f + amplitude * 0.8f) else 0.15f
                    val barH = (12.dp.toPx() + (s * 36.dp.toPx() * dynAmp)).coerceIn(8.dp.toPx(), size.height)
                    val x = i * (barWidth + spacing)
                    val y = (size.height - barH) / 2f

                    drawRoundRect(
                        color = if (i % 2 == 0) SakuraPinkBright else LavenderGlow,
                        topLeft = Offset(x, y),
                        size = Size(barWidth, barH),
                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                    )
                }
            }

            // Rodapé: Controles da Chamada (Fechar, Botão Central Mic, Botão Desligar)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Fechar
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(GlassFillDark)
                        .border(1.dp, GlassBorder, CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Fechar",
                        tint = Color.White
                    )
                }

                // Botão Central de Microfone
                Surface(
                    shape = CircleShape,
                    color = Color.Transparent,
                    modifier = Modifier
                        .size(68.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onMicToggle)
                        .shadow(12.dp, CircleShape)
                        .testTag("voice_call_center_mic")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MinaButtonGradient)
                            .border(2.dp, SakuraPinkBright, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isListening) Icons.Default.Mic else Icons.Default.MicNone,
                            contentDescription = "Microfone",
                            tint = Color.White,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }

                // Desligar Chamada (Vermelho)
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFDC2626))
                        .testTag("voice_call_hangup_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.CallEnd,
                        contentDescription = "Desligar chamada",
                        tint = Color.White
                    )
                }
            }
        }
    }
}
