package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CommandCenterDao {
    // Agents
    @Query("SELECT * FROM agent_profiles ORDER BY priorityOrder ASC, id ASC")
    fun observeAgents(): Flow<List<AgentProfileEntity>>

    @Query("SELECT * FROM agent_profiles ORDER BY priorityOrder ASC, id ASC")
    suspend fun getAgentsOnce(): List<AgentProfileEntity>

    @Query("SELECT * FROM agent_profiles WHERE linkedAccountProfileId = :profileId LIMIT 1")
    suspend fun getAgentByLinkedAccountId(profileId: Long): AgentProfileEntity?

    @Query("SELECT COUNT(*) FROM agent_profiles")
    suspend fun getAgentCount(): Int

    @Query("SELECT * FROM agent_profiles WHERE id = :id LIMIT 1")
    suspend fun getAgentById(id: Long): AgentProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAgent(agent: AgentProfileEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAgents(agents: List<AgentProfileEntity>)

    @Update
    suspend fun updateAgent(agent: AgentProfileEntity)

    @Query(
        """
        UPDATE agent_profiles
        SET lastLatencyMs = :latencyMs,
            localTokensUsed = localTokensUsed + :tokensDelta,
            weeklyPercent = :weeklyPercent,
            isConnected = :connected,
            lastSyncAt = :syncAt
        WHERE id = :id
        """
    )
    suspend fun recordAgentTelemetry(
        id: Long,
        latencyMs: Long,
        tokensDelta: Long,
        weeklyPercent: Int,
        connected: Boolean,
        syncAt: Long
    )

    @Query("UPDATE agent_profiles SET autoApprove = :autoApprove WHERE id = :id")
    suspend fun updateAgentAutoApprove(id: Long, autoApprove: Boolean)

    @Query("DELETE FROM agent_profiles WHERE id = :id")
    suspend fun deleteAgent(id: Long)

    @Query("DELETE FROM agent_profiles WHERE linkedAccountProfileId = 0 AND UPPER(name) IN ('SAKEN', 'SAKURA')")
    suspend fun deleteLegacyDefaultAgents()

    @Query("DELETE FROM group_messages WHERE UPPER(senderName) IN ('SAKEN', 'SAKURA') AND isUser = 0 AND (senderId = 'agent_1' OR content LIKE '%Grup Komando AI Muse siap%')")
    suspend fun deleteLegacyWelcomeMessages()

    // Group Chat Messages
    @Query("SELECT * FROM group_messages ORDER BY timestamp ASC, id ASC LIMIT 250")
    fun observeGroupMessages(): Flow<List<GroupMessageEntity>>

    @Query("SELECT * FROM group_messages ORDER BY timestamp DESC, id DESC LIMIT :limit")
    suspend fun getRecentMessagesOnce(limit: Int = 18): List<GroupMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(msg: GroupMessageEntity): Long

    @Query("DELETE FROM group_messages")
    suspend fun clearGroupMessages()

    // Tasks & Reports
    @Query("SELECT * FROM agent_tasks ORDER BY updatedAt DESC, id DESC")
    fun observeTasks(): Flow<List<AgentTaskEntity>>

    @Query("SELECT * FROM agent_tasks WHERE id = :id LIMIT 1")
    suspend fun getTaskById(id: Long): AgentTaskEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: AgentTaskEntity): Long

    @Update
    suspend fun updateTask(task: AgentTaskEntity)

    @Query("DELETE FROM agent_tasks")
    suspend fun clearTasks()

    // Activity History
    @Query("SELECT * FROM activity_logs ORDER BY timestamp DESC, id DESC LIMIT 120")
    fun observeActivityLogs(): Flow<List<ActivityLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertActivityLog(log: ActivityLogEntity): Long

    @Query("DELETE FROM activity_logs")
    suspend fun clearActivityLogs()
}
