package com.cauri.core.data.repository

import com.cauri.core.data.database.dao.TiopLinkDao
import com.cauri.core.data.database.entity.AccountEntity.Companion.CASH_ACCOUNT_ID
import com.cauri.core.data.database.entity.TransactionEntity
import com.cauri.core.data.database.entity.TransactionOrigin
import com.cauri.core.data.database.entity.TransactionStatus
import com.cauri.core.data.database.entity.TransactionType
import com.cauri.core.data.model.FoodExpense
import com.cauri.core.data.model.TiopExpense
import com.cauri.core.data.service.FoodExpenseService
import java.time.Clock
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first

/** Default implementation for [TiopLinkRepository]. */
@Singleton
internal class TiopLinkRepositoryImpl @Inject constructor(
    private val tiopLinkDao: TiopLinkDao,
    private val categories: CategoryRepository,
    private val foods: FoodExpenseService,
    private val clock: Clock,
) : TiopLinkRepository {
    override suspend fun savePending(expense: TiopExpense) {
        val food = foods.foodCategory(categories.categories.first())
        tiopLinkDao.savePending(
            transaction = TransactionEntity(
                // Cash first: a dish bought on the way is paid in cash most of the time; the user may change it.
                accountId = CASH_ACCOUNT_ID,
                type = TransactionType.EXPENSE,
                status = TransactionStatus.DETECTED,
                origin = TransactionOrigin.TIOP,
                amount = expense.amount,
                occurredAt = clock.instant(),
                categoryId = food?.id,
                placeId = null,
                rawSignalId = null,
                transferGroup = null,
                counterparty = expense.merchant,
                note = expense.note,
                foreignAmount = null,
                foreignCurrency = null,
                proposedAmount = expense.amount,
            ),
            reference = expense.reference,
        )
    }

    override suspend fun foodExpenses(since: Instant): List<FoodExpense> = foods.foodExpenses(
        expenses = tiopLinkDao.getExpensesSince(since),
        // An archived category keeps its expenses.
        categories = categories.categories.first() + categories.archived.first(),
    )

    override suspend fun linkMeal(transactionId: Long, mealId: String?): Boolean =
        tiopLinkDao.linkMeal(transactionId = transactionId, mealId = mealId)
}
