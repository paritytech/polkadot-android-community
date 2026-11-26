package io.paritytech.polkadotapp.feature_backup_impl.data

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.paritytech.polkadotapp.common.data.storage.SingleValueStorage
import io.paritytech.polkadotapp.common.data.storage.SingleValueStorageFactory
import io.paritytech.polkadotapp.tools_backup_api.domain.PasskeyCredentialId
import io.paritytech.polkadotapp.tools_backup_api.domain.PasskeyPresence
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.time.Instant

class WalletBackupStoreTest {
    private val passkeyId = PasskeyCredentialId("passkey-id")
    private val createdCheck = PasskeyCheck(PasskeyPresence.FOUND, Instant.fromEpochMilliseconds(1_000L))
    private val laterCheck = PasskeyCheck(PasskeyPresence.MISSING, Instant.fromEpochMilliseconds(2_000L))

    private val storedJson = MutableStateFlow<String?>(null)
    private val storage = mockk<SingleValueStorage<String>> {
        every { valueFlow() } returns storedJson
        coEvery { getValue() } coAnswers {
            val current = storedJson.value
            yield()
            current
        }
        coEvery { saveValue(any()) } coAnswers { storedJson.value = firstArg() }
    }
    private val storageFactory = mockk<SingleValueStorageFactory> {
        every { preferences<String>("wallet_backup", any(), any()) } returns storage
    }
    private val json = createWalletBackupJson()
    private val store = WalletBackupStore(storageFactory, json)

    @Test
    fun `a missing record reads as an imported phrase`() = runTest {
        assertEquals(WalletBackup.ImportedPhrase, store.read().getOrThrow())
        assertEquals(WalletBackup.ImportedPhrase, store.observe().first())
    }

    @Test
    fun `an unparseable record is observed as an imported phrase and fails to read`() = runTest {
        storedJson.value = "not a wallet backup"

        assertEquals(WalletBackup.ImportedPhrase, store.observe().first())
        assertTrue("Expected a read failure, got ${store.read()}", store.read().isFailure)
    }

    @Test
    fun `every record reads back as saved`() = runTest {
        val records = listOf(unconfirmedPasskey(), WalletBackup.GeneratedPhrase, WalletBackup.ImportedPhrase)

        val readBack = records.map { record -> saveAndRead(record) }

        assertEquals(records, readBack)
    }

    @Test
    fun `a check of the recorded passkey replaces its last check`() = runTest {
        store.save(unconfirmedPasskey()).getOrThrow()

        store.recordPasskeyCheck(passkeyId, laterCheck).getOrThrow()

        assertEquals(unconfirmedPasskey().copy(lastCheck = laterCheck), store.read().getOrThrow())
    }

    @Test
    fun `a check of another passkey is ignored`() = runTest {
        store.save(unconfirmedPasskey()).getOrThrow()

        store.recordPasskeyCheck(PasskeyCredentialId("other-passkey-id"), laterCheck).getOrThrow()

        assertEquals(unconfirmedPasskey(), store.read().getOrThrow())
    }

    @Test
    fun `confirming the phrase marks the passkey record confirmed`() = runTest {
        store.save(unconfirmedPasskey()).getOrThrow()

        store.confirmPhraseWrittenDown().getOrThrow()

        assertEquals(unconfirmedPasskey().copy(isPhraseConfirmed = true), store.read().getOrThrow())
    }

    @Test
    fun `a concurrent check and confirmation both persist`() = runTest {
        store.save(unconfirmedPasskey()).getOrThrow()

        launch { store.recordPasskeyCheck(passkeyId, laterCheck).getOrThrow() }
        launch { store.confirmPhraseWrittenDown().getOrThrow() }
        testScheduler.advanceUntilIdle()

        val expected = WalletBackup.Passkey(passkeyId, laterCheck, isPhraseConfirmed = true)
        assertEquals(expected, store.read().getOrThrow())
    }

    @Test
    fun `a check and a confirmation leave phrase records untouched`() = runTest {
        storedJson.value = json.encodeWalletBackup(WalletBackup.GeneratedPhrase)

        store.recordPasskeyCheck(passkeyId, laterCheck).getOrThrow()
        store.confirmPhraseWrittenDown().getOrThrow()

        assertEquals(WalletBackup.GeneratedPhrase, store.read().getOrThrow())
        verifyNothingSaved()
    }

    private suspend fun saveAndRead(record: WalletBackup): WalletBackup {
        store.save(record).getOrThrow()

        return store.read().getOrThrow()
    }

    private fun unconfirmedPasskey(): WalletBackup.Passkey {
        return WalletBackup.Passkey(passkeyId, createdCheck, isPhraseConfirmed = false)
    }

    private fun verifyNothingSaved() {
        coVerify(exactly = 0) { storage.saveValue(any()) }
    }
}
