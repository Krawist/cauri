package com.cauri.core.data.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * A category covered by a budget: one budget at most per category.
 *
 * @property categoryId The top-level expense category.
 * @property budgetId The budget covering it.
 */
@Entity(
    tableName = "budget_categories",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = BudgetEntity::class,
            parentColumns = ["id"],
            childColumns = ["budgetId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("budgetId")],
)
internal data class BudgetCategoryEntity(@PrimaryKey val categoryId: Long, val budgetId: Long)
