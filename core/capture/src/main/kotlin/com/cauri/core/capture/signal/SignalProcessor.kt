package com.cauri.core.capture.signal

import com.cauri.core.data.model.NewAccount
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * Reads the raw signals with the templates and records what they report as transactions « à confirmer ». A message
 * about an account the user does not have creates nothing: Cauri offers to follow that account, and respects a refusal
 * until the user changes their mind. One bank may hold several of the user's accounts: a message goes to the account
 * with the number it writes.
 */
interface SignalProcessor {
    /** The accounts Cauri offers to follow, having recognised their messages. */
    val proposedAccounts: Flow<List<NewAccount>>

    /** The accounts the user chose not to follow. */
    val ignoredAccounts: Flow<List<NewAccount>>

    /** The accounts whose number the user must choose among those their bank's messages write. */
    val numberChoices: StateFlow<List<AccountNumberChoice>>

    /**
     * Reads every signal no template read yet, oldest first, then links the debits and credits that are transfers
     * between the user's accounts; safe to call at any time, runs once at a time.
     */
    suspend fun process()

    /** Creates [account] and reads its messages received so far. */
    suspend fun follow(account: NewAccount)

    /** Stops offering [account]: its messages stay raw. */
    suspend fun ignore(account: NewAccount)

    /**
     * Keeps [number] as the one of the account [accountId]: the operations read on it from messages of another number
     * are forgotten and read again, on the account of their number or offered to follow.
     */
    suspend fun chooseNumber(accountId: Long, number: String)
}
