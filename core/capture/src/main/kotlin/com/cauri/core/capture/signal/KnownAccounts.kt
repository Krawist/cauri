package com.cauri.core.capture.signal

import com.cauri.core.data.model.AccountKind
import com.cauri.core.data.model.NewAccount
import com.cauri.core.data.model.knownBanks
import com.cauri.core.data.model.knownMobileMoney
import com.cauri.core.data.model.knownPrepaidCards

private const val CURRENCY = "XAF"

/**
 * The account to create to follow [key]: a provider (« UBA »), or a provider and the key of an account number its
 * messages write (« UBA#912…83 », [accountChoiceKey]), named as the user would declare it, followed by that number;
 * `null` when Cauri does not know the provider.
 */
internal fun knownAccount(key: String): NewAccount? {
    val provider = key.substringBefore(NUMBER_SEPARATOR)
    val number = key.substringAfter(NUMBER_SEPARATOR, missingDelimiterValue = "").ifEmpty { null }
    return knownProvider(provider)?.let { account ->
        account.copy(name = number?.let { "${account.name} $it" } ?: account.name, number = number)
    }
}

/** The key under which the choice to follow [account] or not is kept: its provider, and its number when known. */
internal fun accountChoiceKey(account: NewAccount): String =
    account.number?.let { "${account.provider}$NUMBER_SEPARATOR$it" } ?: account.provider

private const val NUMBER_SEPARATOR = '#'

private fun knownProvider(provider: String): NewAccount? {
    val mobileMoney = knownMobileMoney.firstOrNull { it.code == provider }?.let { it.code to it.name }
    val bank = knownBanks.firstOrNull { it.code == provider }?.let { it.code to it.name }
    val card = knownPrepaidCards.firstOrNull { it.code == provider }?.let { it.code to it.name }
    val kind = when {
        mobileMoney != null -> AccountKind.MOBILE_MONEY
        bank != null -> AccountKind.BANK
        else -> AccountKind.PREPAID_CARD
    }
    return (mobileMoney ?: bank ?: card)?.let { (code, name) ->
        NewAccount(name = name, kind = kind, provider = code, currency = CURRENCY)
    }
}
