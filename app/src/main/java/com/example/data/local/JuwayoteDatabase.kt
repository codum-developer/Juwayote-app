package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import kotlinx.coroutines.flow.Flow

/**
 * Convertisseur Room pour stocker proprement CurrencyCode sous forme de texte SQLite.
 */
class JuwayoteConverters {
    @TypeConverter
    fun fromCurrency(value: CurrencyCode): String = value.name

    @TypeConverter
    fun toCurrency(value: String): CurrencyCode =
        CurrencyCode.entries.firstOrNull { it.name == value } ?: CurrencyCode.CDF
}

@Dao
interface PersonDao {
    @Query("SELECT * FROM entities ORDER BY name ASC")
    fun observeAll(): Flow<List<PersonEntity>>

    @Query("SELECT * FROM entities ORDER BY name ASC")
    suspend fun getAllOnce(): List<PersonEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(entity: PersonEntity): Long

    @Query("SELECT COUNT(*) FROM expenses WHERE entity_id = :entityId")
    suspend fun countLinkedExpenses(entityId: Long): Int

    @Query("DELETE FROM entities WHERE id = :entityId")
    suspend fun deleteById(entityId: Long)

    @Query("DELETE FROM entities")
    suspend fun deleteAll()
}

@Dao
interface ProductDao {
    @Query("SELECT * FROM products ORDER BY name ASC")
    fun observeAll(): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products ORDER BY name ASC")
    suspend fun getAllOnce(): List<ProductEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(product: ProductEntity): Long

    @Query("SELECT COUNT(*) FROM expenses WHERE product_id = :productId")
    suspend fun countLinkedExpenses(productId: Long): Int

    @Query("DELETE FROM products WHERE id = :productId")
    suspend fun deleteById(productId: Long)

    @Query("DELETE FROM products")
    suspend fun deleteAll()
}

@Dao
interface ExpenseDao {
    @Query(
        """
        SELECT e.id, e.amount, e.currency, e.entity_id AS entityId, p.name AS entityName,
               e.product_id AS productId, pr.name AS productName, e.timestamp, e.note
        FROM expenses e
        INNER JOIN entities p ON e.entity_id = p.id
        INNER JOIN products pr ON e.product_id = pr.id
        ORDER BY e.timestamp DESC
        """
    )
    fun observeAllWithDetails(): Flow<List<ExpenseWithDetails>>

    @Query("SELECT * FROM expenses ORDER BY timestamp ASC")
    suspend fun getAllOnce(): List<ExpenseEntity>

    @Query("SELECT * FROM expenses WHERE timestamp BETWEEN :startMillis AND :endMillis ORDER BY timestamp DESC")
    suspend fun getPeriodOnce(startMillis: Long, endMillis: Long): List<ExpenseEntity>

    @Query(
        """
        SELECT e.id, e.amount, e.currency, e.entity_id AS entityId, p.name AS entityName,
               e.product_id AS productId, pr.name AS productName, e.timestamp, e.note
        FROM expenses e
        INNER JOIN entities p ON e.entity_id = p.id
        INNER JOIN products pr ON e.product_id = pr.id
        WHERE e.entity_id = :entityId AND e.timestamp BETWEEN :startMillis AND :endMillis
        ORDER BY e.timestamp DESC
        """
    )
    suspend fun getDetailsForEntityInPeriod(
        entityId: Long,
        startMillis: Long,
        endMillis: Long
    ): List<ExpenseWithDetails>

    @Query(
        """
        SELECT e.id, e.amount, e.currency, e.entity_id AS entityId, p.name AS entityName,
               e.product_id AS productId, pr.name AS productName, e.timestamp, e.note
        FROM expenses e
        INNER JOIN entities p ON e.entity_id = p.id
        INNER JOIN products pr ON e.product_id = pr.id
        WHERE e.product_id = :productId AND e.timestamp BETWEEN :startMillis AND :endMillis
        ORDER BY e.timestamp DESC
        """
    )
    suspend fun getDetailsForProductInPeriod(
        productId: Long,
        startMillis: Long,
        endMillis: Long
    ): List<ExpenseWithDetails>

    @Query("SELECT COUNT(*) FROM expenses")
    suspend fun countAll(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(expense: ExpenseEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(expenses: List<ExpenseEntity>)

    @Query("DELETE FROM expenses WHERE id = :expenseId")
    suspend fun deleteById(expenseId: Long)

    @Query("DELETE FROM expenses")
    suspend fun deleteAll()

    // Classement par entité sur la période avec consolidation des devises en FC
    @Query(
        """
        SELECT p.id, p.name,
            COALESCE(SUM(CASE WHEN e.currency = 'CDF' THEN e.amount ELSE 0.0 END), 0.0) AS totalCdf,
            COALESCE(SUM(CASE WHEN e.currency = 'USD' THEN e.amount ELSE 0.0 END), 0.0) AS totalUsd,
            COALESCE(SUM(CASE WHEN e.currency = 'CDF' THEN e.amount ELSE e.amount * :usdToCdfRate END), 0.0) AS consolidatedInCdf,
            COUNT(e.id) AS count
        FROM entities p
        INNER JOIN expenses e ON e.entity_id = p.id
        WHERE e.timestamp BETWEEN :startMillis AND :endMillis
        GROUP BY p.id, p.name
        ORDER BY consolidatedInCdf DESC
        """
    )
    suspend fun getEntityRanking(
        startMillis: Long,
        endMillis: Long,
        usdToCdfRate: Double
    ): List<RankingRow>

    // Classement par produit/motif sur la période avec consolidation des devises en FC
    @Query(
        """
        SELECT pr.id, pr.name,
            COALESCE(SUM(CASE WHEN e.currency = 'CDF' THEN e.amount ELSE 0.0 END), 0.0) AS totalCdf,
            COALESCE(SUM(CASE WHEN e.currency = 'USD' THEN e.amount ELSE 0.0 END), 0.0) AS totalUsd,
            COALESCE(SUM(CASE WHEN e.currency = 'CDF' THEN e.amount ELSE e.amount * :usdToCdfRate END), 0.0) AS consolidatedInCdf,
            COUNT(e.id) AS count
        FROM products pr
        INNER JOIN expenses e ON e.product_id = pr.id
        WHERE e.timestamp BETWEEN :startMillis AND :endMillis
        GROUP BY pr.id, pr.name
        ORDER BY consolidatedInCdf DESC
        """
    )
    suspend fun getProductRanking(
        startMillis: Long,
        endMillis: Long,
        usdToCdfRate: Double
    ): List<RankingRow>

    // Agrégation journalière locale pour le graphique comparatif et l'identification du jour record
    @Query(
        """
        SELECT strftime('%Y-%m-%d', e.timestamp / 1000, 'unixepoch', 'localtime') AS dayKey,
            COALESCE(SUM(CASE WHEN e.currency = 'CDF' THEN e.amount ELSE 0.0 END), 0.0) AS totalCdf,
            COALESCE(SUM(CASE WHEN e.currency = 'USD' THEN e.amount ELSE 0.0 END), 0.0) AS totalUsd,
            COALESCE(SUM(CASE WHEN e.currency = 'CDF' THEN e.amount ELSE e.amount * :usdToCdfRate END), 0.0) AS consolidatedInCdf
        FROM expenses e
        WHERE e.timestamp BETWEEN :startMillis AND :endMillis
        GROUP BY dayKey
        ORDER BY dayKey ASC
        """
    )
    suspend fun getDailyTotals(
        startMillis: Long,
        endMillis: Long,
        usdToCdfRate: Double
    ): List<DailyTotalRow>
}

/**
 * Base Room SQLite locale configurée en mode WAL (Write-Ahead Logging) pour supporter
 * de très grands volumes de données (1 Go+ selon l'espace disponible sur l'appareil).
 */
@Database(
    entities = [PersonEntity::class, ProductEntity::class, ExpenseEntity::class],
    version = 1,
    exportSchema = true
)
@TypeConverters(JuwayoteConverters::class)
abstract class JuwayoteDatabase : RoomDatabase() {
    abstract fun personDao(): PersonDao
    abstract fun productDao(): ProductDao
    abstract fun expenseDao(): ExpenseDao

    companion object {
        @Volatile
        private var INSTANCE: JuwayoteDatabase? = null

        fun getInstance(context: Context): JuwayoteDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    JuwayoteDatabase::class.java,
                    "juwayote_offline.db"
                )
                    .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
