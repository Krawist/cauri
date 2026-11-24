package com.cauri.core.data.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.cauri.core.data.model.BudgetColor
import com.cauri.core.data.model.BudgetPeriod
import java.time.Instant

/**
 * A budget of the user; its categories are [BudgetCategoryEntity] rows.
 *
 * @property id Generated identifier.
 * @property name What the user calls it.
 * @property amount Amount a period, in minor units of XAF.
 * @property period Whether it starts again each month or each week.
 * @property color Its colour.
 * @property alert Whether Cauri tells the user once 80 % of it is spent in a period.
 * @property carryOverSince When the carry-over was turned on, or the period changed with it on; `null` when off.
 * @property suggestedAmount Amount Cauri suggested, in the same unit, next to the one kept; `null` when typed alone.
 * @property alertedAt When Cauri last told that 80 % of it was spent; `null` before the first time.
 * @property createdAt When the user created it: the budgets show in that order.
 */
@Entity(tableName = "budgets")
internal data class BudgetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val amount: Long,
    val period: BudgetPeriod,
    val color: BudgetColor,
    val alert: Boolean,
    val carryOverSince: Instant?,
    val suggestedAmount: Long?,
    val alertedAt: Instant?,
    val createdAt: Instant,
)
