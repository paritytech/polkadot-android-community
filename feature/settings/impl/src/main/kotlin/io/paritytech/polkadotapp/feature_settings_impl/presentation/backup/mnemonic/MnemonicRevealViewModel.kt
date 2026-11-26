package io.paritytech.polkadotapp.feature_settings_impl.presentation.backup.mnemonic

import dagger.hilt.android.lifecycle.HiltViewModel
import io.paritytech.polkadotapp.common.presentation.screens.BaseViewModel
import io.paritytech.polkadotapp.common.presentation.ui.errors.UnexpectedPresentationError
import io.paritytech.polkadotapp.common.utils.flowOf
import io.paritytech.polkadotapp.common.utils.flowOfAll
import io.paritytech.polkadotapp.common.utils.launchUnit
import io.paritytech.polkadotapp.common.utils.stateInBackground
import io.paritytech.polkadotapp.design.components.mnemonic.model.toWordList
import io.paritytech.polkadotapp.feature_settings_impl.SettingsRouter
import io.paritytech.polkadotapp.feature_settings_impl.domain.interactors.MnemonicRevealInteractor
import io.paritytech.polkadotapp.feature_settings_impl.presentation.backup.mnemonic.models.WrittenDownCheckUiState
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class MnemonicRevealViewModel @Inject constructor(
    private val router: SettingsRouter,
    private val interactor: MnemonicRevealInteractor
) : BaseViewModel(), MnemonicRevealContract {
    private val isConfirmingPhrase = MutableStateFlow(false)

    override val mnemonic = flowOf { interactor.getMnemonic().toWordList().toImmutableList() }
        .stateInBackground(SharingStarted.Eagerly, persistentListOf())

    override val isMnemonicHidden = MutableStateFlow(true)

    override val writtenDownCheck: StateFlow<WrittenDownCheckUiState> = observeWrittenDownCheck()
        .stateIn(this, SharingStarted.Eagerly, WrittenDownCheckUiState.Hidden)

    override fun back() {
        router.back()
    }

    override fun revealMnemonic() {
        isMnemonicHidden.value = false
    }

    override fun onWrittenDownTicked() {
        if (writtenDownCheck.value != WrittenDownCheckUiState.Unticked) return
        if (!isConfirmingPhrase.compareAndSet(expect = false, update = true)) return

        launchUnit { confirmPhraseWrittenDown() }
    }

    private suspend fun confirmPhraseWrittenDown() {
        interactor.confirmPhraseWrittenDown()
            .onFailure { error ->
                showPresentationError(UnexpectedPresentationError(error))
                isConfirmingPhrase.value = false
            }
    }

    // The checkbox stays for the whole visit once it was needed on opening, so ticking it shows Ticked, not Hidden.
    private fun observeWrittenDownCheck(): Flow<WrittenDownCheckUiState> = flowOfAll {
        val needsConfirmation = interactor.observeNeedsPhraseConfirmation()
        val neededOnOpening = needsConfirmation.first()

        if (neededOnOpening) {
            needsConfirmation.map(::writtenDownCheckFor)
        } else {
            flowOf { WrittenDownCheckUiState.Hidden }
        }
    }

    private fun writtenDownCheckFor(needsConfirmation: Boolean): WrittenDownCheckUiState {
        return if (needsConfirmation) WrittenDownCheckUiState.Unticked else WrittenDownCheckUiState.Ticked
    }
}
