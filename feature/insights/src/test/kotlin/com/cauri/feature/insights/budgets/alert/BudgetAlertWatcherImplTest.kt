package com.cauri.feature.insights.budgets.alert

import com.cauri.core.data.model.Budget
import com.cauri.core.data.model.BudgetProgress
import com.cauri.core.data.repository.FakeBudgetRepository
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import java.time.LocalDate
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test

internal class BudgetAlertWatcherImplTest {
    private val budgets = FakeBudgetRepository()

    @Nested
    inner class Start {
        @Test
        fun `should tell each budget reaching 80 percent, then keep it told`() {
            // given
            val notifier = RecordingNotifier(allowed = true)
            BudgetAlertWatcherImpl(budgets = budgets, notifier = notifier).start()

            // when
            budgets.alerts.value = listOf(progress())

            // then
            eventually { budgets.alerted shouldContainExactly listOf(3L) }
            notifier.shown.map { it.budget.id } shouldContainExactly listOf(3L)
        }

        @Test
        fun `should not keep it told while notifications are not allowed`() {
            // given
            val notifier = RecordingNotifier(allowed = false)
            BudgetAlertWatcherImpl(budgets = budgets, notifier = notifier).start()

            // when
            budgets.alerts.value = listOf(progress())

            // then
            eventually { notifier.shown.map { it.budget.id } shouldContainExactly listOf(3L) }
            budgets.alerted.shouldBeEmpty()
        }
    }

    // The watcher collects on its own thread.
    private fun eventually(check: () -> Unit) {
        repeat(ATTEMPTS) {
            if (runCatching(check).isSuccess) return
            Thread.sleep(WAIT_MILLIS)
        }
        check()
    }

    private fun progress() = BudgetProgress(
        budget = Budget(id = 3, name = "Sorties", amount = 10_000, categoryIds = listOf(1), alert = true),
        start = LocalDate.of(2026, 11, 1),
        end = LocalDate.of(2026, 12, 1),
        available = 10_000,
        carried = 0,
        spent = 8_500,
        projected = 20_000,
    )

    private class RecordingNotifier(private val allowed: Boolean) : BudgetAlertNotifier {
        val shown = mutableListOf<BudgetProgress>()

        override fun show(progress: BudgetProgress): Boolean {
            shown += progress
            return allowed
        }
    }

    private companion object {
        const val ATTEMPTS = 50
        const val WAIT_MILLIS = 20L
    }
}
