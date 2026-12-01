package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val role: String, // "user" or "model"
    val content: String,
    val timestamp: Long = System.currentTimeMillis(),
    val actionType: String? = null,
    val actionLabel: String? = null,
    val actionPayload: String? = null
)

@Entity(tableName = "memory_facts")
data class MemoryFactEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fact: String,
    val category: String = "Preference",
    val timestamp: Long = System.currentTimeMillis()
)

enum class AssistantItemCategory(val title: String, val hindiTitle: String) {
    REMINDER("Reminder", "रिमाइंडर"),
    NOTE("Note", "नोट"),
    TODO("To-Do", "काम की लिस्ट"),
    EXPENSE("Expense", "खर्च नोट"),
    SHOPPING("Shopping", "खरीदारी"),
    BIRTHDAY("Birthday / Date", "जन्मदिन / खास दिन")
}

@Entity(tableName = "assistant_items")
data class AssistantItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val category: String,
    val title: String,
    val details: String = "",
    val dueText: String = "",
    val amountText: String = "",
    val isDone: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)
