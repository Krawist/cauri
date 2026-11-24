package com.cauri.feature.insights.budgets

import com.cauri.core.data.model.Budget

/** What the user does on « Budgets » and in the sheet of a budget. */
internal interface BudgetsActions {
    /** Opens the sheet of a new budget. */
    fun onNew()

    /** Opens the sheet of [budget]. */
    fun onEdit(budget: Budget)

    /** Closes the sheet without saving. */
    fun onClose()

    /** Keeps [draft] as typed: its name, period, colour and switches. */
    fun onDraftChange(draft: BudgetDraft)

    /** Keeps the amount typed, digits only. */
    fun onAmountChange(text: String)

    /** Adds or removes [categoryId]; a category of another budget asks first. */
    fun onCategory(categoryId: Long)

    /** Answers whether the category of another budget moves to this one. */
    fun onMove(confirmed: Boolean)

    /** Takes the amount Cauri suggests. */
    fun onUseSuggestion()

    /** Saves the budget, once it has a name, an amount and a category; else points out what is missing. */
    fun onSave()

    /** Deletes the budget: its categories go back outside any budget. */
    fun onDelete()
}
