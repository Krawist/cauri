package com.cauri.core.capture.signal

import com.cauri.core.ai.LanguageModel
import com.cauri.core.capture.reminder.ReminderDecider
import com.cauri.core.data.model.NewAccount
import com.cauri.core.data.model.RawSignal
import com.cauri.core.data.preferences.UserPreferencesRepository
import com.cauri.core.data.repository.AccountRepository
import com.cauri.core.data.repository.RawSignalRepository
import com.cauri.core.data.repository.TransactionRepository
import com.cauri.core.data.repository.TransferRepository
import com.cauri.core.data.repository.VisitRepository
import com.cauri.core.parsing.MessageParser
import com.cauri.core.parsing.ModelMessageReader
import com.cauri.core.parsing.model.ParsedMessage
import com.cauri.core.parsing.model.ReceivedMessage
import java.time.Clock
import java.time.Duration
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Default implementation for [SignalProcessor]. */
@Singleton
// One dependency per kind of data the processing reads or writes, one function per step of the reading.
@Suppress("LongParameterList", "TooManyFunctions")
internal class SignalProcessorImpl @Inject constructor(
    private val rawSignalRepository: RawSignalRepository,
    private val templateCatalogRepository: TemplateCatalogRepository,
    private val messageParser: MessageParser,
    private val detectionService: DetectionService,
    private val accountRepository: AccountRepository,
    private val transactionRepository: TransactionRepository,
    private val transferRepository: TransferRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val visitRepository: VisitRepository,
    private val reminders: ReminderDecider,
    private val languageModel: LanguageModel,
    private val modelReader: ModelMessageReader,
    private val clock: Clock,
) : SignalProcessor {
    // The listener and the screens may ask at the same time: a signal must be read only once.
    private val mutex = Mutex()

    override val proposedAccounts: Flow<List<NewAccount>> = preferencesRepository.proposedAccounts.map(::known)

    override val ignoredAccounts: Flow<List<NewAccount>> = preferencesRepository.ignoredAccounts.map(::known)

    private val choices = MutableStateFlow<List<AccountNumberChoice>>(emptyList())

    override val numberChoices: StateFlow<List<AccountNumberChoice>> = choices.asStateFlow()

    // The account numbers the messages of each provider write, read from every signal once, then from each new one.
    private var numbersSeen: MutableMap<String, MutableSet<String>>? = null

    override suspend fun process() {
        mutex.withLock { readSignals() }
    }

    private suspend fun readSignals() {
        val unparsed = rawSignalRepository.unparsed().mapNotNull { signal -> parse(signal)?.let { signal to it } }
        unparsed.forEach { (_, parsed) -> see(parsed) }
        resolveNumbers()
        unparsed.forEach { (signal, parsed) -> record(signal, parsed) }
            // Then the phone's model, when it has one, for the messages no template knows.
            if (languageModel.isAvailable()) readWithModel()
            // A transfer between two accounts comes as two messages: once both are read, they become one transfer.
            transferRepository.linkTransfers()
            // A payment read during a visit to a shop is what was spent there.
            visitRepository.attachTransactions(clock.instant())
            // Each new card: notify now, in the evening, or not at all.
            reminders.decidePending()
    }

    // The operation [parsed] in [signal], on its account; an account the user does not have is offered instead. One
    // bank may hold several of the user's accounts: the account is the one with the number the message writes. A
    // message without number goes to the bank's one account, unless its messages write several numbers: the SMS of
    // the same operation tells, the message stays raw. While the user has not said which number is theirs, nothing.
    private suspend fun record(signal: RawSignal, parsed: ParsedMessage) {
        val accounts = accountRepository.accountsOf(parsed.provider)
        val number = parsed.account
        val account = if (number == null) {
            accounts.singleOrNull()?.takeIf { numbersSeen()[parsed.provider].orEmpty().size <= 1 }
        } else {
            accounts.firstOrNull { it.number == number }
        }
        val offered = knownAccount(parsed.provider)?.let { known ->
            when {
                accounts.isEmpty() -> known
                number != null && accounts.none { it.number == null } -> known.copy(number = number)
                else -> null
            }
        }?.let(::accountChoiceKey)
        if (account != null) {
            val operation = detectionService.detect(
                signal = signal,
                parsed = parsed,
                account = account,
                accounts = accountRepository.accounts.first(),
            )
            transactionRepository.recordDetected(operation)
        } else if (offered != null) {
            preferencesRepository.proposeAccount(offered)
        }
    }

    // What a template reads in [signal]; `null` when none does.
    private fun parse(signal: RawSignal): ParsedMessage? = messageParser.parse(
        message = signal.toMessage(),
        catalog = templateCatalogRepository.catalog,
        zone = ZoneId.systemDefault(),
    )

    // Keeps the account number [parsed] writes among those of its provider.
    private suspend fun see(parsed: ParsedMessage) {
        parsed.account?.let { numbersSeen().getOrPut(parsed.provider) { mutableSetOf() } += it }
    }

    // The account numbers each provider's messages write, by provider: read from every signal the first time.
    private suspend fun numbersSeen(): MutableMap<String, MutableSet<String>> = numbersSeen
        ?: rawSignalRepository.all()
            .mapNotNull { signal -> parse(signal)?.let { parsed -> parsed.account?.let { parsed.provider to it } } }
            .groupBy({ it.first }, { it.second })
            .mapValues { (_, numbers) -> numbers.toMutableSet() }
            .toMutableMap()
            .also { numbersSeen = it }

    // An account whose number Cauri does not know takes the one its bank's messages write, the others' numbers left
    // out; with several, the user says which (numberChoices).
    private suspend fun resolveNumbers() {
        val seen = numbersSeen()
        val pending = accountRepository.accounts.first().filter { it.number == null }.mapNotNull { account ->
            val others = accountRepository.accountsOf(account.provider).mapNotNull { it.number }.toSet()
            val numbers = seen[account.provider].orEmpty().minus(others).sorted()
            if (numbers.size == 1) accountRepository.setNumber(id = account.id, number = numbers.single())
            AccountNumberChoice(account = account, numbers = numbers).takeIf { numbers.size > 1 }
        }
        choices.value = pending
    }

    // Each recent message no template read is asked about once, a few at a time: the model takes seconds each. Only
    // what it copied from the message is kept (ModelMessageReader); the operation waits « à confirmer » as any other.
    private suspend fun readWithModel() {
        rawSignalRepository.unreadByModel(since = clock.instant() - MODEL_WINDOW, limit = MODEL_BATCH)
            .forEach { signal ->
                val message = signal.toMessage()
                // No answer, such as AICore busy: the message is asked about again next time.
                val answer = languageModel.answer(modelReader.prompt(message)) ?: return@forEach
                rawSignalRepository.markReadByModel(signal.id)
                modelReader.read(answer, message, templateCatalogRepository.catalog)?.let { record(signal, it) }
            }
    }

    override suspend fun follow(account: NewAccount) {
        val existing = accountRepository.accountsOf(account.provider)
        val followed = if (account.number == null) {
            existing.isNotEmpty()
        } else {
            existing.any { it.number == account.number }
        }
        if (!followed) accountRepository.createAccount(account)
        preferencesRepository.clearAccountChoice(accountChoiceKey(account))
        process()
    }

    override suspend fun ignore(account: NewAccount) {
        preferencesRepository.ignoreAccount(accountChoiceKey(account))
    }

    override suspend fun chooseNumber(accountId: Long, number: String) {
        mutex.withLock {
            accountRepository.setNumber(id = accountId, number = number)
            // What was read on it from the messages of another number is read again, on the right account.
            val read = transactionRepository.signalsOn(accountId).toSet()
            val elsewhere = rawSignalRepository.all()
                .filter { it.id in read }
                .filter { signal -> parse(signal)?.account.let { it != null && it != number } }
                .map { it.id }
            transactionRepository.forgetSignals(elsewhere)
            readSignals()
        }
    }

    private fun known(providers: Set<String>): List<NewAccount> = providers.sorted().mapNotNull(::knownAccount)

    private fun RawSignal.toMessage() =
        ReceivedMessage(packageName = sender, title = title, text = text, receivedAt = receivedAt)

    private companion object {
        // An older message is history: what it reports was spent long ago.
        val MODEL_WINDOW: Duration = Duration.ofDays(7)
        const val MODEL_BATCH = 10
    }
}
