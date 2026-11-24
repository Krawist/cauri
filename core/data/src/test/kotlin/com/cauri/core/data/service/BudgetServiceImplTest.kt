package com.cauri.core.data.service

import com.cauri.core.data.model.Budget
import com.cauri.core.data.model.BudgetOverrun
import com.cauri.core.data.model.BudgetPeriod
import com.cauri.core.data.model.BudgetProgress
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.maps.shouldBeEmpty
import io.kotest.matchers.shouldBe
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test

internal class BudgetServiceImplTest {
    private val budgets = BudgetServiceImpl()

    @Nested
    inner class Suggest {
        @Test
        fun `should suggest nothing before four weeks of history`() {
            // given
            val spending =
                listOf(
                    spend(category = 1, amount = 5_000, daysAgo = 2),
                    spend(category = 1, amount = 5_000, daysAgo = 3),
                )

            // when
            val suggested = budgets.suggest(spending, firstTransactionAt = NOW - Duration.ofDays(27), now = NOW)

            // then
            suggested.shouldBeEmpty()
        }

        @Test
        fun `should bring six weeks of spending to a month, rounded up to 500 F`() {
            // given
            val spending =
                listOf(
                    spend(category = 1, amount = 20_000, daysAgo = 10),
                    spend(category = 1, amount = 22_100, daysAgo = 30),
                )

            // when
            val suggested = budgets.suggest(spending, firstTransactionAt = NOW - Duration.ofDays(90), now = NOW)

            // then
            suggested shouldBe mapOf(1L to 30_500L)
        }

        @Test
        fun `should read only the history there is within the six weeks`() {
            // given
            val spending =
                listOf(
                    spend(category = 1, amount = 10_000, daysAgo = 5),
                    spend(category = 1, amount = 18_000, daysAgo = 20),
                )

            // when
            val suggested = budgets.suggest(spending, firstTransactionAt = NOW - Duration.ofDays(30), now = NOW)

            // then
            suggested shouldBe mapOf(1L to 28_000L)
        }

        @Test
        fun `should leave out a category spent on once`() {
            // given
            val spending = listOf(spend(category = 2, amount = 50_000, daysAgo = 3))

            // when
            val suggested = budgets.suggest(spending, firstTransactionAt = NOW - Duration.ofDays(60), now = NOW)

            // then
            suggested.shouldBeEmpty()
        }

        @Test
        fun `should leave out the expenses without category`() {
            // given
            val spending = List(2) { CategorySpend(categoryId = null, amount = 5_000, occurredAt = NOW) }

            // when
            val suggested = budgets.suggest(spending, firstTransactionAt = NOW - Duration.ofDays(60), now = NOW)

            // then
            suggested.shouldBeEmpty()
        }
    }

    @Nested
    inner class SuggestFor {
        @Test
        fun `should keep a monthly amount for a month`() {
            // when
            val amount = budgets.suggestFor(monthly = 30_500, period = BudgetPeriod.MONTH)

            // then
            amount shouldBe 30_500
        }

        @Test
        fun `should bring a monthly amount to a week, rounded up to 500 F`() {
            // when
            val amount = budgets.suggestFor(monthly = 30_000, period = BudgetPeriod.WEEK)

            // then
            amount shouldBe 7_000
        }
    }

    @Nested
    inner class PeriodOf {
        @Test
        fun `should start a month on its first day`() {
            // when
            val period = budgets.periodOf(BudgetPeriod.MONTH, LocalDate.of(2026, 11, 18))

            // then
            period shouldBe ClosedPeriod(start = LocalDate.of(2026, 11, 1), end = LocalDate.of(2026, 12, 1))
        }

        @Test
        fun `should start a week on its Monday`() {
            // when
            val period = budgets.periodOf(BudgetPeriod.WEEK, LocalDate.of(2026, 11, 18))

            // then
            period shouldBe ClosedPeriod(start = LocalDate.of(2026, 11, 16), end = LocalDate.of(2026, 11, 23))
        }
    }

    @Nested
    inner class Overview {
        @Test
        fun `should count in a budget the expenses of its categories in its period`() {
            // given
            val budget = Budget(id = 1, name = "Déplacements", amount = 28_000, categoryIds = listOf(2))
            val spending = listOf(
                spentOn(category = 2, amount = 31_500, day = LocalDate.of(2026, 11, 3)),
                spentOn(category = 2, amount = 9_000, day = LocalDate.of(2026, 10, 30)),
                spentOn(category = 3, amount = 4_000, day = LocalDate.of(2026, 11, 4)),
            )

            // when
            val overview = overview(listOf(budget), spending)

            // then
            overview.budgets.single() shouldBe BudgetProgress(
                budget = budget,
                start = LocalDate.of(2026, 11, 1),
                end = LocalDate.of(2026, 12, 1),
                available = 28_000,
                carried = 0,
                spent = 31_500,
                projected = 72_500,
            )
        }

        @Test
        fun `should count this month what no budget covers, the expenses without category included`() {
            // given
            val budget = Budget(id = 1, name = "Déplacements", amount = 28_000, categoryIds = listOf(2))
            val spending = listOf(
                spentOn(category = 2, amount = 1_000, day = LocalDate.of(2026, 11, 3)),
                spentOn(category = 3, amount = 4_000, day = LocalDate.of(2026, 11, 4)),
                spentOn(category = null, amount = 2_500, day = LocalDate.of(2026, 11, 5)),
                spentOn(category = 3, amount = 9_000, day = LocalDate.of(2026, 10, 30)),
            )

            // when
            val overview = overview(listOf(budget), spending)

            // then
            overview.outside shouldBe 6_500
        }

        @Test
        fun `should total what the budgets may spend and have left, an overrun taking from the others`() {
            // given
            val budgets = listOf(
                Budget(id = 1, name = "Vie courante", amount = 90_000, categoryIds = listOf(1)),
                Budget(id = 2, name = "Déplacements", amount = 28_000, categoryIds = listOf(2)),
            )
            val spending = listOf(
                spentOn(category = 1, amount = 60_000, day = LocalDate.of(2026, 11, 2)),
                spentOn(category = 2, amount = 31_500, day = LocalDate.of(2026, 11, 3)),
            )

            // when
            val overview = overview(budgets, spending)

            // then
            Triple(overview.budgeted, overview.remaining, overview.perDay) shouldBe Triple(118_000L, 26_500L, 1_400L)
        }

        @Test
        fun `should carry nothing of a period gone over`() {
            // given
            val budget = Budget(
                id = 1,
                name = "Sorties",
                amount = 10_000,
                period = BudgetPeriod.WEEK,
                categoryIds = listOf(1),
                carryOver = true,
                carryOverSince = Instant.parse("2026-11-03T08:00:00Z"),
            )
            val spending = listOf(
                spentOn(category = 1, amount = 6_000, day = LocalDate.of(2026, 11, 4)),
                spentOn(category = 1, amount = 15_000, day = LocalDate.of(2026, 11, 10)),
                spentOn(category = 1, amount = 1_000, day = LocalDate.of(2026, 11, 17)),
            )

            // when
            val overview = overview(listOf(budget), spending, today = LocalDate.of(2026, 11, 18))

            // then
            overview.budgets.single().let { it.carried to it.available } shouldBe (0L to 10_000L)
        }

        @Test
        fun `should carry what a period left unspent to the next one`() {
            // given
            val budget = Budget(
                id = 1,
                name = "Sorties",
                amount = 10_000,
                period = BudgetPeriod.WEEK,
                categoryIds = listOf(1),
                carryOver = true,
                carryOverSince = Instant.parse("2026-11-03T08:00:00Z"),
            )
            val spending = listOf(spentOn(category = 1, amount = 6_000, day = LocalDate.of(2026, 11, 4)))

            // when
            val overview = overview(listOf(budget), spending, today = LocalDate.of(2026, 11, 10))

            // then
            overview.budgets.single().let { it.carried to it.available } shouldBe (4_000L to 14_000L)
        }

        @Test
        fun `should tell the budget whose period goes the furthest over at the pace so far`() {
            // given
            val budgets = listOf(
                Budget(id = 1, name = "Vie courante", amount = 90_000, categoryIds = listOf(1)),
                Budget(id = 2, name = "Déplacements", amount = 28_000, categoryIds = listOf(2)),
            )
            val spending = listOf(
                spentOn(category = 1, amount = 50_000, day = LocalDate.of(2026, 11, 2)),
                spentOn(category = 2, amount = 31_500, day = LocalDate.of(2026, 11, 3)),
            )

            // when
            val overview = overview(budgets, spending)

            // then
            overview.overrun shouldBe
                BudgetOverrun(name = "Déplacements", period = BudgetPeriod.MONTH, over = 3_500, projected = 72_500)
        }
    }

    @Nested
    inner class ShouldAlert {
        @Test
        fun `should alert once 80 percent of the budget is spent`() {
            // given
            val progress = progress(spent = 8_000, alert = true)

            // when & then
            budgets.shouldAlert(progress, alertedOn = null).shouldBeTrue()
        }

        @Test
        fun `should not alert again in the same period`() {
            // given
            val progress = progress(spent = 9_000, alert = true)

            // when & then
            budgets.shouldAlert(progress, alertedOn = LocalDate.of(2026, 11, 10)).shouldBeFalse()
        }

        @Test
        fun `should alert again in a new period`() {
            // given
            val progress = progress(spent = 9_000, alert = true)

            // when & then
            budgets.shouldAlert(progress, alertedOn = LocalDate.of(2026, 10, 28)).shouldBeTrue()
        }

        @Test
        fun `should not alert below 80 percent`() {
            // given
            val progress = progress(spent = 7_900, alert = true)

            // when & then
            budgets.shouldAlert(progress, alertedOn = null).shouldBeFalse()
        }

        @Test
        fun `should not alert for a budget whose alert is off`() {
            // given
            val progress = progress(spent = 9_000, alert = false)

            // when & then
            budgets.shouldAlert(progress, alertedOn = null).shouldBeFalse()
        }
    }

    private fun overview(
        budgets: List<Budget>,
        spending: List<CategorySpend>,
        today: LocalDate = LocalDate.of(2026, 11, 13),
    ) = this.budgets.overview(budgets = budgets, spending = spending, today = today, dayOf = ::dayOf)

    private fun progress(spent: Long, alert: Boolean) = BudgetProgress(
        budget = Budget(id = 1, name = "Sorties", amount = 10_000, categoryIds = listOf(1), alert = alert),
        start = LocalDate.of(2026, 11, 1),
        end = LocalDate.of(2026, 12, 1),
        available = 10_000,
        carried = 0,
        spent = spent,
        projected = spent,
    )

    private fun spentOn(category: Long?, amount: Long, day: LocalDate) =
        CategorySpend(categoryId = category, amount = amount, occurredAt = day.atTime(12, 0).toInstant(ZoneOffset.UTC))

    private fun dayOf(instant: Instant): LocalDate = instant.atZone(ZoneOffset.UTC).toLocalDate()

    private fun spend(category: Long, amount: Long, daysAgo: Long) =
        CategorySpend(categoryId = category, amount = amount, occurredAt = NOW - Duration.ofDays(daysAgo))

    private companion object {
        val NOW: Instant = Instant.parse("2026-11-03T12:00:00Z")
    }
}
