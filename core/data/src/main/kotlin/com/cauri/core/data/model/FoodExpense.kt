package com.cauri.core.data.model

import java.time.Instant

/**
 * A food expense the Tiop app reads (CAU-59).
 *
 * @property transactionId Cauri's identifier of the expense.
 * @property amount Amount in minor units of XAF: the one confirmed, or Cauri's proposal while it waits.
 * @property spentAt When it was spent.
 * @property merchant Name of the place, as the message, the user or the place named it; `null` when unknown.
 * @property kind A meal or shopping.
 * @property reference Tiop's identifier when Tiop sent the expense; `null` otherwise.
 * @property mealId Tiop's identifier of the meal linked to it; `null` while none is linked.
 */
data class FoodExpense(
    val transactionId: Long,
    val amount: Long,
    val spentAt: Instant,
    val merchant: String?,
    val kind: FoodKind,
    val reference: String?,
    val mealId: String?,
)
