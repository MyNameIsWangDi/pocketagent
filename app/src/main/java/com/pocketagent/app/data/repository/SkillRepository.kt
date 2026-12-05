package com.pocketagent.app.data.repository

import com.pocketagent.app.data.local.AppDatabase
import com.pocketagent.app.data.local.SkillEntity
import com.pocketagent.app.data.skills.BuiltInSkills
import kotlinx.coroutines.flow.Flow

/**
 * Skill 仓库：内置 skill 播种 + 用户自建 skill 的增删改查。
 *
 * 沿用小程序那套策略：内置 skill 只更新正文，不动用户数据；
 * 用户自建 skill 与内置同 id 空间，但 builtIn 标记决定能否编辑。
 */
class SkillRepository(private val db: AppDatabase) {

    private val dao = db.skillDao()

    fun observeAll(): Flow<List<SkillEntity>> = dao.observeAll()

    fun observeEnabled(): Flow<List<SkillEntity>> = dao.observeAll()

    suspend fun getAll(): List<SkillEntity> = dao.getAll()

    suspend fun getEnabled(): List<SkillEntity> = dao.getEnabled()

    suspend fun getById(id: Long): SkillEntity? = dao.getById(id)

    suspend fun findByKey(key: String): SkillEntity? = dao.findByKey(key)

    /** 播种/升级内置 skill，保留用户自建项。 */
    suspend fun ensureBuiltInSkills() {
        BuiltInSkills.all.forEach { spec ->
            val existing = dao.findByKey(spec.key)
            if (existing == null) {
                dao.insert(
                    SkillEntity(
                        key = spec.key,
                        name = spec.name,
                        emoji = spec.emoji,
                        description = spec.description,
                        prompt = spec.prompt,
                        whenToUse = spec.whenToUse,
                        tags = spec.tags,
                        builtIn = true,
                        enabled = true,
                        sortOrder = spec.sortOrder
                    )
                )
            } else {
                // 正文变了就升级；保留 enabled（用户可能主动关掉）
                val changed = existing.prompt != spec.prompt ||
                    existing.name != spec.name ||
                    existing.description != spec.description ||
                    existing.emoji != spec.emoji ||
                    existing.whenToUse != spec.whenToUse ||
                    existing.tags != spec.tags ||
                    !existing.builtIn
                if (changed) {
                    dao.insert(
                        existing.copy(
                            name = spec.name,
                            emoji = spec.emoji,
                            description = spec.description,
                            prompt = spec.prompt,
                            whenToUse = spec.whenToUse,
                            tags = spec.tags,
                            builtIn = true,
                            sortOrder = spec.sortOrder,
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                }
            }
        }
    }

    /** 保存（新建或更新）。内置 skill 不允许改正文。 */
    suspend fun save(skill: SkillEntity): Long {
        val existing = if (skill.id > 0) dao.getById(skill.id) else dao.findByKey(skill.key)
        if (existing?.builtIn == true) {
            // 只允许切换启用状态
            return dao.insert(existing.copy(enabled = skill.enabled, updatedAt = System.currentTimeMillis()))
        }
        return dao.insert(
            skill.copy(
                name = skill.name.trim(),
                key = skill.key.trim(),
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun setEnabled(id: Long, enabled: Boolean) {
        val cur = dao.getById(id) ?: return
        dao.insert(cur.copy(enabled = enabled, updatedAt = System.currentTimeMillis()))
    }

    /** 删除：内置 skill 不允许删。 */
    suspend fun delete(id: Long) {
        val cur = dao.getById(id) ?: return
        if (cur.builtIn) return
        dao.deleteById(id)
    }

    /** 把选中的 skill 正文拼成一段提示词，供 Agent 注入。 */
    suspend fun buildSkillPrompt(ids: Set<Long>): String {
        if (ids.isEmpty()) return ""
        val picked = getEnabled().filter { it.id in ids }
        if (picked.isEmpty()) return ""
        return buildString {
            append("\n\n===== 已启用技能 =====")
            append("\n本轮已挂载以下技能，必须遵循里面的规范执行（优先级高于通用风格要求）：")
            picked.forEach { s ->
                if (isNotEmpty()) append("\n")
                append("\n【技能 · ${s.name}】")
                if (s.whenToUse.isNotBlank()) append("\n适用场景：${s.whenToUse}")
                append("\n").append(s.prompt.trim())
            }
        }
    }
}
