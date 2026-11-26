package io.paritytech.polkadotapp.feature_backup_impl.domain

import io.paritytech.polkadotapp.common.data.memory.ComputationalScope
import io.paritytech.polkadotapp.common.data.time.TimeProvider
import io.paritytech.polkadotapp.common.presentation.AppInitializer
import io.paritytech.polkadotapp.common.utils.flatMap
import io.paritytech.polkadotapp.common.utils.logFailure
import io.paritytech.polkadotapp.feature_backup_impl.data.PasskeyCheck
import io.paritytech.polkadotapp.feature_backup_impl.data.WalletBackup
import io.paritytech.polkadotapp.feature_backup_impl.data.WalletBackupStore
import io.paritytech.polkadotapp.tools_backup_api.domain.WalletPasskeysService
import kotlinx.coroutines.launch
import javax.inject.Inject

class PasskeyPresenceCheck @Inject constructor(
    private val walletBackupStore: WalletBackupStore,
    private val walletPasskeysService: WalletPasskeysService,
    private val timeProvider: TimeProvider,
) : AppInitializer {
    context(scope: ComputationalScope)
    override fun initialize(): Result<Unit> {
        if (!walletPasskeysService.canFindPasskeySilently()) return Result.success(Unit)

        scope.launch { checkStoredPasskey().logFailure("Launch passkey check failed") }

        return Result.success(Unit)
    }

    private suspend fun checkStoredPasskey(): Result<Unit> {
        return walletBackupStore.read().flatMap { backup ->
            if (backup !is WalletBackup.Passkey) return@flatMap Result.success(Unit)

            checkPasskey(backup)
        }
    }

    private suspend fun checkPasskey(passkey: WalletBackup.Passkey): Result<Unit> {
        return walletPasskeysService.findPasskeySilently(passkey.id).flatMap { presence ->
            val check = PasskeyCheck(presence, timeProvider.now())
            walletBackupStore.recordPasskeyCheck(passkey.id, check)
        }
    }
}
