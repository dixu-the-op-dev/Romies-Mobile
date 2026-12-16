package com.example.data.repository

import com.example.data.local.ChatMessageEntity
import com.example.data.local.McpServerEntity
import com.example.data.local.MemoryEntity
import com.example.data.local.PreferencesRepository
import com.example.data.local.ReminderEntity
import com.example.data.local.RoamiesDao
import com.example.data.local.RoamiesPreferences
import com.example.data.local.SecureKeyStore
import com.example.data.local.SkillEntity
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject

class RoamiesRepository(
  private val dao: RoamiesDao,
  val preferencesRepository: PreferencesRepository,
  val secureKeyStore: SecureKeyStore,
) {
  val memoriesFlow: Flow<List<MemoryEntity>> = dao.observeMemories()
  val remindersFlow: Flow<List<ReminderEntity>> = dao.observeReminders()
  val skillsFlow: Flow<List<SkillEntity>> = dao.observeSkills()
  val mcpServersFlow: Flow<List<McpServerEntity>> = dao.observeMcpServers()
  val recentChatFlow: Flow<List<ChatMessageEntity>> = dao.observeRecentChatMessages()
  val preferencesFlow: Flow<RoamiesPreferences> = preferencesRepository.preferencesFlow

  suspend fun getMemoriesSnapshot(): List<MemoryEntity> = dao.getAllMemoriesOnce()

  suspend fun getSkillsSnapshot(): List<SkillEntity> = dao.getAllSkillsOnce()

  suspend fun getEnabledMcpServersSnapshot(): List<McpServerEntity> =
    dao.getEnabledMcpServersOnce()

  suspend fun getActiveRemindersSnapshot(): List<ReminderEntity> = dao.getActiveRemindersOnce()

  suspend fun getReminderById(id: Long): ReminderEntity? = dao.getReminderById(id)

  suspend fun addMemory(content: String, category: String = "fact"): Long {
    return dao.insertMemory(MemoryEntity(content = content.trim(), category = category))
  }

  suspend fun updateMemory(memory: MemoryEntity) = dao.updateMemory(memory)

  suspend fun deleteMemory(id: Long) = dao.deleteMemoryById(id)

  suspend fun addSkill(name: String, instruction: String): Long {
    return dao.insertSkill(SkillEntity(name = name.trim(), instruction = instruction.trim()))
  }

  suspend fun deleteSkill(id: Long) = dao.deleteSkillById(id)

  suspend fun addMcpServer(
    name: String,
    url: String,
    apiKey: String = "",
    discoveredToolsJson: String = "[]",
  ): Long {
    return dao.insertMcpServer(
      McpServerEntity(
        name = name.trim(),
        url = url.trim(),
        apiKey = apiKey.trim(),
        discoveredToolsJson = discoveredToolsJson,
      )
    )
  }

  suspend fun updateMcpServer(server: McpServerEntity) = dao.updateMcpServer(server)

  suspend fun deleteMcpServer(id: Long) = dao.deleteMcpServerById(id)

  suspend fun addReminder(reminder: ReminderEntity): Long = dao.insertReminder(reminder)

  suspend fun updateReminder(reminder: ReminderEntity) = dao.updateReminder(reminder)

  suspend fun deleteReminder(id: Long) = dao.deleteReminderById(id)

  suspend fun addChatMessage(
    role: String,
    text: String,
    hadScreenshot: Boolean = false,
    responseMode: String = "chat",
  ): Long {
    return dao.insertChatMessage(
      ChatMessageEntity(
        role = role,
        text = text,
        hadScreenshot = hadScreenshot,
        responseMode = responseMode,
      )
    )
  }

  suspend fun exportMemoryBackupJson(): String {
    val memories = dao.getAllMemoriesOnce()
    val reminders = dao.getAllRemindersOnce()
    val skills = dao.getAllSkillsOnce()
    val mcpServers = dao.getEnabledMcpServersOnce()
    val messages = dao.getAllChatMessagesOnce()

    val root = JSONObject()
    root.put("version", 3)
    root.put("exportedAt", System.currentTimeMillis())

    val memArray = JSONArray()
    memories.forEach { m ->
      memArray.put(
        JSONObject().apply {
          put("content", m.content)
          put("category", m.category)
          put("createdAt", m.createdAt)
        }
      )
    }
    root.put("memories", memArray)

    val skillArray = JSONArray()
    skills.forEach { s ->
      skillArray.put(
        JSONObject().apply {
          put("name", s.name)
          put("instruction", s.instruction)
          put("createdAt", s.createdAt)
        }
      )
    }
    root.put("skills", skillArray)

    val mcpArray = JSONArray()
    mcpServers.forEach { srv ->
      mcpArray.put(
        JSONObject().apply {
          put("name", srv.name)
          put("url", srv.url)
          put("isEnabled", srv.isEnabled)
        }
      )
    }
    root.put("mcpServers", mcpArray)

    val remArray = JSONArray()
    reminders.forEach { r ->
      remArray.put(
        JSONObject().apply {
          put("title", r.title)
          put("triggerAtMillis", r.triggerAtMillis)
          put("isRoutine", r.isRoutine)
          put("routineLabel", r.routineLabel)
          put("hourOfDay", r.hourOfDay)
          put("minuteOfDay", r.minuteOfDay)
          put("isCompleted", r.isCompleted)
          put("isEnabled", r.isEnabled)
          put("createdAt", r.createdAt)
        }
      )
    }
    root.put("reminders", remArray)

    val chatArray = JSONArray()
    messages.forEach { c ->
      chatArray.put(
        JSONObject().apply {
          put("role", c.role)
          put("text", c.text)
          put("hadScreenshot", c.hadScreenshot)
          put("responseMode", c.responseMode)
          put("createdAt", c.createdAt)
        }
      )
    }
    root.put("chatHistory", chatArray)

    return root.toString(2)
  }

  suspend fun clearAllMemoryAndHistory() {
    dao.clearMemories()
    dao.clearReminders()
    dao.clearSkills()
    dao.clearMcpServers()
    dao.clearChatHistory()
  }
}
