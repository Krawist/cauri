package com.cauri.core.data.model

/**
 * An expense the Tiop app sent when the user went to buy a dish (« J'y vais »), to confirm in Cauri.
 *
 * @property reference Tiop's identifier of the expense, the same when the user taps twice.
 * @property amount Tiop's estimate, in minor units of XAF: the last price paid there.
 * @property merchant Name of the place; `null` when Tiop gave none.
 * @property note Name of the dish; `null` when Tiop gave none.
 */
data class TiopExpense(
    val reference: String,
    val amount: Long,
    val merchant: String?,
    val note: String?,
)
