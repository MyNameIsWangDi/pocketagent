package com.pocketagent.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Skill：可复用的能力说明（提示词 + 可选工具白名单）。
 *
 * 与「角色」的区别：
 *  - 角色是长期身份，决定 AI 是谁；
 *  - Skill 是临时技能包，对话时按需挂上，决定这一轮「怎么做」。
 *
 * 内置 skill 代码只读；用户/ai 可以新建自己的 skill。
 */
@Entity(tableName = "skills")
data class SkillEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** 稳定标识（内置用，如 web-mini-app） */
    val key: String = "",
    val name: String,
    val emoji: String = "🧠",
    val description: String = "",
    /** 技能正文：会作为指令注入到系统提示词里 */
    val prompt: String = "",
    /** 适用范围提示，如「做网页小程序时」 */
    val whenToUse: String = "",
    /** 工具白名单（JSON 数组，空表示不限制） */
    val allowedToolsJson: String = "[]",
    /** 标签，逗号分隔 */
    val tags: String = "",
    /** 是否内置（代码只读） */
    val builtIn: Boolean = false,
    val enabled: Boolean = true,
    /** 排序权重，越小越靠前 */
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
