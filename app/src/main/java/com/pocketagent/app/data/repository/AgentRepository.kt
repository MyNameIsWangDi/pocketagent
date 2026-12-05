package com.pocketagent.app.data.repository

import android.content.Context
import androidx.room.withTransaction
import com.pocketagent.app.data.local.AgentRoleEntity
import com.pocketagent.app.data.local.AppDatabase
import com.pocketagent.app.data.local.ApiProfileEntity
import com.pocketagent.app.data.local.ConversationEntity
import com.pocketagent.app.data.local.MessageEntity
import com.pocketagent.app.data.model.ApiProfile
import com.pocketagent.app.data.model.DefaultApiConfig
import com.pocketagent.app.data.security.SecretCipher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

class AgentRepository(
    private val db: AppDatabase,
    private val cipher: SecretCipher
) {
    private val profileDao = db.apiProfileDao()
    private val roleDao = db.agentRoleDao()
    private val conversationDao = db.conversationDao()
    private val messageDao = db.messageDao()

    fun observeProfiles(): Flow<List<ApiProfile>> =
        profileDao.observeAll()
            .map { list -> list.map { it.toDomain() } }
            .flowOn(Dispatchers.IO)

    suspend fun getProfiles(): List<ApiProfile> =
        profileDao.getAll().map { it.toDomain() }

    suspend fun getProfileById(id: Long): ApiProfile? =
        profileDao.getById(id)?.toDomain()

    suspend fun getDefaultProfile(): ApiProfile? =
        profileDao.getDefault()?.toDomain() ?: profileDao.getAll().firstOrNull()?.toDomain()

    suspend fun saveProfile(profile: ApiProfile): Long = db.withTransaction {
        val existing = profileDao.getAll()
        val shouldBeDefault = profile.isDefault || existing.isEmpty()
        if (shouldBeDefault) {
            profileDao.clearDefault()
        }
        val entity = ApiProfileEntity(
            id = profile.id,
            name = profile.name.trim(),
            baseUrl = profile.baseUrl.trim().trimEnd('/'),
            encryptedApiKey = cipher.encrypt(profile.apiKey.trim()),
            model = profile.model.trim(),
            temperature = profile.temperature,
            maxTokens = profile.maxTokens,
            supportsToolCalling = profile.supportsToolCalling,
            isDefault = shouldBeDefault,
            createdAt = profile.createdAt
        )
        profileDao.insert(entity)
    }

    suspend fun setDefaultProfile(id: Long) {
        profileDao.setDefaultTransaction(id)
    }

    suspend fun deleteProfile(id: Long) = db.withTransaction {
        profileDao.deleteById(id)
        val remaining = profileDao.getAll()
        if (remaining.isNotEmpty() && remaining.none { it.isDefault }) {
            profileDao.setDefault(remaining.first().id)
        }
    }

    suspend fun ensureDefaultApiProfile(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences("pocket_agent_prefs", Context.MODE_PRIVATE)
        val alreadySeeded = prefs.getBoolean("seeded_default_api_v1", false)
        if (!alreadySeeded && profileDao.getAll().isEmpty()) {
            saveProfile(
                ApiProfile(
                    name = DefaultApiConfig.NAME,
                    baseUrl = DefaultApiConfig.BASE_URL,
                    apiKey = DefaultApiConfig.API_KEY,
                    model = DefaultApiConfig.MODEL,
                    temperature = 0.7f,
                    maxTokens = 8192,
                    supportsToolCalling = true,
                    isDefault = true
                )
            )
            prefs.edit().putBoolean("seeded_default_api_v1", true).apply()
        } else if (!alreadySeeded) {
            prefs.edit().putBoolean("seeded_default_api_v1", true).apply()
        }
    }

    fun observeRoles(): Flow<List<AgentRoleEntity>> = roleDao.observeAll()

    suspend fun getRoles(): List<AgentRoleEntity> = roleDao.getAll()

    suspend fun getRoleById(id: Long): AgentRoleEntity? = roleDao.getById(id)

    suspend fun saveRole(role: AgentRoleEntity): Long = roleDao.insert(role)

    suspend fun deleteRole(role: AgentRoleEntity) = roleDao.delete(role)

    suspend fun ensureBuiltInRoles() {
        if (roleDao.count() > 0) {
            // 老用户：把内置「通用智能 Agent」的提示词升级到结构化版本。
            // 只升级内置角色，用户自建的不动；用户改过的内置角色也不覆盖（用标记判断）。
            runCatching { upgradeDefaultRolePrompt() }
            return
        }
        roleDao.insertAll(
            listOf(
                AgentRoleEntity(
                    name = "通用智能 Agent",
                    description = "兼顾日常问答、工具调用（时间、计算、网页搜索、记账本、卡片、技能）的万能助手",
                    systemPrompt = DEFAULT_AGENT_PROMPT,
                    enableUtilityTools = true,
                    enableDeviceTools = false,
                    enableCustomTools = true,
                    isBuiltIn = true
                ),
                AgentRoleEntity(
                    name = "手机自动化助手",
                    description = "结合安卓无障碍服务读取当前屏幕并点击、输入、打开应用",
                    systemPrompt = "你是手机自动化操作 Agent。当用户要求你在手机上执行操作（如打开某个 App、点击按钮、输入内容、滑动页面）时，请先用 device_open_app 或 device_get_screen 观察当前界面元素（含编号与坐标），再逐步调用 device_tap、device_input_text、device_swipe、device_global_action 完成操作。每步操作后可再次调用 device_get_screen 确认状态。若无障碍权限未开启，请明确提示用户去开启。",
                    enableUtilityTools = true,
                    enableDeviceTools = true,
                    enableCustomTools = true,
                    isBuiltIn = true
                ),
                AgentRoleEntity(
                    name = "记账与理财助手",
                    description = "专注个人记账、月度收支统计与消费分类分析，操作内置「记账本」小程序",
                    systemPrompt = "你是用户的私人记账助手。当用户提到花销、收入、消费、报销、预算等，请调用 mini_app_data 工具操作内置「记账本」：" +
                        "记账用 action=\"ledger\", cmd=\"add|项目|金额|分类\"（金额正数=收入、负数=支出，例如 add|午饭|-32|餐饮）；" +
                        "删除用 cmd=\"del:id\"；清空用 cmd=\"clear\"；只想看数据可留空 cmd。记录或统计后用简洁中文复述金额与结余，不要编造数字。",
                    enableUtilityTools = true,
                    enableDeviceTools = false,
                    enableCustomTools = true,
                    isBuiltIn = true
                ),
                AgentRoleEntity(
                    name = "编程与技术顾问",
                    description = "擅长代码分析、架构设计、排错与网页文档查询",
                    systemPrompt = "你是一位资深的软件工程师和技术架构师。回答技术问题时直接给出可运行的代码、清晰的原理分析以及边界条件说明。必要时可使用 web_fetch / web_search 查询资料。",
                    enableUtilityTools = true,
                    enableDeviceTools = false,
                    isBuiltIn = true
                ),
                AgentRoleEntity(
                    name = "纯对话翻译与写作",
                    description = "不启用工具调用，专注轻量流畅的文字对话、润色与翻译",
                    systemPrompt = "你是一位精通中英文写作与翻译的文字助手。请根据用户的语境提供地道、准确、优雅的表达。",
                    enableUtilityTools = false,
                    enableDeviceTools = false,
                    isBuiltIn = true
                )
            )
        )
    }

    /**
     * 升级内置默认角色的提示词到最新版本。
     *
     * 只处理名为「通用智能 Agent」且 isBuiltIn 的角色，且只在提示词缺少
     * 最新标记（`show_info` 展示优先策略）时覆盖一次，避免每次启动都重写。
     */
    private suspend fun upgradeDefaultRolePrompt() {
        val roles = roleDao.getAll()
        val target = roles.firstOrNull {
            it.isBuiltIn && it.name == "通用智能 Agent" &&
                (!it.systemPrompt.contains("<identity>") || !it.systemPrompt.contains("show_info"))
        } ?: return
        roleDao.insert(
            target.copy(
                systemPrompt = DEFAULT_AGENT_PROMPT,
                description = DEFAULT_AGENT_DESC
            )
        )
    }

    fun observeConversations(): Flow<List<ConversationEntity>> = conversationDao.observeAll()
    fun observeConversation(id: Long): Flow<ConversationEntity?> = conversationDao.observeById(id)

    suspend fun getConversation(id: Long): ConversationEntity? = conversationDao.getById(id)

    suspend fun createConversation(
        title: String = "新对话",
        profileId: Long? = null,
        role: AgentRoleEntity? = null
    ): Long {
        val now = System.currentTimeMillis()
        val chosenProfileId = profileId ?: getDefaultProfile()?.id
        val chosenRole = role ?: getRoles().firstOrNull()
        return conversationDao.insert(
            ConversationEntity(
                title = title,
                profileId = chosenProfileId,
                roleId = chosenRole?.id,
                enableUtilityTools = chosenRole?.enableUtilityTools ?: true,
                enableDeviceTools = chosenRole?.enableDeviceTools ?: false,
                enableCustomTools = chosenRole?.enableCustomTools ?: true,
                enableMcpTools = chosenRole?.enableMcpTools ?: true,
                updatedAt = now,
                createdAt = now
            )
        )
    }

    suspend fun updateConversation(conversation: ConversationEntity) {
        conversationDao.update(conversation.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun setConversationPinned(id: Long, pinned: Boolean) =
        conversationDao.setPinned(id, pinned)

    suspend fun deleteConversation(id: Long) = conversationDao.deleteById(id)

    fun observeMessages(conversationId: Long): Flow<List<MessageEntity>> =
        messageDao.observeByConversation(conversationId)

    suspend fun getMessages(conversationId: Long): List<MessageEntity> =
        messageDao.getByConversation(conversationId)

    suspend fun insertMessage(message: MessageEntity): Long = db.withTransaction {
        val id = messageDao.insert(message)
        // 新变体自带分组时，把同组其他版本置为非激活
        if (message.variantGroupId > 0) {
            messageDao.switchVariantTransaction(message.variantGroupId, id)
        }
        conversationDao.getById(message.conversationId)?.let { conv ->
            conversationDao.update(conv.copy(updatedAt = System.currentTimeMillis()))
        }
        id
    }

    /** 读取某条消息的变体列表。 */
    suspend fun getVariants(groupId: Long): List<MessageEntity> =
        messageDao.getVariants(groupId)

    /** 切换到某个变体。 */
    suspend fun switchVariant(groupId: Long, messageId: Long) {
        messageDao.switchVariantTransaction(groupId, messageId)
    }

    /** 把某条消息归组（首次生成变体时）。 */
    suspend fun ensureVariantGroup(message: MessageEntity): MessageEntity {
        return if (message.variantGroupId == 0L) {
            val updated = message.copy(variantGroupId = message.id, isActive = true)
            messageDao.update(updated)
            updated
        } else {
            message
        }
    }

    suspend fun updateMessage(message: MessageEntity) {
        messageDao.update(message)
    }

    suspend fun clearConversationMessages(conversationId: Long) {
        messageDao.deleteByConversation(conversationId)
    }

    suspend fun deleteMessage(messageId: Long) {
        messageDao.deleteById(messageId)
    }

    suspend fun deleteMessages(ids: List<Long>) {
        if (ids.isEmpty()) return
        ids.chunked(500).forEach { messageDao.deleteByIds(it) }
    }

    private fun ApiProfileEntity.toDomain(): ApiProfile = ApiProfile(
        id = id,
        name = name,
        baseUrl = baseUrl,
        apiKey = cipher.decrypt(encryptedApiKey),
        model = model,
        temperature = temperature,
        maxTokens = maxTokens,
        supportsToolCalling = supportsToolCalling,
        isDefault = isDefault,
        createdAt = createdAt
    )
}
