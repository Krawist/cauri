package com.cauri.core.data.repository

import com.cauri.core.data.database.dao.BudgetDao
import com.cauri.core.data.database.entity.BudgetEntity
import com.cauri.core.data.database.entity.IgnoredBudgetSuggestionEntity
import com.cauri.core.data.model.Budget
import com.cauri.core.data.model.BudgetPeriod
import com.cauri.core.data.model.BudgetProgress
import com.cauri.core.data.model.BudgetSuggestion
import com.cauri.core.data.model.BudgetsOverview
import com.cauri.core.data.model.CategoryNature
import com.cauri.core.data.service.BudgetService
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map

/** Default implementation for [BudgetRepository]. */
@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
internal class BudgetRepositoryImpl @Inject constructor(
    private val budgetDao: BudgetDao,
    private val categories: CategoryRepository,
    private val service: BudgetService,
    private val clock: Clock,
) : BudgetRepository {
    override val budgets: Flow<List<Budget>> =
        combine(budgetDao.observeAll(), budgetDao.observeCategories()) { all, covered ->
            val byBudget = covered.groupBy({ it.budgetId }, { it.categoryId })
            all.map { it.toBudget(categoryIds = byBudget[it.id].orEmpty()) }
        }

    override val overview: Flow<BudgetsOverview> = budgets.flatMapLatest { all ->
        val today = LocalDate.now(clock)
        val since = service.since(budgets = all, today = today, dayOf = ::dayOf)
        budgetDao.observeSpending(since = since.atStartOfDay(clock.zone).toInstant()).map { spending ->
            service.overview(budgets = all, spending = spending, today = LocalDate.now(clock), dayOf = ::dayOf)
        }
    }

    override val alerts: Flow<List<BudgetProgress>> = overview.map { current ->
        current.budgets.filter { service.shouldAlert(progress = it, alertedOn = it.budget.alertedAt?.let(::dayOf)) }
    }

    override suspend fun suggestions(): List<BudgetSuggestion> {
        val covered = budgets.first().flatMap { it.categoryIds }.toSet() + budgetDao.getIgnored()
        // A budget covers top-level categories: their sub-categories count in them.
        val expenses = categories.categories.first()
            .filter { it.nature == CategoryNature.EXPENSE && it.parentId == null && it.id !in covered }
        val suggested = suggested()
        return expenses.mapNotNull { category ->
            suggested[category.id]?.let {
                BudgetSuggestion(categoryId = category.id, categoryName = category.name, amount = it)
            }
        }
    }

    override suspend fun suggest(categoryIds: Set<Long>, period: BudgetPeriod): Long? = suggested()
        .filterKeys { it in categoryIds }
        .values
        .takeIf { it.isNotEmpty() }
        ?.let { service.suggestFor(monthly = it.sum(), period = period) }

    override suspend fun save(budget: Budget, suggested: Long?): Long {
        val now = clock.instant()
        val saved = budgetDao.get(budget.id)
        // The carry-over starts again when turned on, or when the periods it carries between change.
        val carryOverSince = when {
            !budget.carryOver -> null
            saved?.carryOverSince != null && saved.period == budget.period -> saved.carryOverSince
            else -> now
        }
        return budgetDao.save(
            budget = BudgetEntity(
                id = budget.id,
                name = budget.name.trim(),
                amount = budget.amount,
                period = budget.period,
                color = budget.color,
                alert = budget.alert,
                carryOverSince = carryOverSince,
                suggestedAmount = suggested,
                alertedAt = saved?.alertedAt,
                createdAt = saved?.createdAt ?: now,
            ),
            categoryIds = budget.categoryIds,
        )
    }

    override suspend fun delete(id: Long) = budgetDao.delete(id)

    override suspend fun ignore(categoryId: Long) =
        budgetDao.ignore(IgnoredBudgetSuggestionEntity(categoryId = categoryId, ignoredAt = clock.instant()))

    override suspend fun markAlerted(id: Long) = budgetDao.setAlertedAt(id = id, at = clock.instant())

    // What each category spent on twice would get a month, after four weeks of history.
    private suspend fun suggested(): Map<Long, Long> {
        val now = clock.instant()
        return service.suggest(
            spending = budgetDao.getSpending(since = now - BudgetService.WINDOW),
            firstTransactionAt = budgetDao.getFirstTransactionAt(),
            now = now,
        )
    }

    private fun dayOf(instant: Instant): LocalDate = instant.atZone(clock.zone).toLocalDate()

    private fun BudgetEntity.toBudget(categoryIds: List<Long>) = Budget(
        id = id,
        name = name,
        amount = amount,
        period = period,
        color = color,
        categoryIds = categoryIds,
        alert = alert,
        carryOver = carryOverSince != null,
        carryOverSince = carryOverSince,
        alertedAt = alertedAt,
    )
}
