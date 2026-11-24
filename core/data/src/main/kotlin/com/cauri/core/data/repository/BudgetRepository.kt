package com.cauri.core.data.repository

import com.cauri.core.data.model.Budget
import com.cauri.core.data.model.BudgetPeriod
import com.cauri.core.data.model.BudgetProgress
import com.cauri.core.data.model.BudgetSuggestion
import com.cauri.core.data.model.BudgetsOverview
import kotlinx.coroutines.flow.Flow

/** The budgets of the user, each covering some expense categories, and those Cauri suggests from real spending. */
interface BudgetRepository {
    /** The budgets, in the order they were created, again after each change. */
    val budgets: Flow<List<Budget>>

    /** Where the budgets stand today, again after each change of the budgets or of the transactions. */
    val overview: Flow<BudgetsOverview>

    /**
     * The budgets to tell the user about now, again after each change: their alert on, 80 % of them spent, and not told
     * yet in their period ([markAlerted]).
     */
    val alerts: Flow<List<BudgetProgress>>

    /**
     * The budgets Cauri suggests, by name of category, after four weeks of history: one for each top-level expense
     * category spent on twice at least, in no budget and never ignored.
     */
    suspend fun suggestions(): List<BudgetSuggestion>

    /**
     * What Cauri suggests for a budget of [categoryIds] each [period]: what they cost over the last six weeks, brought
     * to the period; `null` before four weeks of history or when none was spent on twice.
     */
    suspend fun suggest(categoryIds: Set<Long>, period: BudgetPeriod): Long?

    /**
     * Saves [budget], a new one when its id is 0, its categories leaving the budgets they were in, next to the amount
     * Cauri [suggested] (`null` when typed alone); its id.
     */
    suspend fun save(budget: Budget, suggested: Long?): Long

    /** Deletes the budget [id]: its categories go back outside any budget. */
    suspend fun delete(id: Long)

    /** Ignores the suggestion for [categoryId]: Cauri suggests none again for it. */
    suspend fun ignore(categoryId: Long)

    /** Keeps that Cauri told the user, now, that 80 % of the budget [id] is spent. */
    suspend fun markAlerted(id: Long)
}
