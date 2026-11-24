package com.cauri.feature.insights.budgets

import com.cauri.core.data.model.Budget
import com.cauri.core.data.model.BudgetColor
import com.cauri.core.data.model.BudgetPeriod
import com.cauri.core.data.model.BudgetProgress
import com.cauri.core.data.model.Category
import com.cauri.core.data.model.CategoryNature
import com.cauri.core.data.repository.FakeBudgetRepository
import com.cauri.core.data.repository.FakeCategoryRepository
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import java.time.Clock
import java.time.LocalDate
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
internal class BudgetsViewModelTest {
    private val budgets = FakeBudgetRepository()
    private val categories = FakeCategoryRepository()
    private lateinit var viewModel: BudgetsViewModel

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        viewModel = BudgetsViewModel(budgets = budgets, categories = categories, clock = Clock.systemUTC())
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Nested
    inner class Categories {
        @Test
        fun `should offer the top-level expense categories only`() {
            // when
            categories.categories.value = listOf(
                Category(id = 1, name = "Transport", nature = CategoryNature.EXPENSE),
                Category(id = 2, name = "Taxi", nature = CategoryNature.EXPENSE, parentId = 1),
                Category(id = 3, name = "Salaire", nature = CategoryNature.INCOME),
            )

            // then
            viewModel.uiState.value.categories.map { it.id } shouldContainExactly listOf(1L)
        }
    }

    @Nested
    inner class OnNew {
        @Test
        fun `should open a new budget in the first colour no budget has`() {
            // given
            overview(Budget(id = 1, name = "Vie courante", amount = 90_000, categoryIds = listOf(1)))

            // when
            viewModel.onNew()

            // then
            viewModel.uiState.value.draft shouldBe BudgetDraft(color = BudgetColor.GOLD)
        }
    }

    @Nested
    inner class OnSave {
        @Test
        fun `should save the budget typed with its categories`() {
            // given
            categories.categories.value = listOf(Category(id = 2, name = "Transport", nature = CategoryNature.EXPENSE))
            viewModel.onNew()
            viewModel.onDraftChange(checkNotNull(viewModel.uiState.value.draft).copy(name = "Déplacements"))
            viewModel.onAmountChange("28000")
            viewModel.onCategory(2)

            // when
            viewModel.onSave()

            // then
            budgets.saved shouldContainExactly listOf(
                Budget(
                    id = 1,
                    name = "Déplacements",
                    amount = 28_000,
                    period = BudgetPeriod.MONTH,
                    color = BudgetColor.LAGOON,
                    categoryIds = listOf(2),
                ) to null,
            )
            viewModel.uiState.value.draft.shouldBeNull()
        }

        @Test
        fun `should point out what is missing instead of saving`() {
            // given
            viewModel.onNew()

            // when
            viewModel.onSave()

            // then
            val draft = checkNotNull(viewModel.uiState.value.draft)
            (draft.nameMissing && draft.amountMissing && draft.categoriesMissing).shouldBeTrue()
            budgets.saved.shouldBeEmpty()
        }
    }

    @Nested
    inner class OnCategory {
        @Test
        fun `should ask before taking a category from another budget`() {
            // given
            overview(Budget(id = 1, name = "Vie courante", amount = 90_000, categoryIds = listOf(4)))
            viewModel.onNew()

            // when
            viewModel.onCategory(4)

            // then
            checkNotNull(viewModel.uiState.value.draft).let { it.moving to it.categoryIds } shouldBe (4L to emptySet())
        }

        @Test
        fun `should take the category once the user says so`() {
            // given
            overview(Budget(id = 1, name = "Vie courante", amount = 90_000, categoryIds = listOf(4)))
            viewModel.onNew()
            viewModel.onCategory(4)

            // when
            viewModel.onMove(confirmed = true)

            // then
            checkNotNull(viewModel.uiState.value.draft).let { it.moving to it.categoryIds } shouldBe (null to setOf(4L))
        }
    }

    @Nested
    inner class OnUseSuggestion {
        @Test
        fun `should take the amount Cauri suggests for the categories chosen`() {
            // given
            budgets.suggestedAmount = 28_000
            viewModel.onNew()
            viewModel.onCategory(2)

            // when
            viewModel.onUseSuggestion()

            // then
            checkNotNull(viewModel.uiState.value.draft).amount shouldBe "28000"
        }
    }

    @Nested
    inner class OnDelete {
        @Test
        fun `should delete the budget open`() {
            // given
            val budget = Budget(id = 1, name = "Vie courante", amount = 90_000, categoryIds = listOf(1))
            budgets.budgets.value = listOf(budget)
            overview(budget)
            viewModel.onEdit(budget)

            // when
            viewModel.onDelete()

            // then
            budgets.budgets.value.shouldBeEmpty()
        }
    }

    // The budgets as the overview gives them, nothing spent.
    private fun overview(vararg budget: Budget) {
        budgets.overview.value = budgets.overview.value.copy(
            budgets = budget.map {
                BudgetProgress(
                    budget = it,
                    start = LocalDate.of(2026, 11, 1),
                    end = LocalDate.of(2026, 12, 1),
                    available = it.amount,
                    carried = 0,
                    spent = 0,
                    projected = 0,
                )
            },
        )
    }
}
