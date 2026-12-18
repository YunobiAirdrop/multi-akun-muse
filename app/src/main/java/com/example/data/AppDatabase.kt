package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        AccountProfileEntity::class,
        VpnProfileEntity::class,
        AgentProfileEntity::class,
        GroupMessageEntity::class,
        AgentTaskEntity::class,
        ActivityLogEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun accountProfileDao(): AccountProfileDao
    abstract fun vpnProfileDao(): VpnProfileDao
    abstract fun commandCenterDao(): CommandCenterDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `vpn_profiles` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `usHubId` TEXT NOT NULL,
                        `endpointHost` TEXT NOT NULL,
                        `wireGuardConfig` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `lastConnectedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `account_profiles` ADD COLUMN `vmId` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `account_profiles` ADD COLUMN `weeklyUsagePercent` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `account_profiles` ADD COLUMN `extraTokensLabel` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `account_profiles` ADD COLUMN `autoApprove` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `account_profiles` ADD COLUMN `lastQuotaCheckedAt` INTEGER NOT NULL DEFAULT 0")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `agent_profiles` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `roleBadge` TEXT NOT NULL,
                        `providerType` TEXT NOT NULL,
                        `modelId` TEXT NOT NULL,
                        `endpointUrl` TEXT NOT NULL,
                        `apiKey` TEXT NOT NULL,
                        `systemPersona` TEXT NOT NULL,
                        `isConnected` INTEGER NOT NULL,
                        `lastLatencyMs` INTEGER NOT NULL,
                        `localTokensUsed` INTEGER NOT NULL,
                        `weeklyPercent` INTEGER NOT NULL,
                        `autoApprove` INTEGER NOT NULL,
                        `avatarColorHex` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `lastSyncAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `group_messages` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `senderId` TEXT NOT NULL,
                        `senderName` TEXT NOT NULL,
                        `senderRole` TEXT NOT NULL,
                        `isUser` INTEGER NOT NULL,
                        `isSystem` INTEGER NOT NULL,
                        `content` TEXT NOT NULL,
                        `chainTaskId` INTEGER NOT NULL,
                        `latencyMs` INTEGER NOT NULL,
                        `timestamp` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `agent_tasks` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `chainSummary` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `currentStep` INTEGER NOT NULL,
                        `totalSteps` INTEGER NOT NULL,
                        `pendingPromptForNextStep` TEXT NOT NULL,
                        `pendingAgentId` INTEGER NOT NULL,
                        `remainingChainIdsCsv` TEXT NOT NULL,
                        `remainingInstructionsJson` TEXT NOT NULL,
                        `resultSummary` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `activity_logs` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `category` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `detail` TEXT NOT NULL,
                        `latencyMs` INTEGER NOT NULL,
                        `timestamp` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `agent_profiles` ADD COLUMN `linkedAccountProfileId` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `agent_profiles` ADD COLUMN `customTaskInstruction` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `agent_profiles` ADD COLUMN `priorityOrder` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `agent_profiles` ADD COLUMN `groupParticipationEnabled` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `agent_profiles` ADD COLUMN `strictMentionOnly` INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "usvault_accounts.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .fallbackToDestructiveMigration(false)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
