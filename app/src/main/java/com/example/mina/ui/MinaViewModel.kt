package com.example.mina.ui

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mina.data.AiProviderCatalog
import com.example.mina.data.AiProviderRouting
import com.example.mina.data.AiProviderType
import com.example.mina.data.AssistantDefaults
import com.example.mina.data.AssistantSheet
import com.example.mina.data.AttachmentKind
import com.example.mina.data.ChatMessage
import com.example.mina.data.ClonedArtifact
import com.example.mina.data.CustomOutfitRecord
import com.example.mina.data.DevProjectRecord
import com.example.mina.data.DevServerStatus
import com.example.mina.data.DevStack
import com.example.mina.data.DocumentAttachmentHelper
import com.example.mina.data.GitHubCloneService
import com.example.mina.data.ImageStorageHelper
import com.example.mina.data.LocalAiProviderStore
import com.example.mina.data.LocalMinaStore
import com.example.mina.data.MemoryMoment
import com.example.mina.data.MinaAiService
import com.example.mina.data.MinaCatalog
import com.example.mina.data.MinaDevWorkspace
import com.example.mina.data.MinaLocalDevServer
import com.example.mina.data.MinaMemoryExtractor
import com.example.mina.data.MinaOfflineAssistantEngine
import com.example.mina.data.MinaRepository
import com.example.mina.data.MinaScreenKey
import com.example.mina.data.MinaShynessReactionHelper
import com.example.mina.data.MultiProviderSettings
import com.example.mina.data.PendingAttachment
import com.example.mina.data.ProviderEndpointConfig
import com.example.mina.data.ProviderTestResult
import com.example.mina.data.SavedDocumentRecord
import com.example.mina.data.SettingToggleCommand
import com.example.mina.data.TermuxBridge
import com.example.mina.data.TermuxDispatchResult
import com.example.mina.data.UserProfile
import com.example.mina.data.VoiceSettingTarget
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "MinaViewModel"
private const val STOP_TIMEOUT_MILLIS = 5000L

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class ChatStreamState(
    val isTyping: Boolean = false,
    val streamingText: String = "",
    val errorMessage: String? = null,
    val activeProviderLabel: String? = null,
    val usedFailover: Boolean = false,
    val activeSpeaker: String = "mina"
)

data class RoomState(
    val bubbleText: String = "Vamos assistir um anime juntos? ♡",
    val affectionBurst: Int = 0,
    val isBusy: Boolean = false,
    val errorMessage: String? = null,
    val activeSpeaker: String = "mina"
)

data class CloneState(
    val isCloning: Boolean = false,
    val progressMessage: String? = null,
    val errorMessage: String? = null
)

class MinaViewModel(
    private val localStore: LocalMinaStore,
    private val repository: MinaRepository,
    private val aiService: MinaAiService,
    private val currentUserId: String?,
    private val providerStore: LocalAiProviderStore? = null
) : ViewModel() {

    private fun Throwable.unwrapFirestoreException(): Throwable {
        val firestoreError = generateSequence(this) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && this is CancellationException) throw this
        return firestoreError ?: this
    }

    val profileState: StateFlow<UiState<UserProfile>> = if (currentUserId == null) {
        localStore.profileFlow
            .map<UserProfile, UiState<UserProfile>> { UiState.Success(it) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Success(localStore.getProfile())
            )
    } else {
        combine(
            repository.observeUserProfile(currentUserId),
            localStore.profileFlow
        ) { remoteProfile, localProfile ->
            val base = remoteProfile ?: UserProfile(userId = currentUserId)
            base.copy(
                activeAssistant = localProfile.activeAssistant,
                dualModeEnabled = localProfile.dualModeEnabled,
                voiceName = localProfile.voiceName.ifBlank { base.voiceName }
            )
        }
            .map<UserProfile, UiState<UserProfile>> { UiState.Success(it) }
            .catch { error ->
                val root = error.unwrapFirestoreException()
                Log.w(TAG, "Error observing profile", root)
                emit(UiState.Error(root.message ?: "Erro ao carregar perfil"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )
    }

    val messagesState: StateFlow<UiState<List<ChatMessage>>> = if (currentUserId == null) {
        localStore.messagesFlow
            .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Success(localStore.getMessages())
            )
    } else {
        repository.observeMessages(currentUserId)
            .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
            .catch { error ->
                val root = error.unwrapFirestoreException()
                Log.w(TAG, "Error observing messages", root)
                emit(UiState.Error(root.message ?: "Erro ao carregar conversas"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )
    }

    val memoriesState: StateFlow<UiState<List<MemoryMoment>>> = if (currentUserId == null) {
        localStore.memoriesFlow
            .map<List<MemoryMoment>, UiState<List<MemoryMoment>>> { UiState.Success(it) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Success(localStore.getMemories())
            )
    } else {
        repository.observeMemories(currentUserId)
            .map<List<MemoryMoment>, UiState<List<MemoryMoment>>> { UiState.Success(it) }
            .catch { error ->
                val root = error.unwrapFirestoreException()
                Log.w(TAG, "Error observing memories", root)
                emit(UiState.Error(root.message ?: "Erro ao carregar memórias"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )
    }

    private val _chatStreamState = MutableStateFlow(ChatStreamState())
    val chatStreamState: StateFlow<ChatStreamState> = _chatStreamState.asStateFlow()

    private val _roomState = MutableStateFlow(RoomState())
    val roomState: StateFlow<RoomState> = _roomState.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    val customOutfitPath: StateFlow<String?> = localStore.customOutfitPathFlow
    val customOutfits: StateFlow<List<CustomOutfitRecord>> = localStore.customOutfitsFlow
    val selectedScenarioId: StateFlow<String?> = localStore.selectedScenarioIdFlow
    val chatImagePaths: StateFlow<Map<String, String>> = localStore.chatImagePathsFlow
    val uploadedImages: StateFlow<List<String>> = localStore.uploadedImagesFlow
    val clonedRepoName: StateFlow<String> = localStore.clonedRepoNameFlow
    val clonedAtLabel: StateFlow<String> = localStore.clonedAtLabelFlow
    val clonedArtifacts: StateFlow<List<ClonedArtifact>> = localStore.clonedArtifactsFlow
    val savedDocuments: StateFlow<List<SavedDocumentRecord>> = localStore.savedDocumentsFlow
    val wakeWordEnabled: StateFlow<Boolean> = localStore.wakeWordEnabledFlow
    val handsFreeEnabled: StateFlow<Boolean> = localStore.handsFreeEnabledFlow
    val locationSharingEnabled: StateFlow<Boolean> = localStore.locationSharingEnabledFlow
    val lastLocationSummary: StateFlow<String> = localStore.lastLocationSummaryFlow
    val devProjects: StateFlow<List<DevProjectRecord>> = localStore.devProjectsFlow
    val assistantSheets: StateFlow<Map<String, AssistantSheet>> = localStore.assistantSheetsFlow

    private val localDevServer = MinaLocalDevServer()
    val devServerStatus: StateFlow<DevServerStatus> = localDevServer.statusFlow

    private val _lastTermuxResult = MutableStateFlow<TermuxDispatchResult?>(null)
    val lastTermuxResult: StateFlow<TermuxDispatchResult?> = _lastTermuxResult.asStateFlow()

    private val _cloneState = MutableStateFlow(CloneState())
    val cloneState: StateFlow<CloneState> = _cloneState.asStateFlow()

    private val _fallbackProviderSettings = MutableStateFlow(MultiProviderSettings())
    val providerSettings: StateFlow<MultiProviderSettings> =
        providerStore?.settingsFlow ?: _fallbackProviderSettings.asStateFlow()

    override fun onCleared() {
        super.onCleared()
        localDevServer.stop(silent = true)
    }

    init {
        if (currentUserId != null) {
            viewModelScope.launch {
                repository.ensureInitialUserData(
                    userId = currentUserId,
                    seedProfile = localStore.getProfile(),
                    seedMessages = localStore.getMessages(),
                    seedMemories = localStore.getMemories()
                ).onFailure { e ->
                    Log.e(TAG, "Failed to initialize user data", e)
                    _statusBanner.value = e.localizedMessage ?: "Falha ao sincronizar dados na nuvem."
                }
            }
        }
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun clearChatError() {
        _chatStreamState.value = _chatStreamState.value.copy(errorMessage = null)
    }

    fun sendMessage(
        rawText: String,
        attachedImage: Bitmap? = null,
        attachedImagePath: String? = null,
        context: Context? = null,
        screenKey: MinaScreenKey = MinaScreenKey.CHAT,
        attachedDocument: PendingAttachment? = null,
        attachedDocuments: List<PendingAttachment> = emptyList(),
        onAiReplyComplete: ((String) -> Unit)? = null
    ) {
        val allAttachments = buildList {
            if (attachedDocument != null) add(attachedDocument)
            addAll(attachedDocuments)
        }
        val docOnlyAttachments = allAttachments.filter { it.kind != AttachmentKind.IMAGE }
        val allBitmaps = buildList {
            if (attachedImage != null) add(attachedImage)
            for (item in allAttachments) {
                if (item.bitmap != null) add(item.bitmap)
            }
        }

        val userPromptText = rawText.trim().ifBlank {
            when {
                docOnlyAttachments.size == 1 ->
                    "Mina, analise este arquivo (${docOnlyAttachments.first().displayName}) e me explique os pontos principais ♡"
                docOnlyAttachments.size > 1 ->
                    "Mina, analise todos esses ${docOnlyAttachments.size} arquivos anexados e me explique os pontos principais ♡"
                allBitmaps.isNotEmpty() ->
                    "O que você acha dessa imagem? ♡"
                else -> ""
            }
        }
        if (userPromptText.isEmpty() || _chatStreamState.value.isTyping) return

        val effectiveImagePath = attachedImagePath ?: allAttachments.firstOrNull { !it.localPath.isNullOrBlank() }?.localPath
        val displayMessage = if (docOnlyAttachments.isNotEmpty()) {
            val header = docOnlyAttachments.joinToString("\n") { "📎 ${it.displayName} (${it.shortMetaLabel()})" }
            "$header\n$userPromptText"
        } else {
            userPromptText
        }
        val aiPromptMessage = buildString {
            for (doc in docOnlyAttachments) {
                val docCtx = doc.buildPromptContext()
                if (!docCtx.isNullOrBlank()) {
                    appendLine(docCtx)
                    appendLine()
                }
            }
            if (docOnlyAttachments.isNotEmpty()) {
                append("Pedido do usuário: ")
            }
            append(userPromptText)
        }

        val profile = (profileState.value as? UiState.Success)?.data
            ?: UserProfile(userId = currentUserId ?: "local")
        val history = (messagesState.value as? UiState.Success)?.data ?: emptyList()
        val memories = (memoriesState.value as? UiState.Success)?.data ?: emptyList()
        val responder = resolveNextResponder(profile, history)
        val currentProviderSettings = providerSettings.value
        val effectiveScreenKey = if (allBitmaps.isNotEmpty()) MinaScreenKey.SCREEN_VISION else screenKey
        val primaryTarget = AiProviderRouting.resolvePrimaryTarget(
            screenKey = if (allBitmaps.isNotEmpty() && currentProviderSettings.screenAssignments[MinaScreenKey.SCREEN_VISION] != null) {
                MinaScreenKey.SCREEN_VISION
            } else {
                screenKey
            },
            defaultProfileModel = profile.selectedModel,
            settings = currentProviderSettings
        )

        viewModelScope.launch {
            _chatStreamState.value = ChatStreamState(
                isTyping = true,
                streamingText = "",
                errorMessage = null,
                activeProviderLabel = "${primaryTarget.provider.shortName} • ${AiProviderCatalog.shortLabelForModel(primaryTarget.modelId)}",
                usedFailover = false,
                activeSpeaker = responder
            )

            // Save sent documents into the device-local document library for quick reuse
            if (context != null && docOnlyAttachments.isNotEmpty()) {
                val dateLabel = java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale("pt", "BR")).format(java.util.Date())
                for (doc in docOnlyAttachments) {
                    val savedTextPath = doc.extractedText?.let {
                        DocumentAttachmentHelper.saveTextToLibraryFile(context, it)
                    }
                    localStore.saveDocumentRecord(
                        SavedDocumentRecord(
                            id = java.util.UUID.randomUUID().toString(),
                            displayName = doc.displayName,
                            kindName = doc.kind.name,
                            extension = doc.extension,
                            metaLabel = doc.shortMetaLabel(),
                            savedAtLabel = dateLabel,
                            fileSizeBytes = doc.fileSizeBytes,
                            previewPath = doc.localPath,
                            textFilePath = savedTextPath,
                            snippet = doc.extractedText?.take(500).orEmpty(),
                            pageCount = doc.pageCount,
                            rowCount = doc.rowCount
                        )
                    )
                }
            }

            if (!effectiveImagePath.isNullOrBlank()) {
                localStore.recordChatImage("user", displayMessage, effectiveImagePath)
            }

            if (currentUserId == null) {
                localStore.addMessage("user", displayMessage)
            } else {
                val saveUserResult = repository.addMessage(currentUserId, "user", displayMessage)
                if (saveUserResult.isFailure) {
                    val err = saveUserResult.exceptionOrNull()
                    _chatStreamState.value = ChatStreamState(
                        isTyping = false,
                        errorMessage = err?.localizedMessage ?: "Falha ao enviar mensagem."
                    )
                    return@launch
                }
            }

            // Auto-extract durable personal facts from the user's message into Memories
            if (docOnlyAttachments.isEmpty()) {
                val extractedFacts = MinaMemoryExtractor.extractNewFacts(userPromptText, memories)
                if (extractedFacts.isNotEmpty()) {
                    for (fact in extractedFacts) {
                        if (currentUserId == null) {
                            localStore.addMemory(fact.title, fact.iconType)
                        } else {
                            repository.addMemory(currentUserId, fact.title, fact.iconType)
                        }
                    }
                    _statusBanner.value = "Nova memória salva ♡: ${extractedFacts.first().title}"
                }
            }

            // Direct Dev Studio / Termux / Local Server actions (works seamlessly online and offline)
            val directDevIntent = if (docOnlyAttachments.isEmpty()) {
                MinaOfflineAssistantEngine.parseDevIntent(userPromptText)
            } else {
                null
            }
            if (context != null && directDevIntent in setOf("DEV_CREATE_WEB_CHAT", "DEV_START_SERVER", "DEV_STOP_SERVER", "DEV_OPEN_TERMUX")) {
                val devReply = executeChatDevIntent(context, directDevIntent!!, responder)
                if (currentUserId == null) {
                    localStore.addMessage(responder, devReply)
                } else {
                    repository.addMessage(currentUserId, responder, devReply)
                }
                _chatStreamState.value = ChatStreamState(
                    isTyping = false,
                    streamingText = "",
                    errorMessage = null,
                    activeProviderLabel = "Estúdio Dev • Local",
                    usedFailover = false,
                    activeSpeaker = responder
                )
                onAiReplyComplete?.invoke(devReply)
                return@launch
            }

            // Check if Offline Mode (global or per-screen) or direct Device Command
            val isOfflineModel = primaryTarget.provider == AiProviderType.OFFLINE ||
                profile.selectedModel == "mina-offline-compact" && currentProviderSettings.screenAssignments[effectiveScreenKey] == null
            val isDeviceCommand = docOnlyAttachments.isEmpty() && MinaOfflineAssistantEngine.isDeviceOrOfflineCommand(userPromptText)
            val sheetsSnapshot = localStore.getAssistantSheets()

            if (context != null && (isOfflineModel || isDeviceCommand)) {
                val offlineResult = MinaOfflineAssistantEngine.execute(
                    context = context,
                    rawInput = userPromptText,
                    profile = profile,
                    hasAttachedImage = allBitmaps.isNotEmpty(),
                    speakerRole = responder,
                    assistantSheets = sheetsSnapshot
                )

                if (isOfflineModel || (offlineResult.executedAction != null && offlineResult.executedAction != "OFFLINE_COMPANION_CHAT")) {
                    offlineResult.settingToggle?.let { toggle ->
                        applyVoiceSettingToggle(toggle)
                    }
                    if (offlineResult.executedAction?.startsWith("CHOOSE_OUTFIT:") == true) {
                        val parts = offlineResult.executedAction.split(":")
                        if (parts.size >= 4) {
                            saveAppearance(parts[1], parts[2], parts[3])
                        }
                    }

                    val reply = if (offlineResult.executedAction?.startsWith("DEV_") == true) {
                        executeChatDevIntent(context, offlineResult.executedAction, responder)
                    } else {
                        offlineResult.replyText
                    }
                    if (currentUserId == null) {
                        localStore.addMessage(responder, reply)
                    } else {
                        repository.addMessage(currentUserId, responder, reply)
                    }
                    _chatStreamState.value = ChatStreamState(
                        isTyping = false,
                        streamingText = "",
                        errorMessage = null,
                        activeProviderLabel = "Offline • ${sheetsSnapshot[responder]?.name ?: if (responder == "manu") "Manu" else "Mina"}",
                        usedFailover = false,
                        activeSpeaker = responder
                    )
                    onAiReplyComplete?.invoke(reply)
                    return@launch
                }
            }

            try {
                val result = aiService.streamReplyWithFailover(
                    userMessage = aiPromptMessage,
                    historyMessages = history,
                    profile = profile,
                    memories = memories,
                    screenKey = screenKey,
                    providerSettings = currentProviderSettings,
                    attachedImages = allBitmaps,
                    clonedRepoName = localStore.getClonedRepoName(),
                    clonedArtifacts = localStore.getClonedArtifacts(),
                    customOutfits = localStore.getCustomOutfits(),
                    selectedScenarioId = localStore.getSelectedScenarioId(),
                    userLocationSummary = if (localStore.locationSharingEnabledFlow.value) {
                        localStore.lastLocationSummaryFlow.value
                    } else {
                        ""
                    },
                    devProjects = localStore.getDevProjects(),
                    devServerUrl = activeServerPromptLabel(),
                    speakerRole = responder,
                    dualModeEnabled = profile.dualModeEnabled,
                    assistantSheets = sheetsSnapshot,
                    onProviderStatus = { provider, modelId, isFailover ->
                        val label = "${provider.shortName} • ${AiProviderCatalog.shortLabelForModel(modelId)}" +
                            if (isFailover) " (failover)" else ""
                        _chatStreamState.value = _chatStreamState.value.copy(
                            activeProviderLabel = label,
                            usedFailover = isFailover
                        )
                    },
                    onChunk = { partial ->
                        _chatStreamState.value = _chatStreamState.value.copy(
                            isTyping = true,
                            streamingText = partial,
                            errorMessage = null,
                            activeSpeaker = responder
                        )
                    }
                )
                val finalLabel = "${result.provider.shortName} • ${AiProviderCatalog.shortLabelForModel(result.modelId)}" +
                    if (result.usedFailover) " (failover)" else ""
                val finalReplyText = processAiDevProjectDirective(context, result.text)
                if (currentUserId == null) {
                    localStore.addMessage(responder, finalReplyText)
                } else {
                    repository.addMessage(currentUserId, responder, finalReplyText)
                }
                _chatStreamState.value = ChatStreamState(
                    isTyping = false,
                    streamingText = "",
                    errorMessage = null,
                    activeProviderLabel = finalLabel,
                    usedFailover = result.usedFailover,
                    activeSpeaker = responder
                )
                onAiReplyComplete?.invoke(finalReplyText)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "All configured AI providers failed; checking offline fallback", e)
                if (context != null) {
                    val fallbackResult = MinaOfflineAssistantEngine.execute(
                        context = context,
                        rawInput = userPromptText,
                        profile = profile,
                        hasAttachedImage = allBitmaps.isNotEmpty(),
                        speakerRole = responder,
                        assistantSheets = sheetsSnapshot
                    )
                    val offlineNotice = if (fallbackResult.executedAction == "OFFLINE_COMPANION_CHAT") {
                        "${fallbackResult.replyText}\n\n(🌸 Nota: Respondido pelo motor offline integrado após failover)"
                    } else {
                        fallbackResult.replyText
                    }
                    if (currentUserId == null) {
                        localStore.addMessage(responder, offlineNotice)
                    } else {
                        repository.addMessage(currentUserId, responder, offlineNotice)
                    }
                    _chatStreamState.value = ChatStreamState(
                        isTyping = false,
                        streamingText = "",
                        errorMessage = null,
                        activeProviderLabel = "Offline • Failover",
                        usedFailover = true,
                        activeSpeaker = responder
                    )
                    onAiReplyComplete?.invoke(offlineNotice)
                } else {
                    _chatStreamState.value = ChatStreamState(
                        isTyping = false,
                        errorMessage = e.localizedMessage ?: "Não foi possível obter resposta.",
                        activeSpeaker = responder
                    )
                }
            }
        }
    }

    fun addCustomOutfitModel(
        context: Context,
        uri: Uri,
        name: String,
        description: String,
        category: String,
        occasion: String,
        isScenario: Boolean,
        styleLevel: String,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            ImageStorageHelper.savePickedImage(context, uri, subfolder = "custom_outfits")
                .onSuccess { (path, _) ->
                    val recordId = "custom_${java.util.UUID.randomUUID().toString().take(8)}"
                    val safeStyle = MinaShynessReactionHelper.normalizeStyleLabel(styleLevel)
                    val record = CustomOutfitRecord(
                        id = recordId,
                        name = name.trim().take(32).ifBlank { if (isScenario) "Cenário Novo" else "Roupa Nova" },
                        description = description.trim().take(100),
                        category = category.ifBlank { "Especial" },
                        occasion = occasion.ifBlank { "Dia a Dia" },
                        imagePath = path,
                        isScenario = isScenario,
                        styleLevel = safeStyle
                    )
                    localStore.addCustomOutfitRecord(record)
                    val reaction = MinaShynessReactionHelper.evaluateReaction(
                        outfitName = record.name,
                        styleLevel = safeStyle,
                        description = record.description,
                        occasion = record.occasion,
                        isScenario = isScenario
                    )
                    if (!isScenario) {
                        val safeOcc = if (occasion in MinaCatalog.occasions) occasion else "Dia a Dia"
                        val nextExpr = if (reaction.isShy) "Envergonhada" else "Sorriso"
                        localStore.updateAppearance(record.id, safeOcc, nextExpr)
                        if (currentUserId != null) {
                            repository.updateAppearance(
                                currentUserId,
                                selectedOutfitId = record.id,
                                selectedOccasion = safeOcc,
                                selectedExpression = nextExpr
                            )
                        }
                    }
                    _statusBanner.value = reaction.message
                    onComplete()
                }
                .onFailure { err ->
                    Log.e(TAG, "Failed to save custom outfit model", err)
                    _statusBanner.value = err.localizedMessage ?: "Não foi possível carregar o modelo."
                }
        }
    }

    fun deleteCustomOutfitModel(recordId: String) {
        localStore.deleteCustomOutfitRecord(recordId)
        _statusBanner.value = "Modelo removido do guarda-roupa."
    }

    fun updateCustomOutfitModel(
        recordId: String,
        name: String,
        description: String,
        category: String,
        occasion: String,
        isScenario: Boolean,
        styleLevel: String
    ) {
        val existing = localStore.getCustomOutfits().firstOrNull { it.id == recordId } ?: return
        val safeStyle = MinaShynessReactionHelper.normalizeStyleLabel(styleLevel)
        val updated = existing.copy(
            name = name.trim().take(32).ifBlank { if (isScenario) "Cenário Personalizado" else "Roupa Personalizada" },
            description = description.trim().take(100),
            category = category.ifBlank { "Especial" },
            occasion = occasion.ifBlank { "Dia a Dia" },
            isScenario = isScenario,
            styleLevel = safeStyle
        )
        localStore.updateCustomOutfitRecord(updated)

        val currentProfile = (profileState.value as? UiState.Success)?.data ?: localStore.getProfile()
        if (!isScenario && currentProfile.selectedOutfitId == recordId) {
            val reaction = MinaShynessReactionHelper.evaluateReaction(
                outfitName = updated.name,
                styleLevel = safeStyle,
                description = updated.description,
                occasion = updated.occasion,
                isScenario = false
            )
            val safeOcc = if (occasion in MinaCatalog.occasions) occasion else currentProfile.selectedOccasion
            val nextExpr = if (reaction.isShy) "Envergonhada" else currentProfile.selectedExpression
            localStore.updateAppearance(recordId, safeOcc, nextExpr)
            if (currentUserId != null) {
                viewModelScope.launch {
                    repository.updateAppearance(currentUserId, recordId, safeOcc, nextExpr)
                }
            }
            _statusBanner.value = if (reaction.isShy) reaction.message else "Modelo \"${updated.name}\" atualizado ♡"
        } else {
            _statusBanner.value = "Modelo \"${updated.name}\" atualizado ♡"
        }
    }

    fun selectCustomScenario(scenarioId: String?) {
        localStore.setSelectedScenarioId(scenarioId)
        val scenarioName = scenarioId?.let { id ->
            localStore.getCustomOutfits().firstOrNull { it.id == id }?.name
        }
        _statusBanner.value = if (scenarioName != null) {
            "Cenário aplicado: $scenarioName ♡"
        } else {
            "Cenário padrão restaurado."
        }
    }

    fun uploadCustomOutfit(context: Context, uri: Uri, onComplete: () -> Unit = {}) {
        val profile = (profileState.value as? UiState.Success)?.data
            ?: UserProfile(userId = currentUserId ?: "local")
        viewModelScope.launch {
            ImageStorageHelper.savePickedImage(context, uri, subfolder = "custom_outfits")
                .onSuccess { (path, _) ->
                    localStore.setCustomOutfitPath(path)
                    if (currentUserId != null) {
                        repository.updateAppearance(
                            currentUserId,
                            selectedOutfitId = "custom_photo",
                            selectedOccasion = profile.selectedOccasion,
                            selectedExpression = profile.selectedExpression
                        )
                    }
                    _statusBanner.value = "Foto da Mina carregada ♡"
                    onComplete()
                }
                .onFailure { err ->
                    Log.e(TAG, "Failed to save custom outfit image", err)
                    _statusBanner.value = err.localizedMessage ?: "Não foi possível carregar a imagem."
                }
        }
    }

    fun uploadGalleryImage(context: Context, uri: Uri) {
        viewModelScope.launch {
            ImageStorageHelper.savePickedImage(context, uri, subfolder = "user_gallery")
                .onSuccess { (path, _) ->
                    localStore.addUploadedImage(path)
                    _statusBanner.value = "Imagem carregada com sucesso ♡"
                }
                .onFailure { err ->
                    Log.e(TAG, "Failed to upload gallery image", err)
                    _statusBanner.value = err.localizedMessage ?: "Erro ao carregar imagem."
                }
        }
    }

    fun useGalleryImageAsMina(path: String) {
        val profile = (profileState.value as? UiState.Success)?.data
            ?: UserProfile(userId = currentUserId ?: "local")
        localStore.setCustomOutfitPath(path)
        if (currentUserId != null) {
            viewModelScope.launch {
                repository.updateAppearance(
                    currentUserId,
                    selectedOutfitId = "custom_photo",
                    selectedOccasion = profile.selectedOccasion,
                    selectedExpression = profile.selectedExpression
                )
            }
        }
        _statusBanner.value = "Imagem aplicada no visual da Mina ♡"
    }

    fun removeGalleryImage(path: String) {
        localStore.removeUploadedImage(path)
        _statusBanner.value = "Imagem removida da galeria."
    }

    fun cloneGitHubRepository(
        context: Context,
        repoInput: String,
        token: String? = null
    ) {
        if (_cloneState.value.isCloning) return
        viewModelScope.launch {
            _cloneState.value = CloneState(
                isCloning = true,
                progressMessage = "Iniciando git clone...",
                errorMessage = null
            )
            GitHubCloneService.cloneRepository(
                context = context,
                repoInput = repoInput,
                personalAccessToken = token,
                onProgress = { msg ->
                    _cloneState.value = _cloneState.value.copy(progressMessage = msg)
                }
            ).onSuccess { result ->
                localStore.saveCloneResult(result)
                _cloneState.value = CloneState(
                    isCloning = false,
                    progressMessage = null,
                    errorMessage = null
                )
                _statusBanner.value = "Clonado: ${result.savedImagePaths.size} imagens e ${result.artifacts.size} arquivos ♡"
            }.onFailure { err ->
                Log.e(TAG, "GitHub clone failed", err)
                _cloneState.value = CloneState(
                    isCloning = false,
                    progressMessage = null,
                    errorMessage = err.localizedMessage ?: "Erro ao clonar repositório."
                )
            }
        }
    }

    fun clearCloneError() {
        _cloneState.value = _cloneState.value.copy(errorMessage = null)
    }

    fun sendArtifactToChat(artifact: ClonedArtifact) {
        val snippet = artifact.content.take(2500)
        sendMessage("Mina, analise este arquivo do repositório (${artifact.path}):\n\n$snippet")
    }

    fun sendGalleryImageToChat(path: String, context: Context? = null) {
        viewModelScope.launch {
            val bitmap = withContext(Dispatchers.IO) {
                ImageStorageHelper.loadBitmapFromPath(path)
            }
            if (bitmap == null) {
                _statusBanner.value = "Não foi possível abrir esta imagem."
                return@launch
            }
            sendMessage(
                rawText = "O que você acha dessa imagem? ♡",
                attachedImage = bitmap,
                attachedImagePath = path,
                context = context,
                screenKey = MinaScreenKey.SCREEN_VISION
            )
        }
    }

    fun triggerRoomAction(actionType: String) {
        if (_roomState.value.isBusy) return
        val profile = (profileState.value as? UiState.Success)?.data
            ?: UserProfile(userId = currentUserId ?: "local")
        val memories = (memoriesState.value as? UiState.Success)?.data ?: emptyList()
        val sheets = localStore.getAssistantSheets()
        val responder = if (profile.dualModeEnabled) {
            if (_roomState.value.activeSpeaker == "mina") "manu" else "mina"
        } else {
            if (profile.activeAssistant.equals("manu", ignoreCase = true)) "manu" else "mina"
        }
        val activeName = sheets[responder]?.name ?: if (responder == "manu") "Manu" else "Mina"

        val prompt = when (actionType) {
            "pet" -> "O usuário acabou de fazer carinho em você ($activeName) no quarto virtual. Reaja como a $activeName em 1 ou 2 frases curtas."
            "gift" -> "O usuário te deu um presente surpresa (flores de sakura e docinhos) no quarto virtual. Reaja como a $activeName em 1 ou 2 frases curtas."
            else -> "O usuário tocou em você ($activeName) no quarto virtual para chamar atenção. Diga algo combinando com a personalidade da $activeName em 1 ou 2 frases."
        }

        viewModelScope.launch {
            _roomState.value = _roomState.value.copy(isBusy = true, errorMessage = null, activeSpeaker = responder)
            try {
                val reaction = aiService.generateQuickReaction(
                    actionPrompt = prompt,
                    profile = profile,
                    memories = memories,
                    screenKey = MinaScreenKey.ROOM,
                    providerSettings = providerSettings.value,
                    speakerRole = responder,
                    dualModeEnabled = profile.dualModeEnabled,
                    assistantSheets = sheets
                )
                _roomState.value = _roomState.value.copy(
                    bubbleText = reaction,
                    affectionBurst = _roomState.value.affectionBurst + 1,
                    isBusy = false,
                    activeSpeaker = responder
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Room reaction timed out", e)
                _roomState.value = _roomState.value.copy(
                    isBusy = false,
                    errorMessage = "Tempo esgotado ao interagir com $activeName."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Room reaction failed", e)
                val offlineReaction = when {
                    responder == "manu" && actionType == "pet" -> "Ei, gostei desse carinho… chega mais perto 💜😏"
                    responder == "manu" && actionType == "gift" -> "Presente pra mim? Mandou bem demais, adorei! 💜✨"
                    responder == "manu" -> "Tô por aqui no apê! Bora jogar, programar ou conversar? 💜"
                    actionType == "pet" -> "Awn… adorei o carinho na cabeça ♡"
                    actionType == "gift" -> "Que presente lindo! Obrigada, meu bem 🌸💕"
                    else -> "Vamos ficar juntinhos no quarto? ♡"
                }
                _roomState.value = _roomState.value.copy(
                    bubbleText = offlineReaction,
                    affectionBurst = _roomState.value.affectionBurst + 1,
                    isBusy = false,
                    errorMessage = null,
                    activeSpeaker = responder
                )
            }
        }
    }

    fun saveProfileLikes(nickname: String, likes: List<String>) {
        if (currentUserId == null) {
            localStore.updateProfileLikes(nickname, likes)
            _statusBanner.value = "Preferências salvas ♡"
            return
        }
        viewModelScope.launch {
            repository.updateProfileLikes(currentUserId, nickname, likes)
                .onSuccess { _statusBanner.value = "Preferências salvas ♡" }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Erro ao salvar preferências." }
        }
    }

    fun savePersonality(
        affection: Int,
        playfulness: Int,
        shyness: Int,
        initiative: Int,
        conversationStyle: String,
        moreAffectionate: Boolean,
        tellJokes: Boolean
    ) {
        if (currentUserId == null) {
            localStore.updatePersonality(
                affection, playfulness, shyness, initiative,
                conversationStyle, moreAffectionate, tellJokes
            )
            _statusBanner.value = "Personalidade da Mina atualizada ♡"
            return
        }
        viewModelScope.launch {
            repository.updatePersonality(
                currentUserId, affection, playfulness, shyness, initiative,
                conversationStyle, moreAffectionate, tellJokes
            )
                .onSuccess { _statusBanner.value = "Personalidade da Mina atualizada ♡" }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Erro ao salvar personalidade." }
        }
    }

    fun saveAppearance(outfitId: String, occasion: String, expression: String) {
        val customRecord = localStore.getCustomOutfits().firstOrNull { it.id == outfitId }
        val outfit = MinaCatalog.outfitFor(outfitId, localStore.getCustomOutfits())
        val styleLevel = customRecord?.styleLevel
            ?: MinaShynessReactionHelper.inferStyleLevel(outfit.name, outfit.description, occasion)
        val reaction = MinaShynessReactionHelper.evaluateReaction(
            outfitName = outfit.name,
            styleLevel = styleLevel,
            description = outfit.description,
            occasion = occasion,
            isScenario = false
        )
        val effectiveExpression = if (reaction.isShy && expression == "Sorriso") {
            "Envergonhada"
        } else {
            expression
        }
        val bannerText = if (reaction.isShy) reaction.message else "Visual da Mina aplicado ♡"

        if (currentUserId == null) {
            localStore.updateAppearance(outfitId, occasion, effectiveExpression)
            _statusBanner.value = bannerText
            return
        }
        viewModelScope.launch {
            repository.updateAppearance(currentUserId, outfitId, occasion, effectiveExpression)
                .onSuccess { _statusBanner.value = bannerText }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Erro ao aplicar aparência." }
        }
    }

    fun minaAutonomousChooseAppearance(
        onComplete: ((outfitName: String, occasionName: String, speech: String) -> Unit)? = null
    ): Triple<String, String, String> {
        val profile = (profileState.value as? UiState.Success)?.data
            ?: UserProfile(userId = currentUserId ?: "local")
        val availableOutfits = com.example.mina.data.MinaCatalog.outfits
        val chosenOutfit = availableOutfits.filter { it.id != profile.selectedOutfitId }.randomOrNull() ?: availableOutfits.first()
        val chosenOccasion = chosenOutfit.occasion.ifBlank { com.example.mina.data.MinaCatalog.occasions.random() }
        val chosenExpr = listOf("Carinhosa", "Sorriso", "Surpresa").random()
        val isManu = profile.activeAssistant.equals("manu", ignoreCase = true)

        saveAppearance(chosenOutfit.id, chosenOccasion, chosenExpr)
        val speech = if (isManu) {
            "Escolhi o visual ${chosenOutfit.name} no cenário $chosenOccasion! Bora curtir nesse estilo? 😏💜"
        } else {
            "Escolhi o visual ${chosenOutfit.name} e o cenário $chosenOccasion para ficarmos no clima ideal, meu amor! O que achou de me ver assim? Gostou? 😏🌸"
        }
        val who = if (isManu) "Manu" else "Mina"
        _statusBanner.value = "$who escolheu: ${chosenOutfit.name} ($chosenOccasion) ♡"
        onComplete?.invoke(chosenOutfit.name, chosenOccasion, speech)
        return Triple(chosenOutfit.name, chosenOccasion, speech)
    }

    fun saveAiModel(modelId: String, economicMode: Boolean, thinkingMode: String = "Rápido") {
        if (currentUserId == null) {
            localStore.updateAiModel(modelId, economicMode, thinkingMode)
            _statusBanner.value = "Configurações de IA e Pensamento salvas ♡"
            return
        }
        viewModelScope.launch {
            repository.updateAiModel(currentUserId, modelId, economicMode, thinkingMode)
                .onSuccess { _statusBanner.value = "Configurações de IA e Pensamento salvas ♡" }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Erro ao salvar modelo de IA." }
        }
    }

    fun saveProviderSettings(settings: MultiProviderSettings) {
        if (providerStore != null) {
            providerStore.saveSettings(settings)
        } else {
            _fallbackProviderSettings.value = settings
        }
    }

    fun saveAiAndProviderSettings(
        modelId: String,
        economicMode: Boolean,
        thinkingMode: String,
        settings: MultiProviderSettings
    ) {
        saveProviderSettings(settings)
        saveAiModel(modelId, economicMode, thinkingMode)
    }

    fun showBannerMessage(message: String) {
        _statusBanner.value = message
    }

    fun deleteSavedDocument(docId: String) {
        localStore.deleteSavedDocument(docId)
        _statusBanner.value = "Documento removido da biblioteca."
    }

    fun setWakeWordEnabled(enabled: Boolean, announce: Boolean = true) {
        localStore.setWakeWordEnabled(enabled)
        if (announce) {
            _statusBanner.value = if (enabled) {
                "\"Ei Mina\" ativado ♡ Diga \"Ei Mina\" com o app aberto"
            } else {
                "\"Ei Mina\" desativado."
            }
        }
    }

    fun setHandsFreeEnabled(enabled: Boolean, announce: Boolean = false) {
        localStore.setHandsFreeEnabled(enabled)
        if (announce) {
            _statusBanner.value = if (enabled) "Modo mãos livres ativado ♡" else "Modo mãos livres desativado."
        }
    }

    fun applyVoiceSettingToggle(toggle: SettingToggleCommand) {
        val profile = (profileState.value as? UiState.Success)?.data
            ?: localStore.getProfile()
        when (toggle.target) {
            VoiceSettingTarget.VOICE -> saveSettings(
                themeMode = profile.themeMode,
                voiceEnabled = toggle.enable,
                language = profile.language,
                notificationsEnabled = profile.notificationsEnabled,
                animationsEnabled = profile.animationsEnabled
            )
            VoiceSettingTarget.WAKE_WORD -> setWakeWordEnabled(toggle.enable, announce = false)
            VoiceSettingTarget.HANDS_FREE -> setHandsFreeEnabled(toggle.enable, announce = false)
            VoiceSettingTarget.NOTIFICATIONS -> saveSettings(
                themeMode = profile.themeMode,
                voiceEnabled = profile.voiceEnabled,
                language = profile.language,
                notificationsEnabled = toggle.enable,
                animationsEnabled = profile.animationsEnabled
            )
            VoiceSettingTarget.ANIMATIONS -> saveSettings(
                themeMode = profile.themeMode,
                voiceEnabled = profile.voiceEnabled,
                language = profile.language,
                notificationsEnabled = profile.notificationsEnabled,
                animationsEnabled = toggle.enable
            )
            VoiceSettingTarget.THEME_DARK -> saveSettings(
                themeMode = if (toggle.enable) "Escuro" else "Claro",
                voiceEnabled = profile.voiceEnabled,
                language = profile.language,
                notificationsEnabled = profile.notificationsEnabled,
                animationsEnabled = profile.animationsEnabled
            )
            VoiceSettingTarget.THEME_LIGHT -> saveSettings(
                themeMode = if (toggle.enable) "Claro" else "Escuro",
                voiceEnabled = profile.voiceEnabled,
                language = profile.language,
                notificationsEnabled = profile.notificationsEnabled,
                animationsEnabled = profile.animationsEnabled
            )
            VoiceSettingTarget.THEME_AUTO -> saveSettings(
                themeMode = if (toggle.enable) "Automático" else "Escuro",
                voiceEnabled = profile.voiceEnabled,
                language = profile.language,
                notificationsEnabled = profile.notificationsEnabled,
                animationsEnabled = profile.animationsEnabled
            )
            VoiceSettingTarget.ECONOMIC_MODE -> saveAiModel(
                modelId = profile.selectedModel,
                economicMode = toggle.enable,
                thinkingMode = profile.thinkingMode
            )
            VoiceSettingTarget.THINKING_DEEP -> saveAiModel(
                modelId = profile.selectedModel,
                economicMode = profile.economicMode,
                thinkingMode = if (toggle.enable) "Profundo" else "Rápido"
            )
            VoiceSettingTarget.THINKING_FAST -> saveAiModel(
                modelId = profile.selectedModel,
                economicMode = profile.economicMode,
                thinkingMode = if (toggle.enable) "Rápido" else "Profundo"
            )
            VoiceSettingTarget.FAILOVER -> saveProviderSettings(
                providerSettings.value.copy(failoverEnabled = toggle.enable)
            )
            VoiceSettingTarget.OFFLINE_MODE -> {
                val targetModel = if (toggle.enable) "mina-offline-compact" else "gemini-4-hydrogen"
                saveAiModel(
                    modelId = targetModel,
                    economicMode = profile.economicMode,
                    thinkingMode = profile.thinkingMode
                )
            }
            VoiceSettingTarget.MORE_AFFECTIONATE -> savePersonality(
                affection = profile.affection,
                playfulness = profile.playfulness,
                shyness = profile.shyness,
                initiative = profile.initiative,
                conversationStyle = profile.conversationStyle,
                moreAffectionate = toggle.enable,
                tellJokes = profile.tellJokes
            )
            VoiceSettingTarget.TELL_JOKES -> savePersonality(
                affection = profile.affection,
                playfulness = profile.playfulness,
                shyness = profile.shyness,
                initiative = profile.initiative,
                conversationStyle = profile.conversationStyle,
                moreAffectionate = profile.moreAffectionate,
                tellJokes = toggle.enable
            )
        }
        _statusBanner.value = toggle.confirmationMessage
    }

    suspend fun testProviderConnection(config: ProviderEndpointConfig): ProviderTestResult =
        aiService.testProviderConnection(config)

    fun setLocationSharingEnabled(enabled: Boolean, announce: Boolean = true) {
        localStore.setLocationSharingEnabled(enabled)
        if (!enabled && announce) {
            _statusBanner.value = "Compartilhamento de localização desativado."
        } else if (enabled && announce) {
            _statusBanner.value = "Localização ativada para a Mina ♡"
        }
    }

    fun refreshAndSaveLocation(context: Context, onResult: ((String) -> Unit)? = null) {
        viewModelScope.launch {
            com.example.mina.data.MinaDeviceHelper.fetchCurrentLocation(context)
                .onSuccess { info ->
                    val summary = info.toDisplaySummary()
                    localStore.setLastLocationSummary(summary)
                    localStore.setLocationSharingEnabled(true)
                    _statusBanner.value = "Localização atualizada: ${info.label.ifBlank { summary }}"
                    onResult?.invoke(info.toChatMessage())
                }
                .onFailure { err ->
                    _statusBanner.value = err.localizedMessage ?: "Não foi possível obter a localização."
                }
        }
    }

    fun saveDeviceFileToGallery(context: Context, uri: Uri) {
        viewModelScope.launch {
            DocumentAttachmentHelper.loadFromUri(context, uri)
                .onSuccess { att ->
                    if (att.kind == AttachmentKind.IMAGE && att.localPath != null) {
                        localStore.addUploadedImage(att.localPath)
                        _statusBanner.value = "Imagem \"${att.displayName}\" salva na galeria ♡"
                    } else {
                        val dateLabel = java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale("pt", "BR"))
                            .format(java.util.Date())
                        val savedTextPath = att.extractedText?.let {
                            DocumentAttachmentHelper.saveTextToLibraryFile(context, it)
                        }
                        localStore.saveDocumentRecord(
                            SavedDocumentRecord(
                                id = java.util.UUID.randomUUID().toString(),
                                displayName = att.displayName,
                                kindName = att.kind.name,
                                extension = att.extension,
                                metaLabel = att.shortMetaLabel(),
                                savedAtLabel = dateLabel,
                                fileSizeBytes = att.fileSizeBytes,
                                previewPath = att.localPath,
                                textFilePath = savedTextPath,
                                snippet = att.extractedText?.take(500).orEmpty(),
                                pageCount = att.pageCount,
                                rowCount = att.rowCount
                            )
                        )
                        _statusBanner.value = "Arquivo \"${att.displayName}\" salvo na biblioteca ♡"
                    }
                }
                .onFailure { err ->
                    _statusBanner.value = err.localizedMessage ?: "Não foi possível carregar o arquivo."
                }
        }
    }

    fun saveVoiceSettings(
        voiceEnabled: Boolean,
        pitch: Float,
        speed: Float,
        preset: String,
        voiceName: String = ""
    ) {
        localStore.updateVoiceSettings(voiceEnabled, pitch, speed, preset, voiceName)
        if (currentUserId == null) {
            _statusBanner.value = "Voz da Mina atualizada ♡"
            return
        }
        viewModelScope.launch {
            repository.updateVoiceSettings(currentUserId, voiceEnabled, pitch, speed, preset)
                .onSuccess { _statusBanner.value = "Voz da Mina atualizada ♡" }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Erro ao salvar voz." }
        }
    }

    fun saveSettings(
        themeMode: String,
        voiceEnabled: Boolean,
        language: String,
        notificationsEnabled: Boolean,
        animationsEnabled: Boolean
    ) {
        if (currentUserId == null) {
            localStore.updateSettings(
                themeMode, voiceEnabled, language, notificationsEnabled, animationsEnabled
            )
            return
        }
        viewModelScope.launch {
            repository.updateSettings(
                currentUserId, themeMode, voiceEnabled, language, notificationsEnabled, animationsEnabled
            )
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Erro ao salvar configurações." }
        }
    }

    fun resolveNextResponder(profile: UserProfile, history: List<ChatMessage>): String {
        if (!profile.dualModeEnabled) {
            return if (profile.activeAssistant.equals("manu", ignoreCase = true)) "manu" else "mina"
        }
        val lastAssistantTurn = history.lastOrNull { it.sender != "user" }
        return when (lastAssistantTurn?.resolvedSpeaker()) {
            "mina" -> "manu"
            "manu" -> "mina"
            else -> if (profile.activeAssistant.equals("manu", ignoreCase = true)) "manu" else "mina"
        }
    }

    fun setAssistantMode(assistant: String, dualModeEnabled: Boolean) {
        val safeAssistant = if (assistant.equals("manu", ignoreCase = true)) "manu" else "mina"
        localStore.updateAssistantSettings(safeAssistant, dualModeEnabled)
        val sheets = localStore.getAssistantSheets()
        val minaName = sheets["mina"]?.name ?: "Mina"
        val manuName = sheets["manu"]?.name ?: "Manu"
        _statusBanner.value = when {
            dualModeEnabled -> "Modo Duplo Alternado: $minaName & $manuName por turnos 👥"
            safeAssistant == "manu" -> "Conversando com: $manuName 💜"
            else -> "Conversando com: $minaName 🌸"
        }
    }

    fun setActiveAssistant(assistant: String) {
        val prof = (profileState.value as? UiState.Success)?.data ?: localStore.getProfile()
        setAssistantMode(assistant, prof.dualModeEnabled)
    }

    fun setDualModeEnabled(enabled: Boolean) {
        val prof = (profileState.value as? UiState.Success)?.data ?: localStore.getProfile()
        setAssistantMode(prof.activeAssistant, enabled)
    }

    fun saveAssistantSheet(sheet: AssistantSheet) {
        localStore.saveAssistantSheet(sheet)
        if (sheet.id == "mina" && currentUserId != null) {
            viewModelScope.launch {
                repository.updatePersonality(
                    currentUserId,
                    sheet.affection,
                    sheet.playfulness,
                    sheet.shyness,
                    sheet.initiative,
                    sheet.conversationStyle,
                    sheet.moreAffectionate,
                    sheet.tellJokes
                )
                repository.updateVoiceSettings(
                    currentUserId,
                    voiceEnabled = (profileState.value as? UiState.Success)?.data?.voiceEnabled ?: true,
                    pitch = sheet.voicePitch,
                    speed = sheet.voiceSpeed,
                    preset = sheet.voicePreset
                )
            }
        }
        _statusBanner.value = "Ficha de ${sheet.name.ifBlank { sheet.id }} salva ♡"
    }

    fun resetAssistantSheet(assistantId: String) {
        val restored = localStore.resetAssistantSheet(assistantId)
        _statusBanner.value = "Ficha de ${restored.name} restaurada para o padrão."
    }

    fun updateAssistantSheetAvatar(context: Context, assistantId: String, uri: Uri) {
        viewModelScope.launch {
            ImageStorageHelper.savePickedImage(context, uri, subfolder = "assistant_avatars")
                .onSuccess { (path, _) ->
                    val current = localStore.sheetFor(assistantId)
                    localStore.saveAssistantSheet(current.copy(avatarPath = path))
                    _statusBanner.value = "Foto da ficha de ${current.name} atualizada ♡"
                }
                .onFailure { err ->
                    _statusBanner.value = err.localizedMessage ?: "Não foi possível carregar a foto da ficha."
                }
        }
    }

    fun addMemory(title: String, iconType: String) {
        if (currentUserId == null) {
            localStore.addMemory(title, iconType)
            _statusBanner.value = "Memória guardada ♡"
            return
        }
        viewModelScope.launch {
            repository.addMemory(currentUserId, title, iconType)
                .onSuccess { _statusBanner.value = "Memória guardada ♡" }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Erro ao salvar memória." }
        }
    }

    fun deleteMemory(memoryId: String) {
        if (currentUserId == null) {
            localStore.deleteMemory(memoryId)
            return
        }
        viewModelScope.launch {
            repository.deleteMemory(currentUserId, memoryId)
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Erro ao remover memória." }
        }
    }

    fun clearChatHistory() {
        if (currentUserId == null) {
            localStore.clearMessages()
            _statusBanner.value = "Histórico limpo."
            return
        }
        viewModelScope.launch {
            repository.clearMessages(currentUserId)
                .onSuccess {
                    repository.addMessage(currentUserId, "mina", "Conversa reiniciada! Sobre o que quer falar agora? ♡")
                    _statusBanner.value = "Histórico limpo."
                }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Erro ao limpar histórico." }
        }
    }

    // --- Estúdio Dev, Termux & Servidor Web Local ---

    fun createDevProject(
        context: Context,
        name: String,
        stack: DevStack,
        port: Int = 8765,
        customFiles: Map<String, String>? = null,
        autoStartServer: Boolean = false
    ): DevProjectRecord {
        val (record, _) = MinaDevWorkspace.scaffoldProject(
            baseRootDir = MinaDevWorkspace.projectsRootDir(context),
            name = name,
            stack = stack,
            port = port,
            customFiles = customFiles
        )
        localStore.upsertDevProject(record)
        if (autoStartServer) {
            startLocalDevServer(record.id)
        } else {
            _statusBanner.value = "Projeto \"${record.name}\" organizado (${record.files.size} arquivos) ♡"
        }
        return record
    }

    fun createAndStartWebChatServer(context: Context, port: Int = 8765): DevServerStatus {
        val existing = localStore.getDevProjects().firstOrNull { it.stack == DevStack.WEB_CHAT }
        val project = existing ?: createDevProject(
            context = context,
            name = "Chat Web Local da Mina",
            stack = DevStack.WEB_CHAT,
            port = port,
            autoStartServer = false
        )
        val status = startLocalDevServerInternal(project)
        if (status.isRunning) {
            _statusBanner.value = "Chat Web Local ativo em ${status.url} ♡"
        }
        return status
    }

    fun saveDevProjectFile(projectId: String, relativePath: String, content: String) {
        val project = localStore.getDevProjects().firstOrNull { it.id == projectId } ?: return
        val updated = MinaDevWorkspace.saveSingleFile(project, relativePath, content)
        localStore.upsertDevProject(updated)
        _statusBanner.value = "Arquivo $relativePath salvo ♡"
    }

    fun deleteDevProject(projectId: String) {
        val project = localStore.getDevProjects().firstOrNull { it.id == projectId } ?: return
        if (devServerStatus.value.projectId == projectId) {
            stopLocalDevServer()
        }
        MinaDevWorkspace.deleteProjectDir(project)
        localStore.deleteDevProject(projectId)
        _statusBanner.value = "Projeto \"${project.name}\" removido."
    }

    fun startLocalDevServer(projectId: String) {
        val project = localStore.getDevProjects().firstOrNull { it.id == projectId } ?: return
        val status = startLocalDevServerInternal(project)
        _statusBanner.value = if (status.isRunning) {
            "Servidor local ativo em ${status.url} 🚀"
        } else {
            status.errorMessage ?: "Não foi possível iniciar o servidor."
        }
    }

    private fun startLocalDevServerInternal(project: DevProjectRecord): DevServerStatus {
        return localDevServer.start(
            project = project,
            getMessages = {
                (messagesState.value as? UiState.Success)?.data ?: localStore.getMessages()
            },
            onWebChatMessage = { userMsg ->
                answerWebChatMessage(userMsg)
            }
        )
    }

    fun stopLocalDevServer() {
        localDevServer.stop(silent = false)
        _statusBanner.value = "Servidor web local encerrado."
    }

    fun refreshDevServerLanUrls() {
        localDevServer.refreshLanAddresses()
        val lan = devServerStatus.value.primaryLanUrl
        _statusBanner.value = if (lan.isNotBlank()) {
            "Endereço da rede atualizado: $lan"
        } else {
            "Nenhum IP Wi-Fi/LAN detectado no momento."
        }
    }

    private fun DevServerStatus.formatEndpointsForChat(): String = buildString {
        append("📱 Neste aparelho: $url")
        if (primaryLanUrl.isNotBlank()) {
            append("\n🌐 Na mesma rede (Wi-Fi/LAN): $primaryLanUrl")
            if (lanUrls.size > 1) {
                append("\n🔗 Outros IPs locais: ${lanUrls.drop(1).joinToString(", ")}")
            }
        } else {
            append("\n💡 Conecte o celular no Wi-Fi (ou roteador) para liberar acesso de outros dispositivos pelo IP da rede.")
        }
    }

    private fun activeServerPromptLabel(): String =
        devServerStatus.value.takeIf { it.isRunning }?.let { status ->
            if (status.primaryLanUrl.isNotBlank()) {
                "${status.url} (Mesma rede Wi-Fi: ${status.primaryLanUrl})"
            } else {
                status.url
            }
        }.orEmpty()

    fun runTermuxCommand(
        context: Context,
        command: String,
        workdir: String = TermuxBridge.TERMUX_HOME
    ) {
        val cleanCmd = command.trim()
        if (cleanCmd.isBlank()) return
        val res = TermuxBridge.runCommand(context, cleanCmd, workdir = workdir)
        _lastTermuxResult.value = res
        _statusBanner.value = res.message
    }

    fun syncAndRunProjectInTermux(context: Context, projectId: String) {
        val project = localStore.getDevProjects().firstOrNull { it.id == projectId } ?: return
        val files = MinaDevWorkspace.readProjectFiles(project)
        val syncCmd = TermuxBridge.buildSyncProjectCommand(project, files)
        val startCmd = TermuxBridge.buildStartServerCommand(project)
        val fullCmd = "$syncCmd && $startCmd"
        val res = TermuxBridge.runCommand(context, fullCmd)
        _lastTermuxResult.value = res
        _statusBanner.value = res.message
    }

    fun clearTermuxResult() {
        _lastTermuxResult.value = null
    }

    private fun executeChatDevIntent(context: Context, action: String, speakerRole: String = "mina"): String {
        val isManu = speakerRole.equals("manu", ignoreCase = true)
        return when {
            action == "DEV_CREATE_WEB_CHAT" -> {
                val status = createAndStartWebChatServer(context)
                if (status.isRunning) {
                    if (isManu) {
                        "Fechou! Criei e subi o Chat Web Local na sua rede! 🌐💜\n\n" +
                            "${status.formatEndpointsForChat()}\n\n" +
                            "Qualquer dispositivo no mesmo Wi-Fi pode abrir esse link para conversar com a gente — inclusive mandar imagem e documento!"
                    } else {
                        "Prontinho, meu amor! Criei e subi o seu Chat Web Local acessível na sua rede! 🌐💬\n\n" +
                            "${status.formatEndpointsForChat()}\n\n" +
                            "Qualquer celular ou PC no mesmo Wi-Fi pode abrir esse link para conversar comigo! Também deixei os arquivos prontos (`index.html`, `style.css`, `chat.js`, `server.py` e `server.js`) caso queira rodar no Termux."
                    }
                } else {
                    "Preparei o projeto do Chat Web Local no Estúdio Dev, mas a porta local falhou: ${status.errorMessage ?: "tente abrir pelo Estúdio Dev"}."
                }
            }

            action == "DEV_START_SERVER" -> {
                val existing = localStore.getDevProjects().firstOrNull()
                if (existing != null) {
                    val status = startLocalDevServerInternal(existing)
                    if (status.isRunning) {
                        "Subi o servidor do projeto \"${existing.name}\" (${existing.stack.label})! 🚀♡\n\n${status.formatEndpointsForChat()}"
                    } else {
                        "Não consegui subir o servidor: ${status.errorMessage ?: "erro desconhecido"}."
                    }
                } else {
                    val status = createAndStartWebChatServer(context)
                    "Como ainda não havia um projeto ativo, criei e subi o Chat Web Local! ♡\n\n${status.formatEndpointsForChat()}"
                }
            }

            action == "DEV_STOP_SERVER" -> {
                stopLocalDevServer()
                "Encerrei o servidor web local para você, meu bem! Quando quiser subir de novo é só me pedir ♡"
            }

            action == "DEV_OPEN_TERMUX" -> {
                val opened = TermuxBridge.openTermuxApp(context)
                if (opened) {
                    "Abri o Termux para você! Se precisar enviar comandos direto por aqui ou sincronizar um projeto, abra o menu Estúdio Dev & Termux ♡"
                } else {
                    "Não encontrei o Termux instalado neste aparelho, mas você pode instalar pelo botão no Estúdio Dev e continuar usando o nosso Servidor Local embutido!"
                }
            }

            action.startsWith("DEV_CREATE_PROJECT:") -> {
                val stackName = action.substringAfter("DEV_CREATE_PROJECT:")
                val stack = runCatching { DevStack.valueOf(stackName) }.getOrDefault(DevStack.WEB_STATIC)
                val projName = when (stack) {
                    DevStack.PYTHON -> "Servidor Python Mina"
                    DevStack.NODE -> "Servidor Node Mina"
                    DevStack.WEB_CHAT -> "Chat Web Local da Mina"
                    DevStack.WEB_STATIC -> "Site Web da Mina"
                }
                val record = createDevProject(context, projName, stack, autoStartServer = true)
                val status = devServerStatus.value
                val endpoints = if (status.isRunning) {
                    status.formatEndpointsForChat()
                } else {
                    "📱 Neste aparelho: http://127.0.0.1:${record.port}"
                }
                "Organizei o projeto \"${record.name}\" (${record.stack.label}) com ${record.files.size} arquivos e subi o servidor! 🚀♡\n\n" +
                    "$endpoints\n\nVocê pode editar os códigos ou enviar direto para o Termux no Estúdio Dev."
            }

            else -> "Tudo pronto no Estúdio Dev & Termux! ♡"
        }
    }

    private fun processAiDevProjectDirective(context: Context?, rawReply: String): String {
        if (context == null) return MinaDevWorkspace.stripProjectDirective(rawReply)
        val parsed = MinaDevWorkspace.extractProjectDirective(rawReply) ?: return rawReply
        val cleanText = MinaDevWorkspace.stripProjectDirective(rawReply)
        val record = createDevProject(
            context = context,
            name = parsed.name,
            stack = parsed.stack,
            port = parsed.port,
            customFiles = parsed.files,
            autoStartServer = true
        )
        val status = devServerStatus.value
        val endpoints = if (status.isRunning) {
            status.formatEndpointsForChat()
        } else {
            "📱 Neste aparelho: http://127.0.0.1:${record.port}"
        }
        return buildString {
            if (cleanText.isNotBlank()) {
                append(cleanText)
                append("\n\n")
            }
            append("📁 Projeto \"${record.name}\" (${record.stack.label}) salvo com ${record.files.size} arquivos no Estúdio Dev & Termux!\n")
            append(endpoints)
        }
    }

    private suspend fun answerWebChatMessage(userMessage: String): String {
        val clean = userMessage.trim()
        if (clean.isEmpty()) return "Oi! Pode me mandar sua mensagem ♡"

        if (currentUserId == null) {
            localStore.addMessage("user", clean)
        } else {
            repository.addMessage(currentUserId, "user", clean)
        }

        val profile = (profileState.value as? UiState.Success)?.data ?: localStore.getProfile()
        val history = (messagesState.value as? UiState.Success)?.data ?: localStore.getMessages()
        val memories = (memoriesState.value as? UiState.Success)?.data ?: localStore.getMemories()
        val responder = resolveNextResponder(profile, history)

        val reply = try {
            val result = aiService.streamReplyWithFailover(
                userMessage = clean,
                historyMessages = history,
                profile = profile,
                memories = memories,
                screenKey = MinaScreenKey.CHAT,
                providerSettings = providerSettings.value,
                devProjects = localStore.getDevProjects(),
                devServerUrl = activeServerPromptLabel(),
                speakerRole = responder,
                dualModeEnabled = profile.dualModeEnabled,
                assistantSheets = localStore.getAssistantSheets(),
                onChunk = {}
            )
            result.text
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            "Recebi sua mensagem no Chat Web Local: \"$clean\"! (Configure ou conecte a IA para respostas completas online) ♡"
        }

        if (currentUserId == null) {
            localStore.addMessage(responder, reply)
        } else {
            repository.addMessage(currentUserId, responder, reply)
        }
        return if (responder == "manu" && !reply.startsWith("[Manu]")) "Manu: $reply" else reply
    }
}
