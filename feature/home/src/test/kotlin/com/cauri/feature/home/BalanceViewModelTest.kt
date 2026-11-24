package com.cauri.feature.home

import com.cauri.core.data.repository.FakeAccountRepository
import io.kotest.matchers.shouldBe
import java.time.Clock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
internal class BalanceViewModelTest {
    private val accounts = FakeAccountRepository()
    private lateinit var viewModel: BalanceViewModel

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        viewModel = BalanceViewModel(accounts = accounts, clock = Clock.systemUTC())
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Nested
    inner class OnRename {
        @Test
        fun `should rename the account`() {
            // when
            viewModel.onRename(accountId = 3, name = "UBA Perso")

            // then
            accounts.names shouldBe mapOf(3L to "UBA Perso")
        }
    }
}
