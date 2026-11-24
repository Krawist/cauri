package com.cauri.core.data.service

import java.time.LocalDate

/**
 * A period of a budget.
 *
 * @property start Its first day.
 * @property end The day after its last.
 */
internal data class ClosedPeriod(val start: LocalDate, val end: LocalDate)
