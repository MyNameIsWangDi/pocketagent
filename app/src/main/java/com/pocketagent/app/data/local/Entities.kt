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
    val allowClarify: Boolean = true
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
    indices = [Index("conversationId")]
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

@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val content: String,
    val updatedAt: Long = System.currentTimeMillis()
)
