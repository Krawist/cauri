package com.cauri.core.data.service

import com.cauri.core.data.database.dao.ExpenseForTiop
import com.cauri.core.data.model.Category
import com.cauri.core.data.model.CategoryIcon
import com.cauri.core.data.model.CategoryNature
import com.cauri.core.data.model.FoodExpense
import com.cauri.core.data.model.FoodKind
import java.text.Normalizer
import javax.inject.Inject
import javax.inject.Singleton

/** Default implementation for [FoodExpenseService]. */
@Singleton
internal class FoodExpenseServiceImpl @Inject constructor() : FoodExpenseService {
    override fun foodCategory(categories: Collection<Category>): Category? = categories.firstOrNull {
        it.nature == CategoryNature.EXPENSE && it.parentId == null && it.isFood()
    } ?: categories.firstOrNull { it.nature == CategoryNature.EXPENSE && it.isFood() }

    override fun foodExpenses(
        expenses: Collection<ExpenseForTiop>,
        categories: Collection<Category>,
    ): List<FoodExpense> {
        val byId = categories.associateBy { it.id }
        return expenses.mapNotNull { expense ->
            val category = byId[expense.categoryId]
            val parent = category?.parentId?.let(byId::get)
            // A card still to type proposes its amount: Tiop's estimate, or the usual one of the shop.
            val amount = expense.amount.takeIf { it > 0 } ?: expense.proposedAmount?.takeIf { it > 0 }
            val food = listOfNotNull(category, parent).any { it.isFood() }
            amount?.takeIf { food }?.let {
                FoodExpense(
                    transactionId = expense.transactionId,
                    amount = it,
                    spentAt = expense.occurredAt,
                    merchant = expense.counterparty ?: expense.placeName,
                    kind = kind(listOfNotNull(expense.counterparty, expense.placeName, category?.name)),
                    reference = expense.reference,
                    mealId = expense.mealId,
                )
            }
        }
    }

    /**
     * Returns whether this category is food: it has the food icon, or its name says so, such as « Alimentation », for a
     * category the user created without an icon.
     */
    private fun Category.isFood(): Boolean = icon == CategoryIcon.FOOD || FOOD_NAMES.containsMatchIn(plain(name))

    /** Shopping when one of [names] names a supermarket or a market, accents and case ignored; a meal otherwise. */
    private fun kind(names: Collection<String>): FoodKind {
        val shopping = names.any { GROCERIES.containsMatchIn(plain(it)) }
        return if (shopping) FoodKind.GROCERIES else FoodKind.RESTAURANT
    }

    /** Returns the [text] in lower case and without accents, such as « marche mokolo » for « Marché Mokolo ». */
    private fun plain(text: String): String = Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD)
        .filterNot { Character.getType(it) == Character.NON_SPACING_MARK.toInt() }

    private companion object {
        // The words of food in the name of a category, without accents, at the start of a word.
        val FOOD_NAMES = listOf(
            "alimentation",
            "cantine",
            "food",
            "manger",
            "nourriture",
            "repas",
            "resto",
            "snack",
            "vivres",
        ).joinToString(separator = "|", prefix = "\\b(", postfix = ")").toRegex()

        // The supermarkets of Cameroon and the words of shopping, without accents, at the start of a word:
        // « marche » finds the markets (« Marché Mokolo »), « supermarch » the « Supermarché ».
        val GROCERIES = listOf(
            "carrefour",
            "casino",
            "courses",
            "dovv",
            "epicerie",
            "mahima",
            "marche",
            "market",
            "niki",
            "santa lucia",
            "spar",
            "superette",
            "supermarch",
        ).joinToString(separator = "|", prefix = "\\b(", postfix = ")").toRegex()
    }
}
