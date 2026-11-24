package com.cauri.core.data.model

/**
 * Where the budgets stand together, every figure computed by code.
 *
 * @property budgets Each budget in its current period, in the user's order.
 * @property budgeted What the budgets may spend in their periods, in minor units of XAF.
 * @property remaining What they have left, in the same unit: below 0 once their overruns pass what the others have
 *   left.
 * @property perDay What they have left a day until the end of their periods, rounded down to 100 F; never below 0.
 * @property outside What the expenses outside any budget cost this month, the ones without category included.
 * @property daysLeft Days left in the month, today included.
 * @property overrun The budget gone over the most, or else that its period will go over the most; `null` for none.
 */
data class BudgetsOverview(
    val budgets: List<BudgetProgress>,
    val budgeted: Long,
    val remaining: Long,
    val perDay: Long,
    val outside: Long,
    val daysLeft: Int,
    val overrun: BudgetOverrun?,
)
