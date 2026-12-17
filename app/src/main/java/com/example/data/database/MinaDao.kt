package com.example.data.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface MinaDao {
    @Query("SELECT * FROM chat_messages ORDER BY timestamp ASC")
    fun getAllMessages(): Flow<List<ChatMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: ChatMessageEntity): Long

    @Query("DELETE FROM chat_messages")
    suspend fun clearMessages()

    @Query("SELECT * FROM memories ORDER BY isPinned DESC, updatedAt DESC, timestamp DESC")
    fun getAllMemories(): Flow<List<MemoryEntity>>

    @Query("SELECT * FROM memories WHERE LOWER(memoryKey) = LOWER(:key) LIMIT 1")
    suspend fun findMemoryByKey(key: String): MemoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMemory(memory: MemoryEntity)

    @androidx.room.Update
    suspend fun updateMemory(memory: MemoryEntity)

    @Query("UPDATE memories SET isPinned = :pinned, updatedAt = :updatedAt WHERE id = :memoryId")
    suspend fun setMemoryPinned(memoryId: Long, pinned: Boolean, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM memories WHERE id = :memoryId")
    suspend fun deleteMemory(memoryId: Long)

    @Query("SELECT * FROM model_configs ORDER BY priority ASC")
    fun getAllModelConfigs(): Flow<List<ModelConfigEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertModelConfig(config: ModelConfigEntity)

    @Query("UPDATE model_configs SET isDefault = (providerId = :defaultProviderId)")
    suspend fun setDefaultProvider(defaultProviderId: String)

    @Query("SELECT * FROM tool_operations ORDER BY timestamp DESC")
    fun getAllToolOperations(): Flow<List<ToolOperationEntity>>

    @Query("SELECT * FROM tool_operations WHERE isUndone = 0 ORDER BY timestamp DESC LIMIT 1")
    suspend fun getLatestUndoableOperation(): ToolOperationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertToolOperation(operation: ToolOperationEntity): Long

    @Query("UPDATE tool_operations SET isUndone = :isUndone, status = CASE WHEN :isUndone THEN 'undone' ELSE status END WHERE id = :id")
    suspend fun updateToolOperationUndone(id: Long, isUndone: Boolean)
}
