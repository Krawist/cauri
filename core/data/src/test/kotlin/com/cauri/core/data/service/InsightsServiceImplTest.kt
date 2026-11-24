package com.cauri.core.data.service

import com.cauri.core.data.model.Habit
import com.cauri.core.data.model.HabitCost
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test

internal class InsightsServiceImplTest {
    private val service = InsightsServiceImpl()

    @Nested
    inner class Insights {
        @Test
        fun `should total the month, its cash and the rest of the counts`() {
            // given
            val expenses = listOf(
                MonthExpense(amount = 10_000, cash = true, unidentified = false),
                MonthExpense(amount = 4_100, cash = true, unidentified = true),
                MonthExpense(amount = 6_000, cash = false, unidentified = false),
            )

            // when
            val insights = service.insights(expenses = expenses)

            // then
            Triple(insights.spent, insights.cash, insights.unidentified) shouldBe Triple(20_100L, 14_100L, 4_100L)
        }
    }

    @Nested
    inner class HabitCostOf {
        @Test
        fun `should tell the yearly cost of the habit tapped the most`() {
            // given
            val uses =
                List(20) { HabitUse(note = "Beignets", amount = 500) } +
                    List(3) { HabitUse(note = "Moto", amount = 1_000) }

            // when
            val cost = service.habitCost(
                habits = listOf(
                    Habit(id = 1, name = "Beignets", amount = 500, categoryId = 1),
                    Habit(id = 2, name = "Moto", amount = 1_000, categoryId = 2),
                ),
                uses = uses,
            )

            // then
            cost shouldBe HabitCost(name = "Beignets", uses = 20, yearly = 122_000)
        }
    }
}
