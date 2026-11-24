package com.cauri.feature.insights.budgets

import com.cauri.core.data.model.Budget
import com.cauri.core.data.model.BudgetsOverview
import com.cauri.core.data.model.Category
import java.time.YearMonth

/**
 * What « Budgets » shows.
 *
 * @property month The current month.
 * @property overview Where the budgets stand; `null` until read.
 * @property categories The top-level expense categories a budget may cover, in the user's order.
 * @property budgetOf The budget covering each category, by category; none for a category outside any budget.
 * @property draft The budget open in its sheet; `null` when the sheet is closed.
 */
internal data class BudgetsUiState(
    val month: YearMonth,
    val overview: BudgetsOverview? = null,
    val categories: List<Category> = emptyList(),
    val budgetOf: Map<Long, Budget> = emptyMap(),
    val draft: BudgetDraft? = null,
)
