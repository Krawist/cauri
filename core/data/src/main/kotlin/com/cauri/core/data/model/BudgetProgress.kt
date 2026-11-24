package com.cauri.core.data.model

import java.time.LocalDate

/**
 * Where a budget stands in its current period.
 *
 * @property budget The budget.
 * @property start First day of the period.
 * @property end Day after its last day.
 * @property available What the period may spend, in minor units of XAF: its amount and what earlier periods carried.
 * @property carried Of [available], what earlier periods left unspent; 0 without carry-over.
 * @property spent Spent in its categories since [start], in the same unit.
 * @property projected What the period will have spent by [end] at the pace of its days gone, rounded to 500 F.
 */
data class BudgetProgress(
    val budget: Budget,
    val start: LocalDate,
    val end: LocalDate,
    val available: Long,
    val carried: Long,
    val spent: Long,
    val projected: Long,
)
