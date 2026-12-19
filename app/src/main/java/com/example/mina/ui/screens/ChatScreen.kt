package com.example.mina.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import com.example.mina.data.MinaSpeechEngine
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
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Weekend
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.derivedStateOf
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
import com.example.mina.data.AssistantDefaults
import com.example.mina.data.AssistantSheet
import com.example.mina.data.AttachmentKind
import com.example.mina.data.ChatMessage
import com.example.mina.data.DocumentAttachmentHelper
import com.example.mina.data.ImageStorageHelper
import com.example.mina.data.PendingAttachment
import com.example.mina.data.SavedDocumentRecord
import com.example.mina.data.UserProfile
import com.example.mina.ui.ChatStreamState
import com.example.mina.ui.components.AttachmentPickerDialog
import com.example.mina.ui.components.DocumentLibraryDialog
import com.example.mina.ui.components.MinaOutfitImage
import com.example.mina.ui.components.ScreenVisionPickerDialog
import com.example.mina.ui.components.rememberScreenVisionActions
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
    savedDocuments: List<SavedDocumentRecord> = emptyList(),
    devServerUrl: String = "",
    assistantSheets: Map<String, AssistantSheet> = emptyMap(),
    nextTurnSpeaker: String = profile.activeAssistant,
    onSelectAssistantMode: (String, Boolean) -> Unit = { _, _ -> },
    onOpenManu: () -> Unit = {},
    onOpenDevStudio: () -> Unit = {},
    onDeleteSavedDocument: (String) -> Unit = {},
    onSendMessage: (String, Bitmap?, String?, List<PendingAttachment>) -> Unit,
    onOpenVoiceChat: () -> Unit,
    onOpenRoom: () -> Unit,
    onClearChat: () -> Unit,
    onDismissError: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val minaSheet = assistantSheets["mina"] ?: AssistantDefaults.defaultMinaSheet()
    val manuSheet = assistantSheets["manu"] ?: AssistantDefaults.defaultManuSheet()

    var inputText by remember { mutableStateOf("") }
    var pendingAttachments by remember { mutableStateOf<List<PendingAttachment>>(emptyList()) }
    var isLoadingAttachment by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }
    var showAttachmentPicker by remember { mutableStateOf(false) }
    var showDocumentLibrary by remember { mutableStateOf(false) }
    var showScreenVisionDialog by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()

    val speechEngine = remember(context) {
        MinaSpeechEngine(
            context = context,
            pitch = profile.voicePitch,
            speechRate = profile.voiceSpeed,
            selectedVoiceName = profile.voiceName
        )
    }

    LaunchedEffect(profile.voicePitch, profile.voiceSpeed, profile.voiceName) {
        speechEngine.updateVoiceConfig(profile.voicePitch, profile.voiceSpeed, profile.voiceName)
    }

    androidx.compose.runtime.DisposableEffect(speechEngine) {
        onDispose {
            speechEngine.destroy()
        }
    }

    fun appendAttachments(newItems: List<PendingAttachment>) {
        if (newItems.isEmpty()) return
        val combined = (pendingAttachments + newItems).take(DocumentAttachmentHelper.MAX_ATTACHMENTS_PER_MESSAGE)
        if (pendingAttachments.size + newItems.size > DocumentAttachmentHelper.MAX_ATTACHMENTS_PER_MESSAGE) {
            localError = "Limite de ${DocumentAttachmentHelper.MAX_ATTACHMENTS_PER_MESSAGE} anexos por mensagem."
        }
        pendingAttachments = combined
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(DocumentAttachmentHelper.MAX_ATTACHMENTS_PER_MESSAGE)
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                localError = null
                isLoadingAttachment = true
                val loaded = mutableListOf<PendingAttachment>()
                var firstErr: String? = null
                for (uri in uris) {
                    ImageStorageHelper.savePickedImage(context, uri, subfolder = "chat_images")
                        .onSuccess { (path, bitmap) ->
                            loaded.add(
                                PendingAttachment(
                                    displayName = "foto_${System.currentTimeMillis() % 10000}.jpg",
                                    kind = AttachmentKind.IMAGE,
                                    extension = "jpg",
                                    fileSizeBytes = java.io.File(path).length(),
                                    localPath = path,
                                    bitmap = bitmap
                                )
                            )
                        }
                        .onFailure { err ->
                            if (firstErr == null) firstErr = err.localizedMessage
                        }
                }
                appendAttachments(loaded)
                if (firstErr != null && loaded.isEmpty()) {
                    localError = firstErr ?: "Não foi possível carregar as imagens."
                }
                isLoadingAttachment = false
            }
        }
    }

    var pendingCameraUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var pendingCameraFile by remember { mutableStateOf<java.io.File?>(null) }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { saved ->
        val uri = pendingCameraUri
        val file = pendingCameraFile
        pendingCameraUri = null
        pendingCameraFile = null
        if (saved && uri != null) {
            scope.launch {
                localError = null
                isLoadingAttachment = true
                com.example.mina.data.ImageStorageHelper.savePickedImage(context, uri, subfolder = "chat_images")
                    .onSuccess { (path, bitmap) ->
                        appendAttachments(
                            listOf(
                                PendingAttachment(
                                    displayName = "camera_${System.currentTimeMillis() % 10000}.jpg",
                                    kind = AttachmentKind.IMAGE,
                                    extension = "jpg",
                                    fileSizeBytes = java.io.File(path).length(),
                                    localPath = path,
                                    bitmap = bitmap
                                )
                            )
                        )
                    }
                    .onFailure { err ->
                        localError = err.localizedMessage ?: "Não foi possível salvar a foto da câmera."
                    }
                runCatching { file?.delete() }
                isLoadingAttachment = false
            }
        } else {
            runCatching { file?.delete() }
        }
    }

    fun launchCameraCapture() {
        runCatching {
            val (uri, file) = com.example.mina.data.MinaDeviceHelper.createTempCameraCapture(context)
            pendingCameraUri = uri
            pendingCameraFile = file
            takePictureLauncher.launch(uri)
        }.onFailure { err ->
            localError = err.localizedMessage ?: "Não foi possível abrir a câmera."
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchCameraCapture()
        } else {
            localError = "Permissão de câmera necessária para tirar fotos."
        }
    }

    fun fetchAndInsertLocation() {
        scope.launch {
            localError = null
            isLoadingAttachment = true
            com.example.mina.data.MinaDeviceHelper.fetchCurrentLocation(context)
                .onSuccess { info ->
                    val locationMsg = info.toChatMessage()
                    if (inputText.isBlank()) {
                        inputText = locationMsg
                    } else {
                        inputText = "$inputText\n\n$locationMsg"
                    }
                }
                .onFailure { err ->
                    localError = err.localizedMessage ?: "Não foi possível obter a localização."
                }
            isLoadingAttachment = false
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants.values.any { it }
        if (granted) {
            fetchAndInsertLocation()
        } else {
            localError = "Permissão de localização necessária para compartilhar sua posição."
        }
    }

    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                localError = null
                isLoadingAttachment = true
                val loaded = mutableListOf<PendingAttachment>()
                var firstErr: String? = null
                for (uri in uris) {
                    DocumentAttachmentHelper.loadFromUri(context, uri)
                        .onSuccess { loaded.add(it) }
                        .onFailure { err ->
                            if (firstErr == null) firstErr = err.localizedMessage
                        }
                }
                appendAttachments(loaded)
                if (firstErr != null) {
                    localError = firstErr
                }
                isLoadingAttachment = false
            }
        }
    }

    val screenVisionActions = rememberScreenVisionActions(
        onCaptured = { result ->
            localError = null
            appendAttachments(
                listOf(
                    PendingAttachment(
                        displayName = "captura_tela.jpg",
                        kind = AttachmentKind.IMAGE,
                        extension = "jpg",
                        fileSizeBytes = java.io.File(result.path).length(),
                        localPath = result.path,
                        bitmap = result.bitmap
                    )
                )
            )
            if (inputText.isBlank()) {
                inputText = "Mina, olha a minha tela agora e me diz o que você está vendo! Dá a sua opinião sincera e comente sobre o que está nela ♡"
            }
        },
        onError = { err ->
            localError = err
        }
    )

    val hasAttachment = pendingAttachments.isNotEmpty()

    fun triggerSend() {
        if ((inputText.isNotBlank() || hasAttachment) && !streamState.isTyping && !isLoadingAttachment) {
            onSendMessage(inputText, null, null, pendingAttachments)
            inputText = ""
            pendingAttachments = emptyList()
        }
    }

    val isNearBottom by remember {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()
                ?: return@derivedStateOf true
            val lastIndex = layoutInfo.totalItemsCount - 1
            if (lastVisible.index < lastIndex - 1) return@derivedStateOf false
            if (lastVisible.index == lastIndex) {
                val bottomEdge = lastVisible.offset + lastVisible.size
                bottomEdge <= layoutInfo.viewportEndOffset + 140
            } else {
                true
            }
        }
    }

    LaunchedEffect(messages.size) {
        val total = messages.size + if (streamState.isTyping) 1 else 0
        if (total > 0) {
            listState.animateScrollToItem(total - 1, scrollOffset = 100_000)
        }
    }

    LaunchedEffect(streamState.streamingText) {
        if (streamState.isTyping && isNearBottom) {
            val total = messages.size + 1
            listState.scrollToItem(total - 1, scrollOffset = 100_000)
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
                            val headerTitle = when {
                                profile.dualModeEnabled -> "${minaSheet.name} & ${manuSheet.name}"
                                profile.activeAssistant == "manu" -> manuSheet.name
                                else -> minaSheet.name
                            }
                            val typingSpeakerName = if (streamState.activeSpeaker == "manu") manuSheet.name else minaSheet.name
                            Text(
                                text = headerTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(if (streamState.usedFailover) MinaSakuraPink else MinaOnlineGreen)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = when {
                                        streamState.isTyping -> "$typingSpeakerName digitando..."
                                        !streamState.activeProviderLabel.isNullOrBlank() -> streamState.activeProviderLabel
                                        profile.dualModeEnabled -> "Turnos alternados"
                                        else -> "Online"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (streamState.usedFailover) MinaSakuraPink else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showScreenVisionDialog = true },
                        modifier = Modifier.testTag("chat_view_screen_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Visibility,
                            contentDescription = "Ver Tela",
                            tint = MinaSakuraPink
                        )
                    }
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
                        onClick = onOpenDevStudio,
                        modifier = Modifier.testTag("chat_dev_studio_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Terminal,
                            contentDescription = "Estúdio Dev e Termux",
                            tint = if (devServerUrl.isNotBlank()) MinaOnlineGreen else MinaSakuraPink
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
                .background(MaterialTheme.colorScheme.background)
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
        ) {
            if (devServerUrl.isNotBlank()) {
                Surface(
                    color = MinaOnlineGreen.copy(alpha = 0.14f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("chat_active_server_banner")
                        .clickable { onOpenDevStudio() }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "🌐 Servidor Local ativo: $devServerUrl",
                            style = MaterialTheme.typography.labelMedium,
                            color = MinaOnlineGreen,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "Abrir",
                            style = MaterialTheme.typography.labelMedium,
                            color = MinaSakuraPink,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            // Assistant Mode Switcher Strip (Mina | Manu | Ambas por Turnos)
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val isMinaOnly = !profile.dualModeEnabled && profile.activeAssistant != "manu"
                    val isManuOnly = !profile.dualModeEnabled && profile.activeAssistant == "manu"
                    val isDual = profile.dualModeEnabled

                    ChatAssistantChip(
                        label = "🌸 ${minaSheet.name}",
                        selected = isMinaOnly,
                        testTag = "chat_mode_mina",
                        onClick = { onSelectAssistantMode("mina", false) }
                    )
                    ChatAssistantChip(
                        label = "💜 ${manuSheet.name}",
                        selected = isManuOnly,
                        testTag = "chat_mode_manu",
                        onClick = { onSelectAssistantMode("manu", false) }
                    )
                    ChatAssistantChip(
                        label = "👥 Ambas (Turnos)",
                        selected = isDual,
                        testTag = "chat_mode_dual",
                        onClick = { onSelectAssistantMode(profile.activeAssistant, true) }
                    )
                    if (isDual) {
                        Text(
                            text = "Vez: ${if (nextTurnSpeaker == "manu") manuSheet.name else minaSheet.name}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MinaSakuraPink,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .border(
                                1.dp,
                                MinaSakuraPink.copy(alpha = 0.45f),
                                RoundedCornerShape(16.dp)
                            )
                            .clip(RoundedCornerShape(16.dp))
                            .testTag("chat_edit_sheets_button")
                            .clickable { onOpenManu() }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Editar fichas",
                                tint = MinaSakuraPink,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Fichas",
                                style = MaterialTheme.typography.labelSmall,
                                color = MinaSakuraPink,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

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

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(messages, key = { it.id.ifEmpty { "${it.sender}_${it.timeLabel}_${it.text.hashCode()}" } }) { msg ->
                        val speakerRole = msg.resolvedSpeaker()
                        val isUser = speakerRole == "user"
                        val displayText = msg.displayBody()
                        val imgPath = chatImagePaths["${msg.sender}_${msg.text.trim()}"]
                        val speakerSheet = if (speakerRole == "manu") manuSheet else minaSheet
                        ChatBubbleRow(
                            text = displayText,
                            timeLabel = msg.timeLabel,
                            isUser = isUser,
                            speakerRole = speakerRole,
                            speakerName = speakerSheet.name,
                            manuAvatarPath = manuSheet.avatarPath,
                            outfitId = profile.selectedOutfitId,
                            customOutfitPath = customOutfitPath,
                            attachedImagePath = imgPath,
                            onSpeak = if (!isUser) {
                                {
                                    speechEngine.updateVoiceConfig(
                                        speakerSheet.voicePitch,
                                        speakerSheet.voiceSpeed,
                                        speakerSheet.voiceName
                                    )
                                    speechEngine.speak(displayText)
                                }
                            } else null
                        )
                    }

                    if (streamState.isTyping) {
                        val typingSheet = if (streamState.activeSpeaker == "manu") manuSheet else minaSheet
                        item(key = "streaming_indicator") {
                            ChatBubbleRow(
                                text = streamState.streamingText.ifBlank { "••• ${typingSheet.name} está digitando..." },
                                timeLabel = "Agora",
                                isUser = false,
                                speakerRole = streamState.activeSpeaker,
                                speakerName = typingSheet.name,
                                manuAvatarPath = manuSheet.avatarPath,
                                outfitId = profile.selectedOutfitId,
                                customOutfitPath = customOutfitPath,
                                attachedImagePath = null,
                                onSpeak = null
                            )
                        }
                    }
                }

                if (!isNearBottom && (streamState.isTyping || messages.isNotEmpty())) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MinaVioletDeep.copy(alpha = 0.9f),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(12.dp)
                            .minimumInteractiveComponentSize()
                            .border(1.dp, MinaSakuraPink.copy(alpha = 0.65f), RoundedCornerShape(18.dp))
                            .clip(RoundedCornerShape(18.dp))
                            .testTag("chat_scroll_bottom_button")
                            .clickable {
                                scope.launch {
                                    val total = messages.size + if (streamState.isTyping) 1 else 0
                                    if (total > 0) {
                                        listState.animateScrollToItem(total - 1, scrollOffset = 100_000)
                                    }
                                }
                            }
                    ) {
                        Text(
                            text = "Fim ↓",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            // Loading indicator while decoding large images/documents
            if (isLoadingAttachment) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            color = MinaSakuraPink,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Preparando anexo...",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            // Attached multi-file preview strip before sending
            if (pendingAttachments.isNotEmpty()) {
                val hasDocs = pendingAttachments.any { it.kind != AttachmentKind.IMAGE }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(pendingAttachments.indices.toList()) { idx ->
                                val item = pendingAttachments[idx]
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier
                                        .widthIn(min = 150.dp, max = 220.dp)
                                        .border(
                                            1.dp,
                                            MinaVioletPrimary.copy(alpha = 0.35f),
                                            RoundedCornerShape(12.dp)
                                        )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(start = 6.dp, end = 2.dp, top = 6.dp, bottom = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (item.bitmap != null) {
                                            Image(
                                                bitmap = item.bitmap.asImageBitmap(),
                                                contentDescription = item.displayName,
                                                modifier = Modifier
                                                    .size(44.dp)
                                                    .clip(RoundedCornerShape(8.dp)),
                                                contentScale = ContentScale.Crop
                                            )
                                        } else {
                                            val docIcon = when (item.kind) {
                                                AttachmentKind.PDF -> Icons.Default.PictureAsPdf
                                                AttachmentKind.CSV -> Icons.Default.TableChart
                                                else -> Icons.Default.Description
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .size(44.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(MinaVioletPrimary.copy(alpha = 0.22f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = docIcon,
                                                    contentDescription = item.kind.label,
                                                    tint = MinaSakuraPink,
                                                    modifier = Modifier.size(22.dp)
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = item.displayName,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1
                                            )
                                            Text(
                                                text = item.shortMetaLabel(),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .testTag("chat_remove_attachment_$idx")
                                                .clickable {
                                                    pendingAttachments = pendingAttachments.filterIndexed { i, _ -> i != idx }
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Remover ${item.displayName}",
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        val suggestions = if (hasDocs) {
                            listOf(
                                if (pendingAttachments.size > 1) "Resuma todos ♡" else "Resuma esse arquivo ♡",
                                "Pontos principais",
                                "Compare / analise"
                            )
                        } else {
                            listOf(
                                "O que acha? ♡",
                                "Opinião sincera 😏",
                                "Explique o que vê"
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            suggestions.forEach { suggestion ->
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
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                    )
                                }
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
                            onClick = { showAttachmentPicker = true },
                            modifier = Modifier.testTag("chat_attach_image_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.AttachFile,
                                contentDescription = "Anexar imagem ou documento",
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
                            .clickable(enabled = (inputText.isNotBlank() || hasAttachment) && !streamState.isTyping && !isLoadingAttachment) {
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

    if (showAttachmentPicker) {
        AttachmentPickerDialog(
            savedDocumentCount = savedDocuments.size,
            onDismiss = { showAttachmentPicker = false },
            onPickImage = {
                photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onTakePhoto = {
                if (com.example.mina.data.MinaDeviceHelper.hasCameraPermission(context)) {
                    launchCameraCapture()
                } else {
                    cameraPermissionLauncher.launch(android.Manifest.permission.CAMERA)
                }
            },
            onPickDocument = {
                documentPickerLauncher.launch(DocumentAttachmentHelper.ALL_DEVICE_FILE_MIME_TYPES)
            },
            onOpenLibrary = {
                showDocumentLibrary = true
            },
            onShareLocation = {
                if (com.example.mina.data.MinaDeviceHelper.hasLocationPermission(context)) {
                    fetchAndInsertLocation()
                } else {
                    locationPermissionLauncher.launch(com.example.mina.data.MinaDeviceHelper.LOCATION_PERMISSIONS)
                }
            },
            onOpenScreenVision = {
                showScreenVisionDialog = true
            }
        )
    }

    if (showDocumentLibrary) {
        DocumentLibraryDialog(
            documents = savedDocuments,
            onSelectDocument = { record ->
                scope.launch {
                    isLoadingAttachment = true
                    DocumentAttachmentHelper.loadSavedDocumentAsAttachment(context, record)
                        .onSuccess { loaded -> appendAttachments(listOf(loaded)) }
                        .onFailure { err ->
                            localError = err.localizedMessage ?: "Não foi possível reabrir este documento."
                        }
                    isLoadingAttachment = false
                }
            },
            onDeleteDocument = onDeleteSavedDocument,
            onDismiss = { showDocumentLibrary = false }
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
}

@Composable
private fun ChatAssistantChip(
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (selected) MinaVioletPrimary.copy(alpha = 0.72f) else MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .border(
                1.dp,
                if (selected) MinaSakuraPink else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                RoundedCornerShape(16.dp)
            )
            .clip(RoundedCornerShape(16.dp))
            .testTag(testTag)
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
        )
    }
}

@Composable
private fun ChatBubbleRow(
    text: String,
    timeLabel: String,
    isUser: Boolean,
    speakerRole: String = if (isUser) "user" else "mina",
    speakerName: String = if (speakerRole == "manu") "Manu" else "Mina",
    manuAvatarPath: String? = null,
    outfitId: String,
    customOutfitPath: String?,
    attachedImagePath: String?,
    onSpeak: ((String) -> Unit)? = null
) {
    val isManu = speakerRole == "manu"
    val attachedBitmap = remember(attachedImagePath) {
        ImageStorageHelper.loadBitmapFromPath(attachedImagePath)
    }
    val manuAvatarBitmap = remember(manuAvatarPath) {
        ImageStorageHelper.loadBitmapFromPath(manuAvatarPath)
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom
    ) {
        if (!isUser) {
            if (isManu) {
                if (manuAvatarBitmap != null) {
                    Image(
                        bitmap = manuAvatarBitmap.asImageBitmap(),
                        contentDescription = speakerName,
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .border(1.2.dp, MinaSakuraPink, CircleShape),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(listOf(MinaVioletPrimary, MinaSakuraPink))
                            )
                            .border(1.2.dp, MinaSakuraPink, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${speakerName.take(1).uppercase()}♡",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            } else {
                MinaOutfitImage(
                    outfitId = outfitId,
                    customOutfitPath = customOutfitPath,
                    contentDescription = speakerName,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .border(1.2.dp, MinaSakuraPink.copy(alpha = 0.75f), CircleShape),
                    contentScale = ContentScale.Crop
                )
            }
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
                                    if (isManu) MinaSakuraPink.copy(alpha = 0.65f)
                                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                                    bubbleShape
                                )
                        }
                    )
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (!isUser) {
                        Text(
                            text = if (isManu) "$speakerName 💜" else "$speakerName 🌸",
                            style = MaterialTheme.typography.labelSmall,
                            color = MinaSakuraPink,
                            fontWeight = FontWeight.Bold
                        )
                    }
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!isUser && onSpeak != null) {
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .testTag("chat_message_speak_button")
                                    .clickable { onSpeak(text) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.VolumeUp,
                                    contentDescription = if (isManu) "Ouvir voz da Manu" else "Ouvir voz da Mina",
                                    tint = MinaSakuraPink,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        } else {
                            Spacer(modifier = Modifier.size(1.dp))
                        }
                        Text(
                            text = if (isUser) "$timeLabel ✓✓" else timeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isUser) {
                                Color.White.copy(alpha = 0.78f)
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                            }
                        )
                    }
                }
            }
        }
    }
}
