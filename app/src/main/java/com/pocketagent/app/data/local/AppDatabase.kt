package com.pocketagent.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ApiProfileEntity::class,
        AgentRoleEntity::class,
        ConversationEntity::class,
        MessageEntity::class,
        NoteEntity::class,
        LedgerEntryEntity::class,
        CustomToolEntity::class,
        McpServerEntity::class,
        UsageRecordEntity::class,
        QuotaSettingEntity::class,
        McpOAuthTokenEntity::class,
        TripPlanEntity::class,
        TripStopEntity::class,
        CustomModuleEntity::class,
        CustomModuleRecordEntity::class,
        ReminderEntity::class,
        AppShortcutEntity::class,
        MiniAppEntity::class,
        MiniAppStateEntity::class,
        MiniAppKvEntity::class,
        GoalEntity::class,
        GoalTaskEntity::class
    ],
    version = 21,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun apiProfileDao(): ApiProfileDao
    abstract fun agentRoleDao(): AgentRoleDao
    abstract fun conversationDao(): ConversationDao
    abstract fun messageDao(): MessageDao
    abstract fun noteDao(): NoteDao
    abstract fun ledgerDao(): LedgerDao
    abstract fun customToolDao(): CustomToolDao
    abstract fun mcpServerDao(): McpServerDao
    abstract fun usageDao(): UsageDao
    abstract fun quotaDao(): QuotaDao
    abstract fun mcpTokenDao(): McpTokenDao
    abstract fun tripPlanDao(): TripPlanDao
    abstract fun customModuleDao(): CustomModuleDao
    abstract fun reminderDao(): ReminderDao
    abstract fun appShortcutDao(): AppShortcutDao
    abstract fun miniAppDao(): MiniAppDao
    abstract fun goalDao(): GoalDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `ledger_entries` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `amount` REAL NOT NULL,
                        `type` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `note` TEXT NOT NULL,
                        `occurredAt` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `custom_tools` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `parametersJson` TEXT NOT NULL,
                        `httpMethod` TEXT NOT NULL,
                        `urlTemplate` TEXT NOT NULL,
                        `headersJson` TEXT NOT NULL,
                        `bodyTemplate` TEXT NOT NULL,
                        `enabled` INTEGER NOT NULL,
                        `resultMode` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `messages` ADD COLUMN `cardJson` TEXT")
                db.execSQL("ALTER TABLE `conversations` ADD COLUMN `enableCustomTools` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `agent_roles` ADD COLUMN `enableCustomTools` INTEGER NOT NULL DEFAULT 1")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `mcp_servers` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `endpoint` TEXT NOT NULL,
                        `headersJson` TEXT NOT NULL,
                        `transport` TEXT NOT NULL,
                        `enabled` INTEGER NOT NULL,
                        `catalogId` TEXT,
                        `note` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("ALTER TABLE `conversations` ADD COLUMN `enableMcpTools` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `agent_roles` ADD COLUMN `enableMcpTools` INTEGER NOT NULL DEFAULT 1")
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `usage_records` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `profileId` INTEGER NOT NULL,
                        `providerName` TEXT NOT NULL,
                        `modelName` TEXT NOT NULL,
                        `promptTokens` INTEGER NOT NULL,
                        `completionTokens` INTEGER NOT NULL,
                        `totalTokens` INTEGER NOT NULL,
                        `cachedTokens` INTEGER NOT NULL,
                        `reasoningTokens` INTEGER NOT NULL,
                        `conversationId` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_usage_records_createdAt` ON `usage_records` (`createdAt`)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `quota_settings` (
                        `profileId` INTEGER NOT NULL,
                        `providerName` TEXT NOT NULL,
                        `totalQuota` INTEGER NOT NULL,
                        `usedQuota` INTEGER NOT NULL,
                        `expireAt` INTEGER NOT NULL,
                        `balanceText` TEXT NOT NULL,
                        `note` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`profileId`)
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `mcp_servers` ADD COLUMN `authType` TEXT NOT NULL DEFAULT 'token'")
                db.execSQL("ALTER TABLE `mcp_servers` ADD COLUMN `oauthClientId` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `mcp_servers` ADD COLUMN `oauthClientSecret` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `mcp_servers` ADD COLUMN `oauthAuthorizeUrl` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `mcp_servers` ADD COLUMN `oauthTokenUrl` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `mcp_servers` ADD COLUMN `oauthScopes` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `mcp_servers` ADD COLUMN `oauthRedirectUri` TEXT NOT NULL DEFAULT 'pocketagent://mcp/oauth'")
                db.execSQL("ALTER TABLE `mcp_servers` ADD COLUMN `providerLogo` TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `mcp_oauth_tokens` (
                        `serverId` INTEGER NOT NULL,
                        `accessTokenEnc` TEXT NOT NULL,
                        `refreshTokenEnc` TEXT NOT NULL,
                        `tokenType` TEXT NOT NULL,
                        `scope` TEXT NOT NULL,
                        `expiresAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`serverId`)
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `mcp_servers` ADD COLUMN `authHeaderMode` TEXT NOT NULL DEFAULT 'bearer'")
                db.execSQL("ALTER TABLE `mcp_servers` ADD COLUMN `transportMode` TEXT NOT NULL DEFAULT 'auto'")
            }
        }

        private val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `messages` ADD COLUMN `variantGroupId` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `messages` ADD COLUMN `isActive` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `messages` ADD COLUMN `parentId` INTEGER")
            }
        }

        private val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `conversations` ADD COLUMN `isPinned` INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `trip_plans` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `destination` TEXT NOT NULL,
                        `startDate` TEXT NOT NULL,
                        `days` INTEGER NOT NULL,
                        `budget` REAL NOT NULL,
                        `note` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `trip_stops` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `planId` INTEGER NOT NULL,
                        `title` TEXT NOT NULL,
                        `type` TEXT NOT NULL,
                        `address` TEXT NOT NULL,
                        `day` INTEGER NOT NULL,
                        `startTime` TEXT NOT NULL,
                        `stayMinutes` INTEGER NOT NULL,
                        `cost` REAL NOT NULL,
                        `note` TEXT NOT NULL,
                        `sortOrder` INTEGER NOT NULL,
                        `done` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        FOREIGN KEY(`planId`) REFERENCES `trip_plans`(`id`)
                            ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_trip_stops_planId` ON `trip_stops` (`planId`)")
            }
        }

        private val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `custom_modules` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `titleField` TEXT NOT NULL,
                        `fieldsJson` TEXT NOT NULL,
                        `categoryField` TEXT NOT NULL,
                        `amountField` TEXT NOT NULL,
                        `enabled` INTEGER NOT NULL,
                        `builtIn` INTEGER NOT NULL,
                        `script` TEXT NOT NULL DEFAULT '',
                        `viewScript` TEXT NOT NULL DEFAULT '',
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `custom_module_records` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `moduleId` INTEGER NOT NULL,
                        `dataJson` TEXT NOT NULL,
                        `occurredAt` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        FOREIGN KEY(`moduleId`) REFERENCES `custom_modules`(`id`)
                            ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_custom_module_records_moduleId` " +
                        "ON `custom_module_records` (`moduleId`)"
                )
            }
        }

        private val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `custom_modules` ADD COLUMN `script` TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `reminders` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `note` TEXT NOT NULL,
                        `triggerAt` INTEGER NOT NULL,
                        `kind` TEXT NOT NULL,
                        `repeatRule` TEXT NOT NULL,
                        `enabled` INTEGER NOT NULL,
                        `addedToCalendar` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `agent_roles` ADD COLUMN `emoji` TEXT NOT NULL DEFAULT '🤖'")
                db.execSQL("ALTER TABLE `agent_roles` ADD COLUMN `greeting` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `agent_roles` ADD COLUMN `temperature` REAL NOT NULL DEFAULT -1")
                db.execSQL("ALTER TABLE `agent_roles` ADD COLUMN `quickPromptsJson` TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("ALTER TABLE `agent_roles` ADD COLUMN `replyStyle` TEXT NOT NULL DEFAULT 'balanced'")
                db.execSQL("ALTER TABLE `agent_roles` ADD COLUMN `allowClarify` INTEGER NOT NULL DEFAULT 1")
            }
        }

        private val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `custom_modules` ADD COLUMN `viewScript` TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_15_16 = object : Migration(15, 16) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `app_shortcuts` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `intent` TEXT NOT NULL,
                        `sampleQuery` TEXT NOT NULL,
                        `appName` TEXT NOT NULL,
                        `stepsJson` TEXT NOT NULL,
                        `successCount` INTEGER NOT NULL,
                        `lastUsedAt` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_app_shortcuts_intent` ON `app_shortcuts` (`intent`)")
            }
        }

        private val MIGRATION_16_17 = object : Migration(16, 17) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `mini_apps` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `emoji` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `code` TEXT NOT NULL,
                        `permissions` TEXT NOT NULL,
                        `enabled` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `mini_app_state` (
                        `appId` INTEGER NOT NULL,
                        `stateJson` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`appId`)
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_17_18 = object : Migration(17, 18) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `mini_apps` ADD COLUMN `lastUsedAt` INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_18_19 = object : Migration(18, 19) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `goals` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `note` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `deadline` TEXT NOT NULL,
                        `progress` INTEGER NOT NULL,
                        `status` TEXT NOT NULL,
                        `emoji` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `completedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `goal_tasks` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `goalId` INTEGER NOT NULL,
                        `title` TEXT NOT NULL,
                        `note` TEXT NOT NULL,
                        `planDate` TEXT NOT NULL,
                        `priority` TEXT NOT NULL,
                        `done` INTEGER NOT NULL,
                        `sortOrder` INTEGER NOT NULL,
                        `estimateMinutes` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `completedAt` INTEGER NOT NULL,
                        FOREIGN KEY(`goalId`) REFERENCES `goals`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_goal_tasks_goalId` ON `goal_tasks` (`goalId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_goal_tasks_planDate` ON `goal_tasks` (`planDate`)")
            }
        }

        private val MIGRATION_19_20 = object : Migration(19, 20) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `mini_app_kv` (
                        `appId` INTEGER NOT NULL,
                        `key` TEXT NOT NULL,
                        `value` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`appId`, `key`)
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_20_21 = object : Migration(20, 21) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // 小程序支持「原生 / 网页」双模式，老数据默认原生
                db.execSQL("ALTER TABLE `mini_apps` ADD COLUMN `mode` TEXT NOT NULL DEFAULT 'native'")
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "pocket_agent.db"
                )
                    .addMigrations(
                        MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4,
                        MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7,
                        MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10,
                        MIGRATION_10_11, MIGRATION_11_12, MIGRATION_12_13,
                        MIGRATION_13_14, MIGRATION_14_15, MIGRATION_15_16,
                        MIGRATION_16_17, MIGRATION_17_18, MIGRATION_18_19,
                        MIGRATION_19_20, MIGRATION_20_21
                    )
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
