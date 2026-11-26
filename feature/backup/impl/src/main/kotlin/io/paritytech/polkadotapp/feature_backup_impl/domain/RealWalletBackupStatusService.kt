package io.paritytech.polkadotapp.feature_backup_impl.domain

import io.paritytech.polkadotapp.common.utils.flatMap
import io.paritytech.polkadotapp.common.utils.flatRecover
import io.paritytech.polkadotapp.common.utils.logFailure
import io.paritytech.polkadotapp.common.utils.runCancellableCatching
import io.paritytech.polkadotapp.feature_account_api.data.repository.AccountRepository
import io.paritytech.polkadotapp.feature_backup_api.domain.WalletBackupStatus
import io.paritytech.polkadotapp.feature_backup_api.domain.WalletBackupStatusService
import io.paritytech.polkadotapp.feature_backup_impl.data.WalletBackup
import io.paritytech.polkadotapp.feature_backup_impl.data.WalletBackupStore
import io.paritytech.polkadotapp.tools_backup_api.domain.PasskeyCredentialId
import io.paritytech.polkadotapp.tools_backup_api.domain.PasskeyPresence
import io.paritytech.polkadotapp.tools_backup_api.domain.PasskeyWallet
import io.paritytech.polkadotapp.tools_backup_api.domain.WalletPasskeysService
import io.paritytech.polkadotapp.tools_backup_api.domain.error.PasskeyError
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class RealWalletBackupStatusService @Inject constructor(
    private val walletBackupStore: WalletBackupStore,
    private val walletPasskeysService: WalletPasskeysService,
    private val accountRepository: AccountRepository,
    private val recordPasskeyPresence: RecordPasskeyPresenceUseCase,
) : WalletBackupStatusService {
    override fun observeStatus(): Flow<WalletBackupStatus> = walletBackupStore.observe().map { it.toStatus() }

    override fun observeNeedsPhraseConfirmation(): Flow<Boolean> {
        return walletBackupStore.observe().map { it is WalletBackup.Passkey && !it.isPhraseConfirmed }
    }

    override suspend fun confirmPhraseWrittenDown(): Result<Unit> = walletBackupStore.confirmPhraseWrittenDown()

    override suspend fun canCheckPasskeyOnRequest(): Boolean {
        if (walletPasskeysService.canFindPasskeySilently()) return false

        val backup = walletBackupStore.read()
            .logFailure("Unreadable wallet backup record, hiding the passkey check")
            .getOrNull()

        return backup is WalletBackup.Passkey
    }

    override suspend fun checkPasskeyOnRequest(): Result<Unit> {
        return walletBackupStore.read()
            .flatMap(::requirePasskey)
            .flatMap { passkey -> checkPasskey(passkey.id) }
    }

    private suspend fun checkPasskey(id: PasskeyCredentialId): Result<Unit> {
        return presenceOnRequest(id).flatMap { presence -> recordPasskeyPresence(id, presence) }
    }

    private suspend fun presenceOnRequest(id: PasskeyCredentialId): Result<PasskeyPresence> {
        return walletPasskeysService.deriveWalletFromPasskey(id)
            .flatMap { wallet -> requireDerivesStoredWallet(wallet) }
            .map { PasskeyPresence.FOUND }
            .flatRecover(::missingWhenNotFound)
    }

    private suspend fun requireDerivesStoredWallet(wallet: PasskeyWallet): Result<Unit> {
        val storedEntropy = runCancellableCatching { accountRepository.getWalletMnemonic().entropy }

        return storedEntropy.flatMap { entropy ->
            if (entropy.contentEquals(wallet.entropy)) return@flatMap Result.success(Unit)

            val passkeyId = wallet.passkeyId.base64Url
            val error = IllegalStateException("Passkey $passkeyId derives a different wallet than the stored one")
            Result.failure(error)
        }
    }
}

fun WalletBackup.toStatus(): WalletBackupStatus = when (this) {
    is WalletBackup.Passkey -> passkeyStatus()
    WalletBackup.GeneratedPhrase -> WalletBackupStatus.BackedUpWithPhrase
    WalletBackup.ImportedPhrase -> WalletBackupStatus.ImportedPhrase
}

private fun WalletBackup.Passkey.passkeyStatus(): WalletBackupStatus = when {
    lastCheck.presence == PasskeyPresence.FOUND -> WalletBackupStatus.BackedUpWithPasskey(lastCheck.checkedAt)
    isPhraseConfirmed -> WalletBackupStatus.BackedUpWithPhrase
    else -> WalletBackupStatus.PasskeyMissing
}

private fun missingWhenNotFound(error: Throwable): Result<PasskeyPresence> {
    if (error is PasskeyError.NotFound) return Result.success(PasskeyPresence.MISSING)

    return Result.failure(error)
}

private fun requirePasskey(backup: WalletBackup): Result<WalletBackup.Passkey> {
    if (backup is WalletBackup.Passkey) return Result.success(backup)

    val error = IllegalStateException("Checking a passkey needs a passkey wallet, the wallet is backed up as $backup")
    return Result.failure(error)
}
