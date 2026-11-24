package com.cauri.feature.insights.budgets

import com.cauri.core.data.model.BudgetColor
import com.cauri.core.data.model.BudgetPeriod

/**
 * A budget being created or edited in its sheet.
 *
 * @property id Budget edited; 0 for a new one.
 * @property name Name as typed.
 * @property amount Amount as typed: digits only, in FCFA; empty when none.
 * @property period Month or week.
 * @property color Colour chosen.
 * @property categoryIds Categories chosen.
 * @property alert Whether « M'alerter à 80 % » is on.
 * @property carryOver Whether « Reporter le reste » is on.
 * @property suggestion What Cauri suggests for these categories and this period, in FCFA; `null` for nothing.
 * @property moving Category of another budget the user chose, waiting for « Déplacer »; `null` when none.
 * @property nameMissing Whether the user tried to save without a name.
 * @property amountMissing Whether the user tried to save without an amount.
 * @property categoriesMissing Whether the user tried to save without a category.
 */
internal data class BudgetDraft(
    val id: Long = 0,
    val name: String = "",
    val amount: String = "",
    val period: BudgetPeriod = BudgetPeriod.MONTH,
    val color: BudgetColor = BudgetColor.LAGOON,
    val categoryIds: Set<Long> = emptySet(),
    val alert: Boolean = false,
    val carryOver: Boolean = false,
    val suggestion: Long? = null,
    val moving: Long? = null,
    val nameMissing: Boolean = false,
    val amountMissing: Boolean = false,
    val categoriesMissing: Boolean = false,
)
