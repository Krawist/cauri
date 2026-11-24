package com.cauri.core.data.repository

import com.cauri.core.data.database.CauriDatabase
import com.cauri.core.data.database.entity.AccountEntity.Companion.CASH_ACCOUNT_ID
import com.cauri.core.data.database.entity.TransactionEntity
import com.cauri.core.data.database.entity.TransactionOrigin
import com.cauri.core.data.database.entity.TransactionStatus
import com.cauri.core.data.database.entity.TransactionType
import com.cauri.core.data.database.inMemoryDatabase
import com.cauri.core.data.model.Budget
import com.cauri.core.data.model.BudgetPeriod
import com.cauri.core.data.model.BudgetSuggestion
import com.cauri.core.data.model.CategoryNature
import com.cauri.core.data.model.NewCategory
import com.cauri.core.data.service.BudgetServiceImpl
import com.cauri.core.data.service.CategoryPredictionServiceImpl
import com.cauri.core.data.service.CategoryStyleServiceImpl
import com.cauri.core.data.service.CategorySuggestionServiceImpl
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test

internal class BudgetRepositoryImplTest {
    private lateinit var database: CauriDatabase
    private lateinit var categories: CategoryRepositoryImpl
    private lateinit var repository: BudgetRepositoryImpl

    @BeforeEach
    fun setUp() {
        database = inMemoryDatabase()
        categories = CategoryRepositoryImpl(
            database.categoryDao(),
            CategorySuggestionServiceImpl(),
            CategoryPredictionServiceImpl(),
            CategoryStyleServiceImpl(),
            CLOCK,
        )
        repository = BudgetRepositoryImpl(database.budgetDao(), categories, BudgetServiceImpl(), CLOCK)
    }

    @AfterEach
    fun tearDown() {
        database.close()
    }

    @Nested
    inner class Suggestions {
        @Test
        fun `should suggest a budget for each expense category spent on, after four weeks`() = runTest {
            // given
            val (foodId, _) = categories.createCategories(
                listOf(
                    NewCategory(name = "Alimentation", nature = CategoryNature.EXPENSE),
                    NewCategory(name = "Transport", nature = CategoryNature.EXPENSE),
                ),
            )
            listOf(40L, 20L, 5L).forEach { database.transactionDao().insert(expense(foodId, daysAgo = it)) }

            // when
            val suggestions = repository.suggestions()

            // then
            suggestions shouldContainExactly listOf(
                BudgetSuggestion(categoryId = foodId, categoryName = "Alimentation", amount = 2_500),
            )
        }

        @Test
        fun `should suggest nothing again for a category budgeted or ignored`() = runTest {
            // given
            val (foodId, transportId) = categories.createCategories(
                listOf(
                    NewCategory(name = "Alimentation", nature = CategoryNature.EXPENSE),
                    NewCategory(name = "Transport", nature = CategoryNature.EXPENSE),
                ),
            )
            listOf(40L, 20L, 5L).forEach {
                database.transactionDao().insert(expense(foodId, daysAgo = it))
                database.transactionDao().insert(expense(transportId, daysAgo = it))
            }
            repository.save(
                Budget(name = "Vie courante", amount = 5_000, categoryIds = listOf(foodId)),
                suggested = 3_000,
            )

            // when
            repository.ignore(transportId)

            // then
            repository.suggestions().shouldBeEmpty()
        }
    }

    @Nested
    inner class Suggest {
        @Test
        fun `should suggest for a budget what its categories cost, brought to its period`() = runTest {
            // given
            val (foodId, transportId) = categories.createCategories(
                listOf(
                    NewCategory(name = "Alimentation", nature = CategoryNature.EXPENSE),
                    NewCategory(name = "Transport", nature = CategoryNature.EXPENSE),
                ),
            )
            listOf(40L, 20L, 5L).forEach {
                database.transactionDao().insert(expense(foodId, daysAgo = it))
                database.transactionDao().insert(expense(transportId, daysAgo = it))
            }

            // when
            val suggested = repository.suggest(categoryIds = setOf(foodId, transportId), period = BudgetPeriod.MONTH)

            // then
            suggested shouldBe 5_000
        }
    }

    @Nested
    inner class Save {
        @Test
        fun `should take a category from the budget it was in`() = runTest {
            // given
            val (foodId, phoneId) = categories.createCategories(
                listOf(
                    NewCategory(name = "Alimentation", nature = CategoryNature.EXPENSE),
                    NewCategory(name = "Crédit", nature = CategoryNature.EXPENSE),
                ),
            )
            val first = repository.save(
                Budget(name = "Vie courante", amount = 90_000, categoryIds = listOf(foodId, phoneId)),
                suggested = null,
            )

            // when
            repository.save(Budget(name = "Téléphone", amount = 5_000, categoryIds = listOf(phoneId)), suggested = null)

            // then
            repository.budgets.first().map { it.name to it.categoryIds } shouldContainExactly listOf(
                "Vie courante" to listOf(foodId),
                "Téléphone" to listOf(phoneId),
            )
            repository.budgets.first().first().id shouldBe first
        }

        @Test
        fun `should start the carry-over when it is turned on`() = runTest {
            // given
            val (foodId) = categories.createCategories(
                listOf(NewCategory(name = "Alimentation", nature = CategoryNature.EXPENSE)),
            )
            val id = repository.save(
                Budget(name = "Vie courante", amount = 90_000, categoryIds = listOf(foodId)),
                suggested = null,
            )

            // when
            repository.save(
                Budget(id = id, name = "Vie courante", amount = 90_000, categoryIds = listOf(foodId), carryOver = true),
                suggested = null,
            )

            // then
            repository.budgets.first().single().carryOverSince shouldBe CLOCK.instant()
        }
    }

    @Nested
    inner class Delete {
        @Test
        fun `should put the categories of a budget deleted back outside any budget`() = runTest {
            // given
            val (foodId) = categories.createCategories(
                listOf(NewCategory(name = "Alimentation", nature = CategoryNature.EXPENSE)),
            )
            listOf(40L, 20L, 5L).forEach { database.transactionDao().insert(expense(foodId, daysAgo = it)) }
            val id = repository.save(
                Budget(name = "Vie courante", amount = 90_000, categoryIds = listOf(foodId)),
                suggested = null,
            )

            // when
            repository.delete(id)

            // then
            repository.budgets.first().shouldBeEmpty()
            repository.suggestions().map { it.categoryId } shouldContainExactly listOf(foodId)
        }
    }

    @Nested
    inner class Overview {
        @Test
        fun `should follow what a budget spent in its period`() = runTest {
            // given
            val (foodId) = categories.createCategories(
                listOf(NewCategory(name = "Alimentation", nature = CategoryNature.EXPENSE)),
            )
            repository.save(
                Budget(name = "Vie courante", amount = 90_000, categoryIds = listOf(foodId)),
                suggested = null,
            )

            // when
            database.transactionDao().insert(expense(foodId, daysAgo = 1))

            // then
            repository.overview.first().budgets.single().spent shouldBe 1_000
        }
    }

    private fun expense(categoryId: Long, daysAgo: Long) = TransactionEntity(
        accountId = CASH_ACCOUNT_ID,
        type = TransactionType.EXPENSE,
        status = TransactionStatus.CONFIRMED,
        origin = TransactionOrigin.MANUAL,
        amount = 1_000,
        occurredAt = CLOCK.instant() - Duration.ofDays(daysAgo),
        categoryId = categoryId,
        placeId = null,
        rawSignalId = null,
        transferGroup = null,
        counterparty = null,
        note = null,
        foreignAmount = null,
        foreignCurrency = null,
    )

    private companion object {
        val CLOCK: Clock = Clock.fixed(Instant.parse("2026-11-03T12:00:00Z"), ZoneOffset.UTC)
    }
}
