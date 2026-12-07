package com.example.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Devises supportées par Juwayote : Franc congolais (FC / CDF) et Dollar américain (USD).
 */
enum class CurrencyCode(val symbol: String, val label: String) {
    CDF("FC", "Franc congolais (FC)"),
    USD("USD", "Dollar américain (USD)")
}

/**
 * Entité représentant une personne ou un bénéficiaire qui prend ou dépense l'argent.
 */
@Entity(
    tableName = "entities",
    indices = [Index(value = ["name"], unique = true)]
)
data class PersonEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * Produit ou motif de dépense (ex. : Transport, Alimentation, Scolarité, Loyer).
 */
@Entity(
    tableName = "products",
    indices = [Index(value = ["name"], unique = true)]
)
data class ProductEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * Sortie d'argent enregistrée localement en mode Offline-First.
 * Les clés étrangères utilisent ON DELETE CASCADE afin que la suppression d'une entité
 * ou d'un produit (protégée par PIN + double confirmation) supprime aussi ses dépenses associées.
 */
@Entity(
    tableName = "expenses",
    foreignKeys = [
        ForeignKey(
            entity = PersonEntity::class,
            parentColumns = ["id"],
            childColumns = ["entity_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = ProductEntity::class,
            parentColumns = ["id"],
            childColumns = ["product_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["entity_id"]),
        Index(value = ["product_id"]),
        Index(value = ["timestamp"]),
        Index(value = ["currency", "timestamp"])
    ]
)
data class ExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val amount: Double,
    val currency: CurrencyCode,
    @ColumnInfo(name = "entity_id") val entityId: Long,
    @ColumnInfo(name = "product_id") val productId: Long,
    val timestamp: Long,
    val note: String = ""
)

/**
 * Projection enrichie pour afficher chaque dépense avec les noms lisibles de l'entité et du motif.
 */
data class ExpenseWithDetails(
    val id: Long,
    val amount: Double,
    val currency: CurrencyCode,
    val entityId: Long,
    val entityName: String,
    val productId: Long,
    val productName: String,
    val timestamp: Long,
    val note: String
)

/**
 * Ligne de classement agrégé (par entité ou par produit/motif) avec totaux FC, USD et consolidé en FC.
 */
data class RankingRow(
    val id: Long,
    val name: String,
    val totalCdf: Double,
    val totalUsd: Double,
    val consolidatedInCdf: Double,
    val count: Int
)

/**
 * Total journalier utilisé pour le graphique comparatif et la détection du jour record.
 */
data class DailyTotalRow(
    val dayKey: String,
    val totalCdf: Double,
    val totalUsd: Double,
    val consolidatedInCdf: Double
)
