package io.paritytech.polkadotapp.feature_settings_impl.presentation.backup.mnemonic.models

sealed interface WrittenDownCheckUiState {
    data object Hidden : WrittenDownCheckUiState

    data object Unticked : WrittenDownCheckUiState

    data object Ticked : WrittenDownCheckUiState
}
