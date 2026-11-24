package com.cauri.core.data.repository

import com.cauri.core.data.model.Account
import com.cauri.core.data.model.AccountBalance
import com.cauri.core.data.model.NewAccount
import java.time.Instant
import kotlinx.coroutines.flow.MutableStateFlow

/** In-memory [AccountRepository] for tests: created accounts get the ids 2, 3, 4… in order, Cash being 1. */
class FakeAccountRepository : AccountRepository {
    val created = mutableListOf<NewAccount>()

    /** The accounts [accountOf] finds, by provider. */
    val byProvider = mutableMapOf<String, Account>()

    /** Accounts [accountsOf] finds besides those of [byProvider]: a second account of a bank. */
    val others = mutableListOf<Account>()

    /** Numbers set through [setNumber], by account. */
    val numbers = mutableMapOf<Long, String>()

    /** Names set through [rename], by account. */
    val names = mutableMapOf<Long, String>()

    override val accounts = MutableStateFlow(emptyList<Account>())

    override val balances = MutableStateFlow(emptyList<AccountBalance>())

    /** Balances typed through [recordBalance], each with its account and time. */
    val recordedBalances = mutableListOf<Triple<Long, Long, Instant>>()

    override suspend fun recordBalance(accountId: Long, amount: Long, at: Instant) {
        recordedBalances += Triple(accountId, amount, at)
    }

    override suspend fun createAccounts(accounts: List<NewAccount>) {
        accounts.forEach { createAccount(it) }
    }

    override suspend fun createAccount(account: NewAccount): Long {
        created += account
        val id = created.size + 1L
        byProvider[account.provider] = Account(
            id = id,
            name = account.name,
            kind = account.kind,
            provider = account.provider,
            currency = account.currency,
            number = account.number,
        )
        return id
    }

    override suspend fun accountOf(provider: String): Account? = byProvider[provider]

    override suspend fun accountsOf(provider: String): List<Account> =
        listOfNotNull(byProvider[provider]) + others.filter { it.provider == provider }

    override suspend fun setNumber(id: Long, number: String) {
        numbers[id] = number
    }

    override suspend fun rename(id: Long, name: String) {
        names[id] = name
    }
}
