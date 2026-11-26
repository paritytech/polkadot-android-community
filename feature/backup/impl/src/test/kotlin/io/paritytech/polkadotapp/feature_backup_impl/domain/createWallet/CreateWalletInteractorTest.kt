package io.paritytech.polkadotapp.feature_backup_impl.domain.createWallet

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.paritytech.polkadotapp.feature_backup_impl.domain.InitWalletUseCase
import io.paritytech.polkadotapp.feature_backup_impl.domain.NewWallet
import io.paritytech.polkadotapp.tools_authentication_api.domain.DeviceLockStatus
import io.paritytech.polkadotapp.tools_backup_api.domain.PasskeyCredentialId
import io.paritytech.polkadotapp.tools_backup_api.domain.PasskeyWallet
import io.paritytech.polkadotapp.tools_backup_api.domain.WalletPasskeysService
import io.paritytech.polkadotapp.tools_backup_api.domain.error.PasskeyError
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CreateWalletInteractorTest {
    private val passkeyWallet = PasskeyWallet(PasskeyCredentialId("passkey-id"), ByteArray(16) { 3 })

    private val walletPasskeysService = mockk<WalletPasskeysService>()
    private val initWallet = mockk<InitWalletUseCase>()
    private val interactor = CreateWalletInteractor(walletPasskeysService, initWallet, mockk<DeviceLockStatus>())

    @Test
    fun `a new passkey initialises the wallet from it`() = runTest {
        coEvery { walletPasskeysService.createWalletPasskey() } returns Result.success(passkeyWallet)
        coEvery { initWallet(any()) } returns Result.success(Unit)

        val result = interactor.createPasskeyWallet()

        assertTrue("Expected success, got ${result.exceptionOrNull()}", result.isSuccess)
        coVerify { initWallet(match { it is NewWallet.FromPasskey && it.wallet === passkeyWallet }) }
    }

    @Test
    fun `a failed passkey writes no wallet`() = runTest {
        coEvery { walletPasskeysService.createWalletPasskey() } returns Result.failure(PasskeyError.Cancelled)

        val result = interactor.createPasskeyWallet()

        assertEquals(PasskeyError.Cancelled, result.exceptionOrNull())
        coVerify(exactly = 0) { initWallet(any()) }
    }
}
