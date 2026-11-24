package com.cauri.core.data.model

/**
 * A budget gone over, or that its period will go over at the pace so far.
 *
 * @property name Name of the budget.
 * @property period Its period: what « at the end » means.
 * @property over How far beyond it the budget is already, in minor units of XAF; 0 while it is not.
 * @property projected What the budget will have spent by the end of its period at the pace so far, rounded to 500 F.
 */
data class BudgetOverrun(val name: String, val period: BudgetPeriod, val over: Long, val projected: Long)
