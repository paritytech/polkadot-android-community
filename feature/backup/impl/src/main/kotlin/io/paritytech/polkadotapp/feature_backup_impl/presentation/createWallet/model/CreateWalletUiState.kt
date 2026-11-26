package io.paritytech.polkadotapp.feature_backup_impl.presentation.createWallet.model

import androidx.annotation.StringRes

sealed interface CreateWalletUiState {
    data class Intro(val isCreating: Boolean) : CreateWalletUiState

    data class PasskeyFailed(
        @param:StringRes val reasonRes: Int,
        val mainAction: PasskeyFailedAction,
    ) : CreateWalletUiState
}

enum class PasskeyFailedAction {
    TRY_AGAIN,
    SET_SCREEN_LOCK,
    CONTINUE_WITH_PHRASE,
}
