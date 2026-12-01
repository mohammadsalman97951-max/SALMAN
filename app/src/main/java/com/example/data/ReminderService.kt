package com.example.data

import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import android.provider.CalendarContract
import kotlinx.coroutines.flow.Flow

class ReminderService(private val dao: YesminDao) {

    val allItems: Flow<List<AssistantItemEntity>> = dao.observeAssistantItems()

    suspend fun addItem(
        category: AssistantItemCategory,
        title: String,
        details: String = "",
        dueText: String = "",
        amountText: String = ""
    ): Long {
        return dao.insertAssistantItem(
            AssistantItemEntity(
                category = category.name,
                title = title.trim(),
                details = details.trim(),
                dueText = dueText.trim(),
                amountText = amountText.trim()
            )
        )
    }

    suspend fun toggleDone(item: AssistantItemEntity) {
        dao.updateAssistantItem(item.copy(isDone = !item.isDone))
    }

    suspend fun deleteItem(id: Long) {
        dao.deleteAssistantItemById(id)
    }

    suspend fun clearAll() {
        dao.clearAssistantItems()
    }

    fun launchSetAlarmIntent(context: Context, hour: Int, minute: Int, message: String): Boolean {
        return try {
            val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                putExtra(AlarmClock.EXTRA_HOUR, hour.coerceIn(0, 23))
                putExtra(AlarmClock.EXTRA_MINUTES, minute.coerceIn(0, 59))
                putExtra(AlarmClock.EXTRA_MESSAGE, message)
                putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun launchAddCalendarEventIntent(context: Context, title: String, description: String): Boolean {
        return try {
            val intent = Intent(Intent.ACTION_INSERT).apply {
                data = CalendarContract.Events.CONTENT_URI
                putExtra(CalendarContract.Events.TITLE, title)
                putExtra(CalendarContract.Events.DESCRIPTION, description)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }
}
