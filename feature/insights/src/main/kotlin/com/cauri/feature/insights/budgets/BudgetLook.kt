package com.cauri.feature.insights.budgets

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cauri.core.data.model.Budget
import com.cauri.core.data.model.BudgetColor
import com.cauri.core.design.theme.CauriTheme

private val BarHeight = 10.dp
private val OverGap = 2.dp

/** The colour of a new budget: the first that none of [budgets] has yet. */
internal fun nextColor(budgets: List<Budget>): BudgetColor {
    val used = budgets.map { it.color }.toSet()
    return BudgetColor.entries.firstOrNull { it !in used } ?: BudgetColor.LAGOON
}

/** The palette's colour of [color]. */
@Composable
internal fun colorOf(color: BudgetColor): Color {
    val palette = CauriTheme.palette
    return when (color) {
        BudgetColor.LAGOON -> palette.accent
        BudgetColor.GOLD -> palette.gold
        BudgetColor.VIOLET -> palette.violet
        BudgetColor.PINK -> palette.pink
        BudgetColor.BLUE -> palette.blue
        BudgetColor.GREEN -> palette.greenText
        BudgetColor.NEUTRAL -> palette.muted
    }
}

/** The round mark of a budget, in its [color]. */
@Composable
internal fun BudgetDot(color: BudgetColor, size: Dp = 12.dp) {
    Box(Modifier.size(size).background(colorOf(color), CircleShape))
}

/**
 * What a budget spent of what it [available]: its [color] over the track; once over, its colour up to what it may
 * spend, then the overrun in coral.
 */
@Composable
internal fun BudgetBar(spent: Long, available: Long, color: BudgetColor, modifier: Modifier = Modifier) {
    val palette = CauriTheme.palette
    val shape = RoundedCornerShape(BarHeight / 2)
    if (spent > available) {
        Row(
            modifier = modifier.fillMaxWidth().height(BarHeight),
            horizontalArrangement = Arrangement.spacedBy(OverGap),
        ) {
            if (available > 0) {
                Box(
                    Modifier.weight(available.toFloat()).fillMaxHeight().background(
                        colorOf(color),
                        RoundedCornerShape(topStart = BarHeight / 2, bottomStart = BarHeight / 2),
                    ),
                )
            }
            Box(
                Modifier.weight((spent - available).toFloat()).fillMaxHeight().background(
                    palette.coral,
                    RoundedCornerShape(topEnd = BarHeight / 2, bottomEnd = BarHeight / 2),
                ),
            )
        }
    } else {
        Box(modifier = modifier.fillMaxWidth().height(BarHeight).background(palette.track, shape)) {
            if (spent > 0) {
                Box(
                    Modifier.fillMaxWidth(spent.toFloat() / available).fillMaxHeight()
                        .background(colorOf(color), shape),
                )
            }
        }
    }
}
