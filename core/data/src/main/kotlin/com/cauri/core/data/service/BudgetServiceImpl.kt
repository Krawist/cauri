package com.cauri.core.data.service

import com.cauri.core.data.model.Budget
import com.cauri.core.data.model.BudgetOverrun
import com.cauri.core.data.model.BudgetPeriod
import com.cauri.core.data.model.BudgetProgress
import com.cauri.core.data.model.BudgetsOverview
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToLong

/** Default implementation for [BudgetService]. */
// The rules of the budgets and the small steps they share.
@Suppress("TooManyFunctions")
@Singleton
internal class BudgetServiceImpl @Inject constructor() : BudgetService {
    override fun suggest(spending: List<CategorySpend>, firstTransactionAt: Instant?, now: Instant): Map<Long, Long> {
        val history = firstTransactionAt?.let { Duration.between(it, now) }
        if (history == null || history < BudgetService.LEARNING) return emptyMap()
        val window = minOf(history, BudgetService.WINDOW)
        val days = window.toDays().toDouble()
        return spending.filter { it.categoryId != null && !it.occurredAt.isBefore(now - window) }
            .groupBy { checkNotNull(it.categoryId) }
            .filterValues { it.size >= MIN_EXPENSES }
            .mapValues { (_, expenses) -> roundUp(expenses.sumOf { it.amount } * DAYS_PER_MONTH / days) }
    }

    override fun suggestFor(monthly: Long, period: BudgetPeriod): Long = when (period) {
        BudgetPeriod.MONTH -> monthly
        BudgetPeriod.WEEK -> roundUp(monthly * DAYS_PER_WEEK / DAYS_PER_MONTH)
    }

    override fun periodOf(period: BudgetPeriod, day: LocalDate): ClosedPeriod = when (period) {
        BudgetPeriod.MONTH -> day.withDayOfMonth(1).let { ClosedPeriod(start = it, end = it.plusMonths(1)) }
        BudgetPeriod.WEEK -> day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            .let { ClosedPeriod(start = it, end = it.plusWeeks(1)) }
    }

    override fun since(budgets: List<Budget>, today: LocalDate, dayOf: (Instant) -> LocalDate): LocalDate =
        (budgets.map { periodOf(it.period, carryStart(it, dayOf) ?: today).start } + today.withDayOfMonth(1)).min()

    override fun overview(
        budgets: List<Budget>,
        spending: List<CategorySpend>,
        today: LocalDate,
        dayOf: (Instant) -> LocalDate,
    ): BudgetsOverview {
        val days = spending.map { it to dayOf(it.occurredAt) }
        val progress = budgets.map { progress(budget = it, days = days, today = today, dayOf = dayOf) }
        val month = periodOf(BudgetPeriod.MONTH, today)
        val covered = budgets.flatMap { it.categoryIds }.toSet()
        val perDay = progress.sumOf { (it.available - it.spent).toDouble() / ChronoUnit.DAYS.between(today, it.end) }
        return BudgetsOverview(
            budgets = progress,
            budgeted = progress.sumOf { it.available },
            remaining = progress.sumOf { it.available - it.spent },
            perDay = (perDay / DAY_STEP).toLong().coerceAtLeast(0) * DAY_STEP,
            outside = days.filter { (expense, day) -> expense.categoryId !in covered && day in month }
                .sumOf { (expense, _) -> expense.amount },
            daysLeft = ChronoUnit.DAYS.between(today, month.end).toInt(),
            overrun = overrun(progress),
        )
    }

    override fun shouldAlert(progress: BudgetProgress, alertedOn: LocalDate?): Boolean =
        progress.budget.alert && progress.available > 0 &&
            progress.spent * PERCENT >= progress.available * BudgetService.ALERT_PERCENT &&
            (alertedOn == null || alertedOn < progress.start)

    // Its current period: with carry-over, what each period since it was turned on left is added, never an overrun.
    private fun progress(
        budget: Budget,
        days: List<Pair<CategorySpend, LocalDate>>,
        today: LocalDate,
        dayOf: (Instant) -> LocalDate,
    ): BudgetProgress {
        val categories = budget.categoryIds.toSet()
        val spentIn = { period: ClosedPeriod ->
            days.filter { (expense, day) -> expense.categoryId in categories && day in period }
                .sumOf { (expense, _) -> expense.amount }
        }
        val current = periodOf(budget.period, today)
        var carried = 0L
        var period = carryStart(budget, dayOf)?.let { periodOf(budget.period, it) }
        while (period != null && period.start < current.start) {
            carried = (budget.amount + carried - spentIn(period)).coerceAtLeast(0)
            period = periodOf(budget.period, period.end)
        }
        val spent = spentIn(current)
        val length = ChronoUnit.DAYS.between(current.start, current.end).toDouble()
        val gone = ChronoUnit.DAYS.between(current.start, today) + 1
        return BudgetProgress(
            budget = budget,
            start = current.start,
            end = current.end,
            available = budget.amount + carried,
            carried = carried,
            spent = spent,
            projected = (spent * length / gone / STEP).roundToLong() * STEP,
        )
    }

    // The budget furthest beyond what its period may spend at its end, at the pace of the days gone.
    private fun overrun(progress: List<BudgetProgress>): BudgetOverrun? = progress
        .filter { it.projected > it.available }
        .maxByOrNull { it.projected - it.available }
        ?.let {
            BudgetOverrun(
                name = it.budget.name,
                period = it.budget.period,
                over = (it.spent - it.available).coerceAtLeast(0),
                projected = it.projected,
            )
        }

    private fun carryStart(budget: Budget, dayOf: (Instant) -> LocalDate): LocalDate? =
        budget.carryOverSince?.takeIf { budget.carryOver }?.let(dayOf)

    private operator fun ClosedPeriod.contains(day: LocalDate) = day >= start && day < end

    // Up to the next 500 F: a budget reads round.
    private fun roundUp(amount: Double): Long = Math.ceil(amount / STEP).toLong() * STEP

    private companion object {
        const val MIN_EXPENSES = 2
        const val DAYS_PER_MONTH = 30.0
        const val DAYS_PER_WEEK = 7.0
        const val STEP = 500L
        const val DAY_STEP = 100L
        const val PERCENT = 100
    }
}
