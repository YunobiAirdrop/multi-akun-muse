package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

object AgentProviderType {
    const val GEMINI_BUILTIN = "GEMINI_BUILTIN"
    const val OPENAI_COMPATIBLE = "OPENAI_COMPATIBLE"
}

object AgentTaskStatus {
    const val PENDING = "PENDING"
    const val RUNNING = "RUNNING"
    const val AWAITING_APPROVAL = "AWAITING_APPROVAL"
    const val COMPLETED = "COMPLETED"
    const val FAILED = "FAILED"
}

@Entity(tableName = "agent_profiles")
data class AgentProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val roleBadge: String = "agent",
    val providerType: String = AgentProviderType.GEMINI_BUILTIN,
    val modelId: String = "gemini-4-hydrogen",
    val endpointUrl: String = "",
    // Stored strictly locally in Room; never uploaded to shared Firestore collections.
    val apiKey: String = "",
    val systemPersona: String = "",
    val linkedAccountProfileId: Long = 0L,
    val customTaskInstruction: String = "",
    val priorityOrder: Int = 1,
    val groupParticipationEnabled: Boolean = true,
    val strictMentionOnly: Boolean = false,
    val isConnected: Boolean = true,
    val lastLatencyMs: Long = 0L,
    val localTokensUsed: Long = 0L,
    val weeklyPercent: Int = 0,
    val autoApprove: Boolean = true,
    val avatarColorHex: Long = 0xFF3B82F6,
    val createdAt: Long = System.currentTimeMillis(),
    val lastSyncAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "group_messages")
data class GroupMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val senderId: String,
    val senderName: String,
    val senderRole: String,
    val isUser: Boolean = false,
    val isSystem: Boolean = false,
    val content: String,
    val chainTaskId: Long = 0L,
    val latencyMs: Long = 0L,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "agent_tasks")
data class AgentTaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val chainSummary: String,
    val status: String = AgentTaskStatus.PENDING,
    val currentStep: Int = 1,
    val totalSteps: Int = 1,
    val pendingPromptForNextStep: String = "",
    val pendingAgentId: Long = 0L,
    val remainingChainIdsCsv: String = "",
    val remainingInstructionsJson: String = "",
    val resultSummary: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "activity_logs")
data class ActivityLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val category: String,
    val title: String,
    val detail: String,
    val latencyMs: Long = 0L,
    val timestamp: Long = System.currentTimeMillis()
)
