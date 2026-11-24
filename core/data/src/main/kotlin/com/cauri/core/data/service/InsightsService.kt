package com.cauri.core.data.service

import com.cauri.core.data.model.Habit
import com.cauri.core.data.model.HabitCost
import com.cauri.core.data.model.Insights

/** The figures of « Analyses »: computed here, never by a language model, which may only word them. */
internal interface InsightsService {
    /**
     * The insights of a month from its [expenses]: the total and its cash part; no habit, [habitCost] tells it. The
     * budgets tell where they stand themselves (BudgetRepository.overview).
     */
    fun insights(expenses: List<MonthExpense>): Insights

    /** The habit of [habits] that costs the most over a year at the pace of its [uses] over the last 30 days. */
    fun habitCost(habits: List<Habit>, uses: List<HabitUse>): HabitCost?
}
