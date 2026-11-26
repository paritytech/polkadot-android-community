package io.paritytech.polkadotapp.feature_backup_impl.domain.writeDownPhrase

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.novasama.substrate_sdk_android.encrypt.mnemonic.Mnemonic
import io.novasama.substrate_sdk_android.encrypt.mnemonic.MnemonicCreator
import io.paritytech.polkadotapp.feature_backup_impl.domain.InitWalletUseCase
import io.paritytech.polkadotapp.feature_backup_impl.domain.NewWallet
import kotlinx.coroutines.test.runTest
import org.junit.Test

class WriteDownPhraseInteractorTest {
    private val initWallet = mockk<InitWalletUseCase>()
    private val interactor = WriteDownPhraseInteractor(initWallet)

    @Test
    fun `the shown phrase is recorded as a generated phrase`() = runTest {
        val mnemonic = MnemonicCreator.randomMnemonic(Mnemonic.Length.TWELVE)
        coEvery { initWallet(any()) } returns Result.success(Unit)

        interactor.createPhraseWallet(mnemonic)

        coVerify {
            initWallet(match { it is NewWallet.FromGeneratedPhrase && it.entropy.contentEquals(mnemonic.entropy) })
        }
    }
}
