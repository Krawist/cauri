package com.cauri.core.data.repository

import com.cauri.core.data.database.CauriDatabase
import com.cauri.core.data.database.entity.AccountEntity.Companion.CASH_ACCOUNT_ID
import com.cauri.core.data.database.entity.CategoryEntity
import com.cauri.core.data.database.entity.CategoryStatus
import com.cauri.core.data.database.entity.TransactionEntity
import com.cauri.core.data.database.entity.TransactionOrigin
import com.cauri.core.data.database.entity.TransactionStatus
import com.cauri.core.data.database.entity.TransactionType
import com.cauri.core.data.database.inMemoryDatabase
import com.cauri.core.data.model.Category
import com.cauri.core.data.model.CategoryIcon
import com.cauri.core.data.model.CategoryNature
import com.cauri.core.data.model.FoodExpense
import com.cauri.core.data.model.FoodKind
import com.cauri.core.data.model.TiopExpense
import com.cauri.core.data.service.FoodExpenseServiceImpl
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test

internal class TiopLinkRepositoryImplTest {
    private lateinit var database: CauriDatabase
    private lateinit var categories: FakeCategoryRepository
    private lateinit var repository: TiopLinkRepositoryImpl

    @BeforeEach
    fun setUp() {
        database = inMemoryDatabase()
        categories = FakeCategoryRepository()
        repository = TiopLinkRepositoryImpl(database.tiopLinkDao(), categories, FoodExpenseServiceImpl(), CLOCK)
    }

    @AfterEach
    fun tearDown() {
        database.close()
    }

    @Nested
    inner class SavePending {
        @Test
        fun `should save a cash expense to confirm in the food category`() = runTest {
            // given
            val foodId = database.categoryDao().insert(
                CategoryEntity(
                    name = "Alimentation",
                    parentId = null,
                    nature = CategoryNature.EXPENSE,
                    status = CategoryStatus.ACTIVE,
                ),
            )
            categories.categories.value = listOf(
                Category(id = foodId, name = "Alimentation", nature = CategoryNature.EXPENSE, icon = CategoryIcon.FOOD),
            )

            // when
            repository.savePending(
                TiopExpense(reference = "my-reference", amount = 2_000, merchant = "Chez Wou", note = "Ndolé"),
            )

            // then
            val saved = database.tiopLinkDao().getByReference("my-reference").shouldNotBeNull()
            database.tiopLinkDao().getTransaction(saved.transactionId) shouldBe
                TransactionEntity(
                    id = saved.transactionId,
                    accountId = CASH_ACCOUNT_ID,
                    type = TransactionType.EXPENSE,
                    status = TransactionStatus.DETECTED,
                    origin = TransactionOrigin.TIOP,
                    amount = 2_000,
                    occurredAt = CLOCK.instant(),
                    categoryId = foodId,
                    placeId = null,
                    rawSignalId = null,
                    transferGroup = null,
                    counterparty = "Chez Wou",
                    note = "Ndolé",
                    foreignAmount = null,
                    foreignCurrency = null,
                    proposedAmount = 2_000,
                )
        }

        @Test
        fun `should replace the expense sent before with the same reference`() = runTest {
            // given
            repository.savePending(
                TiopExpense(reference = "my-reference", amount = 2_000, merchant = null, note = null),
            )

            // when
            repository.savePending(
                TiopExpense(reference = "my-reference", amount = 2_500, merchant = null, note = null),
            )

            // then
            database.transactionDao().observeHistory().first().map { it.amount } shouldContainExactly listOf(2_500L)
        }

        @Test
        fun `should keep the answer of the user when the same reference comes again`() = runTest {
            // given
            repository.savePending(
                TiopExpense(reference = "my-reference", amount = 2_000, merchant = null, note = null),
            )
            val saved = database.tiopLinkDao().getByReference("my-reference").shouldNotBeNull()
            database.tiopLinkDao().getTransaction(saved.transactionId).shouldNotBeNull().let {
                database.tiopLinkDao().updateTransaction(it.copy(status = TransactionStatus.CONFIRMED, amount = 1_800))
            }

            // when
            repository.savePending(
                TiopExpense(reference = "my-reference", amount = 2_500, merchant = null, note = null),
            )

            // then
            database.transactionDao().observeHistory().first().map { it.amount } shouldContainExactly listOf(1_800L)
        }
    }

    @Nested
    inner class FoodExpenses {
        @Test
        fun `should give the food expenses since the time asked, the oldest first`() = runTest {
            // given
            val foodId = database.categoryDao().insert(
                CategoryEntity(
                    name = "Alimentation",
                    parentId = null,
                    nature = CategoryNature.EXPENSE,
                    status = CategoryStatus.ACTIVE,
                ),
            )
            categories.categories.value = listOf(
                Category(id = foodId, name = "Alimentation", nature = CategoryNature.EXPENSE, icon = CategoryIcon.FOOD),
            )
            val expense = TransactionEntity(
                accountId = CASH_ACCOUNT_ID,
                type = TransactionType.EXPENSE,
                status = TransactionStatus.CONFIRMED,
                origin = TransactionOrigin.MANUAL,
                amount = 3_000,
                occurredAt = Instant.ofEpochSecond(3_000),
                categoryId = foodId,
                placeId = null,
                rawSignalId = null,
                transferGroup = null,
                counterparty = "Carrefour",
                note = null,
                foreignAmount = null,
                foreignCurrency = null,
            )
            database.transactionDao().insert(expense.copy(occurredAt = Instant.ofEpochSecond(1_000)))
            val second = database.transactionDao().insert(expense)
            val first = database.transactionDao().insert(
                expense.copy(occurredAt = Instant.ofEpochSecond(2_000), counterparty = "Chez Wou"),
            )

            // when
            val expenses = repository.foodExpenses(since = Instant.ofEpochSecond(2_000))

            // then
            expenses shouldContainExactly listOf(
                FoodExpense(
                    transactionId = first,
                    amount = 3_000,
                    spentAt = Instant.ofEpochSecond(2_000),
                    merchant = "Chez Wou",
                    kind = FoodKind.RESTAURANT,
                    reference = null,
                    mealId = null,
                ),
                FoodExpense(
                    transactionId = second,
                    amount = 3_000,
                    spentAt = Instant.ofEpochSecond(3_000),
                    merchant = "Carrefour",
                    kind = FoodKind.GROCERIES,
                    reference = null,
                    mealId = null,
                ),
            )
        }

        @Test
        fun `should give the reference of an expense the Tiop app sent`() = runTest {
            // given
            val foodId = database.categoryDao().insert(
                CategoryEntity(
                    name = "Alimentation",
                    parentId = null,
                    nature = CategoryNature.EXPENSE,
                    status = CategoryStatus.ACTIVE,
                ),
            )
            categories.categories.value = listOf(
                Category(id = foodId, name = "Alimentation", nature = CategoryNature.EXPENSE, icon = CategoryIcon.FOOD),
            )
            repository.savePending(
                TiopExpense(reference = "my-reference", amount = 2_000, merchant = null, note = null),
            )

            // when
            val expenses = repository.foodExpenses(since = Instant.EPOCH)

            // then
            expenses.map { it.reference } shouldContainExactly listOf("my-reference")
        }

        @Test
        fun `should leave out the card of a visit not answered yet`() = runTest {
            // given
            val foodId = database.categoryDao().insert(
                CategoryEntity(
                    name = "Alimentation",
                    parentId = null,
                    nature = CategoryNature.EXPENSE,
                    status = CategoryStatus.ACTIVE,
                ),
            )
            categories.categories.value = listOf(
                Category(id = foodId, name = "Alimentation", nature = CategoryNature.EXPENSE, icon = CategoryIcon.FOOD),
            )
            database.transactionDao().insert(
                TransactionEntity(
                    accountId = CASH_ACCOUNT_ID,
                    type = TransactionType.EXPENSE,
                    status = TransactionStatus.DETECTED,
                    origin = TransactionOrigin.VISIT,
                    amount = 0,
                    occurredAt = Instant.ofEpochSecond(1_000),
                    categoryId = foodId,
                    placeId = null,
                    rawSignalId = null,
                    transferGroup = null,
                    counterparty = "Marché Mokolo",
                    note = null,
                    foreignAmount = null,
                    foreignCurrency = null,
                    proposedAmount = 2_000,
                ),
            )

            // when
            val expenses = repository.foodExpenses(since = Instant.EPOCH)

            // then
            expenses.shouldBeEmpty()
        }
    }

    @Nested
    inner class LinkMeal {
        @Test
        fun `should link a meal to an expense`() = runTest {
            // given
            val foodId = database.categoryDao().insert(
                CategoryEntity(
                    name = "Alimentation",
                    parentId = null,
                    nature = CategoryNature.EXPENSE,
                    status = CategoryStatus.ACTIVE,
                ),
            )
            categories.categories.value = listOf(
                Category(id = foodId, name = "Alimentation", nature = CategoryNature.EXPENSE, icon = CategoryIcon.FOOD),
            )
            val expenseId = database.transactionDao().insert(
                TransactionEntity(
                    accountId = CASH_ACCOUNT_ID,
                    type = TransactionType.EXPENSE,
                    status = TransactionStatus.CONFIRMED,
                    origin = TransactionOrigin.MANUAL,
                    amount = 2_000,
                    occurredAt = Instant.ofEpochSecond(1_000),
                    categoryId = foodId,
                    placeId = null,
                    rawSignalId = null,
                    transferGroup = null,
                    counterparty = null,
                    note = null,
                    foreignAmount = null,
                    foreignCurrency = null,
                ),
            )

            // when
            val linked = repository.linkMeal(transactionId = expenseId, mealId = "my-meal-id")

            // then
            linked.shouldBeTrue()
            repository.foodExpenses(since = Instant.EPOCH).single().mealId shouldBe "my-meal-id"
        }

        @Test
        fun `should keep the reference of an expense the Tiop app sent`() = runTest {
            // given
            repository.savePending(
                TiopExpense(reference = "my-reference", amount = 2_000, merchant = null, note = null),
            )
            val saved = database.tiopLinkDao().getByReference("my-reference").shouldNotBeNull()

            // when
            repository.linkMeal(transactionId = saved.transactionId, mealId = "my-meal-id")

            // then
            database.tiopLinkDao().getByTransaction(saved.transactionId).shouldNotBeNull().let {
                listOf(it.reference, it.mealId) shouldContainExactly listOf("my-reference", "my-meal-id")
            }
        }

        @Test
        fun `should link nothing to an expense that does not exist`() = runTest {
            // when
            val linked = repository.linkMeal(transactionId = 42, mealId = "my-meal-id")

            // then
            linked.shouldBeFalse()
        }
    }

    private companion object {
        val CLOCK: Clock = Clock.fixed(Instant.parse("2026-12-08T12:00:00Z"), ZoneOffset.UTC)
    }
}
