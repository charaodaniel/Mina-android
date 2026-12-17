package com.example.viewmodel

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiRepository
import com.example.ai.MinaPersona
import com.example.ai.StreamEvent
import com.example.character.CharacterState
import com.example.character.MinaAnimation
import com.example.character.MinaExpression
import com.example.character.MinaMode
import com.example.character.MinaOutfit
import com.example.character.RelationshipStage
import com.example.character.RelationshipState
import com.example.contextrouter.ContextualModelRouter
import com.example.data.database.ChatMessageEntity
import com.example.data.database.MemoryEntity
import com.example.data.database.MinaDatabase
import com.example.data.database.ModelConfigEntity
import com.example.data.database.ToolOperationEntity
import com.example.tools.MemoryCapture
import com.example.tools.MinaToolRegistry
import com.example.tools.RelationshipUpdate
import com.example.ui.theme.TimeOfDayMode
import com.example.voice.GeminiVoicePreset
import com.example.voice.MinaSpeechRecognizer
import com.example.voice.MinaVoiceEngine
import com.example.voice.VoiceOption
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

private val Context.minaPrefs by preferencesDataStore(name = "mina_settings")
private const val TAG = "MinaViewModel"

data class FailoverLogEntry(
    val fromModel: String,
    val toModel: String,
    val reason: String,
    val timestamp: Long = System.currentTimeMillis()
)

class MinaViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val dao = MinaDatabase.getDatabase(application).minaDao()
    private val aiRepository = AiRepository()
    private val voiceEngine = MinaVoiceEngine(application.applicationContext, viewModelScope)

    private val speechRecognizer = MinaSpeechRecognizer(application.applicationContext) { recognizedText ->
        if (recognizedText.isNotBlank() && !_isProcessing.value) {
            sendMessage(recognizedText)
        }
    }

    private val KEY_CHARACTER_JSON = stringPreferencesKey("character_state_json")
    private val KEY_RELATIONSHIP_JSON = stringPreferencesKey("relationship_state_json")
    private val KEY_AUTO_ROUTER = booleanPreferencesKey("auto_router_enabled")
    private val KEY_FAILOVER_ENABLED = booleanPreferencesKey("failover_enabled")
    private val KEY_MANUAL_PROVIDER = stringPreferencesKey("manual_provider_id")
    private val KEY_SEEDED = booleanPreferencesKey("initial_seed_done")
    private val KEY_AUTO_SPEAK = booleanPreferencesKey("voice_auto_speak")
    private val KEY_USE_NEURAL_VOICE = booleanPreferencesKey("voice_use_neural")
    private val KEY_NEURAL_VOICE_NAME = stringPreferencesKey("voice_neural_name")
    private val KEY_VOICE_ID = stringPreferencesKey("voice_selected_id")
    private val KEY_VOICE_PITCH = floatPreferencesKey("voice_pitch")
    private val KEY_VOICE_RATE = floatPreferencesKey("voice_rate")
    private val KEY_CAMERA_ZOOM = floatPreferencesKey("camera_zoom")
    private val KEY_TIME_OF_DAY = stringPreferencesKey("time_of_day_mode")
    private val KEY_HANDS_FREE = booleanPreferencesKey("hands_free_mode")

    val messages: StateFlow<List<ChatMessageEntity>> = dao.getAllMessages()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val memories: StateFlow<List<MemoryEntity>> = dao.getAllMemories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val modelConfigs: StateFlow<List<ModelConfigEntity>> = dao.getAllModelConfigs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val toolOperations: StateFlow<List<ToolOperationEntity>> = dao.getAllToolOperations()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _characterState = MutableStateFlow(CharacterState())
    val characterState: StateFlow<CharacterState> = _characterState.asStateFlow()

    private val _relationshipState = MutableStateFlow(RelationshipState())
    val relationshipState: StateFlow<RelationshipState> = _relationshipState.asStateFlow()

    private val _cameraZoom = MutableStateFlow(1.0f)
    val cameraZoom: StateFlow<Float> = _cameraZoom.asStateFlow()

    private val _timeOfDayMode = MutableStateFlow(TimeOfDayMode.AUTO)
    val timeOfDayMode: StateFlow<TimeOfDayMode> = _timeOfDayMode.asStateFlow()

    private val _handsFreeMode = MutableStateFlow(false)
    val handsFreeMode: StateFlow<Boolean> = _handsFreeMode.asStateFlow()

    val isListening: StateFlow<Boolean> = speechRecognizer.isListening
    val speechAmplitude: StateFlow<Float> = speechRecognizer.rmsAmplitude
    val partialSpeechText: StateFlow<String> = speechRecognizer.partialText
    val speechError: StateFlow<String?> = speechRecognizer.errorMessage

    private val _lipSyncAmplitude = MutableStateFlow(0f)
    val lipSyncAmplitude: StateFlow<Float> = _lipSyncAmplitude.asStateFlow()

    private val _isExtractingMemories = MutableStateFlow(false)
    val isExtractingMemories: StateFlow<Boolean> = _isExtractingMemories.asStateFlow()

    private val _memoryStatusNotice = MutableStateFlow<String?>(null)
    val memoryStatusNotice: StateFlow<String?> = _memoryStatusNotice.asStateFlow()

    private val _autoRoutingEnabled = MutableStateFlow(true)
    val autoRoutingEnabled: StateFlow<Boolean> = _autoRoutingEnabled.asStateFlow()

    private val _failoverEnabled = MutableStateFlow(true)
    val failoverEnabled: StateFlow<Boolean> = _failoverEnabled.asStateFlow()

    private val _failoverLogs = MutableStateFlow<List<FailoverLogEntry>>(emptyList())
    val failoverLogs: StateFlow<List<FailoverLogEntry>> = _failoverLogs.asStateFlow()

    private val _lastFailoverNotice = MutableStateFlow<String?>(null)
    val lastFailoverNotice: StateFlow<String?> = _lastFailoverNotice.asStateFlow()

    private val _isValidatingChain = MutableStateFlow(false)
    val isValidatingChain: StateFlow<Boolean> = _isValidatingChain.asStateFlow()

    private val _autoSpeakEnabled = MutableStateFlow(true)
    val autoSpeakEnabled: StateFlow<Boolean> = _autoSpeakEnabled.asStateFlow()

    private val _useNeuralVoice = MutableStateFlow(true)
    val useNeuralVoice: StateFlow<Boolean> = _useNeuralVoice.asStateFlow()

    private val _selectedNeuralVoice = MutableStateFlow("Leda")
    val selectedNeuralVoice: StateFlow<String> = _selectedNeuralVoice.asStateFlow()

    private val _voicePitch = MutableStateFlow(1.15f)
    val voicePitch: StateFlow<Float> = _voicePitch.asStateFlow()

    private val _voiceRate = MutableStateFlow(0.94f)
    val voiceRate: StateFlow<Float> = _voiceRate.asStateFlow()

    private val _selectedVoiceId = MutableStateFlow<String?>(null)
    val selectedVoiceId: StateFlow<String?> = _selectedVoiceId.asStateFlow()

    val neuralVoicePresets: List<GeminiVoicePreset> = voiceEngine.neuralPresets
    val isGeneratingVoice: StateFlow<Boolean> = voiceEngine.isGenerating
    val isSpeaking: StateFlow<Boolean> = voiceEngine.isSpeaking
    val speakingMessageId: StateFlow<Long?> = voiceEngine.speakingMessageId
    val voiceError: StateFlow<String?> = voiceEngine.voiceError
    val isVoiceReady: StateFlow<Boolean> = voiceEngine.isReady
    val availableVoices: StateFlow<List<VoiceOption>> = voiceEngine.availableDeviceVoices
    val activeVoiceName: StateFlow<String?> = voiceEngine.activeDeviceVoiceName
    val cachedVoiceClipsCount: StateFlow<Int> = voiceEngine.cachedClipsCount
    val cachedVoiceBytesTotal: StateFlow<Long> = voiceEngine.cachedBytesTotal

    private val _manualProviderId = MutableStateFlow("gemini")
    val manualProviderId: StateFlow<String> = _manualProviderId.asStateFlow()

    private val _isProcessing = MutableStateFlow(false)
    val isProcessing: StateFlow<Boolean> = _isProcessing.asStateFlow()

    private val _streamingText = MutableStateFlow("")
    val streamingText: StateFlow<String> = _streamingText.asStateFlow()

    private val _streamingModelLabel = MutableStateFlow("")
    val streamingModelLabel: StateFlow<String> = _streamingModelLabel.asStateFlow()

    private val _lastRouteReason = MutableStateFlow("Auto -> Firebase AI (Gemini 4 Hydrogen)")
    val lastRouteReason: StateFlow<String> = _lastRouteReason.asStateFlow()

    private val _aiError = MutableStateFlow<String?>(null)
    val aiError: StateFlow<String?> = _aiError.asStateFlow()

    private val _connectionTestResult = MutableStateFlow<String?>(null)
    val connectionTestResult: StateFlow<String?> = _connectionTestResult.asStateFlow()

    init {
        viewModelScope.launch {
            // Load persisted settings & character rig
            val prefs = appContext.minaPrefs.data.first()
            prefs[KEY_CHARACTER_JSON]?.let { json ->
                runCatching { CharacterState.fromJsonString(json) }
                    .onSuccess { _characterState.value = it }
            }
            prefs[KEY_RELATIONSHIP_JSON]?.let { json ->
                runCatching { RelationshipState.fromJsonString(json) }
                    .onSuccess { _relationshipState.value = it }
            }
            _autoRoutingEnabled.value = prefs[KEY_AUTO_ROUTER] ?: true
            _failoverEnabled.value = prefs[KEY_FAILOVER_ENABLED] ?: true
            _manualProviderId.value = prefs[KEY_MANUAL_PROVIDER] ?: "gemini"
            _autoSpeakEnabled.value = prefs[KEY_AUTO_SPEAK] ?: true
            _useNeuralVoice.value = prefs[KEY_USE_NEURAL_VOICE] ?: true
            _selectedNeuralVoice.value = prefs[KEY_NEURAL_VOICE_NAME] ?: "Leda"
            _voicePitch.value = prefs[KEY_VOICE_PITCH] ?: 1.15f
            _voiceRate.value = prefs[KEY_VOICE_RATE] ?: 0.94f
            _selectedVoiceId.value = prefs[KEY_VOICE_ID]
            _cameraZoom.value = (prefs[KEY_CAMERA_ZOOM] ?: 1.0f).coerceIn(0.85f, 3.0f)
            _timeOfDayMode.value = TimeOfDayMode.fromId(prefs[KEY_TIME_OF_DAY])
            _handsFreeMode.value = prefs[KEY_HANDS_FREE] ?: false

            voiceEngine.updateSettings(
                useNeural = _useNeuralVoice.value,
                neuralPreset = _selectedNeuralVoice.value,
                deviceVoiceId = _selectedVoiceId.value,
                pitch = _voicePitch.value,
                rate = _voiceRate.value
            )

            // Lip-sync amplitude generator and hands-free automatic listening loop
            launch {
                voiceEngine.isSpeaking.collect { speaking ->
                    if (speaking) {
                        while (voiceEngine.isSpeaking.value) {
                            val t = System.currentTimeMillis() / 65.0
                            val amp = (0.35f + kotlin.math.sin(t).toFloat() * 0.45f + kotlin.math.cos(t * 1.7).toFloat() * 0.20f).coerceIn(0.1f, 1f)
                            _lipSyncAmplitude.value = amp
                            delay(60)
                        }
                        _lipSyncAmplitude.value = 0f
                        if (_handsFreeMode.value && !_isProcessing.value) {
                            delay(450)
                            speechRecognizer.startListening()
                        }
                    } else {
                        _lipSyncAmplitude.value = 0f
                    }
                }
            }

            // Seed default providers & canonical persona memories once
            if (prefs[KEY_SEEDED] != true) {
                seedDefaults()
                appContext.minaPrefs.edit { it[KEY_SEEDED] = true }
            } else {
                // Ensure existing outdated Gemini model names from v1 are upgraded to gemini-4-hydrogen
                val existing = dao.getAllModelConfigs().first()
                if (existing.isEmpty()) {
                    seedProviders()
                } else {
                    val gemini = existing.find { it.providerId == "gemini" }
                    if (gemini != null && gemini.modelName in listOf("gemini-1.5-flash", "gemini-2.5-flash", "gemini-pro")) {
                        dao.upsertModelConfig(
                            gemini.copy(
                                providerName = "Firebase AI (Gemini)",
                                modelName = "gemini-4-hydrogen",
                                apiKey = ""
                            )
                        )
                    }
                }
            }
        }
    }

    private suspend fun seedDefaults() {
        seedProviders()
        val existingMemories = dao.getAllMemories().first()
        if (existingMemories.isEmpty()) {
            val canonical = listOf(
                MemoryEntity(
                    category = "Identidade",
                    memoryKey = "Nome e Idade",
                    content = "Mina, 23 anos, Programadora e Designer Digital.",
                    isPinned = true,
                    source = "sistema"
                ),
                MemoryEntity(
                    category = "Personalidade",
                    memoryKey = "Traços",
                    content = "Gentil, curiosa, brincalhona, carinhosa e provocativa na medida certa.",
                    isPinned = true,
                    source = "sistema"
                ),
                MemoryEntity(
                    category = "Preferência",
                    memoryKey = "Estética da Mina",
                    content = "Ama flores de cerejeira (sakura), tons violeta noturnos e visuais cyberpunk aconchegantes.",
                    source = "sistema"
                ),
                MemoryEntity(
                    category = "Relacionamento",
                    memoryKey = "Primeiro Encontro",
                    content = "Nos conhecemos no estúdio Sakura Night para conversar, criar e personalizar o rig 2.5D.",
                    isPinned = true,
                    source = "sistema"
                ),
                MemoryEntity(
                    category = "Projeto",
                    memoryKey = "Ambiente",
                    content = "Protótipo Android nativo com esqueleto 2.5D editável e consciência visual.",
                    source = "sistema"
                )
            )
            canonical.forEach { dao.insertMemory(it) }
        }
    }

    private suspend fun seedProviders() {
        val defaults = listOf(
            ModelConfigEntity(
                providerId = "gemini",
                providerName = "Firebase AI (Gemini)",
                modelName = "gemini-4-hydrogen",
                apiKey = "",
                priority = 0,
                isEnabled = true,
                isDefault = true
            ),
            ModelConfigEntity(
                providerId = "openrouter",
                providerName = "OpenRouter",
                modelName = "anthropic/claude-3.5-sonnet",
                apiKey = "",
                priority = 1,
                isEnabled = false,
                isDefault = false
            ),
            ModelConfigEntity(
                providerId = "nvidia",
                providerName = "NVIDIA NIM",
                modelName = "meta/llama-3.1-405b-instruct",
                apiKey = "",
                priority = 2,
                isEnabled = false,
                isDefault = false
            ),
            ModelConfigEntity(
                providerId = "custom",
                providerName = "OpenAI-Compatible",
                modelName = "gpt-4o-mini",
                apiKey = "",
                baseUrl = "https://api.openai.com/v1/chat/completions",
                priority = 3,
                isEnabled = false,
                isDefault = false
            )
        )
        defaults.forEach { dao.upsertModelConfig(it) }
    }

    private fun persistCharacterState(state: CharacterState) {
        _characterState.value = state
        viewModelScope.launch {
            appContext.minaPrefs.edit { it[KEY_CHARACTER_JSON] = state.toJsonString() }
        }
    }

    fun updateCharacterState(update: (CharacterState) -> CharacterState) {
        val updated = update(_characterState.value)
        persistCharacterState(updated)
    }

    fun updateOutfit(outfit: MinaOutfit) {
        updateCharacterState { it.copy(outfit = outfit) }
    }

    fun updateExpression(expression: MinaExpression) {
        updateCharacterState { it.copy(expression = expression) }
    }

    fun updateMode(mode: com.example.character.MinaMode) {
        updateCharacterState { it.copy(mode = mode) }
    }

    private fun persistRelationshipState(state: RelationshipState) {
        _relationshipState.value = state
        viewModelScope.launch {
            appContext.minaPrefs.edit { it[KEY_RELATIONSHIP_JSON] = state.toJsonString() }
        }
    }

    fun clearError() {
        _aiError.value = null
    }

    fun setAutoRouting(enabled: Boolean) {
        _autoRoutingEnabled.value = enabled
        viewModelScope.launch {
            appContext.minaPrefs.edit { it[KEY_AUTO_ROUTER] = enabled }
        }
    }

    fun setFailoverEnabled(enabled: Boolean) {
        _failoverEnabled.value = enabled
        viewModelScope.launch {
            appContext.minaPrefs.edit { it[KEY_FAILOVER_ENABLED] = enabled }
        }
    }

    fun clearFailoverNotice() {
        _lastFailoverNotice.value = null
    }

    fun clearFailoverLogs() {
        _failoverLogs.value = emptyList()
    }

    fun setAutoSpeak(enabled: Boolean) {
        _autoSpeakEnabled.value = enabled
        if (!enabled) voiceEngine.stop()
        viewModelScope.launch {
            appContext.minaPrefs.edit { it[KEY_AUTO_SPEAK] = enabled }
        }
    }

    fun setNeuralVoiceSettings(useNeural: Boolean, neuralPreset: String) {
        _useNeuralVoice.value = useNeural
        _selectedNeuralVoice.value = neuralPreset
        voiceEngine.updateSettings(
            useNeural = useNeural,
            neuralPreset = neuralPreset,
            deviceVoiceId = _selectedVoiceId.value,
            pitch = _voicePitch.value,
            rate = _voiceRate.value
        )
        viewModelScope.launch {
            appContext.minaPrefs.edit { prefs ->
                prefs[KEY_USE_NEURAL_VOICE] = useNeural
                prefs[KEY_NEURAL_VOICE_NAME] = neuralPreset
            }
        }
    }

    fun clearVoiceError() {
        voiceEngine.clearVoiceError()
    }

    fun clearVoiceCache() {
        voiceEngine.clearDiskCache()
    }

    fun setVoiceSettings(voiceId: String?, pitch: Float, rate: Float) {
        val clampedPitch = pitch.coerceIn(0.75f, 1.50f)
        val clampedRate = rate.coerceIn(0.65f, 1.35f)
        _selectedVoiceId.value = voiceId
        _voicePitch.value = clampedPitch
        _voiceRate.value = clampedRate
        voiceEngine.updateSettings(
            useNeural = _useNeuralVoice.value,
            neuralPreset = _selectedNeuralVoice.value,
            deviceVoiceId = voiceId,
            pitch = clampedPitch,
            rate = clampedRate
        )
        viewModelScope.launch {
            appContext.minaPrefs.edit { prefs ->
                if (voiceId == null) prefs.remove(KEY_VOICE_ID) else prefs[KEY_VOICE_ID] = voiceId
                prefs[KEY_VOICE_PITCH] = clampedPitch
                prefs[KEY_VOICE_RATE] = clampedRate
            }
        }
    }

    fun speakText(text: String, messageId: Long? = null) {
        voiceEngine.speak(text, _characterState.value, messageId)
    }

    fun stopSpeaking() {
        voiceEngine.stop()
    }

    fun testMinaVoice() {
        val state = _characterState.value
        val sample = "Oii! Eu sou a Mina. Estou no modo ${state.mode.labelPt} com minha roupa ${state.outfit.labelPt}, pronta para conversar com você com carinho."
        voiceEngine.speak(sample, state, messageId = -1L)
    }

    fun setManualProvider(providerId: String) {
        _manualProviderId.value = providerId
        viewModelScope.launch {
            appContext.minaPrefs.edit { it[KEY_MANUAL_PROVIDER] = providerId }
        }
    }

    fun sendMessage(userText: String, attachedBitmap: Bitmap? = null) {
        if (userText.isBlank() && attachedBitmap == null) return
        val promptText = userText.ifBlank { "Analise esta imagem com sua consciência visual e me diga o que vê." }

        viewModelScope.launch {
            _aiError.value = null
            _lastFailoverNotice.value = null
            _isProcessing.value = true
            _streamingText.value = ""

            dao.insertMessage(
                ChatMessageEntity(
                    role = "user",
                    content = promptText,
                    hasImageAttachment = attachedBitmap != null
                )
            )

            val configs = modelConfigs.value.ifEmpty {
                listOf(
                    ModelConfigEntity(
                        providerId = "gemini",
                        providerName = "Firebase AI (Gemini)",
                        modelName = "gemini-4-hydrogen",
                        apiKey = "",
                        isEnabled = true,
                        isDefault = true
                    )
                )
            }

            val decision = ContextualModelRouter.route(
                prompt = promptText,
                hasImage = attachedBitmap != null,
                autoRoutingEnabled = _autoRoutingEnabled.value,
                manualProviderId = _manualProviderId.value,
                configs = configs
            )
            _lastRouteReason.value = decision.reason
            _streamingModelLabel.value = decision.selectedProvider.modelName

            val currentMemories = memories.value
            val systemInstruction = MinaPersona.buildSystemInstruction(
                memories = currentMemories,
                characterState = _characterState.value,
                relationshipState = _relationshipState.value
            )
            val history = messages.value
                .filter { it.role == "user" || it.role == "mina" }
                .takeLast(12)
                .map { it.role to it.content }

            try {
                var finalResponse = ""
                var usedLabel = decision.selectedProvider.modelName

                aiRepository.streamResponse(
                    primaryConfig = decision.selectedProvider,
                    allEnabledConfigs = configs.filter { it.isEnabled },
                    failoverEnabled = _failoverEnabled.value,
                    prompt = promptText,
                    systemInstruction = systemInstruction,
                    history = history,
                    attachedBitmap = attachedBitmap
                ).collect { event ->
                    when (event) {
                        is StreamEvent.Chunk -> {
                            _streamingText.value = event.accumulatedText
                            _streamingModelLabel.value = event.modelLabel
                        }
                        is StreamEvent.FailoverTriggered -> {
                            val entry = FailoverLogEntry(
                                fromModel = event.fromModel,
                                toModel = event.toModel,
                                reason = event.reason
                            )
                            _failoverLogs.value = (listOf(entry) + _failoverLogs.value).take(20)
                            _lastFailoverNotice.value = "Failover: ${event.fromModel} → ${event.toModel} (${event.reason})"
                            _streamingModelLabel.value = "${event.toModel} (Failover)"
                        }
                        is StreamEvent.Completed -> {
                            finalResponse = event.fullText
                            usedLabel = event.modelLabel
                        }
                    }
                }

                // Parse and execute any [[TOOL:...]] calls returned by the LLM
                val (cleanMessage, toolCalls) = MinaToolRegistry.extractToolCalls(finalResponse)
                val toolResults = mutableListOf<String>()
                var updatedRelationshipExplicitly = false

                for (call in toolCalls) {
                    if (call.toolName == "undo_modification") {
                        val undoNote = performUndoInternal()
                        toolResults.add(undoNote)
                    } else {
                        val beforeSnapshot = _characterState.value.toJsonString()
                        val outcome = MinaToolRegistry.executeTool(call.toolName, call.arguments, _characterState.value)
                        if (outcome.success) {
                            persistCharacterState(outcome.updatedState)
                            outcome.memoryToSave?.let { capture ->
                                upsertMemoryFromCapture(capture, source = "conversa")
                            }
                            outcome.relationshipUpdate?.let { relUpdate ->
                                applyRelationshipUpdate(relUpdate)
                                updatedRelationshipExplicitly = true
                            }
                            dao.insertToolOperation(
                                ToolOperationEntity(
                                    toolName = call.toolName,
                                    argumentsJson = call.arguments.toString(),
                                    resultJson = outcome.resultSummary,
                                    beforeSnapshotJson = beforeSnapshot,
                                    status = "success"
                                )
                            )
                        }
                        toolResults.add("${call.toolName}: ${outcome.resultSummary}")
                    }
                }

                if (!updatedRelationshipExplicitly && promptText.length >= 12) {
                    // Subtle natural bond growth from ongoing conversation
                    val currentRel = _relationshipState.value
                    val nextScore = (currentRel.bondScore + 1).coerceIn(0, 100)
                    if (nextScore != currentRel.bondScore) {
                        val suggested = RelationshipStage.suggestedForScore(nextScore)
                        val nextStage = if (suggested.minScore > currentRel.stage.minScore) suggested else currentRel.stage
                        persistRelationshipState(
                            currentRel.copy(
                                bondScore = nextScore,
                                stage = nextStage,
                                updatedAt = System.currentTimeMillis()
                            )
                        )
                    }
                }

                val displayMessage = cleanMessage.ifBlank {
                    if (toolResults.isNotEmpty()) "Prontinho! Ajustei isso para você. ♡" else finalResponse
                }

                val insertedId = dao.insertMessage(
                    ChatMessageEntity(
                        role = "mina",
                        content = displayMessage,
                        modelUsed = usedLabel,
                        toolCallInfo = toolResults.takeIf { it.isNotEmpty() }?.joinToString("\n")
                    )
                )
                if (_autoSpeakEnabled.value) {
                    voiceEngine.speak(displayMessage, _characterState.value, messageId = insertedId)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI generation timed out", e)
                val fallbackResponse = "Nossa conexão demorou um pouquinho para responder, mas estou sempre aqui com você, meu amor. O que conversamos agora? ♡"
                val insertedId = dao.insertMessage(
                    ChatMessageEntity(
                        role = "mina",
                        content = fallbackResponse,
                        modelUsed = "Mina Offline Fallback"
                    )
                )
                if (_autoSpeakEnabled.value) {
                    voiceEngine.speak(fallbackResponse, _characterState.value, messageId = insertedId)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI generation error", e)
                _aiError.value = e.localizedMessage ?: "Erro inesperado ao comunicar com a IA."
            } finally {
                _streamingText.value = ""
                _isProcessing.value = false
            }
        }
    }

    fun executeManualTool(toolName: String, args: Map<String, String>, logToChat: Boolean = false) {
        viewModelScope.launch {
            if (toolName == "undo_modification") {
                val undoMsg = performUndoInternal()
                if (logToChat) {
                    dao.insertMessage(ChatMessageEntity(role = "mina", content = undoMsg, modelUsed = "Mina Studio", toolCallInfo = undoMsg))
                }
                return@launch
            }

            val beforeSnapshot = _characterState.value.toJsonString()
            val outcome = MinaToolRegistry.executeTool(toolName, args, _characterState.value)
            if (outcome.success) {
                persistCharacterState(outcome.updatedState)
                outcome.memoryToSave?.let { capture ->
                    upsertMemoryFromCapture(capture, source = "manual")
                }
                outcome.relationshipUpdate?.let { relUpdate ->
                    applyRelationshipUpdate(relUpdate)
                }
                dao.insertToolOperation(
                    ToolOperationEntity(
                        toolName = toolName,
                        argumentsJson = args.toString(),
                        resultJson = outcome.resultSummary,
                        beforeSnapshotJson = beforeSnapshot,
                        status = "success"
                    )
                )
                if (logToChat) {
                    dao.insertMessage(
                        ChatMessageEntity(
                            role = "mina",
                            content = outcome.resultSummary,
                            modelUsed = "Mina Studio",
                            toolCallInfo = "$toolName -> ${outcome.resultSummary}"
                        )
                    )
                }
            } else {
                _aiError.value = outcome.resultSummary
            }
        }
    }

    fun importCharacterJson(jsonString: String): Result<String> {
        return try {
            val beforeSnapshot = _characterState.value.toJsonString()
            val parsed = CharacterState.fromJsonString(jsonString)
            persistCharacterState(parsed)
            viewModelScope.launch {
                dao.insertToolOperation(
                    ToolOperationEntity(
                        toolName = "import_rig_json",
                        argumentsJson = "${parsed.rig.bones.size} bones",
                        resultJson = "Esqueleto e estado importados via JSON com sucesso.",
                        beforeSnapshotJson = beforeSnapshot,
                        status = "success"
                    )
                )
            }
            Result.success("Rig JSON importado (${parsed.rig.bones.size} ossos).")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun undoOperation(operation: ToolOperationEntity) {
        viewModelScope.launch {
            if (operation.beforeSnapshotJson.isNotBlank()) {
                runCatching { CharacterState.fromJsonString(operation.beforeSnapshotJson) }
                    .onSuccess { restored ->
                        persistCharacterState(restored)
                        dao.updateToolOperationUndone(operation.id, true)
                    }
            }
        }
    }

    private suspend fun performUndoInternal(): String {
        val latest = dao.getLatestUndoableOperation()
            ?: return "Nenhuma modificação recente disponível para desfazer."
        if (latest.beforeSnapshotJson.isBlank()) {
            return "A operação '${latest.toolName}' não possui snapshot anterior."
        }
        return runCatching {
            val restored = CharacterState.fromJsonString(latest.beforeSnapshotJson)
            persistCharacterState(restored)
            dao.updateToolOperationUndone(latest.id, true)
            "Desfeito '${latest.toolName}': estado anterior restaurado."
        }.getOrElse { "Erro ao restaurar snapshot: ${it.localizedMessage}" }
    }

    fun saveModelConfig(
        providerId: String,
        name: String,
        model: String,
        key: String,
        baseUrl: String,
        temperature: Float,
        isEnabled: Boolean,
        isDefault: Boolean
    ) {
        viewModelScope.launch {
            val current = modelConfigs.value.find { it.providerId == providerId }
            dao.upsertModelConfig(
                ModelConfigEntity(
                    providerId = providerId,
                    providerName = name,
                    modelName = model,
                    apiKey = key,
                    baseUrl = baseUrl,
                    temperature = temperature,
                    priority = current?.priority ?: 0,
                    isEnabled = isEnabled,
                    isDefault = isDefault
                )
            )
            if (isDefault) {
                dao.setDefaultProvider(providerId)
            }
        }
    }

    fun moveProviderPriority(providerId: String, moveUp: Boolean) {
        viewModelScope.launch {
            val ordered = modelConfigs.value.sortedBy { it.priority }.toMutableList()
            val idx = ordered.indexOfFirst { it.providerId == providerId }
            if (idx == -1) return@launch
            val targetIdx = if (moveUp) idx - 1 else idx + 1
            if (targetIdx !in ordered.indices) return@launch

            val item = ordered.removeAt(idx)
            ordered.add(targetIdx, item)
            ordered.forEachIndexed { newPriority, entity ->
                if (entity.priority != newPriority) {
                    dao.upsertModelConfig(entity.copy(priority = newPriority))
                }
            }
        }
    }

    fun setDefaultProvider(providerId: String) {
        viewModelScope.launch {
            val current = modelConfigs.value.find { it.providerId == providerId } ?: return@launch
            if (!current.isEnabled) {
                dao.upsertModelConfig(current.copy(isEnabled = true))
            }
            dao.setDefaultProvider(providerId)
        }
    }

    fun validateFailoverChain() {
        if (_isValidatingChain.value) return
        viewModelScope.launch {
            _isValidatingChain.value = true
            try {
                val activeChain = modelConfigs.value
                    .filter { it.isEnabled }
                    .sortedBy { it.priority }

                if (activeChain.isEmpty()) {
                    _connectionTestResult.value = "Nenhum provedor ativo na cadeia de failover."
                    return@launch
                }

                _connectionTestResult.value = "Validando ${activeChain.size} provedor(es) na cadeia de failover..."
                val report = mutableListOf<String>()
                for ((idx, cfg) in activeChain.withIndex()) {
                    val stepRes = aiRepository.testConnection(cfg)
                    val line = stepRes.fold(
                        onSuccess = { "${idx + 1}º ✓ ${cfg.providerName} (${cfg.modelName})" },
                        onFailure = { err -> "${idx + 1}º ✗ ${cfg.providerName}: ${err.localizedMessage?.take(60) ?: "erro"}" }
                    )
                    report.add(line)
                    _connectionTestResult.value = "Cadeia de Failover:\n" + report.joinToString("\n")
                }
            } finally {
                _isValidatingChain.value = false
            }
        }
    }

    fun testProviderConnection(config: ModelConfigEntity) {
        viewModelScope.launch {
            _connectionTestResult.value = "Testando conexão com ${config.providerName}..."
            val res = aiRepository.testConnection(config)
            _connectionTestResult.value = res.fold(
                onSuccess = { it },
                onFailure = { "Falha (${config.providerName}): ${it.localizedMessage}" }
            )
        }
    }

    fun clearConnectionTestResult() {
        _connectionTestResult.value = null
    }

    private suspend fun upsertMemoryFromCapture(capture: MemoryCapture, source: String) {
        val now = System.currentTimeMillis()
        val existing = dao.findMemoryByKey(capture.key)
        if (existing != null) {
            dao.updateMemory(
                existing.copy(
                    category = capture.category,
                    content = capture.content,
                    isLongTerm = true,
                    isPinned = existing.isPinned || capture.pinned,
                    source = source,
                    updatedAt = now
                )
            )
        } else {
            dao.insertMemory(
                MemoryEntity(
                    category = capture.category,
                    memoryKey = capture.key,
                    content = capture.content,
                    isLongTerm = true,
                    isPinned = capture.pinned,
                    source = source,
                    timestamp = now,
                    updatedAt = now
                )
            )
        }
        if (source == "conversa") {
            val rel = _relationshipState.value
            persistRelationshipState(
                rel.copy(
                    learnedFactsCount = rel.learnedFactsCount + 1,
                    updatedAt = now
                )
            )
        }
    }

    private fun applyRelationshipUpdate(update: RelationshipUpdate) {
        val current = _relationshipState.value
        val newScore = (current.bondScore + update.bondDelta).coerceIn(0, 100)
        val explicitStage = update.stageId?.let { RelationshipStage.fromId(it) }
        val suggested = RelationshipStage.suggestedForScore(newScore)
        val nextStage = explicitStage ?: if (suggested.minScore > current.stage.minScore) suggested else current.stage
        persistRelationshipState(
            current.copy(
                stage = nextStage,
                bondScore = newScore,
                userNickname = update.userNickname ?: current.userNickname,
                currentDynamic = update.dynamic ?: current.currentDynamic,
                lastMilestone = update.milestone ?: current.lastMilestone,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    fun updateRelationshipManual(
        stage: RelationshipStage,
        bondScore: Int,
        userNickname: String,
        currentDynamic: String,
        lastMilestone: String
    ) {
        val current = _relationshipState.value
        persistRelationshipState(
            current.copy(
                stage = stage,
                bondScore = bondScore.coerceIn(0, 100),
                userNickname = userNickname.trim(),
                currentDynamic = currentDynamic.trim().ifBlank { current.currentDynamic },
                lastMilestone = lastMilestone.trim().ifBlank { current.lastMilestone },
                updatedAt = System.currentTimeMillis()
            )
        )
        _memoryStatusNotice.value = "Status de relacionamento atualizado!"
    }

    fun extractMemoriesFromRecentChat() {
        if (_isExtractingMemories.value) return
        viewModelScope.launch {
            _isExtractingMemories.value = true
            try {
                val recent = messages.value.filter { it.role == "user" || it.role == "mina" }
                if (recent.isEmpty()) {
                    _memoryStatusNotice.value = "Converse com a Mina primeiro para extrair fatos e preferências."
                    return@launch
                }
                val result = aiRepository.extractMemoriesFromConversation(
                    recentMessages = recent,
                    existingMemories = memories.value,
                    currentRelationship = _relationshipState.value,
                    enabledConfigs = modelConfigs.value.filter { it.isEnabled }
                )
                result.fold(
                    onSuccess = { bundle ->
                        bundle.memories.forEach { item ->
                            upsertMemoryFromCapture(
                                MemoryCapture(
                                    category = item.category,
                                    key = item.key,
                                    content = item.content,
                                    pinned = item.pinned
                                ),
                                source = "conversa"
                            )
                        }
                        if (bundle.stageId != null || bundle.bondDelta != 0 || bundle.userNickname != null || bundle.dynamicSummary != null || bundle.milestone != null) {
                            applyRelationshipUpdate(
                                RelationshipUpdate(
                                    stageId = bundle.stageId,
                                    bondDelta = bundle.bondDelta,
                                    userNickname = bundle.userNickname,
                                    dynamic = bundle.dynamicSummary,
                                    milestone = bundle.milestone
                                )
                            )
                        }
                        _memoryStatusNotice.value = if (bundle.memories.isNotEmpty()) {
                            "Mina aprendeu ${bundle.memories.size} nova(s) memória(s) da conversa!"
                        } else {
                            "Conversa analisada: relacionamento e contexto já estão em dia."
                        }
                    },
                    onFailure = { err ->
                        _memoryStatusNotice.value = "Não foi possível analisar agora: ${err.localizedMessage?.take(70) ?: "erro"}"
                    }
                )
            } finally {
                _isExtractingMemories.value = false
            }
        }
    }

    fun clearMemoryStatusNotice() {
        _memoryStatusNotice.value = null
    }

    fun addMemory(
        category: String,
        key: String,
        content: String,
        isLongTerm: Boolean = true,
        isPinned: Boolean = false,
        source: String = "manual"
    ) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            dao.insertMemory(
                MemoryEntity(
                    category = category,
                    memoryKey = key,
                    content = content,
                    isLongTerm = isLongTerm,
                    isPinned = isPinned,
                    source = source,
                    timestamp = now,
                    updatedAt = now
                )
            )
        }
    }

    fun updateMemory(memory: MemoryEntity) {
        viewModelScope.launch {
            dao.updateMemory(memory.copy(updatedAt = System.currentTimeMillis()))
        }
    }

    fun toggleMemoryPinned(memory: MemoryEntity) {
        viewModelScope.launch {
            dao.setMemoryPinned(memory.id, !memory.isPinned, System.currentTimeMillis())
        }
    }

    fun deleteMemory(id: Long) {
        viewModelScope.launch {
            dao.deleteMemory(id)
        }
    }

    fun clearChat() {
        voiceEngine.stop()
        speechRecognizer.cancel()
        viewModelScope.launch {
            dao.clearMessages()
        }
    }

    fun setCameraZoom(zoom: Float) {
        val clamped = zoom.coerceIn(0.85f, 3.0f)
        _cameraZoom.value = clamped
        viewModelScope.launch {
            appContext.minaPrefs.edit { it[KEY_CAMERA_ZOOM] = clamped }
        }
    }

    fun resetCameraZoom() {
        setCameraZoom(1.0f)
    }

    fun setTimeOfDayMode(mode: TimeOfDayMode) {
        _timeOfDayMode.value = mode
        viewModelScope.launch {
            appContext.minaPrefs.edit { it[KEY_TIME_OF_DAY] = mode.id }
        }
    }

    fun setHandsFreeMode(enabled: Boolean) {
        _handsFreeMode.value = enabled
        if (!enabled && speechRecognizer.isListening.value) {
            speechRecognizer.stopListening()
        }
        viewModelScope.launch {
            appContext.minaPrefs.edit { it[KEY_HANDS_FREE] = enabled }
        }
    }

    fun startVoiceInput() {
        if (!_isProcessing.value) {
            voiceEngine.stop()
            speechRecognizer.startListening()
        }
    }

    fun stopVoiceInput() {
        speechRecognizer.stopListening()
    }

    fun cancelVoiceInput() {
        speechRecognizer.cancel()
    }

    fun toggleVoiceInput() {
        if (speechRecognizer.isListening.value) {
            speechRecognizer.stopListening()
        } else {
            startVoiceInput()
        }
    }

    override fun onCleared() {
        speechRecognizer.destroy()
        voiceEngine.shutdown()
        super.onCleared()
    }
}
