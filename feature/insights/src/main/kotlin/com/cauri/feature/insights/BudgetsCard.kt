package com.cauri.feature.insights

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.cauri.core.data.model.BudgetProgress
import com.cauri.core.data.model.BudgetsOverview
import com.cauri.core.design.R as DesignR
import com.cauri.core.design.format.formatFcfa
import io.github.krawist.design.glass.GlassSurface
import com.cauri.core.design.theme.CauriRadius
import com.cauri.core.design.theme.CauriSpacing
import com.cauri.core.design.theme.CauriTheme
import com.cauri.feature.insights.budgets.BudgetBar
import com.cauri.feature.insights.budgets.BudgetDot
import com.cauri.feature.insights.budgets.LeftOrOver
import kotlin.math.abs

/**
 * « Budgets » in « Analyses »: what they have left out of what they may spend, each budget with its bar, and what no
 * budget covers; « Gérer » opens « Budgets ».
 */
@Composable
internal fun BudgetsCard(overview: BudgetsOverview, onManage: () -> Unit) {
    val palette = CauriTheme.palette
    GlassSurface(shape = RoundedCornerShape(CauriRadius.card), modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(CauriSpacing.l + 2.dp),
            verticalArrangement = Arrangement.spacedBy(CauriSpacing.m),
        ) {
            Title(onManage = onManage)
            if (overview.budgets.isEmpty()) {
                Text(
                    text = stringResource(R.string.insights_budgets_none),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.muted,
                )
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(CauriSpacing.s),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    // Gone over all together: how far, never a negative amount left.
                    val over = overview.remaining < 0
                    Text(
                        text = stringResource(R.string.insights_amount, formatFcfa(abs(overview.remaining))),
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (over) palette.coralText else palette.ink,
                    )
                    Text(
                        text = stringResource(
                            if (over) R.string.insights_budgets_over else R.string.insights_budgets_remaining,
                            formatFcfa(overview.budgeted),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.muted,
                        modifier = Modifier.padding(bottom = 3.dp),
                    )
                }
                overview.budgets.forEach { BudgetLine(progress = it) }
            }
            if (overview.outside > 0) {
                Text(
                    text = stringResource(R.string.insights_budgets_outside, formatFcfa(overview.outside)),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.muted,
                )
            }
        }
    }
}

// « Budgets » and « Gérer ».
@Composable
private fun Title(onManage: () -> Unit) {
    val palette = CauriTheme.palette
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = stringResource(R.string.insights_budgets),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = palette.ink,
            modifier = Modifier.weight(1f),
        )
        Row(
            modifier = Modifier.clickable(role = Role.Button, onClick = onManage),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.insights_budgets_manage),
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                color = palette.accentText,
            )
            Icon(
                painter = painterResource(DesignR.drawable.ic_chevron),
                contentDescription = null,
                tint = palette.accentText,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

// Its mark, name and « 60 000 / 90 000 », its bar, and what is left or how far over.
@Composable
private fun BudgetLine(progress: BudgetProgress) {
    val palette = CauriTheme.palette
    Column(verticalArrangement = Arrangement.spacedBy(CauriSpacing.xs + 2.dp)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(CauriSpacing.s),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BudgetDot(color = progress.budget.color, size = 10.dp)
            Text(
                text = progress.budget.name,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = palette.ink,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stringResource(
                    R.string.insights_budget_spent_of,
                    formatFcfa(progress.spent),
                    formatFcfa(progress.available),
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.muted,
            )
        }
        BudgetBar(spent = progress.spent, available = progress.available, color = progress.budget.color)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            LeftOrOver(progress = progress)
        }
    }
}
