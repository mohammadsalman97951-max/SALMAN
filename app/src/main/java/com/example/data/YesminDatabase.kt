package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ChatMessageEntity::class,
        MemoryFactEntity::class,
        AssistantItemEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class YesminDatabase : RoomDatabase() {
    abstract fun yesminDao(): YesminDao

    companion object {
        @Volatile
        private var INSTANCE: YesminDatabase? = null

        fun getInstance(context: Context): YesminDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    YesminDatabase::class.java,
                    "yesmin_ai_local.db"
                )
                    .fallbackToDestructiveMigration(true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
