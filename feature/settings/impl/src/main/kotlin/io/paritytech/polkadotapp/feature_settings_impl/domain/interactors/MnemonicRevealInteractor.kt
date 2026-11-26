package io.paritytech.polkadotapp.feature_settings_impl.domain.interactors

import io.paritytech.polkadotapp.feature_account_api.data.repository.AccountRepository
import io.paritytech.polkadotapp.feature_account_api.data.storage.accountSecrets.AccountSecretsStorage
import io.paritytech.polkadotapp.feature_account_api.data.storage.accountSecrets.requireMetaAccountPassphrase
import io.paritytech.polkadotapp.feature_backup_api.domain.WalletBackupStatusService
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

interface MnemonicRevealInteractor {
    suspend fun getMnemonic(): List<String>

    fun observeNeedsPhraseConfirmation(): Flow<Boolean>

    suspend fun confirmPhraseWrittenDown(): Result<Unit>
}

class RealMnemonicRevealInteractor @Inject constructor(
    private val accountRepository: AccountRepository,
    private val accountSecretsStorage: AccountSecretsStorage,
    private val walletBackupStatusService: WalletBackupStatusService,
) : MnemonicRevealInteractor {
    override suspend fun getMnemonic(): List<String> {
        val account = accountRepository.getWalletAccount()
        return accountSecretsStorage.requireMetaAccountPassphrase(account.id).wordList
    }

    override fun observeNeedsPhraseConfirmation(): Flow<Boolean> =
        walletBackupStatusService.observeNeedsPhraseConfirmation()

    override suspend fun confirmPhraseWrittenDown(): Result<Unit> =
        walletBackupStatusService.confirmPhraseWrittenDown()
}
