package com.cauri.core.data.service

import com.cauri.core.data.model.Habit
import com.cauri.core.data.model.HabitCost
import com.cauri.core.data.model.Insights
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToLong

/** Default implementation for [InsightsService]. */
@Singleton
internal class InsightsServiceImpl @Inject constructor() : InsightsService {
    override fun insights(expenses: List<MonthExpense>): Insights = Insights(
        spent = expenses.sumOf { it.amount },
        cash = expenses.filter { it.cash }.sumOf { it.amount },
        unidentified = expenses.filter { it.unidentified }.sumOf { it.amount },
        habit = null,
    )

    // Tapped often enough to tell.
    override fun habitCost(habits: List<Habit>, uses: List<HabitUse>): HabitCost? = habits.mapNotNull { habit ->
        val taps = uses.filter { it.note == habit.name }
        HabitCost(
            name = habit.name,
            uses = taps.size,
            yearly = round(taps.sumOf { it.amount } * DAYS_PER_YEAR / HABIT_DAYS, YEARLY_STEP),
        ).takeIf { taps.size >= MIN_USES }
    }.maxByOrNull { it.yearly }

    private fun round(amount: Double, step: Long): Long = (amount / step).roundToLong() * step

    private companion object {
        const val YEARLY_STEP = 1_000L
        const val DAYS_PER_YEAR = 365.0
        const val HABIT_DAYS = 30
        const val MIN_USES = 4
    }
}
