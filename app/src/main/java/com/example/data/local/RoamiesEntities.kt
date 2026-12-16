package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "memories")
data class MemoryEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val content: String,
  val category: String = "fact", // fact, preference, commitment
  val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "reminders")
data class ReminderEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val title: String,
  val triggerAtMillis: Long,
  val isRoutine: Boolean = false,
  val routineLabel: String = "",
  val hourOfDay: Int = 9,
  val minuteOfDay: Int = 0,
  val isCompleted: Boolean = false,
  val isEnabled: Boolean = true,
  val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "skills")
data class SkillEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val name: String,
  val instruction: String,
  val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "mcp_servers")
data class McpServerEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val name: String,
  val url: String,
  val apiKey: String = "",
  val discoveredToolsJson: String = "[]",
  val isEnabled: Boolean = true,
  val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val role: String, // user, assistant
  val text: String,
  val hadScreenshot: Boolean = false,
  val responseMode: String = "chat",
  val createdAt: Long = System.currentTimeMillis(),
)
