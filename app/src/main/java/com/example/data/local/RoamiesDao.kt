package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface RoamiesDao {
  // Memories
  @Query("SELECT * FROM memories ORDER BY createdAt DESC")
  fun observeMemories(): Flow<List<MemoryEntity>>

  @Query("SELECT * FROM memories ORDER BY createdAt DESC")
  suspend fun getAllMemoriesOnce(): List<MemoryEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertMemory(memory: MemoryEntity): Long

  @Update
  suspend fun updateMemory(memory: MemoryEntity)

  @Query("DELETE FROM memories WHERE id = :id")
  suspend fun deleteMemoryById(id: Long)

  @Query("DELETE FROM memories")
  suspend fun clearMemories()

  // Reminders & Routines
  @Query("SELECT * FROM reminders ORDER BY isCompleted ASC, triggerAtMillis ASC")
  fun observeReminders(): Flow<List<ReminderEntity>>

  @Query("SELECT * FROM reminders WHERE isEnabled = 1 AND isCompleted = 0")
  suspend fun getActiveRemindersOnce(): List<ReminderEntity>

  @Query("SELECT * FROM reminders ORDER BY createdAt DESC")
  suspend fun getAllRemindersOnce(): List<ReminderEntity>

  @Query("SELECT * FROM reminders WHERE id = :id LIMIT 1")
  suspend fun getReminderById(id: Long): ReminderEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertReminder(reminder: ReminderEntity): Long

  @Update
  suspend fun updateReminder(reminder: ReminderEntity)

  @Query("DELETE FROM reminders WHERE id = :id")
  suspend fun deleteReminderById(id: Long)

  @Query("DELETE FROM reminders")
  suspend fun clearReminders()

  // Skills
  @Query("SELECT * FROM skills ORDER BY createdAt DESC")
  fun observeSkills(): Flow<List<SkillEntity>>

  @Query("SELECT * FROM skills ORDER BY createdAt DESC")
  suspend fun getAllSkillsOnce(): List<SkillEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertSkill(skill: SkillEntity): Long

  @Query("DELETE FROM skills WHERE id = :id")
  suspend fun deleteSkillById(id: Long)

  @Query("DELETE FROM skills")
  suspend fun clearSkills()

  // MCP Servers
  @Query("SELECT * FROM mcp_servers ORDER BY createdAt DESC")
  fun observeMcpServers(): Flow<List<McpServerEntity>>

  @Query("SELECT * FROM mcp_servers WHERE isEnabled = 1 ORDER BY createdAt DESC")
  suspend fun getEnabledMcpServersOnce(): List<McpServerEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertMcpServer(server: McpServerEntity): Long

  @Update
  suspend fun updateMcpServer(server: McpServerEntity)

  @Query("DELETE FROM mcp_servers WHERE id = :id")
  suspend fun deleteMcpServerById(id: Long)

  @Query("DELETE FROM mcp_servers")
  suspend fun clearMcpServers()

  // Chat history
  @Query("SELECT * FROM chat_messages ORDER BY createdAt DESC LIMIT 30")
  fun observeRecentChatMessages(): Flow<List<ChatMessageEntity>>

  @Query("SELECT * FROM chat_messages ORDER BY createdAt ASC")
  suspend fun getAllChatMessagesOnce(): List<ChatMessageEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertChatMessage(message: ChatMessageEntity): Long

  @Query("DELETE FROM chat_messages")
  suspend fun clearChatHistory()
}
