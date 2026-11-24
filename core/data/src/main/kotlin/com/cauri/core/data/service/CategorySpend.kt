package com.cauri.core.data.service

import java.time.Instant

/**
 * An expense counted, as the budgets read it.
 *
 * @property categoryId Its category, a sub-category's parent; `null` for none.
 * @property amount Amount, in minor units of XAF.
 * @property occurredAt When it happened.
 */
internal data class CategorySpend(val categoryId: Long?, val amount: Long, val occurredAt: Instant)
