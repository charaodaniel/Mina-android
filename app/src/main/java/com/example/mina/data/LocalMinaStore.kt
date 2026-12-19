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
const val MANU_MEMORY_TITLE = "Manu é minha colega de apartamento e outra assistente virtual (pode aparecer comigo nas fotos)"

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
    val voicePitch: Float = 1.32f,
    val voiceSpeed: Float = 1.05f,
    val voicePreset: String = "Jovem & Doce",
    val voiceName: String = "",
    val thinkingMode: String = "Rápido",
    val language: String = "Português",
    val notificationsEnabled: Boolean = true,
    val animationsEnabled: Boolean = true,
    val activeAssistant: String = "mina",
    val dualModeEnabled: Boolean = false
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
data class SavedDocumentRecord(
    val id: String,
    val displayName: String,
    val kindName: String,
    val extension: String,
    val metaLabel: String,
    val savedAtLabel: String,
    val fileSizeBytes: Long = 0L,
    val previewPath: String? = null,
    val textFilePath: String? = null,
    val snippet: String = "",
    val pageCount: Int? = null,
    val rowCount: Int? = null
)

@Serializable
data class CustomOutfitRecord(
    val id: String,
    val name: String,
    val description: String = "",
    val category: String = "Especial",
    val occasion: String = "Dia a Dia",
    val imagePath: String,
    val isScenario: Boolean = false,
    val styleLevel: String = "Comportada"
)

@Serializable
private data class LocalSnapshotDto(
    val profile: LocalProfileDto,
    val messages: List<LocalMessageDto>,
    val memories: List<LocalMemoryDto>,
    val customOutfitPath: String? = null,
    val customOutfits: List<CustomOutfitRecord> = emptyList(),
    val selectedScenarioId: String? = null,
    val chatImagePaths: Map<String, String> = emptyMap(),
    val uploadedImages: List<String> = emptyList(),
    val clonedRepoName: String = "",
    val clonedAtLabel: String = "",
    val clonedArtifacts: List<ClonedArtifact> = emptyList(),
    val savedDocuments: List<SavedDocumentRecord> = emptyList(),
    val wakeWordEnabled: Boolean = false,
    val handsFreeEnabled: Boolean = true,
    val locationSharingEnabled: Boolean = false,
    val lastLocationSummary: String = "",
    val manuMemorySeeded: Boolean = false,
    val devProjects: List<DevProjectRecord> = emptyList(),
    val assistantSheets: Map<String, AssistantSheet> = emptyMap()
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
                    id = "mem_manu_roommate",
                    title = MANU_MEMORY_TITLE,
                    dateLabel = today,
                    iconType = "sparkle"
                ),
                LocalMemoryDto(
                    id = "mem_welcome_1",
                    title = "Nossa primeira conversa",
                    dateLabel = today,
                    iconType = "heart"
                )
            ),
            manuMemorySeeded = true,
            assistantSheets = AssistantDefaults.defaultMap()
        )
    }

    private fun normalizedSheets(
        rawSheets: Map<String, AssistantSheet>,
        profile: LocalProfileDto
    ): Map<String, AssistantSheet> {
        val defaults = AssistantDefaults.defaultMap()
        val minaBase = rawSheets["mina"] ?: defaults.getValue("mina").copy(
            affection = profile.affection,
            playfulness = profile.playfulness,
            shyness = profile.shyness,
            initiative = profile.initiative,
            conversationStyle = profile.conversationStyle,
            moreAffectionate = profile.moreAffectionate,
            tellJokes = profile.tellJokes,
            voicePitch = profile.voicePitch,
            voiceSpeed = profile.voiceSpeed,
            voicePreset = profile.voicePreset,
            voiceName = profile.voiceName
        )
        val manuBase = rawSheets["manu"] ?: defaults.getValue("manu")
        return mapOf(
            "mina" to minaBase.copy(id = "mina"),
            "manu" to manuBase.copy(id = "manu")
        )
    }

    private fun loadSnapshot(): LocalSnapshotDto {
        val raw = prefs.getString(KEY_SNAPSHOT, null)
        if (!raw.isNullOrBlank()) {
            try {
                val decoded = json.decodeFromString<LocalSnapshotDto>(raw)
                val ensuredSheets = normalizedSheets(decoded.assistantSheets, decoded.profile)
                val needsManuMem = !decoded.manuMemorySeeded
                val needsSheetsInit = decoded.assistantSheets.size < 2
                if (needsManuMem || needsSheetsInit) {
                    val alreadyHasManu = decoded.memories.any { it.title.contains("manu", ignoreCase = true) }
                    val updatedMemories = if (needsManuMem && !alreadyHasManu) {
                        listOf(
                            LocalMemoryDto(
                                id = "mem_manu_roommate",
                                title = MANU_MEMORY_TITLE,
                                dateLabel = todayDateLabel(),
                                iconType = "sparkle"
                            )
                        ) + decoded.memories
                    } else {
                        decoded.memories
                    }
                    val migrated = decoded.copy(
                        memories = updatedMemories,
                        manuMemorySeeded = true,
                        assistantSheets = ensuredSheets
                    )
                    persistSnapshot(migrated)
                    return migrated
                }
                return decoded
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
        voicePitch = voicePitch,
        voiceSpeed = voiceSpeed,
        voicePreset = voicePreset,
        voiceName = voiceName,
        thinkingMode = thinkingMode,
        language = language,
        notificationsEnabled = notificationsEnabled,
        animationsEnabled = animationsEnabled,
        activeAssistant = activeAssistant,
        dualModeEnabled = dualModeEnabled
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

    private val _savedDocumentsFlow = MutableStateFlow(currentSnapshot.savedDocuments)
    val savedDocumentsFlow: StateFlow<List<SavedDocumentRecord>> = _savedDocumentsFlow.asStateFlow()

    private val _wakeWordEnabledFlow = MutableStateFlow(currentSnapshot.wakeWordEnabled)
    val wakeWordEnabledFlow: StateFlow<Boolean> = _wakeWordEnabledFlow.asStateFlow()

    private val _handsFreeEnabledFlow = MutableStateFlow(currentSnapshot.handsFreeEnabled)
    val handsFreeEnabledFlow: StateFlow<Boolean> = _handsFreeEnabledFlow.asStateFlow()

    private val _customOutfitsFlow = MutableStateFlow(currentSnapshot.customOutfits)
    val customOutfitsFlow: StateFlow<List<CustomOutfitRecord>> = _customOutfitsFlow.asStateFlow()

    private val _selectedScenarioIdFlow = MutableStateFlow(currentSnapshot.selectedScenarioId)
    val selectedScenarioIdFlow: StateFlow<String?> = _selectedScenarioIdFlow.asStateFlow()

    private val _locationSharingEnabledFlow = MutableStateFlow(currentSnapshot.locationSharingEnabled)
    val locationSharingEnabledFlow: StateFlow<Boolean> = _locationSharingEnabledFlow.asStateFlow()

    private val _lastLocationSummaryFlow = MutableStateFlow(currentSnapshot.lastLocationSummary)
    val lastLocationSummaryFlow: StateFlow<String> = _lastLocationSummaryFlow.asStateFlow()

    private val _devProjectsFlow = MutableStateFlow(currentSnapshot.devProjects)
    val devProjectsFlow: StateFlow<List<DevProjectRecord>> = _devProjectsFlow.asStateFlow()

    private val _assistantSheetsFlow = MutableStateFlow(
        normalizedSheets(currentSnapshot.assistantSheets, currentSnapshot.profile)
    )
    val assistantSheetsFlow: StateFlow<Map<String, AssistantSheet>> = _assistantSheetsFlow.asStateFlow()

    private inline fun updateSnapshot(transform: (LocalSnapshotDto) -> LocalSnapshotDto) {
        synchronized(this) {
            val updated = transform(currentSnapshot)
            currentSnapshot = updated
            persistSnapshot(updated)
            _profileFlow.value = updated.profile.toDomain()
            _messagesFlow.value = updated.messages.map { it.toDomain() }
            _memoriesFlow.value = updated.memories.map { it.toDomain() }
            _customOutfitPathFlow.value = updated.customOutfitPath
            _customOutfitsFlow.value = updated.customOutfits
            _selectedScenarioIdFlow.value = updated.selectedScenarioId
            _chatImagePathsFlow.value = updated.chatImagePaths
            _uploadedImagesFlow.value = updated.uploadedImages
            _clonedRepoNameFlow.value = updated.clonedRepoName
            _clonedAtLabelFlow.value = updated.clonedAtLabel
            _clonedArtifactsFlow.value = updated.clonedArtifacts
            _savedDocumentsFlow.value = updated.savedDocuments
            _wakeWordEnabledFlow.value = updated.wakeWordEnabled
            _handsFreeEnabledFlow.value = updated.handsFreeEnabled
            _locationSharingEnabledFlow.value = updated.locationSharingEnabled
            _lastLocationSummaryFlow.value = updated.lastLocationSummary
            _devProjectsFlow.value = updated.devProjects
            _assistantSheetsFlow.value = normalizedSheets(updated.assistantSheets, updated.profile)
        }
    }

    fun getProfile(): UserProfile = _profileFlow.value
    fun getMessages(): List<ChatMessage> = _messagesFlow.value
    fun getMemories(): List<MemoryMoment> = _memoriesFlow.value
    fun getClonedRepoName(): String = _clonedRepoNameFlow.value
    fun getClonedArtifacts(): List<ClonedArtifact> = _clonedArtifactsFlow.value
    fun getSavedDocuments(): List<SavedDocumentRecord> = _savedDocumentsFlow.value
    fun getCustomOutfits(): List<CustomOutfitRecord> = _customOutfitsFlow.value
    fun getSelectedScenarioId(): String? = _selectedScenarioIdFlow.value
    fun isWakeWordEnabled(): Boolean = _wakeWordEnabledFlow.value
    fun isHandsFreeEnabled(): Boolean = _handsFreeEnabledFlow.value
    fun getDevProjects(): List<DevProjectRecord> = _devProjectsFlow.value
    fun getAssistantSheets(): Map<String, AssistantSheet> = _assistantSheetsFlow.value
    fun sheetFor(assistantId: String): AssistantSheet {
        val key = if (assistantId.equals("manu", ignoreCase = true)) "manu" else "mina"
        return _assistantSheetsFlow.value[key]
            ?: if (key == "manu") AssistantDefaults.defaultManuSheet() else AssistantDefaults.defaultMinaSheet()
    }

    fun saveAssistantSheet(sheet: AssistantSheet) {
        val key = if (sheet.id.equals("manu", ignoreCase = true)) "manu" else "mina"
        val safeStyle = if (sheet.conversationStyle in MinaCatalog.conversationStyles) {
            sheet.conversationStyle
        } else if (key == "manu") "Provocante" else "Fofa"
        val safePreset = if (sheet.voicePreset in MinaCatalog.voicePresets) {
            sheet.voicePreset
        } else if (key == "manu") "Alegre & Atrevida" else "Jovem & Doce"
        val cleanSheet = sheet.copy(
            id = key,
            name = sheet.name.trim().take(28).ifBlank { if (key == "manu") "Manu" else "Mina" },
            roleTitle = sheet.roleTitle.trim().take(60),
            age = sheet.age.trim().take(20).ifBlank { "22 anos" },
            appearance = sheet.appearance.trim().take(500),
            personalitySummary = sheet.personalitySummary.trim().take(500),
            speechStyle = sheet.speechStyle.trim().take(400),
            specialties = sheet.specialties.trim().take(400),
            customNotes = sheet.customNotes.trim().take(600),
            affection = sheet.affection.coerceIn(0, 100),
            playfulness = sheet.playfulness.coerceIn(0, 100),
            shyness = sheet.shyness.coerceIn(0, 100),
            initiative = sheet.initiative.coerceIn(0, 100),
            conversationStyle = safeStyle,
            voicePitch = sheet.voicePitch.coerceIn(MinaSpeechEngine.MIN_PITCH, MinaSpeechEngine.MAX_PITCH),
            voiceSpeed = sheet.voiceSpeed.coerceIn(MinaSpeechEngine.MIN_SPEED, MinaSpeechEngine.MAX_SPEED),
            voicePreset = safePreset,
            voiceName = sheet.voiceName.trim().take(120)
        )
        updateSnapshot { snap ->
            val currentSheets = normalizedSheets(snap.assistantSheets, snap.profile).toMutableMap()
            currentSheets[key] = cleanSheet
            val updatedProfile = if (key == "mina") {
                snap.profile.copy(
                    affection = cleanSheet.affection,
                    playfulness = cleanSheet.playfulness,
                    shyness = cleanSheet.shyness,
                    initiative = cleanSheet.initiative,
                    conversationStyle = cleanSheet.conversationStyle,
                    moreAffectionate = cleanSheet.moreAffectionate,
                    tellJokes = cleanSheet.tellJokes,
                    voicePitch = cleanSheet.voicePitch,
                    voiceSpeed = cleanSheet.voiceSpeed,
                    voicePreset = cleanSheet.voicePreset,
                    voiceName = cleanSheet.voiceName
                )
            } else {
                snap.profile
            }
            snap.copy(
                profile = updatedProfile,
                assistantSheets = currentSheets
            )
        }
    }

    fun resetAssistantSheet(assistantId: String): AssistantSheet {
        val key = if (assistantId.equals("manu", ignoreCase = true)) "manu" else "mina"
        val defaultSheet = if (key == "manu") {
            AssistantDefaults.defaultManuSheet()
        } else {
            AssistantDefaults.defaultMinaSheet()
        }
        saveAssistantSheet(defaultSheet)
        return defaultSheet
    }

    fun upsertDevProject(project: DevProjectRecord) {
        updateSnapshot { snap ->
            val deduped = snap.devProjects.filterNot { it.id == project.id }
            snap.copy(devProjects = (listOf(project) + deduped).take(25))
        }
    }

    fun deleteDevProject(projectId: String) {
        updateSnapshot { snap ->
            snap.copy(devProjects = snap.devProjects.filterNot { it.id == projectId })
        }
    }

    fun addCustomOutfitRecord(record: CustomOutfitRecord) {
        updateSnapshot { snap ->
            val deduped = snap.customOutfits.filterNot { it.id == record.id }
            snap.copy(
                customOutfits = (listOf(record) + deduped).take(40),
                uploadedImages = (listOf(record.imagePath) + snap.uploadedImages).distinct(),
                customOutfitPath = if (!record.isScenario) record.imagePath else snap.customOutfitPath,
                selectedScenarioId = if (record.isScenario) record.id else snap.selectedScenarioId,
                profile = if (!record.isScenario) {
                    snap.profile.copy(selectedOutfitId = record.id)
                } else {
                    snap.profile
                }
            )
        }
    }

    fun deleteCustomOutfitRecord(recordId: String) {
        updateSnapshot { snap ->
            val removed = snap.customOutfits.firstOrNull { it.id == recordId }
            val remaining = snap.customOutfits.filterNot { it.id == recordId }
            val wasSelectedOutfit = snap.profile.selectedOutfitId == recordId
            val wasSelectedScenario = snap.selectedScenarioId == recordId
            val nextOutfitId = if (wasSelectedOutfit) "loungewear_sakura" else snap.profile.selectedOutfitId
            val nextCustomPath = when {
                removed != null && snap.customOutfitPath == removed.imagePath ->
                    remaining.firstOrNull { !it.isScenario }?.imagePath
                else -> snap.customOutfitPath
            }
            snap.copy(
                customOutfits = remaining,
                customOutfitPath = nextCustomPath,
                selectedScenarioId = if (wasSelectedScenario) null else snap.selectedScenarioId,
                profile = snap.profile.copy(selectedOutfitId = nextOutfitId)
            )
        }
    }

    fun updateCustomOutfitRecord(updated: CustomOutfitRecord) {
        updateSnapshot { snap ->
            val old = snap.customOutfits.firstOrNull { it.id == updated.id } ?: return@updateSnapshot snap
            val newList = snap.customOutfits.map { if (it.id == updated.id) updated else it }
            val wasActiveOutfit = snap.profile.selectedOutfitId == updated.id
            val wasActiveScenario = snap.selectedScenarioId == updated.id

            val nextOutfitId = when {
                wasActiveOutfit && updated.isScenario -> "loungewear_sakura"
                else -> snap.profile.selectedOutfitId
            }
            val nextScenarioId = when {
                wasActiveScenario && !updated.isScenario -> null
                old.isScenario != updated.isScenario && updated.isScenario && wasActiveOutfit -> updated.id
                else -> snap.selectedScenarioId
            }
            val nextCustomPath = when {
                wasActiveOutfit && !updated.isScenario -> updated.imagePath
                wasActiveOutfit && updated.isScenario -> newList.firstOrNull { !it.isScenario }?.imagePath
                else -> snap.customOutfitPath
            }

            snap.copy(
                customOutfits = newList,
                customOutfitPath = nextCustomPath,
                selectedScenarioId = nextScenarioId,
                profile = snap.profile.copy(selectedOutfitId = nextOutfitId)
            )
        }
    }

    fun setSelectedScenarioId(scenarioId: String?) {
        updateSnapshot { snap -> snap.copy(selectedScenarioId = scenarioId) }
    }

    fun setWakeWordEnabled(enabled: Boolean) {
        updateSnapshot { it.copy(wakeWordEnabled = enabled) }
    }

    fun setHandsFreeEnabled(enabled: Boolean) {
        updateSnapshot { it.copy(handsFreeEnabled = enabled) }
    }

    fun setLocationSharingEnabled(enabled: Boolean) {
        updateSnapshot { it.copy(locationSharingEnabled = enabled) }
    }

    fun setLastLocationSummary(summary: String) {
        updateSnapshot { it.copy(lastLocationSummary = summary.trim().take(180)) }
    }

    fun saveDocumentRecord(record: SavedDocumentRecord) {
        updateSnapshot { snap ->
            val deduped = snap.savedDocuments.filterNot {
                it.displayName.equals(record.displayName, ignoreCase = true) && it.kindName == record.kindName
            }
            snap.copy(savedDocuments = (listOf(record) + deduped).take(30))
        }
    }

    fun deleteSavedDocument(docId: String) {
        updateSnapshot { snap ->
            snap.copy(savedDocuments = snap.savedDocuments.filterNot { it.id == docId })
        }
    }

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
            val currentSheets = normalizedSheets(snap.assistantSheets, snap.profile).toMutableMap()
            val minaSheet = currentSheets.getValue("mina").copy(
                affection = affection.coerceIn(0, 100),
                playfulness = playfulness.coerceIn(0, 100),
                shyness = shyness.coerceIn(0, 100),
                initiative = initiative.coerceIn(0, 100),
                conversationStyle = safeStyle,
                moreAffectionate = moreAffectionate,
                tellJokes = tellJokes
            )
            currentSheets["mina"] = minaSheet
            snap.copy(
                assistantSheets = currentSheets,
                profile = snap.profile.copy(
                    affection = minaSheet.affection,
                    playfulness = minaSheet.playfulness,
                    shyness = minaSheet.shyness,
                    initiative = minaSheet.initiative,
                    conversationStyle = minaSheet.conversationStyle,
                    moreAffectionate = minaSheet.moreAffectionate,
                    tellJokes = minaSheet.tellJokes
                )
            )
        }
    }

    fun updateAppearance(outfitId: String, occasion: String, expression: String) {
        val safeOccasion = if (occasion in MinaCatalog.occasions) occasion else "Noite"
        val safeExpression = if (expression in MinaCatalog.expressions) expression else "Sorriso"
        updateSnapshot { snap ->
            val matchedCustom = snap.customOutfits.firstOrNull { it.id == outfitId && !it.isScenario }
            snap.copy(
                customOutfitPath = matchedCustom?.imagePath ?: snap.customOutfitPath,
                profile = snap.profile.copy(
                    selectedOutfitId = outfitId.take(40).ifBlank { "loungewear_sakura" },
                    selectedOccasion = safeOccasion,
                    selectedExpression = safeExpression
                )
            )
        }
    }

    fun updateAiModel(modelId: String, economicMode: Boolean, thinkingMode: String = "Rápido") {
        val validModel = if (modelId in MinaCatalog.aiModels.map { it.id }) modelId else "gemini-4-hydrogen"
        val safeMode = if (thinkingMode in MinaCatalog.thinkingModes) thinkingMode else "Rápido"
        updateSnapshot { snap ->
            snap.copy(
                profile = snap.profile.copy(
                    selectedModel = validModel,
                    economicMode = economicMode,
                    thinkingMode = safeMode
                )
            )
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

    fun updateAssistantSettings(activeAssistant: String, dualModeEnabled: Boolean) {
        updateSnapshot { snap ->
            snap.copy(
                profile = snap.profile.copy(
                    activeAssistant = activeAssistant,
                    dualModeEnabled = dualModeEnabled
                )
            )
        }
    }

    fun updateVoiceSettings(
        voiceEnabled: Boolean,
        pitch: Float,
        speed: Float,
        preset: String,
        voiceName: String = currentSnapshot.profile.voiceName
    ) {
        val safePitch = pitch.coerceIn(MinaSpeechEngine.MIN_PITCH, MinaSpeechEngine.MAX_PITCH)
        val safeSpeed = speed.coerceIn(MinaSpeechEngine.MIN_SPEED, MinaSpeechEngine.MAX_SPEED)
        val safePreset = if (preset in MinaCatalog.voicePresets) preset else "Jovem & Doce"
        updateSnapshot { snap ->
            val currentSheets = normalizedSheets(snap.assistantSheets, snap.profile).toMutableMap()
            currentSheets["mina"] = currentSheets.getValue("mina").copy(
                voicePitch = safePitch,
                voiceSpeed = safeSpeed,
                voicePreset = safePreset,
                voiceName = voiceName.trim().take(120)
            )
            snap.copy(
                assistantSheets = currentSheets,
                profile = snap.profile.copy(
                    voiceEnabled = voiceEnabled,
                    voicePitch = safePitch,
                    voiceSpeed = safeSpeed,
                    voicePreset = safePreset,
                    voiceName = voiceName.trim().take(120)
                )
            )
        }
    }

    fun updateThinkingMode(thinkingMode: String) {
        val safeMode = if (thinkingMode in MinaCatalog.thinkingModes) thinkingMode else "Rápido"
        updateSnapshot { snap ->
            snap.copy(profile = snap.profile.copy(thinkingMode = safeMode))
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
