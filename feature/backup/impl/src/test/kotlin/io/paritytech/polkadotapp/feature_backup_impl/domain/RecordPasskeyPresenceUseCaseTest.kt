package io.paritytech.polkadotapp.feature_backup_impl.domain

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.paritytech.polkadotapp.feature_backup_impl.data.PasskeyCheck
import io.paritytech.polkadotapp.feature_backup_impl.data.WalletBackupStore
import io.paritytech.polkadotapp.test_shared.FakeTimeProvider
import io.paritytech.polkadotapp.tools_backup_api.domain.PasskeyCredentialId
import io.paritytech.polkadotapp.tools_backup_api.domain.PasskeyPresence
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.time.Instant

private const val NOW_MILLIS = 1_795_694_400_000L

class RecordPasskeyPresenceUseCaseTest {
    private val passkeyId = PasskeyCredentialId("passkey-id")
    private val walletBackupStore = mockk<WalletBackupStore>()
    private val recordPasskeyPresence = RecordPasskeyPresenceUseCase(
        walletBackupStore = walletBackupStore,
        timeProvider = FakeTimeProvider { NOW_MILLIS },
    )

    @Test
    fun `records the presence as checked now`() = runTest {
        coEvery { walletBackupStore.recordPasskeyCheck(any(), any()) } returns Result.success(Unit)

        val result = recordPasskeyPresence(passkeyId, PasskeyPresence.MISSING)

        assertTrue("Expected success, got $result", result.isSuccess)
        val check = PasskeyCheck(PasskeyPresence.MISSING, Instant.fromEpochMilliseconds(NOW_MILLIS))
        coVerify(exactly = 1) { walletBackupStore.recordPasskeyCheck(passkeyId, check) }
    }
}
