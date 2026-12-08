package com.cauri.core.data.service

import com.cauri.core.data.database.dao.ExpenseForTiop
import com.cauri.core.data.model.Category
import com.cauri.core.data.model.CategoryIcon
import com.cauri.core.data.model.CategoryNature
import com.cauri.core.data.model.FoodExpense
import com.cauri.core.data.model.FoodKind
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import java.time.Instant
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

internal class FoodExpenseServiceImplTest {
    private val service = FoodExpenseServiceImpl()

    @Nested
    inner class FoodCategory {
        @Test
        fun `should choose the first expense category with the food icon`() {
            // given
            val categories = listOf(
                Category(id = 1, name = "Transport", nature = CategoryNature.EXPENSE, icon = CategoryIcon.TRANSPORT),
                Category(id = 2, name = "Alimentation", nature = CategoryNature.EXPENSE, icon = CategoryIcon.FOOD),
                Category(id = 3, name = "Snacks", nature = CategoryNature.EXPENSE, icon = CategoryIcon.FOOD),
            )

            // when
            val food = service.foodCategory(categories)

            // then
            food?.id shouldBe 2
        }

        @Test
        fun `should prefer a top-level category to a sub-category`() {
            // given
            val categories = listOf(
                Category(
                    id = 1,
                    name = "Restaurant",
                    nature = CategoryNature.EXPENSE,
                    parentId = 2,
                    icon = CategoryIcon.FOOD,
                ),
                Category(id = 2, name = "Alimentation", nature = CategoryNature.EXPENSE, icon = CategoryIcon.FOOD),
            )

            // when
            val food = service.foodCategory(categories)

            // then
            food?.id shouldBe 2
        }

        @Test
        fun `should choose a category named after food when none has the food icon`() {
            // given
            val categories = listOf(
                Category(id = 1, name = "Transport", nature = CategoryNature.EXPENSE, icon = CategoryIcon.TRANSPORT),
                Category(id = 2, name = "Alimentation", nature = CategoryNature.EXPENSE),
            )

            // when
            val food = service.foodCategory(categories)

            // then
            food?.id shouldBe 2
        }

        @Test
        fun `should choose none when no expense category has the food icon`() {
            // given
            val categories = listOf(
                Category(id = 1, name = "Transport", nature = CategoryNature.EXPENSE, icon = CategoryIcon.TRANSPORT),
                Category(id = 2, name = "Vente de beignets", nature = CategoryNature.INCOME, icon = CategoryIcon.FOOD),
            )

            // when
            val food = service.foodCategory(categories)

            // then
            food.shouldBeNull()
        }
    }

    @Nested
    inner class FoodExpenses {
        @Test
        fun `should give an expense of the food category as a meal`() {
            // given
            val expense = ExpenseForTiop(
                transactionId = 7,
                amount = 2_500,
                proposedAmount = null,
                occurredAt = Instant.ofEpochSecond(1_000),
                counterparty = "Chez Wou",
                placeName = null,
                categoryId = 1,
                reference = "my-reference",
                mealId = "my-meal-id",
            )
            val food =
                Category(id = 1, name = "Alimentation", nature = CategoryNature.EXPENSE, icon = CategoryIcon.FOOD)

            // when
            val expenses = service.foodExpenses(expenses = listOf(expense), categories = listOf(food))

            // then
            expenses shouldContainExactly listOf(
                FoodExpense(
                    transactionId = 7,
                    amount = 2_500,
                    spentAt = Instant.ofEpochSecond(1_000),
                    merchant = "Chez Wou",
                    kind = FoodKind.RESTAURANT,
                    reference = "my-reference",
                    mealId = "my-meal-id",
                ),
            )
        }

        @ParameterizedTest
        @ValueSource(strings = ["Alimentation", "Nourriture et repas", "Snacks"])
        fun `should give an expense of a category named after food, without the food icon`(name: String) {
            // given
            val expense = ExpenseForTiop(
                transactionId = 7,
                amount = 2_500,
                proposedAmount = null,
                occurredAt = Instant.ofEpochSecond(1_000),
                counterparty = "Chez Wou",
                placeName = null,
                categoryId = 1,
                reference = null,
                mealId = null,
            )
            val food = Category(id = 1, name = name, nature = CategoryNature.EXPENSE)

            // when
            val expenses = service.foodExpenses(expenses = listOf(expense), categories = listOf(food))

            // then
            expenses.map { it.transactionId } shouldContainExactly listOf(7L)
        }

        @Test
        fun `should give an expense of a sub-category of food`() {
            // given
            val expense = ExpenseForTiop(
                transactionId = 7,
                amount = 2_500,
                proposedAmount = null,
                occurredAt = Instant.ofEpochSecond(1_000),
                counterparty = null,
                placeName = null,
                categoryId = 2,
                reference = null,
                mealId = null,
            )
            val categories = listOf(
                Category(id = 1, name = "Alimentation", nature = CategoryNature.EXPENSE, icon = CategoryIcon.FOOD),
                Category(id = 2, name = "Brochettes", nature = CategoryNature.EXPENSE, parentId = 1),
            )

            // when
            val expenses = service.foodExpenses(expenses = listOf(expense), categories = categories)

            // then
            expenses.map { it.transactionId } shouldContainExactly listOf(7L)
        }

        @Test
        fun `should leave out an expense of another category`() {
            // given
            val expense = ExpenseForTiop(
                transactionId = 7,
                amount = 2_500,
                proposedAmount = null,
                occurredAt = Instant.ofEpochSecond(1_000),
                counterparty = null,
                placeName = null,
                categoryId = 1,
                reference = null,
                mealId = null,
            )
            val transport =
                Category(id = 1, name = "Transport", nature = CategoryNature.EXPENSE, icon = CategoryIcon.TRANSPORT)

            // when
            val expenses = service.foodExpenses(expenses = listOf(expense), categories = listOf(transport))

            // then
            expenses.shouldBeEmpty()
        }

        @ParameterizedTest
        @ValueSource(
            strings = ["Carrefour Bonamoussadi", "Supermarché Mahima", "SANTA LUCIA", "Marché Mokolo", "Dovv"],
        )
        fun `should give shopping at a supermarket or a market, accents and case ignored`(counterparty: String) {
            // given
            val expense = ExpenseForTiop(
                transactionId = 7,
                amount = 2_500,
                proposedAmount = null,
                occurredAt = Instant.ofEpochSecond(1_000),
                counterparty = counterparty,
                placeName = null,
                categoryId = 1,
                reference = null,
                mealId = null,
            )
            val food =
                Category(id = 1, name = "Alimentation", nature = CategoryNature.EXPENSE, icon = CategoryIcon.FOOD)

            // when
            val expenses = service.foodExpenses(expenses = listOf(expense), categories = listOf(food))

            // then
            expenses.single().kind shouldBe FoodKind.GROCERIES
        }

        @Test
        fun `should give shopping at a place named after a supermarket, the place naming the merchant`() {
            // given
            val expense = ExpenseForTiop(
                transactionId = 7,
                amount = 2_500,
                proposedAmount = null,
                occurredAt = Instant.ofEpochSecond(1_000),
                counterparty = null,
                placeName = "Casino Bastos",
                categoryId = 1,
                reference = null,
                mealId = null,
            )
            val food =
                Category(id = 1, name = "Alimentation", nature = CategoryNature.EXPENSE, icon = CategoryIcon.FOOD)

            // when
            val expenses = service.foodExpenses(expenses = listOf(expense), categories = listOf(food))

            // then
            expenses.single().let { listOf(it.merchant, it.kind) } shouldContainExactly
                listOf("Casino Bastos", FoodKind.GROCERIES)
        }

        @Test
        fun `should give shopping in a category of groceries`() {
            // given
            val expense = ExpenseForTiop(
                transactionId = 7,
                amount = 2_500,
                proposedAmount = null,
                occurredAt = Instant.ofEpochSecond(1_000),
                counterparty = null,
                placeName = null,
                categoryId = 2,
                reference = null,
                mealId = null,
            )
            val categories = listOf(
                Category(id = 1, name = "Alimentation", nature = CategoryNature.EXPENSE, icon = CategoryIcon.FOOD),
                Category(id = 2, name = "Courses", nature = CategoryNature.EXPENSE, parentId = 1),
            )

            // when
            val expenses = service.foodExpenses(expenses = listOf(expense), categories = categories)

            // then
            expenses.single().kind shouldBe FoodKind.GROCERIES
        }

        @Test
        fun `should give the amount proposed for an expense still to type`() {
            // given
            val expense = ExpenseForTiop(
                transactionId = 7,
                amount = 0,
                proposedAmount = 1_500,
                occurredAt = Instant.ofEpochSecond(1_000),
                counterparty = null,
                placeName = null,
                categoryId = 1,
                reference = null,
                mealId = null,
            )
            val food =
                Category(id = 1, name = "Alimentation", nature = CategoryNature.EXPENSE, icon = CategoryIcon.FOOD)

            // when
            val expenses = service.foodExpenses(expenses = listOf(expense), categories = listOf(food))

            // then
            expenses.single().amount shouldBe 1_500
        }

        @Test
        fun `should leave out an expense without amount`() {
            // given
            val expense = ExpenseForTiop(
                transactionId = 7,
                amount = 0,
                proposedAmount = null,
                occurredAt = Instant.ofEpochSecond(1_000),
                counterparty = null,
                placeName = null,
                categoryId = 1,
                reference = null,
                mealId = null,
            )
            val food =
                Category(id = 1, name = "Alimentation", nature = CategoryNature.EXPENSE, icon = CategoryIcon.FOOD)

            // when
            val expenses = service.foodExpenses(expenses = listOf(expense), categories = listOf(food))

            // then
            expenses.shouldBeEmpty()
        }
    }
}
