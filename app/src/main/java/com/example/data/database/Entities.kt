package com.example.data.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val role: String, // "user", "mina", "system"
    val content: String,
    val timestamp: Long = System.currentTimeMillis(),
    val modelUsed: String = "Gemini 4 Hydrogen",
    val toolCallInfo: String? = null,
    val hasImageAttachment: Boolean = false
)

@Entity(tableName = "memories")
data class MemoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val category: String, // "Fato", "Preferência", "Relacionamento", "Identidade", "Personalidade", "Projeto", "Experiência"
    val memoryKey: String,
    val content: String,
    val isLongTerm: Boolean = true,
    val isPinned: Boolean = false,
    val source: String = "manual", // "conversa", "manual", "sistema"
    val timestamp: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "model_configs")
data class ModelConfigEntity(
    @PrimaryKey val providerId: String, // "gemini", "openrouter", "nvidia", "custom"
    val providerName: String,
    val modelName: String,
    val apiKey: String,
    val baseUrl: String = "",
    val temperature: Float = 0.7f,
    val priority: Int = 0,
    val isEnabled: Boolean,
    val isDefault: Boolean
)

@Entity(tableName = "tool_operations")
data class ToolOperationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val toolName: String,
    val argumentsJson: String,
    val resultJson: String,
    val beforeSnapshotJson: String = "",
    val status: String, // "success", "failed", "pending_approval", "undone"
    val timestamp: Long = System.currentTimeMillis(),
    val isUndone: Boolean = false
)
