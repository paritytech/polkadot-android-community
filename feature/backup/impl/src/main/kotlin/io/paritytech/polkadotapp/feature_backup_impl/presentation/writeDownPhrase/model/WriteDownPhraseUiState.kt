package io.paritytech.polkadotapp.feature_backup_impl.presentation.writeDownPhrase.model

import io.paritytech.polkadotapp.design.components.mnemonic.model.Word
import kotlinx.collections.immutable.ImmutableList

data class WriteDownPhraseUiState(
    val words: ImmutableList<Word>,
    val isConfirmed: Boolean,
    val isContinueEnabled: Boolean,
    val isSaving: Boolean,
)
