package com.example.data.backup

import com.example.data.local.CurrencyCode
import com.example.data.local.ExpenseEntity
import com.example.data.local.PersonEntity
import com.example.data.local.ProductEntity
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

/**
 * Charge utile complète d'une sauvegarde Juwayote (locale JSON ou Google Drive appDataFolder).
 */
data class JuwayoteBackupPayload(
    val app: String = "Juwayote",
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val exportedAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val deviceId: String = "",
    val deviceName: String = "",
    val usdToCdfRate: Double = 2850.0,
    val entities: List<PersonEntity>,
    val products: List<ProductEntity>,
    val expenses: List<ExpenseEntity>
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 2
    }
}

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
 * Sérialisation, validation stricte de schéma et calcul d'empreinte SHA-256
 * sans dépendance externe grâce à org.json.
 */
class JsonBackupManager {

    fun serialize(payload: JuwayoteBackupPayload): String {
        val root = JSONObject().apply {
            put("app", payload.app)
            put("schemaVersion", payload.schemaVersion)
            put("exportedAt", payload.exportedAt)
            put("updatedAt", payload.updatedAt)
            put("deviceId", payload.deviceId)
            put("deviceName", payload.deviceName)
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

    /**
     * Analyse et valide strictement la structure JSON avant toute injection dans Room
     * pour éviter qu'un fichier corrompu ou d'une version future incompatible n'altère l'app.
     */
    fun parseAndSummarize(rawJson: String): BackupSummary {
        val root = JSONObject(rawJson)

        val appName = root.optString("app", "")
        if (appName != "Juwayote") {
            throw IllegalArgumentException("Ce fichier n'est pas une sauvegarde Juwayote valide.")
        }

        val schemaVersion = root.optInt("schemaVersion", -1)
        if (schemaVersion !in 1..JuwayoteBackupPayload.CURRENT_SCHEMA_VERSION) {
            throw IllegalArgumentException(
                "Version de sauvegarde non supportée (v$schemaVersion). Mets à jour Juwayote avant de restaurer."
            )
        }

        val rate = root.optDouble("usdToCdfRate", 2850.0)
        if (rate.isNaN() || rate.isInfinite() || rate <= 0.0) {
            throw IllegalArgumentException("Taux de change invalide dans la sauvegarde.")
        }

        val entitiesArr = root.optJSONArray("entities")
            ?: throw IllegalArgumentException("Liste des entités manquante dans la sauvegarde.")
        val productsArr = root.optJSONArray("products")
            ?: throw IllegalArgumentException("Liste des motifs manquante dans la sauvegarde.")
        val expensesArr = root.optJSONArray("expenses")
            ?: throw IllegalArgumentException("Liste des dépenses manquante dans la sauvegarde.")

        val entities = buildList {
            for (i in 0 until entitiesArr.length()) {
                val obj = entitiesArr.getJSONObject(i)
                val name = obj.optString("name", "").trim()
                if (name.isEmpty()) {
                    throw IllegalArgumentException("Une entité possède un nom vide.")
                }
                add(
                    PersonEntity(
                        id = obj.optLong("id", 0L),
                        name = name,
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                    )
                )
            }
        }
        val validEntityIds = entities.map { it.id }.toHashSet()

        val products = buildList {
            for (i in 0 until productsArr.length()) {
                val obj = productsArr.getJSONObject(i)
                val name = obj.optString("name", "").trim()
                if (name.isEmpty()) {
                    throw IllegalArgumentException("Un produit/motif possède un nom vide.")
                }
                add(
                    ProductEntity(
                        id = obj.optLong("id", 0L),
                        name = name,
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                    )
                )
            }
        }
        val validProductIds = products.map { it.id }.toHashSet()

        val expenses = buildList {
            for (i in 0 until expensesArr.length()) {
                val obj = expensesArr.getJSONObject(i)
                val amount = obj.getDouble("amount")
                if (amount.isNaN() || amount.isInfinite() || amount <= 0.0) {
                    throw IllegalArgumentException("Montant de dépense invalide dans la sauvegarde.")
                }
                val currName = obj.optString("currency", "")
                val currency = CurrencyCode.entries.firstOrNull { it.name == currName }
                    ?: throw IllegalArgumentException("Devise inconnue dans la sauvegarde : $currName")
                val entityId = obj.getLong("entityId")
                val productId = obj.getLong("productId")
                if (entityId !in validEntityIds || productId !in validProductIds) {
                    throw IllegalArgumentException("Référence entité/motif incohérente dans la sauvegarde.")
                }
                val timestamp = obj.getLong("timestamp")
                if (timestamp <= 0L) {
                    throw IllegalArgumentException("Horodatage de dépense invalide dans la sauvegarde.")
                }
                add(
                    ExpenseEntity(
                        id = obj.optLong("id", 0L),
                        amount = amount,
                        currency = currency,
                        entityId = entityId,
                        productId = productId,
                        timestamp = timestamp,
                        note = obj.optString("note", "")
                    )
                )
            }
        }

        val exportedAt = root.optLong("exportedAt", System.currentTimeMillis())
        val updatedAt = root.optLong("updatedAt", exportedAt)
        val payload = JuwayoteBackupPayload(
            app = appName,
            schemaVersion = schemaVersion,
            exportedAt = exportedAt,
            updatedAt = updatedAt,
            deviceId = root.optString("deviceId", ""),
            deviceName = root.optString("deviceName", ""),
            usdToCdfRate = rate,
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
