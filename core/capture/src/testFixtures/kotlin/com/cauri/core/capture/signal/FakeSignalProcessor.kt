package com.cauri.core.capture.signal

import com.cauri.core.data.model.NewAccount
import kotlinx.coroutines.flow.MutableStateFlow

/** In-memory [SignalProcessor] for tests: it records the calls and reads nothing. */
class FakeSignalProcessor : SignalProcessor {
    override val proposedAccounts = MutableStateFlow<List<NewAccount>>(emptyList())
    override val ignoredAccounts = MutableStateFlow<List<NewAccount>>(emptyList())
    override val numberChoices = MutableStateFlow<List<AccountNumberChoice>>(emptyList())

    /** How many times [process] ran. */
    var processed = 0
    val followed = mutableListOf<NewAccount>()
    val ignored = mutableListOf<NewAccount>()

    /** The numbers chosen, each with its account. */
    val chosen = mutableListOf<Pair<Long, String>>()

    override suspend fun process() {
        processed++
    }

    override suspend fun follow(account: NewAccount) {
        followed += account
        proposedAccounts.value -= account
        ignoredAccounts.value -= account
    }

    override suspend fun ignore(account: NewAccount) {
        ignored += account
        ignoredAccounts.value += proposedAccounts.value.filter { it == account }
        proposedAccounts.value -= account
    }

    override suspend fun chooseNumber(accountId: Long, number: String) {
        chosen += accountId to number
        numberChoices.value = numberChoices.value.filterNot { it.account.id == accountId }
    }
}
