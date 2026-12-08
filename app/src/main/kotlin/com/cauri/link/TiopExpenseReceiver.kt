package com.cauri.link

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.cauri.core.data.model.TiopExpense
import com.cauri.core.data.repository.TiopLinkRepository
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * The expense the Tiop app sends when the user goes to buy a dish (« J'y vais », CAU-59): kept as a cash expense to
 * confirm, in the food category. Only an app signed with Cauri's key may send it
 * (`<applicationId>.permission.LINK`).
 */
@AndroidEntryPoint
internal class TiopExpenseReceiver : BroadcastReceiver() {
    @Inject
    lateinit var tiopLinks: TiopLinkRepository

    override fun onReceive(context: Context, intent: Intent) {
        tiopExpense(intent)?.let { expense ->
            val pending = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    tiopLinks.savePending(expense)
                } finally {
                    pending.finish()
                }
            }
        }
    }

    /** Reads the expense of [intent], or returns `null` when it has no reference, no amount or is not food. */
    private fun tiopExpense(intent: Intent): TiopExpense? {
        val reference = intent.getStringExtra(EXTRA_REFERENCE)?.takeIf { it.isNotBlank() }
        // -1 when Tiop gave no amount.
        val amount = intent.getLongExtra(EXTRA_AMOUNT, -1).takeIf { it in 0..MAX_AMOUNT }
        val food = intent.action == ACTION_ADD_PENDING_EXPENSE && intent.getStringExtra(EXTRA_CATEGORY) == FOOD
        return if (reference != null && amount != null && food) {
            TiopExpense(
                reference = reference,
                amount = amount,
                merchant = intent.getStringExtra(EXTRA_MERCHANT)?.takeIf { it.isNotBlank() },
                note = intent.getStringExtra(EXTRA_NOTE)?.takeIf { it.isNotBlank() },
            )
        } else {
            null
        }
    }

    private companion object {
        // The contract with Tiop: docs/cauri-link.md in the Tiop repository.
        const val ACTION_ADD_PENDING_EXPENSE = "com.cauri.action.ADD_PENDING_EXPENSE"
        const val EXTRA_REFERENCE = "com.cauri.extra.REFERENCE"
        const val EXTRA_AMOUNT = "com.cauri.extra.AMOUNT"
        const val EXTRA_CATEGORY = "com.cauri.extra.CATEGORY"
        const val EXTRA_MERCHANT = "com.cauri.extra.MERCHANT"
        const val EXTRA_NOTE = "com.cauri.extra.NOTE"
        const val FOOD = "food"
        const val MAX_AMOUNT = 10_000_000L
    }
}
