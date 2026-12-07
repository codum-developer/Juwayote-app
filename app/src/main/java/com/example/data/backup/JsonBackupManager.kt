package com.example.data.backup

import com.example.data.local.CurrencyCode
import com.example.data.local.ExpenseEntity
import com.example.data.local.PersonEntity
import com.example.data.local.ProductEntity
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

/**
 * Charge utile complète d'une sauvegarde Juwayote (locale JSON ou restaurée depuis le Cloud).
 */
data class JuwayoteBackupPayload(
    val app: String = "Juwayote",
    val schemaVersion: Int = 1,
    val exportedAt: Long = System.currentTimeMillis(),
    val usdToCdfRate: Double = 2850.0,
    val entities: List<PersonEntity>,
    val products: List<ProductEntity>,
    val expenses: List<ExpenseEntity>
)

data class BackupSummary(
    val payload: JuwayoteBackupPayload,
    val entityCount: Int,
    val productCount: Int,
    val expenseCount: Int,
    val totalCdf: Double,
    val totalUsd: Double,
    val minTimestamp: Long?,
    val maxTimestamp: Long?,
    val contentSignature: String
)

enum class RestoreMode {
    MERGE,
    REPLACE
}

/**
 * Sérialisation et analyse JSON locale sans dépendance externe grâce à org.json.
 */
class JsonBackupManager {

    fun serialize(payload: JuwayoteBackupPayload): String {
        val root = JSONObject().apply {
            put("app", payload.app)
            put("schemaVersion", payload.schemaVersion)
            put("exportedAt", payload.exportedAt)
            put("usdToCdfRate", payload.usdToCdfRate)

            put("entities", JSONArray().apply {
                payload.entities.forEach { entity ->
                    put(JSONObject().apply {
                        put("id", entity.id)
                        put("name", entity.name)
                        put("createdAt", entity.createdAt)
                    })
                }
            })

            put("products", JSONArray().apply {
                payload.products.forEach { product ->
                    put(JSONObject().apply {
                        put("id", product.id)
                        put("name", product.name)
                        put("createdAt", product.createdAt)
                    })
                }
            })

            put("expenses", JSONArray().apply {
                payload.expenses.forEach { exp ->
                    put(JSONObject().apply {
                        put("id", exp.id)
                        put("amount", exp.amount)
                        put("currency", exp.currency.name)
                        put("entityId", exp.entityId)
                        put("productId", exp.productId)
                        put("timestamp", exp.timestamp)
                        put("note", exp.note)
                    })
                }
            })
        }
        return root.toString(2)
    }

    fun parseAndSummarize(rawJson: String): BackupSummary {
        val root = JSONObject(rawJson)
        val entitiesArr = root.optJSONArray("entities") ?: JSONArray()
        val productsArr = root.optJSONArray("products") ?: JSONArray()
        val expensesArr = root.optJSONArray("expenses") ?: JSONArray()

        val entities = buildList {
            for (i in 0 until entitiesArr.length()) {
                val obj = entitiesArr.getJSONObject(i)
                add(
                    PersonEntity(
                        id = obj.optLong("id", 0L),
                        name = obj.getString("name"),
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                    )
                )
            }
        }

        val products = buildList {
            for (i in 0 until productsArr.length()) {
                val obj = productsArr.getJSONObject(i)
                add(
                    ProductEntity(
                        id = obj.optLong("id", 0L),
                        name = obj.getString("name"),
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                    )
                )
            }
        }

        val expenses = buildList {
            for (i in 0 until expensesArr.length()) {
                val obj = expensesArr.getJSONObject(i)
                val currName = obj.optString("currency", CurrencyCode.CDF.name)
                val currency = CurrencyCode.entries.firstOrNull { it.name == currName } ?: CurrencyCode.CDF
                add(
                    ExpenseEntity(
                        id = obj.optLong("id", 0L),
                        amount = obj.getDouble("amount"),
                        currency = currency,
                        entityId = obj.getLong("entityId"),
                        productId = obj.getLong("productId"),
                        timestamp = obj.getLong("timestamp"),
                        note = obj.optString("note", "")
                    )
                )
            }
        }

        val payload = JuwayoteBackupPayload(
            app = root.optString("app", "Juwayote"),
            schemaVersion = root.optInt("schemaVersion", 1),
            exportedAt = root.optLong("exportedAt", System.currentTimeMillis()),
            usdToCdfRate = root.optDouble("usdToCdfRate", 2850.0),
            entities = entities,
            products = products,
            expenses = expenses
        )

        return summarizePayload(payload)
    }

    fun summarizePayload(payload: JuwayoteBackupPayload): BackupSummary {
        val totalCdf = payload.expenses.filter { it.currency == CurrencyCode.CDF }.sumOf { it.amount }
        val totalUsd = payload.expenses.filter { it.currency == CurrencyCode.USD }.sumOf { it.amount }
        val minTs = payload.expenses.minOfOrNull { it.timestamp }
        val maxTs = payload.expenses.maxOfOrNull { it.timestamp }

        return BackupSummary(
            payload = payload,
            entityCount = payload.entities.size,
            productCount = payload.products.size,
            expenseCount = payload.expenses.size,
            totalCdf = totalCdf,
            totalUsd = totalUsd,
            minTimestamp = minTs,
            maxTimestamp = maxTs,
            contentSignature = computeSignature(payload)
        )
    }

    /**
     * Calcule une empreinte SHA-256 déterministe du jeu de données afin de vérifier
     * si une sauvegarde Cloud est déjà identique aux données présentes localement.
     */
    fun computeSignature(payload: JuwayoteBackupPayload): String {
        val canonical = buildString {
            payload.entities.sortedBy { it.name.lowercase() }.forEach { append("E:${it.name};") }
            payload.products.sortedBy { it.name.lowercase() }.forEach { append("P:${it.name};") }
            payload.expenses
                .sortedWith(compareBy({ it.timestamp }, { it.amount }, { it.currency.name }, { it.note }))
                .forEach { append("X:${it.timestamp}|${it.amount}|${it.currency.name}|${it.note};") }
        }
        val digest = MessageDigest.getInstance("SHA-256").digest(canonical.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
