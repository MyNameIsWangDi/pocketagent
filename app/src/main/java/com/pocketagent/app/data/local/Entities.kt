package com.pocketagent.app.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "api_profiles")
data class ApiProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val baseUrl: String,
    val encryptedApiKey: String,
    val model: String,
    val temperature: Float = 0.7f,
    val maxTokens: Int = 4096,
    val supportsToolCalling: Boolean = true,
    val isDefault: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "agent_roles")
data class AgentRoleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String,
    val systemPrompt: String,
    val enableUtilityTools: Boolean = true,
    val enableDeviceTools: Boolean = false,
    val enableCustomTools: Boolean = true,
    val enableMcpTools: Boolean = true,
    val isBuiltIn: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    /** 角色头像 emoji */
    val emoji: String = "🤖",
    /** 开场白：新会话第一条 AI 消息 */
    val greeting: String = "",
    /** 温度覆盖（-1 表示沿用 API 配置） */
    val temperature: Float = -1f,
    /** 快捷指令 JSON 数组：["帮我看下今天安排","给我列个待办"] */
    val quickPromptsJson: String = "[]",
    /** 回复风格：balanced / concise / detailed / playful */
    val replyStyle: String = "balanced",
    /** 是否允许 AI 主动追问澄清 */
    val allowClarify: Boolean = true,

    // ---------------- 高度自定义（v22）
    /** 允许调用的工具白名单，JSON 数组；空数组表示「全部允许」（受上面四个开关约束） */
    val allowedToolsJson: String = "[]",
    /** 禁止调用的工具黑名单，JSON 数组；优先级高于白名单 */
    val deniedToolsJson: String = "[]",
    /** 专属模型名；空表示沿用当前 API 配置的模型 */
    val modelOverride: String = "",
    /** 专属温度；-1 表示沿用 API 配置 */
    val temperatureOverride: Float = -1f,
    /** 该角色的单轮最大步数；0 表示沿用全局（12/24/48） */
    val maxStepsOverride: Int = 0,
    /** 是否启用「专家模式」深度推理（该角色默认开启） */
    val preferExpertMode: Boolean = false,
    /** 附加系统提示片段：角色级补充指令（追加在 systemPrompt 之后） */
    val extraPrompt: String = "",
    /** 小程序默认模式偏好：native / web / wechat / ""（每次询问） */
    val miniAppModePreference: String = "",
    /** 角色专属欢迎语（卡片形式展示） */
    val welcomeCardJson: String = "",
    /** 标签，逗号分隔，用于筛选 */
    val tags: String = "",
    /** 排序权重，越小越靠前 */
    val sortOrder: Int = 0
)

@Entity(tableName = "conversations")
data class ConversationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val profileId: Long? = null,
    val roleId: Long? = null,
    val enableUtilityTools: Boolean = true,
    val enableDeviceTools: Boolean = false,
    val enableCustomTools: Boolean = true,
    val enableMcpTools: Boolean = true,
    val isPinned: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "messages",
    foreignKeys = [
        ForeignKey(
            entity = ConversationEntity::class,
            parentColumns = ["id"],
            childColumns = ["conversationId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("conversationId"), Index("variantGroupId")]
)
data class MessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val conversationId: Long,
    val role: String,
    val content: String,
    val reasoningContent: String? = null,
    val toolCallsJson: String? = null,
    val toolCallId: String? = null,
    val toolName: String? = null,
    /** AI 主动展示的卡片（CardPayload JSON）。 */
    val cardJson: String? = null,
    val isError: Boolean = false,
    /** 变体分组：同一条回复的多次生成共享同一 groupId（0 表示自身 id） */
    val variantGroupId: Long = 0,
    /** 该变体是否为当前显示版本 */
    val isActive: Boolean = true,
    /** 父消息 id，用于编辑后分支 */
    val parentId: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)
