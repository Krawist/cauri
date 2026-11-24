package com.cauri.feature.insights.budgets

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import kotlinx.serialization.Serializable

/** Budgets tab. */
@Serializable
data object BudgetsGraph

@Serializable
internal data object BudgetsRoute

/** « Budgets » (CAU-58): the budgets of the user, each covering some expense categories, and their sheet. */
fun NavGraphBuilder.budgetsGraph() {
    navigation<BudgetsGraph>(startDestination = BudgetsRoute) {
        composable<BudgetsRoute> { BudgetsScreen() }
    }
}
