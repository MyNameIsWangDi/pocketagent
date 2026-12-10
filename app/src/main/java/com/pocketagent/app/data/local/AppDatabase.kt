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
        CustomToolEntity::class,
        McpServerEntity::class,
        UsageRecordEntity::class,
        QuotaSettingEntity::class,
        McpOAuthTokenEntity::class,
        AppShortcutEntity::class,
        MiniAppEntity::class,
        MiniAppPageEntity::class,
        MiniAppStateEntity::class,
        MiniAppKvEntity::class,
        GoalEntity::class,
        GoalTaskEntity::class,
        AgentHookEntity::class,
        SkillEntity::class,
        AppConnectorEntity::class,
        AppConnectorTokenEntity::class,
        AiCompanionEntity::class,
        AiCompanionMemoryEntity::class,
        AiChatMemoryEntity::class,
        AiConversationSummaryEntity::class,
        AiCompanionEventEntity::class
    ],
    version = 39,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun apiProfileDao(): ApiProfileDao
    abstract fun agentRoleDao(): AgentRoleDao
    abstract fun conversationDao(): ConversationDao
    abstract fun messageDao(): MessageDao
    abstract fun customToolDao(): CustomToolDao
    abstract fun mcpServerDao(): McpServerDao
    abstract fun usageDao(): UsageDao
    abstract fun quotaDao(): QuotaDao
    abstract fun mcpTokenDao(): McpTokenDao
    abstract fun appShortcutDao(): AppShortcutDao
    abstract fun miniAppDao(): MiniAppDao
    abstract fun goalDao(): GoalDao
    abstract fun agentHookDao(): AgentHookDao
    abstract fun skillDao(): SkillDao
    abstract fun appConnectorDao(): AppConnectorDao
    abstract fun companionDao(): CompanionDao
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
                if (!hasColumn(db, "custom_modules", "script")) {
                    db.execSQL("ALTER TABLE `custom_modules` ADD COLUMN `script` TEXT NOT NULL DEFAULT ''")
                }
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
                if (!hasColumn(db, "custom_modules", "viewScript")) {
                    db.execSQL("ALTER TABLE `custom_modules` ADD COLUMN `viewScript` TEXT NOT NULL DEFAULT ''")
                }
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

        private val MIGRATION_21_22 = object : Migration(21, 22) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Agent 角色高度自定义：工具白名单/黑名单、模型覆盖、步数覆盖等
                db.execSQL("ALTER TABLE `agent_roles` ADD COLUMN `allowedToolsJson` TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("ALTER TABLE `agent_roles` ADD COLUMN `deniedToolsJson` TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("ALTER TABLE `agent_roles` ADD COLUMN `modelOverride` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `agent_roles` ADD COLUMN `temperatureOverride` REAL NOT NULL DEFAULT -1")
                db.execSQL("ALTER TABLE `agent_roles` ADD COLUMN `maxStepsOverride` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `agent_roles` ADD COLUMN `preferExpertMode` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `agent_roles` ADD COLUMN `extraPrompt` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `agent_roles` ADD COLUMN `miniAppModePreference` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `agent_roles` ADD COLUMN `welcomeCardJson` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `agent_roles` ADD COLUMN `tags` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `agent_roles` ADD COLUMN `sortOrder` INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_22_23 = object : Migration(22, 23) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `agent_hooks` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `event` TEXT NOT NULL,
                        `code` TEXT NOT NULL,
                        `roleId` INTEGER NOT NULL,
                        `toolPattern` TEXT NOT NULL,
                        `enabled` INTEGER NOT NULL,
                        `priority` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_23_24 = object : Migration(23, 24) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // 自定义工具支持 JS 脚本类型
                db.execSQL("ALTER TABLE `custom_tools` ADD COLUMN `kind` TEXT NOT NULL DEFAULT 'http'")
                db.execSQL("ALTER TABLE `custom_tools` ADD COLUMN `script` TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_24_25 = object : Migration(24, 25) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // 1. 计划/目标按对话隔离
                if (!hasColumn(db, "goals", "conversationId")) {
                    db.execSQL("ALTER TABLE `goals` ADD COLUMN `conversationId` INTEGER NOT NULL DEFAULT 0")
                }
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_goals_conversationId` ON `goals` (`conversationId`)")

                // 2. 重建 goal_tasks 移除外键约束，允许 goalId=0 独立任务正常写入
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `goal_tasks_new` (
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
                        `completedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO `goal_tasks_new` (`id`, `goalId`, `title`, `note`, `planDate`, `priority`, `done`, `sortOrder`, `estimateMinutes`, `createdAt`, `updatedAt`, `completedAt`)
                    SELECT `id`, `goalId`, `title`, `note`, `planDate`, `priority`, `done`, `sortOrder`, `estimateMinutes`, `createdAt`, `updatedAt`, `completedAt`
                    FROM `goal_tasks`
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE `goal_tasks`")
                db.execSQL("ALTER TABLE `goal_tasks_new` RENAME TO `goal_tasks`")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_goal_tasks_goalId` ON `goal_tasks` (`goalId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_goal_tasks_planDate` ON `goal_tasks` (`planDate`)")

                // 3. 高频查询索引
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_messages_variantGroupId` ON `messages` (`variantGroupId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_ledger_entries_occurredAt` ON `ledger_entries` (`occurredAt`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_reminders_enabled_triggerAt` ON `reminders` (`enabled`, `triggerAt`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_agent_hooks_enabled_event_roleId` ON `agent_hooks` (`enabled`, `event`, `roleId`)")
            }
        }

        /** 25 -> 26：移除旅行规划与自定义模块功能，顺带删掉对应数据表。 */
        private val MIGRATION_25_26 = object : Migration(25, 26) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS `trip_stops`")
                db.execSQL("DROP TABLE IF EXISTS `trip_plans`")
                db.execSQL("DROP TABLE IF EXISTS `custom_module_records`")
                db.execSQL("DROP TABLE IF EXISTS `custom_modules`")
            }
        }

        /** 26 -> 27：小程序支持内置只读应用（AI 可操作数据、不可改代码）。 */
        private val MIGRATION_26_27 = object : Migration(26, 27) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `mini_apps` ADD COLUMN `builtIn` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `mini_apps` ADD COLUMN `builtInKey` TEXT NOT NULL DEFAULT ''")
            }
        }

        /**
         * 27 -> 28：下线 ledger 工具、备忘录与提醒功能。
         * 记账改由内置「记账本」小程序承载，相关历史表一并清理。
         */
        private val MIGRATION_27_28 = object : Migration(27, 28) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS `reminders`")
                db.execSQL("DROP TABLE IF EXISTS `notes`")
                db.execSQL("DROP TABLE IF EXISTS `ledger_entries`")
            }
        }

        /**
         * 28 -> 29：新增 skills 表（可复用的能力提示词）。
         */
        private val MIGRATION_28_29 = object : Migration(28, 29) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `skills` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `key` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `emoji` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `prompt` TEXT NOT NULL,
                        `whenToUse` TEXT NOT NULL,
                        `allowedToolsJson` TEXT NOT NULL,
                        `tags` TEXT NOT NULL,
                        `builtIn` INTEGER NOT NULL,
                        `enabled` INTEGER NOT NULL,
                        `sortOrder` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        /**
         * 29 -> 30：新增 app_connectors 表（连接手机原生 App）。
         */
        private val MIGRATION_29_30 = object : Migration(29, 30) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `app_connectors` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `key` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `emoji` TEXT NOT NULL,
                        `packageName` TEXT NOT NULL,
                        `altPackages` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `actionsJson` TEXT NOT NULL,
                        `builtIn` INTEGER NOT NULL,
                        `enabled` INTEGER NOT NULL,
                        `lastConnectedAt` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        /**
         * 30 -> 31：连接器改为开放平台 OAuth —— 重建表（新增 OAuth 字段）并加令牌表。
         */
        private val MIGRATION_30_31 = object : Migration(30, 31) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS `app_connectors`")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `app_connectors` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `key` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `emoji` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `authType` TEXT NOT NULL,
                        `authorizeUrl` TEXT NOT NULL,
                        `tokenUrl` TEXT NOT NULL,
                        `refreshUrl` TEXT NOT NULL,
                        `clientKey` TEXT NOT NULL,
                        `clientSecretEnc` TEXT NOT NULL,
                        `scopes` TEXT NOT NULL,
                        `redirectUri` TEXT NOT NULL,
                        `apiBase` TEXT NOT NULL,
                        `actionsJson` TEXT NOT NULL,
                        `builtIn` INTEGER NOT NULL,
                        `enabled` INTEGER NOT NULL,
                        `lastConnectedAt` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `app_connector_tokens` (
                        `connectorId` INTEGER NOT NULL,
                        `accessTokenEnc` TEXT NOT NULL,
                        `refreshTokenEnc` TEXT NOT NULL,
                        `openId` TEXT NOT NULL,
                        `scope` TEXT NOT NULL,
                        `expiresAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`connectorId`)
                    )
                    """.trimIndent()
                )
            }
        }

        /** 31 -> 32：私有的 AI 伙伴（形象、成长、记忆、成长记录）。 */
        private val MIGRATION_31_32 = object : Migration(31, 32) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `ai_companion` (
                        `id` INTEGER NOT NULL,
                        `name` TEXT NOT NULL,
                        `userCallName` TEXT NOT NULL,
                        `level` INTEGER NOT NULL,
                        `xp` INTEGER NOT NULL,
                        `affinity` INTEGER NOT NULL,
                        `style` TEXT NOT NULL,
                        `streakDays` INTEGER NOT NULL,
                        `lastChatAt` INTEGER NOT NULL,
                        `lastActiveDay` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `ai_companion_memories` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `companionId` INTEGER NOT NULL,
                        `kind` TEXT NOT NULL,
                        `content` TEXT NOT NULL,
                        `pinned` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `lastUsedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_ai_companion_memories_companionId` " +
                        "ON `ai_companion_memories` (`companionId`)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `ai_companion_events` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `kind` TEXT NOT NULL,
                        `note` TEXT NOT NULL,
                        `xp` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_ai_companion_events_createdAt` " +
                        "ON `ai_companion_events` (`createdAt`)"
                )
            }
        }

        /** 32 -> 33：伙伴外观主色。 */
        private val MIGRATION_32_33 = object : Migration(32, 33) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `ai_companion` ADD COLUMN `theme` TEXT NOT NULL DEFAULT 'violet'"
                )
            }
        }

        /** 33 -> 34：按聊天隔离的 AI 记忆。 */
        private val MIGRATION_33_34 = object : Migration(33, 34) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `ai_chat_memories` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `convId` TEXT NOT NULL,
                        `kind` TEXT NOT NULL,
                        `content` TEXT NOT NULL,
                        `pinned` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `lastUsedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_ai_chat_memories_convId` " +
                        "ON `ai_chat_memories` (`convId`)"
                )
            }
        }

        /** 34 -> 35：记忆主题键/置信度/来源/过期状态，以及会话滚动摘要。 */
        private val MIGRATION_34_35 = object : Migration(34, 35) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `ai_companion` ADD COLUMN `autoMemoryEnabled` INTEGER NOT NULL DEFAULT 1"
                )

                db.execSQL(
                    "ALTER TABLE `ai_companion_memories` ADD COLUMN `key` TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE `ai_companion_memories` ADD COLUMN `confidence` REAL NOT NULL DEFAULT 1.0"
                )
                db.execSQL(
                    "ALTER TABLE `ai_companion_memories` ADD COLUMN `sourceMessageId` TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE `ai_companion_memories` ADD COLUMN `sourceCreatedAt` INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE `ai_companion_memories` ADD COLUMN `updatedAt` INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE `ai_companion_memories` ADD COLUMN `expiresAt` INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE `ai_companion_memories` ADD COLUMN `status` TEXT NOT NULL DEFAULT 'active'"
                )
                db.execSQL(
                    "UPDATE `ai_companion_memories` SET `updatedAt` = `createdAt` WHERE `updatedAt` = 0"
                )

                db.execSQL(
                    "ALTER TABLE `ai_chat_memories` ADD COLUMN `key` TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE `ai_chat_memories` ADD COLUMN `confidence` REAL NOT NULL DEFAULT 1.0"
                )
                db.execSQL(
                    "ALTER TABLE `ai_chat_memories` ADD COLUMN `sourceMessageId` TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE `ai_chat_memories` ADD COLUMN `sourceCreatedAt` INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE `ai_chat_memories` ADD COLUMN `updatedAt` INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE `ai_chat_memories` ADD COLUMN `expiresAt` INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE `ai_chat_memories` ADD COLUMN `status` TEXT NOT NULL DEFAULT 'active'"
                )
                db.execSQL(
                    "UPDATE `ai_chat_memories` SET `updatedAt` = `createdAt` WHERE `updatedAt` = 0"
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `ai_conversation_summaries` (
                        `convId` TEXT PRIMARY KEY NOT NULL,
                        `summary` TEXT NOT NULL,
                        `coveredUpTo` TEXT NOT NULL,
                        `messageCount` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        /**
         * 35 -> 36：小程序升级为「项目」结构。
         * 新增 manifest / version / icon / favorite，并建页面表；旧数据保留原样。
         */
        private val MIGRATION_35_36 = object : Migration(35, 36) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `mini_apps` ADD COLUMN `manifestJson` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `mini_apps` ADD COLUMN `version` TEXT NOT NULL DEFAULT '1.0.0'")
                db.execSQL("ALTER TABLE `mini_apps` ADD COLUMN `icon` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `mini_apps` ADD COLUMN `favorite` INTEGER NOT NULL DEFAULT 0")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `mini_app_pages` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `appId` INTEGER NOT NULL,
                        `path` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `uiJson` TEXT NOT NULL,
                        `jsCode` TEXT NOT NULL,
                        `isHome` INTEGER NOT NULL,
                        `sortOrder` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_mini_app_pages_appId_path` " +
                        "ON `mini_app_pages` (`appId`, `path`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_mini_app_pages_appId` " +
                        "ON `mini_app_pages` (`appId`)"
                )
            }
        }

        /**
         * 36 -> 37：主对话消息支持多模态图片附件（本地持久化路径列表 JSON）。
         */
        private val MIGRATION_36_37 = object : Migration(36, 37) {
            override fun migrate(db: SupportSQLiteDatabase) {
                if (!hasColumn(db, "messages", "imagePathsJson")) {
                    db.execSQL("ALTER TABLE `messages` ADD COLUMN `imagePathsJson` TEXT")
                }
            }
        }

        /** 37 -> 38：星灵伙伴改为全站共同培养，本地增加公共态缓存字段。 */
        private val MIGRATION_37_38 = object : Migration(37, 38) {
            override fun migrate(db: SupportSQLiteDatabase) {
                if (!hasColumn(db, "ai_companion", "totalXp")) {
                    db.execSQL(
                        "ALTER TABLE `ai_companion` ADD COLUMN `totalXp` INTEGER NOT NULL DEFAULT 0"
                    )
                }
                if (!hasColumn(db, "ai_companion", "sharedVersion")) {
                    db.execSQL(
                        "ALTER TABLE `ai_companion` ADD COLUMN `sharedVersion` INTEGER NOT NULL DEFAULT 0"
                    )
                }
                if (!hasColumn(db, "ai_companion", "lastBroadcastId")) {
                    db.execSQL(
                        "ALTER TABLE `ai_companion` ADD COLUMN `lastBroadcastId` INTEGER NOT NULL DEFAULT 0"
                    )
                }
            }
        }

        /** 38 -> 39：用量记录增加功能位，用于「哪里用了多少」。 */
        private val MIGRATION_38_39 = object : Migration(38, 39) {
            override fun migrate(db: SupportSQLiteDatabase) {
                if (!hasColumn(db, "usage_records", "feature")) {
                    db.execSQL(
                        "ALTER TABLE `usage_records` ADD COLUMN `feature` TEXT NOT NULL DEFAULT ''"
                    )
                }
            }
        }

        private fun hasColumn(db: SupportSQLiteDatabase, table: String, column: String): Boolean {
            db.query("PRAGMA table_info(`$table`)").use { cursor ->
                val nameIndex = cursor.getColumnIndex("name")
                while (cursor.moveToNext()) {
                    if (nameIndex >= 0 && cursor.getString(nameIndex) == column) return true
                }
            }
            return false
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
                        MIGRATION_19_20, MIGRATION_20_21, MIGRATION_21_22, MIGRATION_22_23,
                        MIGRATION_23_24, MIGRATION_24_25, MIGRATION_25_26, MIGRATION_26_27,
                        MIGRATION_27_28, MIGRATION_28_29, MIGRATION_29_30, MIGRATION_30_31,
                        MIGRATION_31_32, MIGRATION_32_33, MIGRATION_33_34, MIGRATION_34_35,
                        MIGRATION_35_36, MIGRATION_36_37, MIGRATION_37_38, MIGRATION_38_39
                    )
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
