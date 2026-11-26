package io.paritytech.polkadotapp.feature_backup_impl.domain.writeDownPhrase

import io.novasama.substrate_sdk_android.encrypt.mnemonic.Mnemonic
import io.novasama.substrate_sdk_android.encrypt.mnemonic.MnemonicCreator
import io.paritytech.polkadotapp.feature_backup_impl.domain.InitWalletUseCase
import io.paritytech.polkadotapp.feature_backup_impl.domain.NewWallet
import javax.inject.Inject

class WriteDownPhraseInteractor @Inject constructor(
    private val initWallet: InitWalletUseCase,
) {
    fun generatePhrase(): Mnemonic = MnemonicCreator.randomMnemonic(Mnemonic.Length.TWELVE)

    suspend fun createPhraseWallet(mnemonic: Mnemonic): Result<Unit> {
        return initWallet(NewWallet.FromGeneratedPhrase(mnemonic.entropy))
    }
}
