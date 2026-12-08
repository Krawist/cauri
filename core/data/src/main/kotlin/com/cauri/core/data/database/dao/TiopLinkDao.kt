package com.cauri.core.data.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.cauri.core.data.database.entity.TiopLinkEntity
import com.cauri.core.data.database.entity.TransactionEntity
import com.cauri.core.data.database.entity.TransactionStatus
import com.cauri.core.data.database.entity.TransactionType
import java.time.Instant

/** The expenses shared with the Tiop app (CAU-59). */
@Dao
internal interface TiopLinkDao {
    @Insert
    suspend fun insertTransaction(transaction: TransactionEntity): Long

    @Update
    suspend fun updateTransaction(transaction: TransactionEntity)

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun getTransaction(id: Long): TransactionEntity?

    @Insert
    suspend fun insert(link: TiopLinkEntity)

    @Update
    suspend fun update(link: TiopLinkEntity)

    @Query("SELECT * FROM tiop_links WHERE transactionId = :transactionId")
    suspend fun getByTransaction(transactionId: Long): TiopLinkEntity?

    @Query("SELECT * FROM tiop_links WHERE reference = :reference")
    suspend fun getByReference(reference: String): TiopLinkEntity?

    /**
     * Saves [transaction], the expense Tiop sent with [reference], all or none. The expense Tiop sent before with the
     * same reference is replaced while it waits for the user; once the user answered it, nothing changes.
     */
    @Transaction
    suspend fun savePending(transaction: TransactionEntity, reference: String) {
        val former = getByReference(reference)?.let { getTransaction(it.transactionId) }
        when {
            former == null -> {
                val id = insertTransaction(transaction)
                insert(TiopLinkEntity(transactionId = id, reference = reference, mealId = null))
            }
            // The user's answer wins over a second tap in Tiop.
            former.status == TransactionStatus.DETECTED -> updateTransaction(transaction.copy(id = former.id))
            else -> Unit
        }
    }

    /**
     * Links the meal [mealId] of Tiop to the expense [transactionId], or unlinks it for a `null`, and returns whether
     * that expense exists.
     */
    @Transaction
    suspend fun linkMeal(transactionId: Long, mealId: String?): Boolean {
        val expense = getTransaction(transactionId)?.takeIf { it.type == TransactionType.EXPENSE }
        expense?.let {
            getByTransaction(transactionId)?.let { update(it.copy(mealId = mealId)) }
                ?: insert(TiopLinkEntity(transactionId = transactionId, reference = null, mealId = mealId))
        }
        return expense != null
    }

    /**
     * The expenses with a category, waiting or confirmed, made at or after [since], the oldest first. The card of a
     * visit is left out until the user says what was spent.
     */
    @Query(
        "SELECT t.id AS transactionId, t.amount, t.proposedAmount, t.occurredAt, t.counterparty, " +
            "places.name AS placeName, t.categoryId, tiop_links.reference, tiop_links.mealId " +
            "FROM transactions AS t LEFT JOIN places ON places.id = t.placeId " +
            "LEFT JOIN tiop_links ON tiop_links.transactionId = t.id " +
            "WHERE t.type = 'EXPENSE' AND t.status IN ('DETECTED', 'CONFIRMED') AND t.categoryId IS NOT NULL " +
            "AND NOT (t.origin = 'VISIT' AND t.status = 'DETECTED') AND t.occurredAt >= :since " +
            "ORDER BY t.occurredAt, t.id",
    )
    suspend fun getExpensesSince(since: Instant): List<ExpenseForTiop>
}
