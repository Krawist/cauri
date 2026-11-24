package com.cauri.feature.insights.budgets.alert

import com.cauri.core.data.model.BudgetProgress

/** Shows the notification that a budget reached 80 %. */
internal interface BudgetAlertNotifier {
    /** Shows it for [progress]; `false` when Cauri may not show notifications. */
    fun show(progress: BudgetProgress): Boolean
}
