package com.cauri.link

import android.content.ContentProvider
import android.content.ContentUris
import android.content.ContentValues
import android.content.UriMatcher
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import com.cauri.core.data.model.FoodExpense
import com.cauri.core.data.model.FoodKind
import com.cauri.core.data.repository.TiopLinkRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.time.Instant
import kotlinx.coroutines.runBlocking

/**
 * Lets the Tiop app read the food expenses and link its meals to them (CAU-59), at `<applicationId>.food`. Only an
 * app signed with Cauri's key may use it (`<applicationId>.permission.LINK`).
 */
internal class FoodExpensesProvider : ContentProvider() {
    /** Gives the provider its repository: Hilt does not inject a content provider. */
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface FoodExpensesEntryPoint {
        fun tiopLinks(): TiopLinkRepository
    }

    private val tiopLinks by lazy {
        EntryPointAccessors.fromApplication(checkNotNull(context), FoodExpensesEntryPoint::class.java).tiopLinks()
    }

    private val matcher = UriMatcher(UriMatcher.NO_MATCH)

    override fun onCreate(): Boolean {
        val authority = "${checkNotNull(context).packageName}$AUTHORITY_SUFFIX"
        matcher.addURI(authority, EXPENSES, MATCH_EXPENSES)
        matcher.addURI(authority, "$EXPENSES/#", MATCH_EXPENSE)
        return true
    }

    // The expenses since `since`, in epoch milliseconds (all of them without it), the oldest first.
    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? = if (matcher.match(uri) == MATCH_EXPENSES) {
        val since = uri.getQueryParameter(SINCE)?.toLongOrNull() ?: 0
        val expenses = runBlocking { tiopLinks.foodExpenses(since = Instant.ofEpochMilli(since)) }
        expensesCursor(expenses)
    } else {
        null
    }

    /** Writes [expenses] as rows of the columns the contract with Tiop gives. */
    private fun expensesCursor(expenses: Collection<FoodExpense>) = MatrixCursor(COLUMNS).apply {
        expenses.forEach {
            addRow(
                arrayOf<Any?>(
                    it.transactionId.toString(),
                    it.amount,
                    it.spentAt.toEpochMilli(),
                    it.merchant,
                    when (it.kind) {
                        FoodKind.RESTAURANT -> "restaurant"
                        FoodKind.GROCERIES -> "groceries"
                    },
                    it.reference,
                    it.mealId,
                ),
            )
        }
    }

    // Links a meal of Tiop to one expense: 1 when the expense exists, 0 otherwise.
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int {
        val linked = matcher.match(uri) == MATCH_EXPENSE &&
            values?.containsKey(MEAL_ID) == true &&
            runBlocking {
                tiopLinks.linkMeal(transactionId = ContentUris.parseId(uri), mealId = values.getAsString(MEAL_ID))
            }
        return if (linked) 1 else 0
    }

    override fun getType(uri: Uri): String? = null

    // Tiop never adds nor deletes an expense here.
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    private companion object {
        // The contract with Tiop: docs/cauri-link.md in the Tiop repository.
        const val AUTHORITY_SUFFIX = ".food"
        const val EXPENSES = "expenses"
        const val SINCE = "since"
        const val MEAL_ID = "meal_id"
        val COLUMNS = arrayOf("id", "amount_fcfa", "spent_at", "merchant", "kind", "reference", MEAL_ID)

        const val MATCH_EXPENSES = 1
        const val MATCH_EXPENSE = 2
    }
}
