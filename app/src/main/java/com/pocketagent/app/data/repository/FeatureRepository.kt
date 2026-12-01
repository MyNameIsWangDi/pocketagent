package com.pocketagent.app.data.repository

import com.pocketagent.app.data.local.AppDatabase
import com.pocketagent.app.data.local.CustomToolEntity
import com.pocketagent.app.data.local.LedgerEntryEntity
import com.pocketagent.app.data.local.McpServerEntity
import kotlinx.coroutines.flow.Flow
import java.util.Calendar

class FeatureRepository(private val db: AppDatabase) {

    private val ledgerDao = db.ledgerDao()
    private val customToolDao = db.customToolDao()

    // ------------------------------------------------------------------ 记账

    fun observeLedger(): Flow<List<LedgerEntryEntity>> = ledgerDao.observeAll()

    suspend fun getLedger(): List<LedgerEntryEntity> = ledgerDao.getAll()

    suspend fun addLedgerEntry(
        amount: Double,
        type: String = "expense",
        category: String = "其他",
        note: String = "",
        occurredAt: Long = System.currentTimeMillis()
    ): Long = ledgerDao.insert(
        LedgerEntryEntity(
            amount = amount,
            type = if (type == "income") "income" else "expense",
            category = category.ifBlank { "其他" },
            note = note.trim(),
            occurredAt = occurredAt
        )
    )

    suspend fun updateLedgerEntry(entry: LedgerEntryEntity) = ledgerDao.update(entry)

    suspend fun deleteLedgerEntry(id: Long) = ledgerDao.deleteById(id)

    // ------------------------------------------------------------------ 自定义工具

    fun observeCustomTools(): Flow<List<CustomToolEntity>> = customToolDao.observeAll()

    suspend fun getCustomTools(): List<CustomToolEntity> = customToolDao.getEnabled()

    suspend fun getEnabledCustomTools(): List<CustomToolEntity> = customToolDao.getEnabled()

    suspend fun saveCustomTool(tool: CustomToolEntity): Long = customToolDao.insert(tool)

    suspend fun deleteCustomTool(id: Long) = customToolDao.deleteById(id)

    // ------------------------------------------------------------------ MCP

    private val mcpDao = db.mcpServerDao()

    fun observeMcpServers(): Flow<List<McpServerEntity>> = mcpDao.observeAll()

    suspend fun getMcpServers(): List<McpServerEntity> = mcpDao.getAll()

    suspend fun getEnabledMcpServers(): List<McpServerEntity> = mcpDao.getEnabled()

    suspend fun getMcpServer(id: Long): McpServerEntity? = mcpDao.getById(id)

    suspend fun findMcpByCatalogId(catalogId: String): McpServerEntity? = mcpDao.findByCatalogId(catalogId)

    suspend fun saveMcpServer(server: McpServerEntity): Long = mcpDao.insert(server)

    suspend fun deleteMcpServer(id: Long) {
        mcpDao.deleteById(id)
        db.mcpTokenDao().delete(id)
    }

    suspend fun getMcpToken(serverId: Long): com.pocketagent.app.data.local.McpOAuthTokenEntity? =
        db.mcpTokenDao().get(serverId)

    suspend fun saveMcpToken(token: com.pocketagent.app.data.local.McpOAuthTokenEntity) =
        db.mcpTokenDao().upsert(token)

    suspend fun clearMcpToken(serverId: Long) = db.mcpTokenDao().delete(serverId)

    /** 统计指定区间（默认本月）的收支汇总。 */
    suspend fun ledgerSummary(year: Int? = null, month: Int? = null): LedgerSummary {
        val cal = Calendar.getInstance()
        val targetYear = year ?: cal.get(Calendar.YEAR)
        val targetMonth = month ?: (cal.get(Calendar.MONTH) + 1)

        val start = Calendar.getInstance().apply {
            clear()
            set(targetYear, targetMonth - 1, 1, 0, 0, 0)
        }.timeInMillis
        val end = Calendar.getInstance().apply {
            clear()
            set(targetYear, targetMonth - 1, 1, 0, 0, 0)
            add(Calendar.MONTH, 1)
        }.timeInMillis

        val entries = ledgerDao.getBetween(start, end)
        val income = entries.filter { it.type == "income" }.sumOf { it.amount }
        val expense = entries.filter { it.type == "expense" }.sumOf { it.amount }
        val byCategory = entries
            .filter { it.type == "expense" }
            .groupBy { it.category }
            .mapValues { (_, list) -> list.sumOf { it.amount } }
            .toList()
            .sortedByDescending { it.second }

        return LedgerSummary(
            year = targetYear,
            month = targetMonth,
            income = income,
            expense = expense,
            balance = income - expense,
            count = entries.size,
            byCategory = byCategory
        )
    }
}

data class LedgerSummary(
    val year: Int,
    val month: Int,
    val income: Double,
    val expense: Double,
    val balance: Double,
    val count: Int,
    val byCategory: List<Pair<String, Double>>
) {
    fun categoryText(limit: Int = 5): String =
        if (byCategory.isEmpty()) "无支出"
        else byCategory.take(limit).joinToString("、") { (name, amount) -> "$name ¥${"%.2f".format(amount)}" }
}
