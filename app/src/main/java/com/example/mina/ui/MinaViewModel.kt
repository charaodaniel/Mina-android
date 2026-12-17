package com.example.mina.ui

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mina.data.ChatMessage
import com.example.mina.data.ClonedArtifact
import com.example.mina.data.GitHubCloneService
import com.example.mina.data.ImageStorageHelper
import com.example.mina.data.LocalMinaStore
import com.example.mina.data.MemoryMoment
import com.example.mina.data.MinaAiService
import com.example.mina.data.MinaOfflineAssistantEngine
import com.example.mina.data.MinaRepository
import com.example.mina.data.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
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
    val errorMessage: String? = null
)

data class RoomState(
    val bubbleText: String = "Vamos assistir um anime juntos? ♡",
    val affectionBurst: Int = 0,
    val isBusy: Boolean = false,
    val errorMessage: String? = null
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
    private val currentUserId: String?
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
        repository.observeUserProfile(currentUserId)
            .map<UserProfile?, UiState<UserProfile>> { profile ->
                UiState.Success(profile ?: UserProfile(userId = currentUserId))
            }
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
    val chatImagePaths: StateFlow<Map<String, String>> = localStore.chatImagePathsFlow
    val uploadedImages: StateFlow<List<String>> = localStore.uploadedImagesFlow
    val clonedRepoName: StateFlow<String> = localStore.clonedRepoNameFlow
    val clonedAtLabel: StateFlow<String> = localStore.clonedAtLabelFlow
    val clonedArtifacts: StateFlow<List<ClonedArtifact>> = localStore.clonedArtifactsFlow

    private val _cloneState = MutableStateFlow(CloneState())
    val cloneState: StateFlow<CloneState> = _cloneState.asStateFlow()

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
        onAiReplyComplete: ((String) -> Unit)? = null
    ) {
        val cleanText = rawText.trim().ifBlank {
            if (attachedImage != null) "O que você acha dessa imagem? ♡" else ""
        }
        if (cleanText.isEmpty() || _chatStreamState.value.isTyping) return

        val profile = (profileState.value as? UiState.Success)?.data
            ?: UserProfile(userId = currentUserId ?: "local")
        val history = (messagesState.value as? UiState.Success)?.data ?: emptyList()
        val memories = (memoriesState.value as? UiState.Success)?.data ?: emptyList()

        viewModelScope.launch {
            _chatStreamState.value = ChatStreamState(isTyping = true, streamingText = "", errorMessage = null)

            if (!attachedImagePath.isNullOrBlank()) {
                localStore.recordChatImage("user", cleanText, attachedImagePath)
            }

            if (currentUserId == null) {
                localStore.addMessage("user", cleanText)
            } else {
                val saveUserResult = repository.addMessage(currentUserId, "user", cleanText)
                if (saveUserResult.isFailure) {
                    val err = saveUserResult.exceptionOrNull()
                    _chatStreamState.value = ChatStreamState(
                        isTyping = false,
                        errorMessage = err?.localizedMessage ?: "Falha ao enviar mensagem."
                    )
                    return@launch
                }
            }

            // Check if Offline Mode or direct Device Command
            val isOfflineModel = profile.selectedModel == "mina-offline-compact"
            val isDeviceCommand = MinaOfflineAssistantEngine.isDeviceOrOfflineCommand(cleanText)

            if (context != null && (isOfflineModel || isDeviceCommand)) {
                val offlineResult = MinaOfflineAssistantEngine.execute(
                    context = context,
                    rawInput = cleanText,
                    profile = profile,
                    hasAttachedImage = (attachedImage != null)
                )

                // If explicit offline model, OR if an actual device action was triggered (volume/app/weather/search/outfit):
                if (isOfflineModel || (offlineResult.executedAction != null && offlineResult.executedAction != "OFFLINE_COMPANION_CHAT")) {
                    if (offlineResult.executedAction?.startsWith("CHOOSE_OUTFIT:") == true) {
                        val parts = offlineResult.executedAction.split(":")
                        if (parts.size >= 4) {
                            saveAppearance(parts[1], parts[2], parts[3])
                        }
                    }

                    val reply = offlineResult.replyText
                    if (currentUserId == null) {
                        localStore.addMessage("mina", reply)
                    } else {
                        repository.addMessage(currentUserId, "mina", reply)
                    }
                    _chatStreamState.value = ChatStreamState(isTyping = false, streamingText = "", errorMessage = null)
                    onAiReplyComplete?.invoke(reply)
                    return@launch
                }
            }

            try {
                val fullReply = aiService.streamReply(
                    userMessage = cleanText,
                    historyMessages = history,
                    profile = profile,
                    memories = memories,
                    attachedImage = attachedImage,
                    clonedRepoName = localStore.getClonedRepoName(),
                    clonedArtifacts = localStore.getClonedArtifacts(),
                    onChunk = { partial ->
                        _chatStreamState.value = ChatStreamState(
                            isTyping = true,
                            streamingText = partial,
                            errorMessage = null
                        )
                    }
                )
                if (currentUserId == null) {
                    localStore.addMessage("mina", fullReply)
                } else {
                    repository.addMessage(currentUserId, "mina", fullReply)
                }
                _chatStreamState.value = ChatStreamState(isTyping = false, streamingText = "", errorMessage = null)
                onAiReplyComplete?.invoke(fullReply)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Cloud AI chat exception; checking offline fallback", e)
                if (context != null) {
                    // Fallback to offline engine
                    val fallbackResult = MinaOfflineAssistantEngine.execute(
                        context = context,
                        rawInput = cleanText,
                        profile = profile,
                        hasAttachedImage = (attachedImage != null)
                    )
                    val offlineNotice = if (fallbackResult.executedAction == "OFFLINE_COMPANION_CHAT") {
                        "${fallbackResult.replyText}\n\n(🌸 Nota: Respondido pelo motor offline integrado)"
                    } else {
                        fallbackResult.replyText
                    }
                    if (currentUserId == null) {
                        localStore.addMessage("mina", offlineNotice)
                    } else {
                        repository.addMessage(currentUserId, "mina", offlineNotice)
                    }
                    _chatStreamState.value = ChatStreamState(isTyping = false, streamingText = "", errorMessage = null)
                    onAiReplyComplete?.invoke(offlineNotice)
                } else {
                    _chatStreamState.value = ChatStreamState(
                        isTyping = false,
                        errorMessage = e.localizedMessage ?: "Não foi possível obter resposta da Mina."
                    )
                }
            }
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

    fun sendGalleryImageToChat(path: String) {
        val bitmap = ImageStorageHelper.loadBitmapFromPath(path)
        if (bitmap == null) {
            _statusBanner.value = "Não foi possível abrir esta imagem."
            return
        }
        sendMessage(
            rawText = "O que você acha dessa imagem? ♡",
            attachedImage = bitmap,
            attachedImagePath = path
        )
    }

    fun triggerRoomAction(actionType: String) {
        if (_roomState.value.isBusy) return
        val profile = (profileState.value as? UiState.Success)?.data
            ?: UserProfile(userId = currentUserId ?: "local")
        val memories = (memoriesState.value as? UiState.Success)?.data ?: emptyList()

        val prompt = when (actionType) {
            "pet" -> "O usuário acabou de fazer carinho na sua cabeça no quarto virtual. Reaja com doçura e espontaneidade em 1 ou 2 frases curtas."
            "gift" -> "O usuário te deu um presente surpresa (flores de sakura e docinhos) no quarto virtual. Agradeça animada em 1 ou 2 frases curtas."
            else -> "O usuário tocou em você para chamar sua atenção no quarto virtual. Diga algo fofo convidando para conversar ou assistir algo juntos em 1 ou 2 frases."
        }

        viewModelScope.launch {
            _roomState.value = _roomState.value.copy(isBusy = true, errorMessage = null)
            try {
                val reaction = aiService.generateQuickReaction(prompt, profile, memories)
                _roomState.value = _roomState.value.copy(
                    bubbleText = reaction,
                    affectionBurst = _roomState.value.affectionBurst + 1,
                    isBusy = false
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Room reaction timed out", e)
                _roomState.value = _roomState.value.copy(
                    isBusy = false,
                    errorMessage = "Tempo esgotado ao interagir com a Mina."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Room reaction failed", e)
                _roomState.value = _roomState.value.copy(
                    isBusy = false,
                    errorMessage = e.localizedMessage ?: "Erro ao interagir com a Mina."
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
        if (currentUserId == null) {
            localStore.updateAppearance(outfitId, occasion, expression)
            _statusBanner.value = "Visual da Mina aplicado ♡"
            return
        }
        viewModelScope.launch {
            repository.updateAppearance(currentUserId, outfitId, occasion, expression)
                .onSuccess { _statusBanner.value = "Visual da Mina aplicado ♡" }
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

        saveAppearance(chosenOutfit.id, chosenOccasion, chosenExpr)
        val speech = "Escolhi o visual ${chosenOutfit.name} e o cenário $chosenOccasion para ficarmos no clima ideal, meu amor! O que achou de me ver assim? Gostou? 😏🌸"
        _statusBanner.value = "Mina escolheu: ${chosenOutfit.name} ($chosenOccasion) ♡"
        onComplete?.invoke(chosenOutfit.name, chosenOccasion, speech)
        return Triple(chosenOutfit.name, chosenOccasion, speech)
    }

    fun saveAiModel(modelId: String, economicMode: Boolean) {
        if (currentUserId == null) {
            localStore.updateAiModel(modelId, economicMode)
            _statusBanner.value = "Configurações de IA salvas ♡"
            return
        }
        viewModelScope.launch {
            repository.updateAiModel(currentUserId, modelId, economicMode)
                .onSuccess { _statusBanner.value = "Configurações de IA salvas ♡" }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Erro ao salvar modelo de IA." }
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
}
