package com.cauri.core.data.service

import com.cauri.core.data.model.Budget
import com.cauri.core.data.model.BudgetPeriod
import com.cauri.core.data.model.BudgetProgress
import com.cauri.core.data.model.BudgetsOverview
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

/** The rules of the budgets: where each stands in its period, and what Cauri suggests from what was really spent. */
internal interface BudgetService {
    /**
     * The budget a month suggested for each category of [spending], by category: nothing before [LEARNING] of history
     * since [firstTransactionAt]; then what each category cost over the last [WINDOW] at most (the history when
     * shorter), brought to 30 days and rounded up to 500 F, for the categories spent on twice at least.
     */
    fun suggest(spending: List<CategorySpend>, firstTransactionAt: Instant?, now: Instant): Map<Long, Long>

    /** [monthly], an amount a month, brought to [period] and rounded up to 500 F. */
    fun suggestFor(monthly: Long, period: BudgetPeriod): Long

    /** The first day of the period of [period] holding [day], and the day after its last. */
    fun periodOf(period: BudgetPeriod, day: LocalDate): ClosedPeriod

    /** The first day whose expenses [overview] reads for [budgets] on [today], each instant on its day by [dayOf]. */
    fun since(budgets: List<Budget>, today: LocalDate, dayOf: (Instant) -> LocalDate): LocalDate

    /**
     * Where [budgets] stand on [today] from [spending], each instant on its day by [dayOf]: what each period may spend
     * (its amount, and with carry-over what each period since it was turned on left unspent, never an overrun), spent
     * and projected; then the totals, what the month spent outside any budget, and the worst overrun.
     */
    fun overview(
        budgets: List<Budget>,
        spending: List<CategorySpend>,
        today: LocalDate,
        dayOf: (Instant) -> LocalDate,
    ): BudgetsOverview

    /**
     * Whether Cauri tells the user about [progress] now: its alert on, [ALERT_PERCENT] % of it spent, and not told yet
     * in its period ([alertedOn], the day it last was, or `null`).
     */
    fun shouldAlert(progress: BudgetProgress, alertedOn: LocalDate?): Boolean

    companion object {
        /** History before the first suggestions: four weeks of real spending. */
        val LEARNING: Duration = Duration.ofDays(28)

        /** Spending read for the suggestions: six weeks at most. */
        val WINDOW: Duration = Duration.ofDays(42)

        /** Share of a budget spent past which Cauri tells the user, in percent. */
        const val ALERT_PERCENT = 80
    }
}
