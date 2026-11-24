package com.cauri.feature.insights.budgets

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.cauri.core.design.theme.CauriTheme
import com.cauri.feature.insights.R

/** « Déplacer Alimentation ? », the [category] being in the budget [from]: « Déplacer » or « Annuler » ([onAnswer]). */
@Composable
internal fun BudgetMoveDialog(category: String, from: String, onAnswer: (Boolean) -> Unit) {
    val palette = CauriTheme.palette
    AlertDialog(
        onDismissRequest = { onAnswer(false) },
        containerColor = palette.background,
        title = { Text(text = stringResource(R.string.budget_move_title, category)) },
        text = { Text(text = stringResource(R.string.budget_move_text, category, from)) },
        confirmButton = {
            TextButton(onClick = { onAnswer(true) }) {
                Text(text = stringResource(R.string.budget_move), color = palette.accentText)
            }
        },
        dismissButton = {
            TextButton(onClick = { onAnswer(false) }) {
                Text(text = stringResource(R.string.budget_cancel), color = palette.muted)
            }
        },
    )
}

