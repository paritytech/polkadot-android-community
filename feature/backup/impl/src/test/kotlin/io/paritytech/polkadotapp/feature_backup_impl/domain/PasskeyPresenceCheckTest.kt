package io.paritytech.polkadotapp.feature_backup_impl.domain

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.paritytech.polkadotapp.common.data.memory.ComputationalScope
import io.paritytech.polkadotapp.feature_backup_impl.data.PasskeyCheck
import io.paritytech.polkadotapp.feature_backup_impl.data.WalletBackup
import io.paritytech.polkadotapp.feature_backup_impl.data.WalletBackupStore
import io.paritytech.polkadotapp.test_shared.FakeTimeProvider
import io.paritytech.polkadotapp.tools_backup_api.domain.PasskeyCredentialId
import io.paritytech.polkadotapp.tools_backup_api.domain.PasskeyPresence
import io.paritytech.polkadotapp.tools_backup_api.domain.WalletPasskeysService
import io.paritytech.polkadotapp.tools_backup_api.domain.error.PasskeyError
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.time.Instant

private const val NOW_MILLIS = 1_795_694_400_000L

class PasskeyPresenceCheckTest {
    private val passkeyId = PasskeyCredentialId("passkey-id")
    private val passkeyRecord = WalletBackup.Passkey(
        id = passkeyId,
        lastCheck = PasskeyCheck(PasskeyPresence.FOUND, Instant.fromEpochMilliseconds(1_000L)),
        isPhraseConfirmed = false,
    )

    private val walletBackupStore = mockk<WalletBackupStore>()
    private val walletPasskeysService = mockk<WalletPasskeysService>()
    private val presenceCheck = PasskeyPresenceCheck(
        walletBackupStore = walletBackupStore,
        walletPasskeysService = walletPasskeysService,
        timeProvider = FakeTimeProvider { NOW_MILLIS },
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
    fun `a found passkey is recorded as found now`() = runTest {
        withSilentCheckSupported(true)
        withRecord(passkeyRecord)
        withSilentCheckResult(Result.success(PasskeyPresence.FOUND))

        runPresenceCheck()

        verifyRecorded(PasskeyPresence.FOUND)
    }

    @Test
    fun `a missing passkey is recorded as missing now`() = runTest {
        withSilentCheckSupported(true)
        withRecord(passkeyRecord)
        withSilentCheckResult(Result.success(PasskeyPresence.MISSING))

        runPresenceCheck()

        verifyRecorded(PasskeyPresence.MISSING)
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
        every { walletPasskeysService.canFindPasskeySilently() } returns isSupported
    }

    private fun withRecord(record: WalletBackup) {
        coEvery { walletBackupStore.read() } returns Result.success(record)
        coEvery { walletBackupStore.recordPasskeyCheck(any(), any()) } returns Result.success(Unit)
    }

    private fun withSilentCheckResult(result: Result<PasskeyPresence>) {
        coEvery { walletPasskeysService.findPasskeySilently(passkeyId) } returns result
    }

    private fun verifyRecorded(presence: PasskeyPresence) {
        val check = PasskeyCheck(presence, Instant.fromEpochMilliseconds(NOW_MILLIS))
        coVerify(exactly = 1) { walletBackupStore.recordPasskeyCheck(passkeyId, check) }
    }

    private fun verifyNothingRecorded() {
        coVerify(exactly = 0) { walletBackupStore.recordPasskeyCheck(any(), any()) }
    }

    private fun verifyNoSilentCheck() {
        coVerify(exactly = 0) { walletPasskeysService.findPasskeySilently(any()) }
    }
}
