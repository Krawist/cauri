package com.cauri.feature.insights.budgets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cauri.core.data.model.Budget
import com.cauri.core.data.model.CategoryNature
import com.cauri.core.data.repository.BudgetRepository
import com.cauri.core.data.repository.CategoryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.YearMonth
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * « Budgets »: where each budget stands in its period, what is left and what no budget covers; the sheet of a budget
 * creates or edits it (name, amount, period, colour, categories, alert and carry-over) or deletes it.
 */
// One function per action of the screen and its sheet.
@Suppress("TooManyFunctions")
@HiltViewModel
internal class BudgetsViewModel @Inject constructor(
    private val budgets: BudgetRepository,
    categories: CategoryRepository,
    clock: Clock,
) : ViewModel(),
    BudgetsActions {
    private val state = MutableStateFlow(BudgetsUiState(month = YearMonth.now(clock)))

    val uiState: StateFlow<BudgetsUiState> = state.asStateFlow()

    private var suggesting: Job? = null

    init {
        viewModelScope.launch {
            combine(budgets.overview, categories.categories) { overview, all -> overview to all }
                .collect { (overview, all) ->
                    state.update { current ->
                        current.copy(
                            overview = overview,
                            // A budget covers top-level expense categories: their sub-categories count in them.
                            categories = all.filter { it.nature == CategoryNature.EXPENSE && it.parentId == null },
                            budgetOf = overview.budgets.flatMap { progress ->
                                progress.budget.categoryIds.map { it to progress.budget }
                            }.toMap(),
                        )
                    }
                }
        }
    }

    override fun onNew() =
        open(BudgetDraft(color = nextColor(state.value.overview?.budgets.orEmpty().map { it.budget })))

    override fun onEdit(budget: Budget) = open(
        BudgetDraft(
            id = budget.id,
            name = budget.name,
            amount = budget.amount.toString(),
            period = budget.period,
            color = budget.color,
            categoryIds = budget.categoryIds.toSet(),
            alert = budget.alert,
            carryOver = budget.carryOver,
        ),
    )

    override fun onClose() = state.update { it.copy(draft = null) }

    override fun onDraftChange(draft: BudgetDraft) {
        val before = state.value.draft
        state.update { it.copy(draft = draft) }
        if (before?.categoryIds != draft.categoryIds || before.period != draft.period) suggest()
    }

    override fun onAmountChange(text: String) = edit {
        it.copy(amount = text.filter(Char::isDigit).take(MAX_DIGITS).trimStart('0'), amountMissing = false)
    }

    override fun onCategory(categoryId: Long) {
        val draft = state.value.draft ?: return
        val other = state.value.budgetOf[categoryId]
        when {
            categoryId in draft.categoryIds -> onDraftChange(draft.copy(categoryIds = draft.categoryIds - categoryId))
            // A category of another budget moves only once the user says so.
            other != null && other.id != draft.id -> edit { it.copy(moving = categoryId) }
            else -> onDraftChange(draft.copy(categoryIds = draft.categoryIds + categoryId, categoriesMissing = false))
        }
    }

    override fun onMove(confirmed: Boolean) {
        val draft = state.value.draft ?: return
        val moving = draft.moving ?: return
        if (confirmed) {
            onDraftChange(
                draft.copy(categoryIds = draft.categoryIds + moving, moving = null, categoriesMissing = false),
            )
        } else {
            edit { it.copy(moving = null) }
        }
    }

    override fun onUseSuggestion() = edit { draft ->
        draft.suggestion?.let { draft.copy(amount = it.toString(), amountMissing = false) } ?: draft
    }

    override fun onSave() {
        val draft = state.value.draft ?: return
        val amount = draft.amount.toLongOrNull()?.takeIf { it > 0 }
        if (draft.name.isBlank() || amount == null || draft.categoryIds.isEmpty()) {
            edit {
                it.copy(
                    nameMissing = draft.name.isBlank(),
                    amountMissing = amount == null,
                    categoriesMissing = draft.categoryIds.isEmpty(),
                )
            }
            return
        }
        val kept = state.value.overview?.budgets?.firstOrNull { it.budget.id == draft.id }?.budget
        state.update { it.copy(draft = null) }
        viewModelScope.launch {
            budgets.save(
                budget = Budget(
                    id = draft.id,
                    name = draft.name,
                    amount = amount,
                    period = draft.period,
                    color = draft.color,
                    // In the user's order.
                    categoryIds = state.value.categories.map { it.id }.filter { it in draft.categoryIds },
                    alert = draft.alert,
                    carryOver = draft.carryOver,
                    carryOverSince = kept?.carryOverSince,
                    alertedAt = kept?.alertedAt,
                ),
                suggested = draft.suggestion,
            )
        }
    }

    override fun onDelete() {
        val draft = state.value.draft ?: return
        state.update { it.copy(draft = null) }
        if (draft.id != 0L) viewModelScope.launch { budgets.delete(draft.id) }
    }

    private fun open(draft: BudgetDraft) {
        state.update { it.copy(draft = draft) }
        suggest()
    }

    private fun edit(change: (BudgetDraft) -> BudgetDraft) = state.update { current ->
        current.copy(draft = current.draft?.let(change))
    }

    // What Cauri suggests for the categories and the period chosen, read again after each change of them.
    private fun suggest() {
        val draft = state.value.draft ?: return
        suggesting?.cancel()
        suggesting = viewModelScope.launch {
            val suggestion = draft.categoryIds.takeIf { it.isNotEmpty() }
                ?.let { budgets.suggest(categoryIds = it, period = draft.period) }
            edit { it.copy(suggestion = suggestion) }
        }
    }

    private companion object {
        // 10 000 000 F at most, as the other amounts typed.
        const val MAX_DIGITS = 8
    }
}
