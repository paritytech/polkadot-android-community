package io.paritytech.polkadotapp.feature_backup_impl.data

import io.paritytech.polkadotapp.tools_backup_api.domain.PasskeyCredentialId
import io.paritytech.polkadotapp.tools_backup_api.domain.PasskeyPresence
import kotlin.time.Instant

sealed interface WalletBackup {
    data class Passkey(
        val id: PasskeyCredentialId,
        val lastCheck: PasskeyCheck,
        val isPhraseConfirmed: Boolean,
    ) : WalletBackup

    data object GeneratedPhrase : WalletBackup

    // Also every wallet made before backups were recorded.
    data object ImportedPhrase : WalletBackup
}

data class PasskeyCheck(val presence: PasskeyPresence, val checkedAt: Instant)
