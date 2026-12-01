package io.paritytech.polkadotapp.feature_usernames_impl.domain.claimUnavailable

import io.mockk.every
import io.mockk.mockk
import io.paritytech.polkadotapp.feature_account_api.data.repository.AccountRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class ClaimUnavailableInteractorTest {
    private val accountRepository = mockk<AccountRepository>()
    private val interactor = ClaimUnavailableInteractor(accountRepository)

    @Test
    fun `a device with a wallet cannot recover another one`() = runTest {
        every { accountRepository.areAccountsInitializedFlow() } returns flowOf(true)

        assertEquals(false, interactor.observeCanRecoverWallet().first())
    }

    @Test
    fun `a device without a wallet can recover one`() = runTest {
        every { accountRepository.areAccountsInitializedFlow() } returns flowOf(false)

        assertEquals(true, interactor.observeCanRecoverWallet().first())
    }
}
