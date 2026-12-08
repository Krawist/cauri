package com.cauri.core.data.service

import com.cauri.core.data.database.dao.ExpenseForTiop
import com.cauri.core.data.model.Category
import com.cauri.core.data.model.FoodExpense

/** Which expenses are food, for the Tiop app (CAU-59), and whether each is a meal or shopping. */
internal interface FoodExpenseService {
    /**
     * The food category of [categories]: the first expense category with the food icon or a name of food, such as
     * « Alimentation », a top-level one first; `null` when there is none.
     */
    fun foodCategory(categories: Collection<Category>): Category?

    /**
     * The food [expenses], those of a category with the food icon or a name of food, or under one, in the order
     * given; each a meal, or shopping when its merchant, its place or its category names a supermarket or a market. An
     * expense without an amount is left out.
     */
    fun foodExpenses(expenses: Collection<ExpenseForTiop>, categories: Collection<Category>): List<FoodExpense>
}
