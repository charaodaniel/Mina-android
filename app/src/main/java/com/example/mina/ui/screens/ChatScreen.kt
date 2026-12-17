package com.example.mina.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import android.speech.tts.TextToSpeech
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Weekend
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.mina.data.ChatMessage
import com.example.mina.data.ImageStorageHelper
import com.example.mina.data.UserProfile
import com.example.mina.ui.ChatStreamState
import com.example.mina.ui.components.MinaOutfitImage
import com.example.mina.ui.theme.MinaOnlineGreen
import com.example.mina.ui.theme.MinaSakuraPink
import com.example.mina.ui.theme.MinaVioletDeep
import com.example.mina.ui.theme.MinaVioletPrimary
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    profile: UserProfile,
    customOutfitPath: String?,
    messages: List<ChatMessage>,
    chatImagePaths: Map<String, String>,
    streamState: ChatStreamState,
    onSendMessage: (String, Bitmap?, String?) -> Unit,
    onOpenVoiceChat: () -> Unit,
    onOpenRoom: () -> Unit,
    onClearChat: () -> Unit,
    onDismissError: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var inputText by remember { mutableStateOf("") }
    var pendingBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var pendingImagePath by remember { mutableStateOf<String?>(null) }
    var localError by remember { mutableStateOf<String?>(null) }

    val listState = rememberLazyListState()

    val tts = remember(context) {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                engine?.language = java.util.Locale("pt", "BR")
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
            }
        }
        engine
    }

    androidx.compose.runtime.DisposableEffect(tts) {
        onDispose {
            tts.stop()
            tts.shutdown()
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                localError = null
                ImageStorageHelper.savePickedImage(context, uri, subfolder = "chat_images")
                    .onSuccess { (path, bitmap) ->
                        pendingImagePath = path
                        pendingBitmap = bitmap
                    }
                    .onFailure { err ->
                        localError = err.localizedMessage ?: "Não foi possível carregar a imagem."
                    }
            }
        }
    }

    val screenPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                localError = null
                ImageStorageHelper.savePickedImage(context, uri, subfolder = "chat_screen_caps")
                    .onSuccess { (path, bitmap) ->
                        pendingImagePath = path
                        pendingBitmap = bitmap
                        inputText = "Mina, olha a minha tela agora e me diz o que você está vendo! Dá a sua opinião sincera e comente sobre o que está nela ♡"
                    }
                    .onFailure { err ->
                        localError = err.localizedMessage ?: "Não foi possível carregar a captura da tela."
                    }
            }
        }
    }

    fun triggerSend() {
        if ((inputText.isNotBlank() || pendingBitmap != null) && !streamState.isTyping) {
            onSendMessage(inputText, pendingBitmap, pendingImagePath)
            inputText = ""
            pendingBitmap = null
            pendingImagePath = null
        }
    }

    LaunchedEffect(messages.size, streamState.streamingText) {
        val total = messages.size + if (streamState.isTyping) 1 else 0
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("chat_back_button")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Voltar"
                        )
                    }
                },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        MinaOutfitImage(
                            outfitId = profile.selectedOutfitId,
                            customOutfitPath = customOutfitPath,
                            contentDescription = "Avatar da Mina",
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .border(1.5.dp, MinaSakuraPink, CircleShape),
                            contentScale = ContentScale.Crop
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Mina",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(MinaOnlineGreen)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = if (streamState.isTyping) "Digitando..." else "Online",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = onOpenVoiceChat,
                        modifier = Modifier.testTag("chat_voice_call_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Phone,
                            contentDescription = "Conversa por Voz",
                            tint = MinaSakuraPink
                        )
                    }
                    IconButton(
                        onClick = onOpenRoom,
                        modifier = Modifier.testTag("chat_room_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Weekend,
                            contentDescription = "Quarto Virtual"
                        )
                    }
                    IconButton(
                        onClick = onClearChat,
                        modifier = Modifier.testTag("chat_clear_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteSweep,
                            contentDescription = "Reiniciar Conversa"
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .background(MaterialTheme.colorScheme.background)
        ) {
            val activeError = localError ?: streamState.errorMessage
            if (activeError != null) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = activeError,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = {
                            localError = null
                            onDismissError()
                        }) {
                            Text("OK")
                        }
                    }
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(messages, key = { it.id.ifEmpty { "${it.sender}_${it.timeLabel}_${it.text.hashCode()}" } }) { msg ->
                    val isUser = msg.sender == "user"
                    val imgPath = chatImagePaths["${msg.sender}_${msg.text.trim()}"]
                    ChatBubbleRow(
                        text = msg.text,
                        timeLabel = msg.timeLabel,
                        isUser = isUser,
                        outfitId = profile.selectedOutfitId,
                        customOutfitPath = customOutfitPath,
                        attachedImagePath = imgPath
                    )
                }

                if (streamState.isTyping) {
                    item(key = "streaming_indicator") {
                        ChatBubbleRow(
                            text = streamState.streamingText.ifBlank { "••• Mina está digitando..." },
                            timeLabel = "Agora",
                            isUser = false,
                            outfitId = profile.selectedOutfitId,
                            customOutfitPath = customOutfitPath,
                            attachedImagePath = null
                        )
                    }
                }
            }

            // Attached image preview strip before sending
            val previewBmp = pendingBitmap
            if (previewBmp != null) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Image(
                            bitmap = previewBmp.asImageBitmap(),
                            contentDescription = "Imagem anexada",
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(10.dp)),
                            contentScale = ContentScale.Crop
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Imagem pronta para a Mina ver ♡",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(32.dp)
                                .clip(CircleShape)
                                .clickable {
                                    pendingBitmap = null
                                    pendingImagePath = null
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Remover imagem",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    // Quick suggestion chips for photo analysis / opinion
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            "O que acha dessa foto? ♡",
                            "Dá sua opinião sincera 😏",
                            "Pesquisa sobre isso 🔍"
                        ).forEach { suggestion ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MinaVioletPrimary.copy(alpha = 0.22f),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { inputText = suggestion }
                            ) {
                                Text(
                                    text = suggestion,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MinaSakuraPink,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Message input bar (glowing twilight pill matching reference mockup)
            Surface(
                color = MaterialTheme.colorScheme.background,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(28.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .border(
                                1.dp,
                                MinaVioletPrimary.copy(alpha = 0.45f),
                                RoundedCornerShape(28.dp)
                            )
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.testTag("chat_attach_image_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.AttachFile,
                                contentDescription = "Enviar imagem para Mina ver",
                                tint = MinaSakuraPink
                            )
                        }

                        OutlinedTextField(
                            value = inputText,
                            onValueChange = { inputText = it },
                            placeholder = {
                                Text(
                                    text = "Digite sua mensagem...",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                                )
                            },
                            singleLine = false,
                            maxLines = 3,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color.Transparent,
                                unfocusedBorderColor = Color.Transparent,
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent
                            ),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = { triggerSend() }),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("chat_message_input")
                        )

                        IconButton(
                            onClick = onOpenVoiceChat,
                            modifier = Modifier.testTag("chat_mic_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Mic,
                                contentDescription = "Falar por Voz",
                                tint = MinaSakuraPink
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(listOf(MinaVioletDeep, MinaVioletPrimary))
                            )
                            .border(1.dp, MinaSakuraPink.copy(alpha = 0.6f), CircleShape)
                            .testTag("chat_send_button")
                            .clickable(enabled = (inputText.isNotBlank() || pendingBitmap != null) && !streamState.isTyping) {
                                triggerSend()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Enviar",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatBubbleRow(
    text: String,
    timeLabel: String,
    isUser: Boolean,
    outfitId: String,
    customOutfitPath: String?,
    attachedImagePath: String?
) {
    val attachedBitmap = remember(attachedImagePath) {
        ImageStorageHelper.loadBitmapFromPath(attachedImagePath)
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom
    ) {
        if (!isUser) {
            MinaOutfitImage(
                outfitId = outfitId,
                customOutfitPath = customOutfitPath,
                contentDescription = "Mina",
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .border(1.2.dp, MinaSakuraPink.copy(alpha = 0.75f), CircleShape),
                contentScale = ContentScale.Crop
            )
            Spacer(modifier = Modifier.width(8.dp))
        }

        val bubbleShape = if (isUser) {
            RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 4.dp)
        } else {
            RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomEnd = 18.dp, bottomStart = 4.dp)
        }

        Column(
            horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
            modifier = Modifier.widthIn(max = 282.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(bubbleShape)
                    .then(
                        if (isUser) {
                            Modifier
                                .background(
                                    Brush.linearGradient(listOf(MinaVioletDeep, MinaVioletPrimary))
                                )
                                .border(1.dp, MinaSakuraPink.copy(alpha = 0.35f), bubbleShape)
                        } else {
                            Modifier
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .border(
                                    1.dp,
                                    MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                                    bubbleShape
                                )
                        }
                    )
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (attachedBitmap != null) {
                        Image(
                            bitmap = attachedBitmap.asImageBitmap(),
                            contentDescription = "Imagem enviada",
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 200.dp)
                                .clip(RoundedCornerShape(12.dp)),
                            contentScale = ContentScale.Crop
                        )
                    }
                    Text(
                        text = text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (isUser) Color.White else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (isUser) "$timeLabel ✓✓" else timeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isUser) {
                            Color.White.copy(alpha = 0.78f)
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                        },
                        modifier = Modifier.align(Alignment.End)
                    )
                }
            }
        }
    }
}
