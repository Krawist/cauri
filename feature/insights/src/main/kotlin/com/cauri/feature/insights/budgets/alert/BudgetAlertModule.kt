package com.cauri.feature.insights.budgets.alert

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
internal abstract class BudgetAlertModule {
    @Binds
    abstract fun bindBudgetAlertNotifier(impl: BudgetAlertNotifierImpl): BudgetAlertNotifier

    @Binds
    abstract fun bindBudgetAlertWatcher(impl: BudgetAlertWatcherImpl): BudgetAlertWatcher
}
