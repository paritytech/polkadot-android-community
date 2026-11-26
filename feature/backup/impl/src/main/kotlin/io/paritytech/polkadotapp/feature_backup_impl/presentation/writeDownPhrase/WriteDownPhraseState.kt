package io.paritytech.polkadotapp.feature_backup_impl.presentation.writeDownPhrase

sealed interface WriteDownPhraseState {
    data class Showing(val isConfirmed: Boolean) : WriteDownPhraseState

    data object Saving : WriteDownPhraseState

    data object Finishing : WriteDownPhraseState
}
