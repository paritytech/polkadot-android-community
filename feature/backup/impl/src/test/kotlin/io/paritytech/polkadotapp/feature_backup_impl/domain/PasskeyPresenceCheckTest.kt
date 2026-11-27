package io.paritytech.polkadotapp.feature_backup_impl.domain

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.paritytech.polkadotapp.common.data.memory.ComputationalScope
import io.paritytech.polkadotapp.feature_backup_impl.data.PasskeyCheck
import io.paritytech.polkadotapp.feature_backup_impl.data.WalletBackup
import io.paritytech.polkadotapp.feature_backup_impl.data.WalletBackupStore
import io.paritytech.polkadotapp.tools_backup_api.domain.WalletPasskeysService
import io.paritytech.polkadotapp.tools_passkeys_api.domain.PasskeyExistenceCheck
import io.paritytech.polkadotapp.tools_passkeys_api.domain.PasskeyId
import io.paritytech.polkadotapp.tools_passkeys_api.domain.error.PasskeyError
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.time.Instant

class PasskeyPresenceCheckTest {
    private val passkeyId = PasskeyId("passkey-id")
    private val passkeyRecord = WalletBackup.Passkey(
        id = passkeyId,
        lastCheck = PasskeyCheck(exists = true, checkedAt = Instant.fromEpochMilliseconds(1_000L)),
        isPhraseConfirmed = false,
    )

    private val walletBackupStore = mockk<WalletBackupStore>()
    private val walletPasskeysService = mockk<WalletPasskeysService>()
    private val recordPasskeyPresence = mockk<RecordPasskeyPresenceUseCase>()
    private val presenceCheck = PasskeyPresenceCheck(
        walletBackupStore = walletBackupStore,
        walletPasskeysService = walletPasskeysService,
        recordPasskeyPresence = recordPasskeyPresence,
    )

    @Test
    fun `nothing is checked when passkeys can't be found silently`() = runTest {
        withSilentCheckSupported(false)

        val result = runPresenceCheck()

        assertTrue("Expected success, got $result", result.isSuccess)
        coVerify(exactly = 0) { walletBackupStore.read() }
        verifyNoSilentCheck()
    }

    @Test
    fun `a phrase wallet is not checked`() = runTest {
        withSilentCheckSupported(true)
        withRecord(WalletBackup.GeneratedPhrase)

        runPresenceCheck()

        verifyNoSilentCheck()
        verifyNothingRecorded()
    }

    @Test
    fun `a found passkey is recorded as found`() = runTest {
        withSilentCheckSupported(true)
        withRecord(passkeyRecord)
        withSilentCheckResult(Result.success(true))

        runPresenceCheck()

        verifyRecorded(exists = true)
    }

    @Test
    fun `a missing passkey is recorded as missing`() = runTest {
        withSilentCheckSupported(true)
        withRecord(passkeyRecord)
        withSilentCheckResult(Result.success(false))

        runPresenceCheck()

        verifyRecorded(exists = false)
    }

    @Test
    fun `a failed check records nothing`() = runTest {
        withSilentCheckSupported(true)
        withRecord(passkeyRecord)
        withSilentCheckResult(Result.failure(PasskeyError.Transient(IllegalStateException("provider locked"))))

        runPresenceCheck()

        verifyNothingRecorded()
    }

    private fun TestScope.runPresenceCheck(): Result<Unit> {
        val result = with(ComputationalScope(this)) { presenceCheck.initialize() }
        testScheduler.advanceUntilIdle()

        return result
    }

    private fun withSilentCheckSupported(isSupported: Boolean) {
        val existenceCheck = if (isSupported) PasskeyExistenceCheck.SILENT else PasskeyExistenceCheck.CONFIRMATION_REQUIRED
        every { walletPasskeysService.passkeyExistenceCheck() } returns existenceCheck
    }

    private fun withRecord(record: WalletBackup) {
        coEvery { walletBackupStore.read() } returns Result.success(record)
        coEvery { recordPasskeyPresence(any()) } returns Result.success(Unit)
    }

    private fun withSilentCheckResult(result: Result<Boolean>) {
        coEvery { walletPasskeysService.checkPasskeyExists(passkeyId) } returns result
    }

    private fun verifyRecorded(exists: Boolean) {
        coVerify(exactly = 1) { recordPasskeyPresence(exists) }
    }

    private fun verifyNothingRecorded() {
        coVerify(exactly = 0) { recordPasskeyPresence(any()) }
    }

    private fun verifyNoSilentCheck() {
        coVerify(exactly = 0) { walletPasskeysService.checkPasskeyExists(any()) }
    }
}
