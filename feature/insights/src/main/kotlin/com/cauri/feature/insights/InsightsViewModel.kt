package com.cauri.feature.insights

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cauri.core.data.model.Budget
import com.cauri.core.data.model.BudgetSuggestion
import com.cauri.core.data.repository.BudgetRepository
import com.cauri.core.data.repository.InsightsRepository
import com.cauri.feature.insights.budgets.nextColor
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.YearMonth
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * « Analyses »: the figures of the month (the cash part, the cost of a habit), where the budgets stand, and the
 * budgets Cauri suggests from real spending, after four weeks: the user accepts each, a budget of its category alone,
 * adjusts it or ignores it, and the card goes.
 */
@HiltViewModel
internal class InsightsViewModel @Inject constructor(
    private val budgets: BudgetRepository,
    private val insights: InsightsRepository,
    clock: Clock,
) : ViewModel() {
    private val state = MutableStateFlow(InsightsUiState(month = YearMonth.now(clock)))

    val uiState: StateFlow<InsightsUiState> = state.asStateFlow()

    init {
        viewModelScope.launch { state.update { it.copy(suggestions = budgets.suggestions()) } }
        viewModelScope.launch { budgets.overview.collect { overview -> state.update { it.copy(budgets = overview) } } }
    }

    /** Reads the figures again, as the screen comes back: an expense may have come since. */
    fun refresh() {
        viewModelScope.launch {
            val figures = insights.insights()
            state.update { it.copy(insights = figures) }
        }
    }

    /** Keeps [suggestion] as a budget of its category alone. */
    fun onAccept(suggestion: BudgetSuggestion) = answer(suggestion) { save(it, amount = it.amount) }

    /** Opens the field of the amount of [suggestion], or closes it with `null`. */
    fun onAdjust(suggestion: BudgetSuggestion?) = state.update { it.copy(adjusting = suggestion) }

    /** Keeps [amount], in FCFA, as the budget of the suggestion being adjusted, next to the one suggested. */
    fun onAmount(amount: Long) {
        val suggestion = state.value.adjusting ?: return
        state.update { it.copy(adjusting = null) }
        answer(suggestion) { save(it, amount = amount) }
    }

    /** Ignores [suggestion]: Cauri suggests none again for its category. */
    fun onIgnore(suggestion: BudgetSuggestion) = answer(suggestion) { budgets.ignore(it.categoryId) }

    // A budget named after the category, in the first colour no budget has yet.
    private suspend fun save(suggestion: BudgetSuggestion, amount: Long) {
        budgets.save(
            budget = Budget(
                name = suggestion.categoryName,
                amount = amount,
                color = nextColor(budgets.budgets.first()),
                categoryIds = listOf(suggestion.categoryId),
            ),
            suggested = suggestion.amount,
        )
    }

    // The card goes at once; the answer is saved behind, and the budgets follow.
    private fun answer(suggestion: BudgetSuggestion, save: suspend (BudgetSuggestion) -> Unit) {
        state.update { current -> current.copy(suggestions = current.suggestions - suggestion) }
        viewModelScope.launch { save(suggestion) }
    }
}
