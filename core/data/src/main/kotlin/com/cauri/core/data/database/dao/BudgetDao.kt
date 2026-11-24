package com.cauri.core.data.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.cauri.core.data.database.entity.BudgetCategoryEntity
import com.cauri.core.data.database.entity.BudgetEntity
import com.cauri.core.data.database.entity.IgnoredBudgetSuggestionEntity
import com.cauri.core.data.service.CategorySpend
import java.time.Instant
import kotlinx.coroutines.flow.Flow

// The expenses counted since :since, each with its top-level category or none.
private const val SPENDING =
    "SELECT COALESCE(categories.parentId, transactions.categoryId) AS categoryId, amount, occurredAt " +
        "FROM transactions LEFT JOIN categories ON categories.id = transactions.categoryId " +
        "WHERE type = 'EXPENSE' AND transactions.status IN ('DETECTED', 'CONFIRMED') AND amount > 0 " +
        "AND occurredAt >= :since"

/** The budgets, their categories, and the spending they follow and are suggested from. */
// One function per read and write of the budgets, their categories and the suggestions ignored.
@Suppress("TooManyFunctions")
@Dao
internal interface BudgetDao {
    /** Every budget, in the order they were created, again after each change. */
    @Query("SELECT * FROM budgets ORDER BY createdAt, id")
    fun observeAll(): Flow<List<BudgetEntity>>

    /** The categories of every budget, again after each change. */
    @Query("SELECT * FROM budget_categories")
    fun observeCategories(): Flow<List<BudgetCategoryEntity>>

    @Query("SELECT * FROM budgets WHERE id = :id")
    suspend fun get(id: Long): BudgetEntity?

    @Insert
    suspend fun insert(budget: BudgetEntity): Long

    @Update
    suspend fun update(budget: BudgetEntity)

    @Query("DELETE FROM budgets WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM budget_categories WHERE budgetId = :budgetId")
    suspend fun deleteCategories(budgetId: Long)

    // A category chosen for this budget leaves the one it was in.
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategories(categories: List<BudgetCategoryEntity>)

    /** Saves [budget] (inserted when its id is 0) with exactly [categoryIds], taken from other budgets; its id. */
    @Transaction
    suspend fun save(budget: BudgetEntity, categoryIds: List<Long>): Long {
        val id = if (budget.id == 0L) insert(budget) else budget.id.also { update(budget) }
        deleteCategories(id)
        insertCategories(categoryIds.map { BudgetCategoryEntity(categoryId = it, budgetId = id) })
        return id
    }

    @Query("UPDATE budgets SET alertedAt = :at WHERE id = :id")
    suspend fun setAlertedAt(id: Long, at: Instant)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun ignore(suggestion: IgnoredBudgetSuggestionEntity)

    @Query("SELECT categoryId FROM ignored_budget_suggestions")
    suspend fun getIgnored(): List<Long>

    /**
     * The expenses counted since [since], of every account: confirmed or waiting, never set aside nor merged, and the
     * cards still at 0 left out; each with its category, a sub-category's parent, or none.
     */
    @Query(SPENDING)
    suspend fun getSpending(since: Instant): List<CategorySpend>

    /** [getSpending], again after each change of the transactions. */
    @Query(SPENDING)
    fun observeSpending(since: Instant): Flow<List<CategorySpend>>

    /** When the first transaction counted happened; `null` before the first. */
    @Query("SELECT MIN(occurredAt) FROM transactions WHERE status IN ('DETECTED', 'CONFIRMED') AND amount > 0")
    suspend fun getFirstTransactionAt(): Instant?
}
