package io.paritytech.polkadotapp.feature_backup_impl.domain

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.novasama.substrate_sdk_android.encrypt.mnemonic.MnemonicCreator
import io.paritytech.polkadotapp.feature_account_api.data.repository.AccountRepository
import io.paritytech.polkadotapp.feature_backup_impl.data.PasskeyCheck
import io.paritytech.polkadotapp.feature_backup_impl.data.WalletBackup
import io.paritytech.polkadotapp.feature_backup_impl.data.WalletBackupStore
import io.paritytech.polkadotapp.tools_backup_api.domain.PasskeyCredentialId
import io.paritytech.polkadotapp.tools_backup_api.domain.PasskeyPresence
import io.paritytech.polkadotapp.tools_backup_api.domain.PasskeyWallet
import io.paritytech.polkadotapp.tools_backup_api.domain.WalletPasskeysService
import io.paritytech.polkadotapp.tools_backup_api.domain.error.PasskeyError
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.time.Instant

class RealWalletBackupStatusServiceTest {
    private val passkeyId = PasskeyCredentialId("passkey-id")
    private val storedEntropy = ByteArray(16) { 7 }
    private val passkeyRecord = WalletBackup.Passkey(
        id = passkeyId,
        lastCheck = PasskeyCheck(PasskeyPresence.MISSING, Instant.fromEpochMilliseconds(1_000L)),
        isPhraseConfirmed = false,
    )

    private val walletBackupStore = mockk<WalletBackupStore>()
    private val walletPasskeysService = mockk<WalletPasskeysService>()
    private val accountRepository = mockk<AccountRepository>()
    private val recordPasskeyPresence = mockk<RecordPasskeyPresenceUseCase>()
    private val statusService = RealWalletBackupStatusService(
        walletBackupStore = walletBackupStore,
        walletPasskeysService = walletPasskeysService,
        accountRepository = accountRepository,
        recordPasskeyPresence = recordPasskeyPresence,
    )

    @Test
    fun `a passkey deriving the stored wallet is recorded as found`() = runTest {
        withRecord(passkeyRecord)
        withStoredWallet()
        withDerivedWallet(Result.success(PasskeyWallet(passkeyId, storedEntropy.copyOf())))

        val result = statusService.checkPasskeyOnRequest()

        assertTrue("Expected success, got $result", result.isSuccess)
        verifyRecorded(PasskeyPresence.FOUND)
    }

    @Test
    fun `a passkey that isn't found is recorded as missing`() = runTest {
        withRecord(passkeyRecord)
        withDerivedWallet(Result.failure(PasskeyError.NotFound))

        val result = statusService.checkPasskeyOnRequest()

        assertTrue("Expected success, got $result", result.isSuccess)
        verifyRecorded(PasskeyPresence.MISSING)
    }

    @Test
    fun `a cancelled check records nothing`() = runTest {
        withRecord(passkeyRecord)
        withDerivedWallet(Result.failure(PasskeyError.Cancelled))

        val result = statusService.checkPasskeyOnRequest()

        assertSame(PasskeyError.Cancelled, result.exceptionOrNull())
        verifyNothingRecorded()
    }

    @Test
    fun `a passkey deriving another wallet fails and records nothing`() = runTest {
        withRecord(passkeyRecord)
        withStoredWallet()
        withDerivedWallet(Result.success(PasskeyWallet(passkeyId, ByteArray(16) { 8 })))

        val result = statusService.checkPasskeyOnRequest()

        assertTrue("Expected a failure, got $result", result.isFailure)
        verifyNothingRecorded()
    }

    @Test
    fun `a phrase wallet can't be checked on request`() = runTest {
        withRecord(WalletBackup.GeneratedPhrase)
        withSilentCheckSupported(false)

        val result = statusService.checkPasskeyOnRequest()

        assertTrue("Expected a failure, got $result", result.isFailure)
        assertFalse(statusService.canCheckPasskeyOnRequest())
    }

    @Test
    fun `a passkey wallet can be checked on request only without the silent check`() = runTest {
        withRecord(passkeyRecord)

        withSilentCheckSupported(false)
        assertTrue(statusService.canCheckPasskeyOnRequest())

        withSilentCheckSupported(true)
        assertFalse(statusService.canCheckPasskeyOnRequest())
    }

    @Test
    fun `an unreadable record can't be checked on request`() = runTest {
        withSilentCheckSupported(false)
        every { walletBackupStore.observe() } returns flowOf(passkeyRecord)
        coEvery { walletBackupStore.read() } returns Result.failure(IllegalStateException("corrupted record"))

        assertFalse(statusService.canCheckPasskeyOnRequest())
    }

    @Test
    fun `only a passkey wallet with an unconfirmed phrase needs the phrase confirmed`() = runTest {
        val records = listOf(
            passkeyRecord,
            passkeyRecord.copy(isPhraseConfirmed = true),
            WalletBackup.GeneratedPhrase,
            WalletBackup.ImportedPhrase,
        )

        val needsConfirmation = records.map { record -> needsPhraseConfirmation(record) }

        assertEquals(listOf(true, false, false, false), needsConfirmation)
    }

    private suspend fun needsPhraseConfirmation(record: WalletBackup): Boolean {
        withRecord(record)

        return statusService.observeNeedsPhraseConfirmation().first()
    }

    private fun withRecord(record: WalletBackup) {
        coEvery { walletBackupStore.read() } returns Result.success(record)
        every { walletBackupStore.observe() } returns flowOf(record)
        coEvery { recordPasskeyPresence(any(), any()) } returns Result.success(Unit)
    }

    private fun withStoredWallet() {
        coEvery { accountRepository.getWalletMnemonic() } returns MnemonicCreator.fromEntropy(storedEntropy)
    }

    private fun withDerivedWallet(result: Result<PasskeyWallet>) {
        coEvery { walletPasskeysService.deriveWalletFromPasskey(passkeyId) } returns result
    }

    private fun withSilentCheckSupported(isSupported: Boolean) {
        every { walletPasskeysService.canFindPasskeySilently() } returns isSupported
    }

    private fun verifyRecorded(presence: PasskeyPresence) {
        coVerify(exactly = 1) { recordPasskeyPresence(passkeyId, presence) }
    }

    private fun verifyNothingRecorded() {
        coVerify(exactly = 0) { recordPasskeyPresence(any(), any()) }
    }
}
