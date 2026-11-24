package com.cauri.feature.insights.budgets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.cauri.core.data.model.BudgetPeriod
import com.cauri.core.design.component.rememberCauriHaptics
import io.github.krawist.design.glass.GlassSurface
import com.cauri.core.design.theme.CauriRadius
import com.cauri.core.design.theme.CauriSpacing
import com.cauri.core.design.theme.CauriTheme
import com.cauri.feature.insights.R

private val RowHeight = 52.dp

/** « M'alerter à 80 % » and « Reporter le reste au mois suivant » of [draft], [onChange] with each switch. */
@Composable
internal fun BudgetSwitches(draft: BudgetDraft, onChange: (BudgetDraft) -> Unit) {
    val palette = CauriTheme.palette
    GlassSurface(shape = RoundedCornerShape(CauriRadius.control), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(horizontal = CauriSpacing.m + 2.dp)) {
            SwitchRow(
                text = stringResource(R.string.budget_alert),
                on = draft.alert,
                onChange = { onChange(draft.copy(alert = it)) },
            )
            HorizontalDivider(color = palette.chip)
            SwitchRow(
                text = stringResource(
                    if (draft.period == BudgetPeriod.MONTH) R.string.budget_carry_month else R.string.budget_carry_week,
                ),
                on = draft.carryOver,
                onChange = { onChange(draft.copy(carryOver = it)) },
            )
        }
    }
}

@Composable
private fun SwitchRow(text: String, on: Boolean, onChange: (Boolean) -> Unit) {
    val palette = CauriTheme.palette
    val haptics = rememberCauriHaptics()
    Row(
        modifier = Modifier.fillMaxWidth().height(RowHeight),
        horizontalArrangement = Arrangement.spacedBy(CauriSpacing.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
            color = palette.ink,
            modifier = Modifier.weight(1f),
        )
        Switch(
            checked = on,
            onCheckedChange = {
                haptics.select()
                onChange(it)
            },
            colors = SwitchDefaults.colors(
                checkedTrackColor = palette.accent,
                checkedThumbColor = Color.White,
                uncheckedTrackColor = palette.trackStrong,
                uncheckedThumbColor = Color.White,
                uncheckedBorderColor = Color.Transparent,
            ),
        )
    }
}
