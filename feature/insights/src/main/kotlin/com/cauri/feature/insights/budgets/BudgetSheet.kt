package com.cauri.feature.insights.budgets

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.cauri.core.data.model.BudgetColor
import com.cauri.core.data.model.BudgetPeriod
import com.cauri.core.design.R as DesignR
import com.cauri.core.design.component.CauriTextField
import com.cauri.core.design.component.dashedBorder
import com.cauri.core.design.component.rememberCauriHaptics
import com.cauri.core.design.format.FcfaVisualTransformation
import com.cauri.core.design.format.formatFcfa
import com.cauri.core.design.theme.CauriRadius
import com.cauri.core.design.theme.CauriSpacing
import com.cauri.core.design.theme.CauriTheme
import com.cauri.feature.insights.R

private val ButtonHeight = 56.dp
private val MarkSize = 48.dp
private val MarkRadius = 16.dp
private val CloseSize = 40.dp
private val SwatchSize = 36.dp
private val ChipHeight = 38.dp

/**
 * The sheet of a budget, as the mockup « Modifier le budget »: its mark, « Budget mensuel » over its name, then its
 * name, amount and period, what Cauri suggests, its colour, its categories (one budget each), « M'alerter à 80 % »,
 * « Reporter le reste », « Supprimer » for a budget saved and « Enregistrer ».
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BudgetSheet(draft: BudgetDraft, state: BudgetsUiState, actions: BudgetsActions) {
    val palette = CauriTheme.palette
    ModalBottomSheet(
        onDismissRequest = actions::onClose,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        // The sheet is its own window: there is nothing of the screen to blur, so the sheet colour is opaque.
        containerColor = palette.sheet.compositeOver(palette.background),
        contentColor = palette.ink,
        scrimColor = palette.scrim,
        dragHandle = { BottomSheetDefaults.DragHandle(color = palette.handle) },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = CauriSpacing.xl, end = CauriSpacing.xl, bottom = CauriSpacing.l),
            verticalArrangement = Arrangement.spacedBy(CauriSpacing.l),
        ) {
            SheetHeader(draft = draft, onClose = actions::onClose)
            NameField(draft = draft, onChange = actions::onDraftChange)
            AmountAndPeriod(draft = draft, actions = actions)
            draft.suggestion?.let { Suggestion(amount = it, period = draft.period, onUse = actions::onUseSuggestion) }
            ColorChoices(draft = draft, onChange = actions::onDraftChange)
            Categories(draft = draft, state = state, onCategory = actions::onCategory)
            BudgetSwitches(draft = draft, onChange = actions::onDraftChange)
            Buttons(draft = draft, actions = actions)
        }
    }
    draft.moving?.let { moving ->
        val category = state.categories.firstOrNull { it.id == moving }
        val from = state.budgetOf[moving]
        if (category != null && from != null) {
            BudgetMoveDialog(category = category.name, from = from.name, onAnswer = actions::onMove)
        }
    }
}

// Its colour, « Budget mensuel » over its name, and the cross.
@Composable
private fun SheetHeader(draft: BudgetDraft, onClose: () -> Unit) {
    val palette = CauriTheme.palette
    Row(
        horizontalArrangement = Arrangement.spacedBy(CauriSpacing.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(MarkSize).background(colorOf(draft.color), RoundedCornerShape(MarkRadius)))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = stringResource(
                    if (draft.period == BudgetPeriod.MONTH) R.string.budget_monthly else R.string.budget_weekly,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = palette.muted,
            )
            Text(
                text = draft.name.ifBlank { stringResource(R.string.budget_new) },
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = palette.ink,
                maxLines = 1,
            )
        }
        Box(
            modifier = Modifier
                .size(CloseSize)
                .background(palette.chip, CircleShape)
                .clickable(role = Role.Button, onClick = onClose),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(DesignR.drawable.ic_help_close),
                contentDescription = stringResource(R.string.budget_close),
                tint = palette.ink,
            )
        }
    }
}

@Composable
private fun NameField(draft: BudgetDraft, onChange: (BudgetDraft) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(CauriSpacing.s)) {
        Label(R.string.budget_name)
        CauriTextField(
            value = draft.name,
            onValueChange = { onChange(draft.copy(name = it, nameMissing = false)) },
            missing = draft.nameMissing,
            textStyle = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Next,
            ),
            placeholder = stringResource(R.string.budget_name_hint),
        )
    }
}

// « Montant » and « Période » side by side: « Par mois » over « Par semaine ».
@Composable
private fun AmountAndPeriod(draft: BudgetDraft, actions: BudgetsActions) {
    val palette = CauriTheme.palette
    Row(horizontalArrangement = Arrangement.spacedBy(CauriSpacing.m - 2.dp)) {
        Column(modifier = Modifier.weight(AMOUNT_WEIGHT), verticalArrangement = Arrangement.spacedBy(CauriSpacing.s)) {
            Label(R.string.budget_amount)
            CauriTextField(
                value = draft.amount,
                onValueChange = actions::onAmountChange,
                missing = draft.amountMissing,
                textStyle = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                visualTransformation = FcfaVisualTransformation,
                trailing = {
                    Text(
                        text = stringResource(R.string.budget_currency),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.muted,
                    )
                },
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(CauriSpacing.s)) {
            Label(R.string.budget_period)
            BudgetPeriodChoice(period = draft.period, onChange = { actions.onDraftChange(draft.copy(period = it)) })
        }
    }
}

// « Cauri propose 28 000 F : … », a tap taking it.
@Composable
private fun Suggestion(amount: Long, period: BudgetPeriod, onUse: () -> Unit) {
    val palette = CauriTheme.palette
    Text(
        text = stringResource(
            if (period == BudgetPeriod.MONTH) R.string.budget_suggestion_month else R.string.budget_suggestion_week,
            formatFcfa(amount),
        ),
        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
        color = palette.accentText,
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.accentSoft, RoundedCornerShape(CauriRadius.control))
            .clickable(role = Role.Button, onClick = onUse)
            .padding(horizontal = CauriSpacing.m + 2.dp, vertical = CauriSpacing.m),
    )
}

// The colours of the budgets, the chosen one ringed.
@Composable
private fun ColorChoices(draft: BudgetDraft, onChange: (BudgetDraft) -> Unit) {
    val palette = CauriTheme.palette
    val description = stringResource(R.string.budget_color)
    Column(verticalArrangement = Arrangement.spacedBy(CauriSpacing.s)) {
        Label(R.string.budget_color)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            BudgetColor.entries.forEach { color ->
                Box(
                    modifier = Modifier
                        .size(SwatchSize)
                        .background(colorOf(color), CircleShape)
                        .then(if (color == draft.color) Modifier.border(3.dp, palette.ink, CircleShape) else Modifier)
                        .clickable(role = Role.RadioButton) { onChange(draft.copy(color = color)) }
                        .semantics { contentDescription = description },
                )
            }
        }
    }
}

// « Catégories incluses »: those chosen ticked in the budget's colour, those of another budget dashed with its name;
// under them the rule of the categories, or, once saved without one, what is missing.
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Categories(draft: BudgetDraft, state: BudgetsUiState, onCategory: (Long) -> Unit) {
    val palette = CauriTheme.palette
    val haptics = rememberCauriHaptics()
    val shape = RoundedCornerShape(ChipHeight / 2)
    Column(verticalArrangement = Arrangement.spacedBy(CauriSpacing.s)) {
        Label(R.string.budget_categories)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(CauriSpacing.s),
            verticalArrangement = Arrangement.spacedBy(CauriSpacing.s),
        ) {
            state.categories.forEach { category ->
                val chosen = category.id in draft.categoryIds
                val other = state.budgetOf[category.id]?.takeIf { !chosen && it.id != draft.id }
                val look = when {
                    chosen -> Modifier
                        .background(colorOf(draft.color).copy(alpha = SOFT_ALPHA), shape)
                        .border(1.5.dp, colorOf(draft.color), shape)
                    other != null -> Modifier.dashedBorder(color = palette.handle, radius = ChipHeight / 2)
                    else -> Modifier.background(palette.chip, shape)
                }
                Row(
                    modifier = Modifier
                        .height(ChipHeight)
                        .then(look)
                        .clickable(role = Role.Checkbox) {
                            haptics.select()
                            onCategory(category.id)
                        }
                        .padding(horizontal = CauriSpacing.m + 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(CauriSpacing.xs + 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (chosen) {
                        Icon(
                            painter = painterResource(DesignR.drawable.ic_check),
                            contentDescription = null,
                            tint = palette.ink,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                    Text(
                        text = other?.let { stringResource(R.string.budget_category_elsewhere, category.name, it.name) }
                            ?: category.name,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (chosen) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                        color = if (other != null) palette.muted else palette.ink,
                    )
                }
            }
        }
        Text(
            text = stringResource(if (draft.categoriesMissing) R.string.budget_categories_missing else NOTE),
            style = MaterialTheme.typography.labelSmall,
            color = if (draft.categoriesMissing) palette.coralText else palette.muted,
        )
    }
}

// « Supprimer » for a budget saved, and « Enregistrer ».
@Composable
private fun Buttons(draft: BudgetDraft, actions: BudgetsActions) {
    val palette = CauriTheme.palette
    val haptics = rememberCauriHaptics()
    Row(
        modifier = Modifier.padding(top = CauriSpacing.s),
        horizontalArrangement = Arrangement.spacedBy(CauriSpacing.m - 2.dp),
    ) {
        if (draft.id != 0L) {
            TextButton(
                onClick = {
                    haptics.reject()
                    actions.onDelete()
                },
                modifier = Modifier.weight(1f).height(ButtonHeight).background(palette.chip, CircleShape),
            ) {
                Text(
                    text = stringResource(R.string.budget_delete),
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.coralText,
                )
            }
        }
        Button(
            onClick = {
                haptics.confirm()
                actions.onSave()
            },
            modifier = Modifier.weight(SAVE_WEIGHT).height(ButtonHeight),
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent),
        ) {
            Text(text = stringResource(R.string.budget_save), style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun Label(@StringRes text: Int) {
    Text(
        text = stringResource(text),
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
        color = CauriTheme.palette.muted,
    )
}

private const val AMOUNT_WEIGHT = 1.3f
private const val SAVE_WEIGHT = 1.6f
private val NOTE = R.string.budget_categories_note

// The fill of a category chosen: its budget's colour, light.
private const val SOFT_ALPHA = 0.18f
