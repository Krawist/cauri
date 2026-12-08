package com.cauri.core.data.database.dao

import java.time.Instant

/**
 * An expense as the Tiop app may read it, before Cauri keeps only the food ones.
 *
 * @property transactionId The expense.
 * @property amount Amount in minor units of XAF; 0 while it is still to type.
 * @property proposedAmount Amount Cauri proposed, in minor units of XAF; `null` when it proposed none.
 * @property occurredAt When the money was spent.
 * @property counterparty Merchant, as the message or the user named it; `null` when unknown.
 * @property placeName Name of the place it was spent at; `null` when unknown.
 * @property categoryId Its category.
 * @property reference Tiop's identifier of the expense, when Tiop sent it; `null` otherwise.
 * @property mealId Tiop's identifier of the meal linked to it; `null` while none is linked.
 */
internal data class ExpenseForTiop(
    val transactionId: Long,
    val amount: Long,
    val proposedAmount: Long?,
    val occurredAt: Instant,
    val counterparty: String?,
    val placeName: String?,
    val categoryId: Long,
    val reference: String?,
    val mealId: String?,
)
