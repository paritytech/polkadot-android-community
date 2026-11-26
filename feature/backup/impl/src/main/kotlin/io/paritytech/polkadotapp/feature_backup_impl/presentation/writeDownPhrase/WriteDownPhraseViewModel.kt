package io.paritytech.polkadotapp.feature_backup_impl.presentation.writeDownPhrase

import dagger.hilt.android.lifecycle.HiltViewModel
import io.novasama.substrate_sdk_android.encrypt.mnemonic.Mnemonic
import io.paritytech.polkadotapp.common.presentation.screens.BaseViewModel
import io.paritytech.polkadotapp.common.presentation.ui.errors.UnexpectedPresentationError
import io.paritytech.polkadotapp.common.utils.logFailure
import io.paritytech.polkadotapp.design.components.mnemonic.model.Word
import io.paritytech.polkadotapp.design.components.mnemonic.model.toWordList
import io.paritytech.polkadotapp.feature_backup_api.presentation.CreateWalletPayload
import io.paritytech.polkadotapp.feature_backup_api.presentation.CreateWalletResult
import io.paritytech.polkadotapp.feature_backup_impl.BackupRouter
import io.paritytech.polkadotapp.feature_backup_impl.domain.writeDownPhrase.WriteDownPhraseInteractor
import io.paritytech.polkadotapp.feature_backup_impl.presentation.common.ensureState
import io.paritytech.polkadotapp.feature_backup_impl.presentation.writeDownPhrase.WriteDownPhraseState.Finishing
import io.paritytech.polkadotapp.feature_backup_impl.presentation.writeDownPhrase.WriteDownPhraseState.Saving
import io.paritytech.polkadotapp.feature_backup_impl.presentation.writeDownPhrase.WriteDownPhraseState.Showing
import io.paritytech.polkadotapp.feature_backup_impl.presentation.writeDownPhrase.model.WriteDownPhraseUiState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class WriteDownPhraseViewModel @Inject constructor(
    private val interactor: WriteDownPhraseInteractor,
    private val router: BackupRouter,
) : BaseViewModel(), WriteDownPhraseContract {
    // Nothing is saved before Continue, so a recreated screen simply shows a new phrase.
    private val mnemonic: Mnemonic = interactor.generatePhrase()
    private val words: ImmutableList<Word> = mnemonic.wordList.toWordList().toImmutableList()
    private val phraseState = MutableStateFlow<WriteDownPhraseState>(Showing(isConfirmed = false))

    override val state: StateFlow<WriteDownPhraseUiState> = phraseState
        .map { it.toUiState(words) }
        .stateIn(this, SharingStarted.Eagerly, phraseState.value.toUiState(words))

    override fun onConfirmedChange(isConfirmed: Boolean) {
        val current = phraseState.value as? Showing ?: return

        phraseState.compareAndSet(current, Showing(isConfirmed))
    }

    override fun onContinue() {
        val current = phraseState.value as? Showing ?: return
        if (!current.isConfirmed) return

        phraseState.ensureState<_, Showing>(this, loading = { Saving }) { showing -> createWallet(showing) }
    }

    override fun onBackClick() {
        if (phraseState.value !is Showing) return

        router.back()
    }

    private suspend fun createWallet(showing: Showing) {
        interactor.createPhraseWallet(mnemonic)
            .logFailure("Saving the generated phrase wallet failed")
            .onSuccess { finish() }
            .onFailure {
                phraseState.value = showing
                showPresentationError(UnexpectedPresentationError(it))
            }
    }

    private fun finish() {
        phraseState.value = Finishing
        router.backWithResult(CreateWalletPayload.REQUEST_KEY, CreateWalletResult.CREATED)
    }
}
