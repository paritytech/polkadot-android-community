package io.paritytech.polkadotapp.feature_backup_impl.domain

import io.paritytech.polkadotapp.feature_backup_api.domain.WalletBackupStatus
import io.paritytech.polkadotapp.feature_backup_impl.data.PasskeyCheck
import io.paritytech.polkadotapp.feature_backup_impl.data.WalletBackup
import io.paritytech.polkadotapp.tools_backup_api.domain.PasskeyCredentialId
import io.paritytech.polkadotapp.tools_backup_api.domain.PasskeyPresence
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.time.Instant

class WalletBackupStatusTest {
    private val checkedAt = Instant.fromEpochMilliseconds(1_795_694_400_000L)

    @Test
    fun `a found passkey is backed up with the passkey since its last check`() {
        val status = passkey(PasskeyPresence.FOUND, isPhraseConfirmed = false).toStatus()

        assertEquals(WalletBackupStatus.BackedUpWithPasskey(checkedAt), status)
    }

    @Test
    fun `a found passkey stays backed up with the passkey once the phrase is confirmed`() {
        val status = passkey(PasskeyPresence.FOUND, isPhraseConfirmed = true).toStatus()

        assertEquals(WalletBackupStatus.BackedUpWithPasskey(checkedAt), status)
    }

    @Test
    fun `a missing passkey with an unconfirmed phrase is missing`() {
        val status = passkey(PasskeyPresence.MISSING, isPhraseConfirmed = false).toStatus()

        assertEquals(WalletBackupStatus.PasskeyMissing, status)
    }

    @Test
    fun `a missing passkey with a confirmed phrase is backed up with the phrase`() {
        val status = passkey(PasskeyPresence.MISSING, isPhraseConfirmed = true).toStatus()

        assertEquals(WalletBackupStatus.BackedUpWithPhrase, status)
    }

    @Test
    fun `a generated phrase is backed up with the phrase`() {
        assertEquals(WalletBackupStatus.BackedUpWithPhrase, WalletBackup.GeneratedPhrase.toStatus())
    }

    @Test
    fun `an imported phrase is an imported phrase`() {
        assertEquals(WalletBackupStatus.ImportedPhrase, WalletBackup.ImportedPhrase.toStatus())
    }

    private fun passkey(presence: PasskeyPresence, isPhraseConfirmed: Boolean): WalletBackup.Passkey {
        return WalletBackup.Passkey(
            id = PasskeyCredentialId("passkey-id"),
            lastCheck = PasskeyCheck(presence, checkedAt),
            isPhraseConfirmed = isPhraseConfirmed,
        )
    }
}
