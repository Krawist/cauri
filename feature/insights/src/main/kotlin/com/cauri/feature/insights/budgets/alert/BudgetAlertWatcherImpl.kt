package com.cauri.feature.insights.budgets.alert

import com.cauri.core.data.repository.BudgetRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Default implementation for [BudgetAlertWatcher]. */
@Singleton
internal class BudgetAlertWatcherImpl @Inject constructor(
    private val budgets: BudgetRepository,
    private val notifier: BudgetAlertNotifier,
) : BudgetAlertWatcher {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private var started = false

    override fun start() {
        if (started) return
        started = true
        // The budgets change with each expense recorded, whatever records it: no periodic job is needed.
        scope.launch {
            budgets.alerts.collect { reached ->
                // Kept as told only once shown: Cauri tells it again once its notifications are allowed.
                reached.filter { notifier.show(it) }.forEach { budgets.markAlerted(it.budget.id) }
            }
        }
    }
}
