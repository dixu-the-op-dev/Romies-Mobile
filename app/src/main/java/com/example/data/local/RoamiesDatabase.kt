package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
  entities = [
    MemoryEntity::class,
    ReminderEntity::class,
    SkillEntity::class,
    McpServerEntity::class,
    ChatMessageEntity::class,
  ],
  version = 3,
  exportSchema = false,
)
abstract class RoamiesDatabase : RoomDatabase() {
  abstract fun roamiesDao(): RoamiesDao

  companion object {
    @Volatile private var INSTANCE: RoamiesDatabase? = null

    fun getInstance(context: Context): RoamiesDatabase {
      return INSTANCE
        ?: synchronized(this) {
          INSTANCE
            ?: Room.databaseBuilder(
                context.applicationContext,
                RoamiesDatabase::class.java,
                "roamies_mobile.db",
              )
              .fallbackToDestructiveMigration(dropAllTables = true)
              .build()
              .also { INSTANCE = it }
        }
    }
  }
}
