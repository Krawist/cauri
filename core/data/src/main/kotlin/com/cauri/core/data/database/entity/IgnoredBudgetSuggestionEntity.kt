package com.cauri.core.data.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey
import java.time.Instant

/**
 * A category whose suggested budget the user ignored: Cauri suggests none again for it.
 *
 * @property categoryId The category.
 * @property ignoredAt When the user ignored it.
 */
@Entity(
    tableName = "ignored_budget_suggestions",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
internal data class IgnoredBudgetSuggestionEntity(@PrimaryKey val categoryId: Long, val ignoredAt: Instant)
