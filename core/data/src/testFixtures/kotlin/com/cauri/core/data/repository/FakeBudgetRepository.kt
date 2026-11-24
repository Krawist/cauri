package com.cauri.core.data.repository

import com.cauri.core.data.model.Budget
import com.cauri.core.data.model.BudgetPeriod
import com.cauri.core.data.model.BudgetProgress
import com.cauri.core.data.model.BudgetSuggestion
import com.cauri.core.data.model.BudgetsOverview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/**
 * In-memory [BudgetRepository] for tests: the test sets the overview and the suggestions; budgets saved, deleted and
 * ignored are kept.
 */
class FakeBudgetRepository : BudgetRepository {
    override val budgets = MutableStateFlow<List<Budget>>(emptyList())

    override val overview = MutableStateFlow(
        BudgetsOverview(
            budgets = emptyList(),
            budgeted = 0,
            remaining = 0,
            perDay = 0,
            outside = 0,
            daysLeft = 30,
            overrun = null,
        ),
    )

    override val alerts = MutableStateFlow<List<BudgetProgress>>(emptyList())

    /** What [suggestions] answers, without the categories budgeted or ignored since. */
    var suggested = listOf<BudgetSuggestion>()

    /** What [suggest] answers, whatever the categories; brought to nothing else. */
    var suggestedAmount: Long? = null

    /** Each budget saved, with the amount suggested next to it. */
    val saved = mutableListOf<Pair<Budget, Long?>>()

    val ignored = mutableListOf<Long>()

    val alerted = mutableListOf<Long>()

    override suspend fun suggestions() = suggested.filter { suggestion ->
        suggestion.categoryId !in ignored && budgets.value.none { suggestion.categoryId in it.categoryIds }
    }

    override suspend fun suggest(categoryIds: Set<Long>, period: BudgetPeriod): Long? = suggestedAmount

    override suspend fun save(budget: Budget, suggested: Long?): Long {
        val id = budget.id.takeIf { it != 0L } ?: ((budgets.value.maxOfOrNull { it.id } ?: 0) + 1)
        saved += budget.copy(id = id) to suggested
        budgets.update { all ->
            all.filter { it.id != id }.map { it.copy(categoryIds = it.categoryIds - budget.categoryIds.toSet()) } +
                budget.copy(id = id)
        }
        return id
    }

    override suspend fun delete(id: Long) = budgets.update { all -> all.filter { it.id != id } }

    override suspend fun ignore(categoryId: Long) {
        ignored += categoryId
    }

    override suspend fun markAlerted(id: Long) {
        alerted += id
    }
}
