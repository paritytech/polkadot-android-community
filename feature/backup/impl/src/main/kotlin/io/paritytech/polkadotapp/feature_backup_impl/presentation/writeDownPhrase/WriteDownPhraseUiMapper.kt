package io.paritytech.polkadotapp.feature_backup_impl.presentation.writeDownPhrase

import io.paritytech.polkadotapp.design.components.mnemonic.model.Word
import io.paritytech.polkadotapp.feature_backup_impl.presentation.writeDownPhrase.model.WriteDownPhraseUiState
import kotlinx.collections.immutable.ImmutableList

fun WriteDownPhraseState.toUiState(words: ImmutableList<Word>): WriteDownPhraseUiState = when (this) {
    is WriteDownPhraseState.Showing -> WriteDownPhraseUiState(
        words = words,
        isConfirmed = isConfirmed,
        isContinueEnabled = isConfirmed,
        isSaving = false,
    )
    WriteDownPhraseState.Saving, WriteDownPhraseState.Finishing -> WriteDownPhraseUiState(
        words = words,
        isConfirmed = true,
        isContinueEnabled = true,
        isSaving = true,
    )
}
