package io.paritytech.polkadotapp.feature_backup_impl.presentation.createWallet

import io.paritytech.polkadotapp.feature_backup_impl.presentation.createWallet.model.CreateWalletUiState
import kotlinx.coroutines.flow.StateFlow

interface CreateWalletContract : CreateWalletActions {
    val state: StateFlow<CreateWalletUiState>
}

interface CreateWalletActions {
    fun onCreatePasskey()

    fun onOpenScreenLockSettings()

    fun onUsePhrase()

    fun onBackClick()
}
