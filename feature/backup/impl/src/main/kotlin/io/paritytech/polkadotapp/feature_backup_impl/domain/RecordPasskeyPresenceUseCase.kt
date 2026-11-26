package io.paritytech.polkadotapp.feature_backup_impl.domain

import io.paritytech.polkadotapp.common.data.time.TimeProvider
import io.paritytech.polkadotapp.feature_backup_impl.data.PasskeyCheck
import io.paritytech.polkadotapp.feature_backup_impl.data.WalletBackupStore
import io.paritytech.polkadotapp.tools_backup_api.domain.PasskeyCredentialId
import io.paritytech.polkadotapp.tools_backup_api.domain.PasskeyPresence
import javax.inject.Inject

class RecordPasskeyPresenceUseCase @Inject constructor(
    private val walletBackupStore: WalletBackupStore,
    private val timeProvider: TimeProvider,
) {
    suspend operator fun invoke(id: PasskeyCredentialId, presence: PasskeyPresence): Result<Unit> {
        val check = PasskeyCheck(presence, timeProvider.now())

        return walletBackupStore.recordPasskeyCheck(id, check)
    }
}
