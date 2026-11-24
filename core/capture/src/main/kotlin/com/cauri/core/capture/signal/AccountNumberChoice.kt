package com.cauri.core.capture.signal

import com.cauri.core.data.model.Account

/**
 * An account whose number Cauri does not know, while the messages of its bank write several: the user says which is
 * theirs.
 *
 * @property account The account, such as « UBA ».
 * @property numbers The keys of the numbers its bank's messages write (« 912…83 »), in order.
 */
data class AccountNumberChoice(val account: Account, val numbers: List<String>)
