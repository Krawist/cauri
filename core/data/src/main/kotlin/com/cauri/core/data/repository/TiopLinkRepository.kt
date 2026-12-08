package com.cauri.core.data.repository

import com.cauri.core.data.model.FoodExpense
import com.cauri.core.data.model.TiopExpense
import java.time.Instant

/** The local link with the Tiop app (CAU-59): the expenses it sends, and the food expenses it reads. */
interface TiopLinkRepository {
    /**
     * Saves [expense] as a cash expense to confirm (« À confirmer »), in the food category, at the current time. The
     * expense Tiop sent before with the same reference is replaced while the user has not answered it.
     */
    suspend fun savePending(expense: TiopExpense)

    /** The food expenses made since [since], waiting or confirmed, the oldest first. */
    suspend fun foodExpenses(since: Instant): List<FoodExpense>

    /**
     * Links the meal [mealId] of Tiop to the expense [transactionId], or unlinks it for a `null`, and returns whether
     * that expense exists.
     */
    suspend fun linkMeal(transactionId: Long, mealId: String?): Boolean
}
