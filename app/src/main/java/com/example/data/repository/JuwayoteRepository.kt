package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.backup.BackupSummary
import com.example.data.backup.JsonBackupManager
import com.example.data.backup.JuwayoteBackupPayload
import com.example.data.backup.RestoreMode
import com.example.data.local.*
import kotlinx.coroutines.flow.Flow

/**
 * Synthèse d'une période (mensuelle par défaut ou personnalisée) pour l'écran Rapports et le PDF.
 */
data class PeriodReportData(
    val startMillis: Long,
    val endMillis: Long,
    val totalCdf: Double,
    val totalUsd: Double,
    val consolidatedTotalCdf: Double,
    val entityRankings: List<RankingRow>,
    val productRankings: List<RankingRow>,
    val dailyTotals: List<DailyTotalRow>,
    val recordDay: DailyTotalRow?
)

/**
 * Source unique de vérité (Single Source of Truth) en architecture Offline-First.
 * Centralise toutes les lectures/écritures Room et les opérations de sauvegarde/restauration.
 */
class JuwayoteRepository(
    private val db: JuwayoteDatabase,
    private val jsonBackupManager: JsonBackupManager = JsonBackupManager()
) {
    private val personDao = db.personDao()
    private val productDao = db.productDao()
    private val expenseDao = db.expenseDao()

    fun observeEntities(): Flow<List<PersonEntity>> = personDao.observeAll()
    fun observeProducts(): Flow<List<ProductEntity>> = productDao.observeAll()
    fun observeAllExpenses(): Flow<List<ExpenseWithDetails>> = expenseDao.observeAllWithDetails()

    suspend fun addEntity(name: String): Long =
        personDao.insert(PersonEntity(name = name.trim()))

    suspend fun addProduct(name: String): Long =
        productDao.insert(ProductEntity(name = name.trim()))

    suspend fun addExpense(
        amount: Double,
        currency: CurrencyCode,
        entityId: Long,
        productId: Long,
        timestamp: Long,
        note: String
    ): Long = expenseDao.insert(
        ExpenseEntity(
            amount = amount,
            currency = currency,
            entityId = entityId,
            productId = productId,
            timestamp = timestamp,
            note = note.trim()
        )
    )

    suspend fun deleteExpense(expenseId: Long) = expenseDao.deleteById(expenseId)

    suspend fun countExpensesForEntity(entityId: Long): Int =
        personDao.countLinkedExpenses(entityId)

    suspend fun deleteEntityAndLinkedData(entityId: Long) =
        personDao.deleteById(entityId)

    suspend fun countExpensesForProduct(productId: Long): Int =
        productDao.countLinkedExpenses(productId)

    suspend fun deleteProductAndLinkedData(productId: Long) =
        productDao.deleteById(productId)

    suspend fun buildPeriodReport(
        startMillis: Long,
        endMillis: Long,
        usdToCdfRate: Double
    ): PeriodReportData {
        val expenses = expenseDao.getPeriodOnce(startMillis, endMillis)
        val totalCdf = expenses.filter { it.currency == CurrencyCode.CDF }.sumOf { it.amount }
        val totalUsd = expenses.filter { it.currency == CurrencyCode.USD }.sumOf { it.amount }
        val consolidatedTotal = totalCdf + (totalUsd * usdToCdfRate)

        val entityRankings = expenseDao.getEntityRanking(startMillis, endMillis, usdToCdfRate)
        val productRankings = expenseDao.getProductRanking(startMillis, endMillis, usdToCdfRate)
        val dailyTotals = expenseDao.getDailyTotals(startMillis, endMillis, usdToCdfRate)
        val recordDay = dailyTotals.maxByOrNull { it.consolidatedInCdf }

        return PeriodReportData(
            startMillis = startMillis,
            endMillis = endMillis,
            totalCdf = totalCdf,
            totalUsd = totalUsd,
            consolidatedTotalCdf = consolidatedTotal,
            entityRankings = entityRankings,
            productRankings = productRankings,
            dailyTotals = dailyTotals,
            recordDay = recordDay
        )
    }

    suspend fun getEntityExpensesForPeriod(
        entityId: Long,
        startMillis: Long,
        endMillis: Long
    ): List<ExpenseWithDetails> =
        expenseDao.getDetailsForEntityInPeriod(entityId, startMillis, endMillis)

    suspend fun getProductExpensesForPeriod(
        productId: Long,
        startMillis: Long,
        endMillis: Long
    ): List<ExpenseWithDetails> =
        expenseDao.getDetailsForProductInPeriod(productId, startMillis, endMillis)

    suspend fun exportLocalBackupPayload(
        usdToCdfRate: Double,
        deviceId: String = "",
        deviceName: String = "",
        updatedAt: Long = System.currentTimeMillis()
    ): JuwayoteBackupPayload {
        return JuwayoteBackupPayload(
            exportedAt = updatedAt,
            updatedAt = updatedAt,
            deviceId = deviceId,
            deviceName = deviceName,
            usdToCdfRate = usdToCdfRate,
            entities = personDao.getAllOnce(),
            products = productDao.getAllOnce(),
            expenses = expenseDao.getAllOnce()
        )
    }

    suspend fun getLocalDataSignature(usdToCdfRate: Double): String {
        val payload = exportLocalBackupPayload(usdToCdfRate)
        return jsonBackupManager.computeSignature(payload)
    }

    suspend fun hasLocalExpenses(): Boolean = expenseDao.countAll() > 0

    /**
     * Restaure une sauvegarde (locale JSON ou Firebase) en mode FUSIONNER ou REMPLACER
     * dans une transaction SQLite atomique pour garantir l'intégrité référentielle.
     */
    suspend fun restoreFromBackup(summary: BackupSummary, mode: RestoreMode) {
        val payload = summary.payload
        db.withTransaction {
            if (mode == RestoreMode.REPLACE) {
                expenseDao.deleteAll()
                personDao.deleteAll()
                productDao.deleteAll()
            }

            val existingEntities = personDao.getAllOnce().associateBy { it.name.lowercase() }.toMutableMap()
            val entityIdMap = mutableMapOf<Long, Long>()
            for (entity in payload.entities) {
                val key = entity.name.lowercase()
                val targetId = existingEntities[key]?.id ?: run {
                    val insertedId = personDao.insert(PersonEntity(name = entity.name, createdAt = entity.createdAt))
                    val refreshed = personDao.getAllOnce().first { it.name.equals(entity.name, ignoreCase = true) }
                    existingEntities[key] = refreshed
                    if (insertedId > 0) insertedId else refreshed.id
                }
                entityIdMap[entity.id] = targetId
            }

            val existingProducts = productDao.getAllOnce().associateBy { it.name.lowercase() }.toMutableMap()
            val productIdMap = mutableMapOf<Long, Long>()
            for (product in payload.products) {
                val key = product.name.lowercase()
                val targetId = existingProducts[key]?.id ?: run {
                    val insertedId = productDao.insert(ProductEntity(name = product.name, createdAt = product.createdAt))
                    val refreshed = productDao.getAllOnce().first { it.name.equals(product.name, ignoreCase = true) }
                    existingProducts[key] = refreshed
                    if (insertedId > 0) insertedId else refreshed.id
                }
                productIdMap[product.id] = targetId
            }

            val existingSignatures = if (mode == RestoreMode.MERGE) {
                expenseDao.getAllOnce().map { "${it.timestamp}|${it.amount}|${it.currency}|${it.note}" }.toHashSet()
            } else {
                emptySet()
            }

            val expensesToInsert = payload.expenses.mapNotNull { exp ->
                val mappedEntityId = entityIdMap[exp.entityId] ?: return@mapNotNull null
                val mappedProductId = productIdMap[exp.productId] ?: return@mapNotNull null
                val sig = "${exp.timestamp}|${exp.amount}|${exp.currency}|${exp.note}"
                if (mode == RestoreMode.MERGE && existingSignatures.contains(sig)) {
                    null
                } else {
                    ExpenseEntity(
                        amount = exp.amount,
                        currency = exp.currency,
                        entityId = mappedEntityId,
                        productId = mappedProductId,
                        timestamp = exp.timestamp,
                        note = exp.note
                    )
                }
            }
            if (expensesToInsert.isNotEmpty()) {
                expenseDao.insertAll(expensesToInsert)
            }
        }
    }
}
