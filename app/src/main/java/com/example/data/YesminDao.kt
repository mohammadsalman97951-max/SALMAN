package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface YesminDao {
    // Chat messages
    @Query("SELECT * FROM chat_messages ORDER BY timestamp ASC, id ASC")
    fun observeChatMessages(): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_messages ORDER BY timestamp DESC, id DESC LIMIT :limit")
    suspend fun getRecentChatMessages(limit: Int = 16): List<ChatMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: ChatMessageEntity): Long

    @Query("DELETE FROM chat_messages")
    suspend fun clearChatMessages()

    // Memory facts
    @Query("SELECT * FROM memory_facts ORDER BY timestamp DESC")
    fun observeMemories(): Flow<List<MemoryFactEntity>>

    @Query("SELECT * FROM memory_facts ORDER BY timestamp DESC LIMIT :limit")
    suspend fun getRecentMemories(limit: Int = 20): List<MemoryFactEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMemory(memory: MemoryFactEntity): Long

    @Query("DELETE FROM memory_facts WHERE id = :id")
    suspend fun deleteMemoryById(id: Long)

    @Query("DELETE FROM memory_facts")
    suspend fun clearMemories()

    // Assistant items (Reminders, Notes, To-Dos, Expenses, Shopping, Birthdays)
    @Query("SELECT * FROM assistant_items ORDER BY isDone ASC, timestamp DESC")
    fun observeAssistantItems(): Flow<List<AssistantItemEntity>>

    @Query("SELECT * FROM assistant_items WHERE category = :category ORDER BY isDone ASC, timestamp DESC")
    suspend fun getItemsByCategory(category: String): List<AssistantItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAssistantItem(item: AssistantItemEntity): Long

    @Update
    suspend fun updateAssistantItem(item: AssistantItemEntity)

    @Query("DELETE FROM assistant_items WHERE id = :id")
    suspend fun deleteAssistantItemById(id: Long)

    @Query("DELETE FROM assistant_items")
    suspend fun clearAssistantItems()
}
