package io.paritytech.polkadotapp.feature_backup_impl.domain

import io.paritytech.polkadotapp.common.data.time.TimeProvider
import io.paritytech.polkadotapp.common.utils.flatMap
import io.paritytech.polkadotapp.common.utils.runCancellableCatching
import io.paritytech.polkadotapp.feature_account_api.data.repository.AccountRepository
import io.paritytech.polkadotapp.feature_backup_impl.data.PasskeyCheck
import io.paritytech.polkadotapp.feature_backup_impl.data.WalletBackup
import io.paritytech.polkadotapp.feature_backup_impl.data.WalletBackupStore
import io.paritytech.polkadotapp.tools_backup_api.domain.PasskeyPresence
import io.paritytech.polkadotapp.tools_backup_api.domain.PasskeyWallet
import javax.inject.Inject

sealed interface NewWallet {
    class FromPasskey(val wallet: PasskeyWallet) : NewWallet

    class FromGeneratedPhrase(val entropy: ByteArray) : NewWallet

    class FromImportedPhrase(val entropy: ByteArray) : NewWallet
}

class InitWalletUseCase @Inject constructor(
    private val accountRepository: AccountRepository,
    private val walletBackupStore: WalletBackupStore,
    private val timeProvider: TimeProvider,
) {
    // The record goes first: accounts without it would read as an imported phrase and never warn.
    suspend operator fun invoke(wallet: NewWallet): Result<Unit> {
        val backup = backupOf(wallet)
        val entropy = entropyOf(wallet)

        return walletBackupStore.save(backup)
            .flatMap { runCancellableCatching { accountRepository.initAccounts(entropy) } }
    }

    private fun backupOf(wallet: NewWallet): WalletBackup = when (wallet) {
        is NewWallet.FromPasskey -> WalletBackup.Passkey(
            id = wallet.wallet.passkeyId,
            lastCheck = PasskeyCheck(PasskeyPresence.FOUND, timeProvider.now()),
            isPhraseConfirmed = false,
        )
        is NewWallet.FromGeneratedPhrase -> WalletBackup.GeneratedPhrase
        is NewWallet.FromImportedPhrase -> WalletBackup.ImportedPhrase
    }

    private fun entropyOf(wallet: NewWallet): ByteArray = when (wallet) {
        is NewWallet.FromPasskey -> wallet.wallet.entropy
        is NewWallet.FromGeneratedPhrase -> wallet.entropy
        is NewWallet.FromImportedPhrase -> wallet.entropy
    }
}
