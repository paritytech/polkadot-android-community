package io.paritytech.polkadotapp.feature_backup_impl.presentation.writeDownPhrase

import io.paritytech.polkadotapp.feature_backup_impl.presentation.writeDownPhrase.model.WriteDownPhraseUiState
import kotlinx.coroutines.flow.StateFlow

interface WriteDownPhraseContract : WriteDownPhraseActions {
    val state: StateFlow<WriteDownPhraseUiState>
}

interface WriteDownPhraseActions {
    fun onConfirmedChange(isConfirmed: Boolean)

    fun onContinue()

    fun onBackClick()
}
