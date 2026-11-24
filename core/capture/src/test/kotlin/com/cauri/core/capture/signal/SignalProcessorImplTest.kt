package com.cauri.core.capture.signal

import com.cauri.core.ai.FakeLanguageModel
import com.cauri.core.capture.reminder.CountingDecider
import com.cauri.core.data.model.Account
import com.cauri.core.data.model.AccountKind
import com.cauri.core.data.model.DetectedType
import com.cauri.core.data.model.NewAccount
import com.cauri.core.data.preferences.FakeUserPreferencesRepository
import com.cauri.core.data.repository.FakeAccountRepository
import com.cauri.core.data.repository.FakeRawSignalRepository
import com.cauri.core.data.repository.FakeTransactionRepository
import com.cauri.core.data.repository.FakeTransferRepository
import com.cauri.core.data.repository.FakeVisitRepository
import com.cauri.core.parsing.MessageParserImpl
import com.cauri.core.parsing.ModelMessageReaderImpl
import com.cauri.core.parsing.model.Direction
import com.cauri.core.parsing.model.MessageKind
import com.cauri.core.parsing.model.MessageTemplate
import com.cauri.core.parsing.model.TemplateCatalog
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import java.time.Clock
import java.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test

internal class SignalProcessorImplTest {
    private val rawSignals = FakeRawSignalRepository()
    private val accounts = FakeAccountRepository()
    private val transactions = FakeTransactionRepository()
    private val transfers = FakeTransferRepository()
    private val preferences = FakeUserPreferencesRepository()
    private val visits = FakeVisitRepository()
    private val model = FakeLanguageModel().apply { available = false }

    // A made-up template: the processing, not the operators' formats, is tested here.
    private val processor = SignalProcessorImpl(
        rawSignalRepository = rawSignals,
        templateCatalogRepository = object : TemplateCatalogRepository {
            override val catalog = TemplateCatalog(
                version = "test",
                templates = listOf(
                    MessageTemplate(
                        id = "orange-money.payment",
                        version = 1,
                        provider = "ORANGE_MONEY",
                        senders = listOf("OrangeMoney"),
                        kind = MessageKind.PAYMENT,
                        direction = Direction.DEBIT,
                        currency = "XAF",
                        pattern = "Paiement de (?<amount>\\d+) FCFA",
                    ),
                    MessageTemplate(
                        id = "uba.debit",
                        version = 1,
                        provider = "UBA",
                        senders = listOf("UBA"),
                        kind = MessageKind.PAYMENT,
                        direction = Direction.DEBIT,
                        currency = "XAF",
                        pattern = "DEBIT (?<amount>\\d+) Compte: (?<account>\\S+)",
                    ),
                ),
            )
        },
        messageParser = MessageParserImpl(),
        detectionService = DetectionServiceImpl(),
        accountRepository = accounts,
        transactionRepository = transactions,
        transferRepository = transfers,
        preferencesRepository = preferences,
        visitRepository = visits,
        reminders = CountingDecider(),
        languageModel = model,
        modelReader = ModelMessageReaderImpl(),
        clock = Clock.systemUTC(),
    )

    @Nested
    inner class Process {
        @Test
        fun `should record what a signal reports on the account of its provider`() = runTest {
            // given
            val accountId = accounts.createAccount(orangeMoney())
            payment(text = "Paiement de 2500 FCFA")

            // when
            processor.process()

            // then
            transactions.detected.map { Triple(it.accountId, it.type, it.amount) } shouldContainExactly
                listOf(Triple(accountId, DetectedType.EXPENSE, 2_500L))
        }

        @Test
        fun `should offer to follow an account it recognises messages of`() = runTest {
            // given
            payment(text = "Paiement de 2500 FCFA")

            // when
            processor.process()

            // then
            processor.proposedAccounts.first() shouldContainExactly listOf(orangeMoney())
            transactions.detected.shouldBeEmpty()
        }

        @Test
        fun `should not offer again an account the user ignored`() = runTest {
            // given
            processor.ignore(orangeMoney())
            payment(text = "Paiement de 2500 FCFA")

            // when
            processor.process()

            // then
            processor.proposedAccounts.first().shouldBeEmpty()
        }

        @Test
        fun `should link the transfers once the signals are read`() = runTest {
            // given
            accounts.createAccount(orangeMoney())
            payment(text = "Paiement de 2500 FCFA")

            // when
            processor.process()

            // then
            transfers.linkRuns shouldBe 1
        }

        @Test
        fun `should have the phone's model read a message no template recognises, once`() = runTest {
            // given
            val accountId = accounts.createAccount(orangeMoney())
            payment(text = "Achat 1500 FCFA chez Boulangerie Test")
            model.available = true
            model.answer = """{"kind": "PAYMENT", "direction": "DEBIT", "amount": "1500"}"""
            processor.process()

            // when
            processor.process()

            // then
            transactions.detected.map { Triple(it.accountId, it.amount, it.templateVersion) } shouldContainExactly
                listOf(Triple(accountId, 1_500L, "model.gemini-nano@1"))
            model.prompts.size shouldBe 1
        }

        @Test
        fun `should keep nothing the model computed`() = runTest {
            // given
            accounts.createAccount(orangeMoney())
            payment(text = "Achat 1500 FCFA, frais 50 FCFA")
            model.available = true

            // when
            model.answer = """{"kind": "PAYMENT", "direction": "DEBIT", "amount": "1550"}"""
            processor.process()

            // then
            transactions.detected.shouldBeEmpty()
        }

        @Test
        fun `should leave a message no template recognises`() = runTest {
            // given
            accounts.createAccount(orangeMoney())
            payment(text = "Votre code est 1234")

            // when
            processor.process()

            // then
            transactions.detected.shouldBeEmpty()
            processor.proposedAccounts.first().shouldBeEmpty()
        }
    }

    @Nested
    inner class AccountNumbers {
        @Test
        fun `should record a message on the account of the number it writes`() = runTest {
            // given
            accounts.byProvider["UBA"] = uba(id = 3, number = "912…83")
            accounts.others += uba(id = 4, number = "180…24")
            ubaDebit(text = "DEBIT 5000 Compte: 180XXXXXXX24")

            // when
            processor.process()

            // then
            transactions.detected.map { it.accountId } shouldContainExactly listOf(4L)
        }

        @Test
        fun `should offer to follow the account of a number the user does not follow`() = runTest {
            // given
            accounts.byProvider["UBA"] = uba(id = 3, number = "912…83")
            ubaDebit(text = "DEBIT 5000 Compte: 180XXXXXXX24")

            // when
            processor.process()

            // then
            transactions.detected.shouldBeEmpty()
            processor.proposedAccounts.first() shouldContainExactly listOf(
                NewAccount(
                    name = "UBA 180…24",
                    kind = AccountKind.BANK,
                    provider = "UBA",
                    currency = "XAF",
                    number = "180…24",
                ),
            )
        }

        @Test
        fun `should give an account the one number its bank's messages write`() = runTest {
            // given
            val account = uba(id = 3, number = null)
            accounts.byProvider["UBA"] = account
            accounts.accounts.value = listOf(account)
            ubaDebit(text = "DEBIT 5000 Compte: 912XXXXXXX83")

            // when
            processor.process()

            // then
            accounts.numbers shouldBe mapOf(3L to "912…83")
        }

        @Test
        fun `should ask which number is the account's when its bank's messages write several`() = runTest {
            // given
            val account = uba(id = 3, number = null)
            accounts.byProvider["UBA"] = account
            accounts.accounts.value = listOf(account)
            ubaDebit(text = "DEBIT 5000 Compte: 912XXXXXXX83")
            ubaDebit(text = "DEBIT 7000 Compte: 180XXXXXXX24")

            // when
            processor.process()

            // then
            processor.numberChoices.value shouldContainExactly
                listOf(AccountNumberChoice(account = account, numbers = listOf("180…24", "912…83")))
            transactions.detected.shouldBeEmpty()
        }
    }

    @Nested
    inner class ChooseNumber {
        @Test
        fun `should read again what another number's messages recorded on the account`() = runTest {
            // given
            accounts.byProvider["UBA"] = uba(id = 3, number = null)
            ubaDebit(text = "DEBIT 5000 Compte: 912XXXXXXX83")
            ubaDebit(text = "DEBIT 7000 Compte: 180XXXXXXX24")
            transactions.signalsByAccount[3] = listOf(1L, 2L)

            // when
            processor.chooseNumber(accountId = 3, number = "912…83")

            // then
            accounts.numbers shouldBe mapOf(3L to "912…83")
            transactions.forgotten shouldContainExactly listOf(2L)
        }
    }

    @Nested
    inner class Follow {
        @Test
        fun `should create the account and read its messages received so far`() = runTest {
            // given
            payment(text = "Paiement de 2500 FCFA")
            processor.process()

            // when
            processor.follow(orangeMoney())

            // then
            accounts.created shouldContainExactly listOf(orangeMoney())
            transactions.detected.map { it.amount } shouldContainExactly listOf(2_500L)
            processor.proposedAccounts.first().shouldBeEmpty()
        }

        @Test
        fun `should let the user follow an account they ignored`() = runTest {
            // given
            processor.ignore(orangeMoney())

            // when
            processor.follow(orangeMoney())

            // then
            processor.ignoredAccounts.first().shouldBeEmpty()
            accounts.created shouldContainExactly listOf(orangeMoney())
        }
    }

    @Nested
    inner class Ignore {
        @Test
        fun `should stop offering the account`() = runTest {
            // given
            payment(text = "Paiement de 2500 FCFA")
            processor.process()

            // when
            processor.ignore(orangeMoney())

            // then
            processor.proposedAccounts.first().shouldBeEmpty()
            processor.ignoredAccounts.first() shouldBe listOf(orangeMoney())
        }
    }

    private suspend fun payment(text: String) {
        rawSignals.record(
            sender = "com.samsung.android.messaging",
            title = "OrangeMoney",
            text = text,
            // Recent: the model reads the messages of the last week only.
            receivedAt = Instant.now(),
        )
    }

    private suspend fun ubaDebit(text: String) {
        rawSignals.record(
            sender = "com.samsung.android.messaging",
            title = "UBA",
            text = text,
            receivedAt = Instant.now(),
        )
    }

    private fun uba(id: Long, number: String?) =
        Account(id = id, name = "UBA", kind = AccountKind.BANK, provider = "UBA", currency = "XAF", number = number)

    private fun orangeMoney() =
        NewAccount(name = "Orange Money", kind = AccountKind.MOBILE_MONEY, provider = "ORANGE_MONEY", currency = "XAF")
}
