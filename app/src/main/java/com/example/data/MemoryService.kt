package com.example.data

import com.example.model.YesminActionSuggestion
import kotlinx.coroutines.flow.Flow

class MemoryService(private val dao: YesminDao) {

    val chatMessages: Flow<List<ChatMessageEntity>> = dao.observeChatMessages()
    val memories: Flow<List<MemoryFactEntity>> = dao.observeMemories()

    suspend fun saveMessage(
        role: String,
        content: String,
        action: YesminActionSuggestion? = null
    ): Long {
        return dao.insertMessage(
            ChatMessageEntity(
                role = role,
                content = content,
                actionType = action?.type?.name,
                actionLabel = action?.label,
                actionPayload = action?.payload
            )
        )
    }

    suspend fun getRecentConversation(limit: Int = 12): List<ChatMessageEntity> {
        return dao.getRecentChatMessages(limit).reversed()
    }

    suspend fun clearChatHistory() {
        dao.clearChatMessages()
    }

    suspend fun addMemory(fact: String, category: String = "User Preference") {
        val clean = fact.trim()
        if (clean.isNotEmpty()) {
            dao.insertMemory(MemoryFactEntity(fact = clean, category = category))
        }
    }

    suspend fun deleteMemory(id: Long) {
        dao.deleteMemoryById(id)
    }

    suspend fun clearAllMemories() {
        dao.clearMemories()
    }

    suspend fun buildMemorySummary(): String {
        val list = dao.getRecentMemories(15)
        if (list.isEmpty()) return ""
        return list.joinToString(separator = "\n") { "- [${it.category}] ${it.fact}" }
    }
}
