package com.cauri.core.data.model

import java.time.Instant

/**
 * A budget of the user, covering some of their expense categories.
 *
 * @property id Identifier of the budget; 0 for one not saved yet.
 * @property name What the user calls it (« Déplacements »).
 * @property amount Amount a period, in minor units of XAF.
 * @property period Whether it starts again each month or each week.
 * @property color Its colour.
 * @property categoryIds The top-level expense categories it covers, their sub-categories with them; each category is in
 *   one budget at most.
 * @property alert Whether Cauri tells the user once 80 % of it is spent in a period.
 * @property carryOver Whether what a period leaves unspent is added to the next one.
 * @property carryOverSince When the carry-over was turned on, or the period changed with it on: the periods before
 *   carry nothing; `null` when [carryOver] is off.
 * @property alertedAt When Cauri last told that 80 % of it was spent; `null` before the first time.
 */
data class Budget(
    val id: Long = 0,
    val name: String,
    val amount: Long,
    val period: BudgetPeriod = BudgetPeriod.MONTH,
    val color: BudgetColor = BudgetColor.LAGOON,
    val categoryIds: List<Long>,
    val alert: Boolean = false,
    val carryOver: Boolean = false,
    val carryOverSince: Instant? = null,
    val alertedAt: Instant? = null,
)
