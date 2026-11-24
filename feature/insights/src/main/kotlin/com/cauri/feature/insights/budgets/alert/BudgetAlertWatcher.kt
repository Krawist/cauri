package com.cauri.feature.insights.budgets.alert

/** Tells the user once a budget reaches 80 %, once a period, when its alert is on. */
interface BudgetAlertWatcher {
    /** Follows the budgets for as long as the app lives, notifying each one as it reaches 80 %. */
    fun start()
}
