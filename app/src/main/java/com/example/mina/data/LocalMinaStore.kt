package com.example.mina.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

private const val PREFS_NAME = "mina_local_companion_prefs"
private const val KEY_SNAPSHOT = "local_snapshot_v1"

@Serializable
private data class LocalProfileDto(
    val userNickname: String = "Você é meu dono ♡",
    val partnerSince: String = "",
    val likes: List<String> = listOf("Jogos", "Tecnologia", "Anime", "Pizza", "Música", "Conversar"),
    val affection: Int = 90,
    val playfulness: Int = 85,
    val shyness: Int = 20,
    val initiative: Int = 80,
    val conversationStyle: String = "Fofa",
    val moreAffectionate: Boolean = true,
    val tellJokes: Boolean = true,
    val selectedOutfitId: String = "loungewear_sakura",
    val selectedOccasion: String = "Noite",
    val selectedExpression: String = "Sorriso",
    val selectedModel: String = "gemini-4-hydrogen",
    val economicMode: Boolean = false,
    val themeMode: String = "Escuro",
    val voiceEnabled: Boolean = true,
    val language: String = "Português",
    val notificationsEnabled: Boolean = true,
    val animationsEnabled: Boolean = true
)

@Serializable
private data class LocalMessageDto(
    val id: String,
    val sender: String,
    val text: String,
    val timeLabel: String
)

@Serializable
private data class LocalMemoryDto(
    val id: String,
    val title: String,
    val dateLabel: String,
    val iconType: String
)

@Serializable
private data class LocalSnapshotDto(
    val profile: LocalProfileDto,
    val messages: List<LocalMessageDto>,
    val memories: List<LocalMemoryDto>,
    val customOutfitPath: String? = null,
    val chatImagePaths: Map<String, String> = emptyMap(),
    val uploadedImages: List<String> = emptyList(),
    val clonedRepoName: String = "",
    val clonedAtLabel: String = "",
    val clonedArtifacts: List<ClonedArtifact> = emptyList()
)

class LocalMinaStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private fun todayDateLabel(): String =
        SimpleDateFormat("dd/MM/yyyy", Locale("pt", "BR")).format(Date())

    private fun nowTimeLabel(): String =
        SimpleDateFormat("HH:mm", Locale("pt", "BR")).format(Date())

    private fun defaultSnapshot(): LocalSnapshotDto {
        val today = todayDateLabel()
        return LocalSnapshotDto(
            profile = LocalProfileDto(partnerSince = today),
            messages = listOf(
                LocalMessageDto(
                    id = "welcome_1",
                    sender = "mina",
                    text = "Oi! Que bom que você voltou. ♡ Como foi o seu dia?",
                    timeLabel = nowTimeLabel()
                )
            ),
            memories = listOf(
                LocalMemoryDto(
                    id = "mem_welcome_1",
                    title = "Nossa primeira conversa",
                    dateLabel = today,
                    iconType = "heart"
                )
            )
        )
    }

    private fun loadSnapshot(): LocalSnapshotDto {
        val raw = prefs.getString(KEY_SNAPSHOT, null)
        if (!raw.isNullOrBlank()) {
            try {
                return json.decodeFromString<LocalSnapshotDto>(raw)
            } catch (_: Exception) {
                // Fall back to fresh default snapshot if corrupted
            }
        }
        val initial = defaultSnapshot()
        persistSnapshot(initial)
        return initial
    }

    private fun persistSnapshot(snapshot: LocalSnapshotDto) {
        prefs.edit().putString(KEY_SNAPSHOT, json.encodeToString(snapshot)).apply()
    }

    private fun LocalProfileDto.toDomain(): UserProfile = UserProfile(
        userId = "local",
        userNickname = userNickname,
        partnerSince = partnerSince.ifBlank { todayDateLabel() },
        likes = likes,
        affection = affection,
        playfulness = playfulness,
        shyness = shyness,
        initiative = initiative,
        conversationStyle = conversationStyle,
        moreAffectionate = moreAffectionate,
        tellJokes = tellJokes,
        selectedOutfitId = selectedOutfitId,
        selectedOccasion = selectedOccasion,
        selectedExpression = selectedExpression,
        selectedModel = selectedModel,
        economicMode = economicMode,
        themeMode = themeMode,
        voiceEnabled = voiceEnabled,
        language = language,
        notificationsEnabled = notificationsEnabled,
        animationsEnabled = animationsEnabled
    )

    private fun LocalMessageDto.toDomain(): ChatMessage = ChatMessage(
        id = id,
        userId = "local",
        sender = sender,
        text = text,
        timeLabel = timeLabel
    )

    private fun LocalMemoryDto.toDomain(): MemoryMoment = MemoryMoment(
        id = id,
        userId = "local",
        title = title,
        dateLabel = dateLabel,
        iconType = iconType
    )

    private var currentSnapshot: LocalSnapshotDto = loadSnapshot()

    private val _profileFlow = MutableStateFlow(currentSnapshot.profile.toDomain())
    val profileFlow: StateFlow<UserProfile> = _profileFlow.asStateFlow()

    private val _messagesFlow = MutableStateFlow(currentSnapshot.messages.map { it.toDomain() })
    val messagesFlow: StateFlow<List<ChatMessage>> = _messagesFlow.asStateFlow()

    private val _memoriesFlow = MutableStateFlow(currentSnapshot.memories.map { it.toDomain() })
    val memoriesFlow: StateFlow<List<MemoryMoment>> = _memoriesFlow.asStateFlow()

    private val _customOutfitPathFlow = MutableStateFlow(currentSnapshot.customOutfitPath)
    val customOutfitPathFlow: StateFlow<String?> = _customOutfitPathFlow.asStateFlow()

    private val _chatImagePathsFlow = MutableStateFlow(currentSnapshot.chatImagePaths)
    val chatImagePathsFlow: StateFlow<Map<String, String>> = _chatImagePathsFlow.asStateFlow()

    private val _uploadedImagesFlow = MutableStateFlow(currentSnapshot.uploadedImages)
    val uploadedImagesFlow: StateFlow<List<String>> = _uploadedImagesFlow.asStateFlow()

    private val _clonedRepoNameFlow = MutableStateFlow(currentSnapshot.clonedRepoName)
    val clonedRepoNameFlow: StateFlow<String> = _clonedRepoNameFlow.asStateFlow()

    private val _clonedAtLabelFlow = MutableStateFlow(currentSnapshot.clonedAtLabel)
    val clonedAtLabelFlow: StateFlow<String> = _clonedAtLabelFlow.asStateFlow()

    private val _clonedArtifactsFlow = MutableStateFlow(currentSnapshot.clonedArtifacts)
    val clonedArtifactsFlow: StateFlow<List<ClonedArtifact>> = _clonedArtifactsFlow.asStateFlow()

    private inline fun updateSnapshot(transform: (LocalSnapshotDto) -> LocalSnapshotDto) {
        synchronized(this) {
            val updated = transform(currentSnapshot)
            currentSnapshot = updated
            persistSnapshot(updated)
            _profileFlow.value = updated.profile.toDomain()
            _messagesFlow.value = updated.messages.map { it.toDomain() }
            _memoriesFlow.value = updated.memories.map { it.toDomain() }
            _customOutfitPathFlow.value = updated.customOutfitPath
            _chatImagePathsFlow.value = updated.chatImagePaths
            _uploadedImagesFlow.value = updated.uploadedImages
            _clonedRepoNameFlow.value = updated.clonedRepoName
            _clonedAtLabelFlow.value = updated.clonedAtLabel
            _clonedArtifactsFlow.value = updated.clonedArtifacts
        }
    }

    fun getProfile(): UserProfile = _profileFlow.value
    fun getMessages(): List<ChatMessage> = _messagesFlow.value
    fun getMemories(): List<MemoryMoment> = _memoriesFlow.value
    fun getClonedRepoName(): String = _clonedRepoNameFlow.value
    fun getClonedArtifacts(): List<ClonedArtifact> = _clonedArtifactsFlow.value

    fun saveCloneResult(result: CloneResult) {
        updateSnapshot { snap ->
            snap.copy(
                uploadedImages = (result.savedImagePaths + snap.uploadedImages).distinct(),
                clonedRepoName = "${result.repoFullName} (${result.branch})",
                clonedAtLabel = result.clonedAtLabel,
                clonedArtifacts = result.artifacts
            )
        }
    }

    fun setCustomOutfitPath(path: String) {
        updateSnapshot { snap ->
            snap.copy(
                customOutfitPath = path,
                uploadedImages = (listOf(path) + snap.uploadedImages).distinct(),
                profile = snap.profile.copy(selectedOutfitId = "custom_photo")
            )
        }
    }

    fun addUploadedImage(path: String) {
        updateSnapshot { snap ->
            snap.copy(uploadedImages = (listOf(path) + snap.uploadedImages).distinct())
        }
    }

    fun removeUploadedImage(path: String) {
        updateSnapshot { snap ->
            val wasActive = snap.customOutfitPath == path
            snap.copy(
                uploadedImages = snap.uploadedImages.filterNot { it == path },
                customOutfitPath = if (wasActive) null else snap.customOutfitPath,
                profile = if (wasActive && snap.profile.selectedOutfitId == "custom_photo") {
                    snap.profile.copy(selectedOutfitId = "loungewear_sakura")
                } else {
                    snap.profile
                }
            )
        }
    }

    fun recordChatImage(sender: String, text: String, imagePath: String) {
        val key = "${sender}_${text.trim()}"
        updateSnapshot { snap ->
            snap.copy(chatImagePaths = snap.chatImagePaths + (key to imagePath))
        }
    }

    fun updateProfileLikes(nickname: String, likes: List<String>) {
        val safeNick = nickname.trim().take(40).ifBlank { "Meu querido ♡" }
        val safeLikes = likes.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(20)
        updateSnapshot { snap ->
            snap.copy(profile = snap.profile.copy(userNickname = safeNick, likes = safeLikes))
        }
    }

    fun updatePersonality(
        affection: Int,
        playfulness: Int,
        shyness: Int,
        initiative: Int,
        conversationStyle: String,
        moreAffectionate: Boolean,
        tellJokes: Boolean
    ) {
        val safeStyle = if (conversationStyle in MinaCatalog.conversationStyles) conversationStyle else "Fofa"
        updateSnapshot { snap ->
            snap.copy(
                profile = snap.profile.copy(
                    affection = affection.coerceIn(0, 100),
                    playfulness = playfulness.coerceIn(0, 100),
                    shyness = shyness.coerceIn(0, 100),
                    initiative = initiative.coerceIn(0, 100),
                    conversationStyle = safeStyle,
                    moreAffectionate = moreAffectionate,
                    tellJokes = tellJokes
                )
            )
        }
    }

    fun updateAppearance(outfitId: String, occasion: String, expression: String) {
        val safeOccasion = if (occasion in MinaCatalog.occasions) occasion else "Noite"
        val safeExpression = if (expression in MinaCatalog.expressions) expression else "Sorriso"
        updateSnapshot { snap ->
            snap.copy(
                profile = snap.profile.copy(
                    selectedOutfitId = outfitId.take(40).ifBlank { "loungewear_sakura" },
                    selectedOccasion = safeOccasion,
                    selectedExpression = safeExpression
                )
            )
        }
    }

    fun updateAiModel(modelId: String, economicMode: Boolean) {
        val validModel = if (modelId in MinaCatalog.aiModels.map { it.id }) modelId else "gemini-4-hydrogen"
        updateSnapshot { snap ->
            snap.copy(profile = snap.profile.copy(selectedModel = validModel, economicMode = economicMode))
        }
    }

    fun updateSettings(
        themeMode: String,
        voiceEnabled: Boolean,
        language: String,
        notificationsEnabled: Boolean,
        animationsEnabled: Boolean
    ) {
        val validTheme = if (themeMode in MinaCatalog.themeModes) themeMode else "Escuro"
        updateSnapshot { snap ->
            snap.copy(
                profile = snap.profile.copy(
                    themeMode = validTheme,
                    voiceEnabled = voiceEnabled,
                    language = language.trim().take(30).ifBlank { "Português" },
                    notificationsEnabled = notificationsEnabled,
                    animationsEnabled = animationsEnabled
                )
            )
        }
    }

    fun addMessage(sender: String, text: String) {
        val cleanText = text.trim().take(4000)
        if (cleanText.isEmpty()) return
        val safeSender = if (sender == "user") "user" else "mina"
        val msg = LocalMessageDto(
            id = UUID.randomUUID().toString(),
            sender = safeSender,
            text = cleanText,
            timeLabel = nowTimeLabel()
        )
        updateSnapshot { snap ->
            snap.copy(messages = snap.messages + msg)
        }
    }

    fun clearMessages() {
        val resetMsg = LocalMessageDto(
            id = UUID.randomUUID().toString(),
            sender = "mina",
            text = "Conversa reiniciada! Sobre o que quer falar agora? ♡",
            timeLabel = nowTimeLabel()
        )
        updateSnapshot { snap ->
            snap.copy(messages = listOf(resetMsg), chatImagePaths = emptyMap())
        }
    }

    fun addMemory(title: String, iconType: String) {
        val cleanTitle = title.trim().take(120)
        if (cleanTitle.isEmpty()) return
        val safeIcon = if (iconType in listOf("heart", "star", "sparkle")) iconType else "heart"
        val mem = LocalMemoryDto(
            id = UUID.randomUUID().toString(),
            title = cleanTitle,
            dateLabel = todayDateLabel(),
            iconType = safeIcon
        )
        updateSnapshot { snap ->
            snap.copy(memories = listOf(mem) + snap.memories)
        }
    }

    fun deleteMemory(memoryId: String) {
        updateSnapshot { snap ->
            snap.copy(memories = snap.memories.filterNot { it.id == memoryId })
        }
    }
}
