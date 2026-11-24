package com.cauri.feature.insights

import com.cauri.core.data.model.Budget
import com.cauri.core.data.model.BudgetSuggestion
import com.cauri.core.data.repository.FakeBudgetRepository
import com.cauri.core.data.repository.FakeInsightsRepository
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import java.time.Clock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
internal class InsightsViewModelTest {
    private val budgets = FakeBudgetRepository()
    private val insights = FakeInsightsRepository()
    private lateinit var viewModel: InsightsViewModel

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        budgets.suggested = listOf(food(), transport())
        viewModel = InsightsViewModel(budgets = budgets, insights = insights, clock = Clock.systemUTC())
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Nested
    inner class OnAccept {
        @Test
        fun `should keep the suggestion as the budget, the card gone`() {
            // when
            viewModel.onAccept(food())

            // then
            budgets.saved shouldContainExactly listOf(
                Budget(id = 1, name = "Alimentation", amount = 52_000, categoryIds = listOf(1)) to 52_000L,
            )
            viewModel.uiState.value.suggestions shouldContainExactly listOf(transport())
        }
    }

    @Nested
    inner class Budgets {
        @Test
        fun `should follow where the budgets stand`() {
            // given
            val overview = budgets.overview.value.copy(budgeted = 163_000, remaining = 36_700)

            // when
            budgets.overview.value = overview

            // then
            viewModel.uiState.value.budgets shouldBe overview
        }
    }

    @Nested
    inner class Refresh {
        @Test
        fun `should read the figures of the month`() {
            // when
            viewModel.refresh()

            // then
            viewModel.uiState.value.insights shouldBe insights.figures
        }
    }

    @Nested
    inner class OnAmount {
        @Test
        fun `should keep the amount typed next to the one suggested`() {
            // given
            viewModel.onAdjust(food())

            // when
            viewModel.onAmount(55_000)

            // then
            budgets.saved shouldContainExactly listOf(
                Budget(id = 1, name = "Alimentation", amount = 55_000, categoryIds = listOf(1)) to 52_000L,
            )
        }
    }

    @Nested
    inner class OnIgnore {
        @Test
        fun `should ignore the suggestion`() {
            // when
            viewModel.onIgnore(transport())

            // then
            budgets.ignored shouldContainExactly listOf(2L)
            budgets.saved.shouldBeEmpty()
        }
    }

    private fun food() = BudgetSuggestion(categoryId = 1, categoryName = "Alimentation", amount = 52_000)

    private fun transport() = BudgetSuggestion(categoryId = 2, categoryName = "Transport", amount = 28_000)
}
