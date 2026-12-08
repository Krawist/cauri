package com.cauri.core.data.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * What ties an expense to the Tiop app (CAU-59): the expense Tiop sent when the user went to buy a dish, or the meal
 * Tiop linked to it once the user said what they ate.
 *
 * @property transactionId The expense; the link goes with it when it is deleted.
 * @property reference Tiop's identifier of the expense it sent; `null` for an expense Tiop did not send.
 * @property mealId Tiop's identifier of the meal linked to the expense; `null` while none is linked.
 */
@Entity(
    tableName = "tiop_links",
    foreignKeys = [
        ForeignKey(
            entity = TransactionEntity::class,
            parentColumns = ["id"],
            childColumns = ["transactionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("reference", unique = true)],
)
internal data class TiopLinkEntity(
    @PrimaryKey val transactionId: Long,
    val reference: String?,
    val mealId: String?,
)
