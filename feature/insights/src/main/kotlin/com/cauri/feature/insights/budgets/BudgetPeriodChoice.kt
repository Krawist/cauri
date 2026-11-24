package com.cauri.feature.insights.budgets

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.cauri.core.data.model.BudgetPeriod
import com.cauri.core.design.component.rememberCauriHaptics
import com.cauri.core.design.theme.CauriRadius
import com.cauri.core.design.theme.CauriTheme
import com.cauri.feature.insights.R

private val ChoiceHeight = 56.dp

/** « Par mois » over « Par semaine », [period] raised; [onChange] with the one tapped. */
@Composable
internal fun BudgetPeriodChoice(period: BudgetPeriod, onChange: (BudgetPeriod) -> Unit) {
    val palette = CauriTheme.palette
    val haptics = rememberCauriHaptics()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(ChoiceHeight)
            .background(palette.chip, RoundedCornerShape(CauriRadius.control))
            .padding(3.dp),
    ) {
        BudgetPeriod.entries.forEach { choice ->
            val chosen = choice == period
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(
                        if (chosen) palette.segment else Color.Transparent,
                        RoundedCornerShape(CauriRadius.control - 3.dp),
                    )
                    .clickable(role = Role.RadioButton) {
                        haptics.select()
                        onChange(choice)
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(
                        if (choice == BudgetPeriod.MONTH) R.string.budget_by_month else R.string.budget_by_week,
                    ),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (chosen) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                    color = if (chosen) palette.ink else palette.muted,
                )
            }
        }
    }
}
