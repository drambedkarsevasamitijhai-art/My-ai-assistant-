package com.example.core.database

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: String,
    val role: String, // "user" | "assistant" | "system"
    val content: String,
    val attachmentName: String? = null,
    val attachmentType: String? = null, // "image" | "document"
    val providerLabel: String = "Local Engine",
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "vault_items")
data class VaultItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val kind: String, // "NOTE" | "TASK" | "PROJECT" | "SAVED_AI" | "REMINDER"
    val title: String,
    val content: String,
    val category: String = "General",
    val tagsCsv: String = "",
    val isCompleted: Boolean = false,
    val priority: String = "Normal", // "Low" | "Normal" | "High" | "Critical"
    val dueDateLabel: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "activity_logs")
data class ActivityLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val studio: String,
    val title: String,
    val detail: String,
    val status: String, // "Success" | "Offline" | "Error" | "Saved"
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "study_cards")
data class StudyCardEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val deckName: String,
    val question: String,
    val answer: String,
    val masteryCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "agent_tasks")
data class AgentTaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val roleName: String,
    val title: String,
    val mode: String, // "Manual" | "Co-Dev" | "Autonomous"
    val status: String, // "Awaiting Approval" | "Completed" | "Rejected"
    val proposalSummary: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "local_models")
data class LocalModelEntity(
    @PrimaryKey val id: String,
    val name: String,
    val sizeLabel: String,
    val capability: String,
    val status: String, // "Installed" | "Not Installed"
    val storagePath: String = ""
)

@Dao
interface ChatMessageDao {
    @Query("SELECT * FROM chat_messages WHERE sessionId = :sessionId ORDER BY timestamp ASC")
    fun observeMessages(sessionId: String): Flow<List<ChatMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(message: ChatMessageEntity): Long

    @Query("DELETE FROM chat_messages WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM chat_messages WHERE sessionId = :sessionId")
    suspend fun clearSession(sessionId: String)
}

@Dao
interface VaultItemDao {
    @Query("SELECT * FROM vault_items ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<VaultItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: VaultItemEntity): Long

    @Update
    suspend fun update(item: VaultItemEntity)

    @Query("DELETE FROM vault_items WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT * FROM vault_items")
    suspend fun getAllSnapshot(): List<VaultItemEntity>
}

@Dao
interface ActivityLogDao {
    @Query("SELECT * FROM activity_logs ORDER BY timestamp DESC LIMIT 25")
    fun observeRecent(): Flow<List<ActivityLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: ActivityLogEntity)

    @Query("DELETE FROM activity_logs")
    suspend fun clearAll()
}

@Dao
interface StudyCardDao {
    @Query("SELECT * FROM study_cards ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<StudyCardEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(card: StudyCardEntity)

    @Update
    suspend fun update(card: StudyCardEntity)

    @Query("DELETE FROM study_cards WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface AgentTaskDao {
    @Query("SELECT * FROM agent_tasks ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<AgentTaskEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(task: AgentTaskEntity)

    @Update
    suspend fun update(task: AgentTaskEntity)

    @Query("DELETE FROM agent_tasks WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface LocalModelDao {
    @Query("SELECT * FROM local_models")
    fun observeAll(): Flow<List<LocalModelEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(models: List<LocalModelEntity>)

    @Update
    suspend fun update(model: LocalModelEntity)
}

@Database(
    entities = [
        ChatMessageEntity::class,
        VaultItemEntity::class,
        ActivityLogEntity::class,
        StudyCardEntity::class,
        AgentTaskEntity::class,
        LocalModelEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AiInfinityDatabase : RoomDatabase() {
    abstract fun chatMessageDao(): ChatMessageDao
    abstract fun vaultItemDao(): VaultItemDao
    abstract fun activityLogDao(): ActivityLogDao
    abstract fun studyCardDao(): StudyCardDao
    abstract fun agentTaskDao(): AgentTaskDao
    abstract fun localModelDao(): LocalModelDao

    companion object {
        @Volatile
        private var INSTANCE: AiInfinityDatabase? = null

        fun getInstance(context: Context): AiInfinityDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AiInfinityDatabase::class.java,
                    "ai_infinity_local_db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}

class AiInfinityRepository(private val db: AiInfinityDatabase) {
    fun observeChat(sessionId: String = "default") = db.chatMessageDao().observeMessages(sessionId)
    suspend fun addChatMessage(msg: ChatMessageEntity) = db.chatMessageDao().insert(msg)
    suspend fun deleteChatMessage(id: Long) = db.chatMessageDao().deleteById(id)
    suspend fun clearChat(sessionId: String = "default") = db.chatMessageDao().clearSession(sessionId)

    val vaultItems = db.vaultItemDao().observeAll()
    suspend fun upsertVaultItem(item: VaultItemEntity) = db.vaultItemDao().insert(item)
    suspend fun updateVaultItem(item: VaultItemEntity) = db.vaultItemDao().update(item)
    suspend fun deleteVaultItem(id: Long) = db.vaultItemDao().deleteById(id)
    suspend fun exportVaultSnapshot(): List<VaultItemEntity> = db.vaultItemDao().getAllSnapshot()

    val recentActivity = db.activityLogDao().observeRecent()
    suspend fun logActivity(studio: String, title: String, detail: String, status: String = "Success") {
        db.activityLogDao().insert(
            ActivityLogEntity(studio = studio, title = title, detail = detail, status = status)
        )
    }
    suspend fun clearActivity() = db.activityLogDao().clearAll()

    val studyCards = db.studyCardDao().observeAll()
    suspend fun addStudyCard(card: StudyCardEntity) = db.studyCardDao().insert(card)
    suspend fun updateStudyCard(card: StudyCardEntity) = db.studyCardDao().update(card)
    suspend fun deleteStudyCard(id: Long) = db.studyCardDao().deleteById(id)

    val agentTasks = db.agentTaskDao().observeAll()
    suspend fun addAgentTask(task: AgentTaskEntity) = db.agentTaskDao().insert(task)
    suspend fun updateAgentTask(task: AgentTaskEntity) = db.agentTaskDao().update(task)

    val localModels = db.localModelDao().observeAll()
    suspend fun seedInitialLocalModelsIfEmpty(current: List<LocalModelEntity>) {
        if (current.isEmpty()) {
            db.localModelDao().insertAll(
                listOf(
                    LocalModelEntity(
                        id = "local-heuristic-core",
                        name = "AI Infinity On-Device Core",
                        sizeLabel = "Built-in (0 MB)",
                        capability = "Offline Stats, Code Templates, Vault Search, CSV & Doc Parsing",
                        status = "Installed"
                    ),
                    LocalModelEntity(
                        id = "local-compact-nlp",
                        name = "Compact Quantized NLP Pack (GGUF Slot)",
                        sizeLabel = "User-Imported Local File",
                        capability = "Offline Summarization & Local Text Pipeline Slot",
                        status = "Not Installed"
                    )
                )
            )
        }
    }
    suspend fun updateLocalModel(model: LocalModelEntity) = db.localModelDao().update(model)
}
