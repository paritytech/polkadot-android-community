package io.paritytech.polkadotapp.feature_backup_impl.domain

import io.paritytech.polkadotapp.common.data.time.TimeProvider
import io.paritytech.polkadotapp.feature_backup_impl.data.PasskeyCheck
import io.paritytech.polkadotapp.feature_backup_impl.data.WalletBackupStore
import io.paritytech.polkadotapp.tools_backup_api.domain.PasskeyPresence
import io.paritytech.polkadotapp.tools_passkeys_api.domain.PasskeyId
import javax.inject.Inject

class RecordPasskeyPresenceUseCase @Inject constructor(
    private val walletBackupStore: WalletBackupStore,
    private val timeProvider: TimeProvider,
) {
    suspend operator fun invoke(id: PasskeyId, presence: PasskeyPresence): Result<Unit> {
        val check = PasskeyCheck(presence, timeProvider.now())

        return walletBackupStore.recordPasskeyCheck(id, check)
    }
}
