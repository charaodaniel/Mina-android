package com.example.mina.data

import android.content.Context
import com.example.mina.R
import com.example.mina.firebase.OperationType
import com.example.mina.firebase.handleFirestoreError
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MinaRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUserId: String): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("Usuário precisa entrar com Google primeiro.")
        check(uid == expectedUserId) { "Usuário autenticado mudou; operação cancelada." }
        return uid
    }

    private fun todayDateLabel(): String =
        SimpleDateFormat("dd/MM/yyyy", Locale("pt", "BR")).format(Date())

    private fun nowTimeLabel(): String =
        SimpleDateFormat("HH:mm", Locale("pt", "BR")).format(Date())

    fun observeUserProfile(userId: String): Flow<UserProfile?> =
        db.collection("users").document(userId)
            .snapshots()
            .map { snapshot ->
                if (!snapshot.exists()) null
                else snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }

    fun observeMessages(userId: String): Flow<List<ChatMessage>> =
        db.collection("users").document(userId)
            .collection("messages")
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }

    fun observeMemories(userId: String): Flow<List<MemoryMoment>> =
        db.collection("users").document(userId)
            .collection("memories")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(MemoryMoment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }

    suspend fun ensureInitialUserData(
        userId: String,
        seedProfile: UserProfile? = null,
        seedMessages: List<ChatMessage> = emptyList(),
        seedMemories: List<MemoryMoment> = emptyList()
    ): Result<Unit> {
        val userDocPath = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val userRef = db.collection("users").document(uid)
            val snapshot = userRef.get().await()
            if (!snapshot.exists()) {
                val today = todayDateLabel()
                val base = seedProfile ?: UserProfile(userId = uid, partnerSince = today)
                val safeStyle = if (base.conversationStyle in MinaCatalog.conversationStyles) base.conversationStyle else "Fofa"
                val safeOccasion = if (base.selectedOccasion in MinaCatalog.occasions) base.selectedOccasion else "Noite"
                val safeExpression = if (base.selectedExpression in MinaCatalog.expressions) base.selectedExpression else "Sorriso"
                val safeModel = if (base.selectedModel in MinaCatalog.aiModels.map { it.id }) base.selectedModel else "gemini-4-hydrogen"
                val safeTheme = if (base.themeMode in MinaCatalog.themeModes) base.themeMode else "Escuro"
                val safePreset = if (base.voicePreset in MinaCatalog.voicePresets) base.voicePreset else "Jovem & Doce"
                val safeThinking = if (base.thinkingMode in MinaCatalog.thinkingModes) base.thinkingMode else "Rápido"
                val initialProfile = mapOf(
                    "userId" to uid,
                    "userNickname" to base.userNickname.trim().take(40).ifBlank { "Você é meu dono ♡" },
                    "partnerSince" to base.partnerSince.ifBlank { today },
                    "likes" to base.likes.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(20),
                    "affection" to base.affection.coerceIn(0, 100),
                    "playfulness" to base.playfulness.coerceIn(0, 100),
                    "shyness" to base.shyness.coerceIn(0, 100),
                    "initiative" to base.initiative.coerceIn(0, 100),
                    "conversationStyle" to safeStyle,
                    "moreAffectionate" to base.moreAffectionate,
                    "tellJokes" to base.tellJokes,
                    "selectedOutfitId" to base.selectedOutfitId.take(40).ifBlank { "loungewear_sakura" },
                    "selectedOccasion" to safeOccasion,
                    "selectedExpression" to safeExpression,
                    "selectedModel" to safeModel,
                    "economicMode" to base.economicMode,
                    "themeMode" to safeTheme,
                    "voiceEnabled" to base.voiceEnabled,
                    "voicePitch" to base.voicePitch.coerceIn(MinaSpeechEngine.MIN_PITCH, MinaSpeechEngine.MAX_PITCH),
                    "voiceSpeed" to base.voiceSpeed.coerceIn(MinaSpeechEngine.MIN_SPEED, MinaSpeechEngine.MAX_SPEED),
                    "voicePreset" to safePreset,
                    "thinkingMode" to safeThinking,
                    "language" to base.language.trim().take(30).ifBlank { "Português" },
                    "notificationsEnabled" to base.notificationsEnabled,
                    "animationsEnabled" to base.animationsEnabled,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                userRef.set(initialProfile).await()

                val messagesToSeed = seedMessages.takeLast(12).filter { it.text.isNotBlank() }
                if (messagesToSeed.isEmpty()) {
                    userRef.collection("messages").document().set(
                        mapOf(
                            "userId" to uid,
                            "sender" to "mina",
                            "text" to "Oi! Que bom que você voltou. ♡ Como foi o seu dia?",
                            "timeLabel" to nowTimeLabel(),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    messagesToSeed.forEach { msg ->
                        userRef.collection("messages").document().set(
                            mapOf(
                                "userId" to uid,
                                "sender" to if (msg.sender == "user") "user" else "mina",
                                "text" to msg.text.trim().take(4000),
                                "timeLabel" to msg.timeLabel.ifBlank { nowTimeLabel() },
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }

                val memoriesToSeed = seedMemories.take(15).filter { it.title.isNotBlank() }
                if (memoriesToSeed.isEmpty()) {
                    userRef.collection("memories").document().set(
                        mapOf(
                            "userId" to uid,
                            "title" to "Nossa primeira conversa",
                            "dateLabel" to today,
                            "iconType" to "heart",
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    userRef.collection("memories").document().set(
                        mapOf(
                            "userId" to uid,
                            "title" to MANU_MEMORY_TITLE,
                            "dateLabel" to today,
                            "iconType" to "sparkle",
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    memoriesToSeed.asReversed().forEach { mem ->
                        val safeIcon = if (mem.iconType in listOf("heart", "star", "sparkle")) mem.iconType else "heart"
                        userRef.collection("memories").document().set(
                            mapOf(
                                "userId" to uid,
                                "title" to mem.title.trim().take(120),
                                "dateLabel" to mem.dateLabel.ifBlank { today },
                                "iconType" to safeIcon,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, userDocPath)
            Result.failure(e)
        }
    }

    suspend fun updateProfileLikes(userId: String, nickname: String, likes: List<String>): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val safeNick = nickname.trim().take(40).ifBlank { "Meu querido ♡" }
            val safeLikes = likes.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(20)
            db.collection("users").document(uid).update(
                mapOf(
                    "userNickname" to safeNick,
                    "likes" to safeLikes,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePersonality(
        userId: String,
        affection: Int,
        playfulness: Int,
        shyness: Int,
        initiative: Int,
        conversationStyle: String,
        moreAffectionate: Boolean,
        tellJokes: Boolean
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val safeStyle = if (conversationStyle in MinaCatalog.conversationStyles) conversationStyle else "Fofa"
            db.collection("users").document(uid).update(
                mapOf(
                    "affection" to affection.coerceIn(0, 100),
                    "playfulness" to playfulness.coerceIn(0, 100),
                    "shyness" to shyness.coerceIn(0, 100),
                    "initiative" to initiative.coerceIn(0, 100),
                    "conversationStyle" to safeStyle,
                    "moreAffectionate" to moreAffectionate,
                    "tellJokes" to tellJokes,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateAppearance(
        userId: String,
        selectedOutfitId: String,
        selectedOccasion: String,
        selectedExpression: String
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val safeOccasion = if (selectedOccasion in MinaCatalog.occasions) selectedOccasion else "Noite"
            val safeExpression = if (selectedExpression in MinaCatalog.expressions) selectedExpression else "Sorriso"
            db.collection("users").document(uid).update(
                mapOf(
                    "selectedOutfitId" to selectedOutfitId.take(40).ifBlank { "loungewear_sakura" },
                    "selectedOccasion" to safeOccasion,
                    "selectedExpression" to safeExpression,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateAiModel(
        userId: String,
        selectedModel: String,
        economicMode: Boolean,
        thinkingMode: String = "Rápido"
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val validModel = if (selectedModel in MinaCatalog.aiModels.map { it.id }) selectedModel else "gemini-4-hydrogen"
            val safeThinking = if (thinkingMode in MinaCatalog.thinkingModes) thinkingMode else "Rápido"
            db.collection("users").document(uid).update(
                mapOf(
                    "selectedModel" to validModel,
                    "economicMode" to economicMode,
                    "thinkingMode" to safeThinking,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateSettings(
        userId: String,
        themeMode: String,
        voiceEnabled: Boolean,
        language: String,
        notificationsEnabled: Boolean,
        animationsEnabled: Boolean
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val validTheme = if (themeMode in MinaCatalog.themeModes) themeMode else "Escuro"
            db.collection("users").document(uid).update(
                mapOf(
                    "themeMode" to validTheme,
                    "voiceEnabled" to voiceEnabled,
                    "language" to language.trim().take(30).ifBlank { "Português" },
                    "notificationsEnabled" to notificationsEnabled,
                    "animationsEnabled" to animationsEnabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateVoiceSettings(
        userId: String,
        voiceEnabled: Boolean,
        pitch: Float,
        speed: Float,
        preset: String
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val safePitch = pitch.coerceIn(MinaSpeechEngine.MIN_PITCH, MinaSpeechEngine.MAX_PITCH)
            val safeSpeed = speed.coerceIn(MinaSpeechEngine.MIN_SPEED, MinaSpeechEngine.MAX_SPEED)
            val safePreset = if (preset in MinaCatalog.voicePresets) preset else "Jovem & Doce"
            db.collection("users").document(uid).update(
                mapOf(
                    "voiceEnabled" to voiceEnabled,
                    "voicePitch" to safePitch,
                    "voiceSpeed" to safeSpeed,
                    "voicePreset" to safePreset,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateThinkingMode(
        userId: String,
        thinkingMode: String
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val safeMode = if (thinkingMode in MinaCatalog.thinkingModes) thinkingMode else "Rápido"
            db.collection("users").document(uid).update(
                mapOf(
                    "thinkingMode" to safeMode,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addMessage(userId: String, sender: String, text: String): Result<Unit> {
        val path = "users/$userId/messages"
        return try {
            val uid = requireUserId(userId)
            val cleanText = text.trim().take(3990)
            require(cleanText.isNotEmpty()) { "Mensagem não pode ser vazia." }
            val isUser = sender == "user"
            val isManu = sender.equals("manu", ignoreCase = true)
            val safeSender = if (isUser) "user" else "mina"
            val storedText = when {
                isManu && !cleanText.startsWith("[Manu] ") -> "[Manu] $cleanText"
                else -> cleanText
            }.take(4000)
            val docRef = db.collection("users").document(uid).collection("messages").document()
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "sender" to safeSender,
                    "text" to storedText,
                    "timeLabel" to nowTimeLabel(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun clearMessages(userId: String): Result<Unit> {
        val path = "users/$userId/messages"
        return try {
            val uid = requireUserId(userId)
            val snapshot = db.collection("users").document(uid).collection("messages").get().await()
            val batch = db.batch()
            snapshot.documents.forEach { batch.delete(it.reference) }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun addMemory(userId: String, title: String, iconType: String = "heart"): Result<Unit> {
        val path = "users/$userId/memories"
        return try {
            val uid = requireUserId(userId)
            val cleanTitle = title.trim().take(120)
            require(cleanTitle.isNotEmpty()) { "Título da memória não pode ser vazio." }
            val safeIcon = if (iconType in listOf("heart", "star", "sparkle")) iconType else "heart"
            val docRef = db.collection("users").document(uid).collection("memories").document()
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "dateLabel" to todayDateLabel(),
                    "iconType" to safeIcon,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMemory(userId: String, memoryId: String): Result<Unit> {
        val path = "users/$userId/memories/$memoryId"
        return try {
            val uid = requireUserId(userId)
            require(memoryId.isNotBlank()) { "ID da memória inválido." }
            db.collection("users").document(uid)
                .collection("memories").document(memoryId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
