package io.paritytech.polkadotapp.feature_backup_impl.presentation.createWallet

import io.paritytech.polkadotapp.feature_backup_impl.presentation.createWallet.CreateWalletState.CreatingPasskey
import io.paritytech.polkadotapp.feature_backup_impl.presentation.createWallet.CreateWalletState.Finishing
import io.paritytech.polkadotapp.feature_backup_impl.presentation.createWallet.CreateWalletState.Intro
import io.paritytech.polkadotapp.feature_backup_impl.presentation.createWallet.CreateWalletState.PasskeyFailed
import io.paritytech.polkadotapp.feature_backup_impl.presentation.createWallet.model.CreateWalletUiState
import io.paritytech.polkadotapp.feature_backup_impl.presentation.createWallet.model.PasskeyFailedAction
import io.paritytech.polkadotapp.common.R as RCommon

fun CreateWalletState.toUiState(): CreateWalletUiState = when (this) {
    Intro -> CreateWalletUiState.Intro(isCreating = false)
    CreatingPasskey, Finishing -> CreateWalletUiState.Intro(isCreating = true)
    is PasskeyFailed -> toFailedUiState()
}

private fun PasskeyFailed.toFailedUiState(): CreateWalletUiState.PasskeyFailed = when (this) {
    PasskeyFailed.Cancelled -> CreateWalletUiState.PasskeyFailed(
        reasonRes = RCommon.string.create_wallet_failed_cancelled,
        mainAction = PasskeyFailedAction.TRY_AGAIN,
    )
    PasskeyFailed.Transient -> CreateWalletUiState.PasskeyFailed(
        reasonRes = RCommon.string.create_wallet_failed_transient,
        mainAction = PasskeyFailedAction.TRY_AGAIN,
    )
    PasskeyFailed.NoScreenLock -> CreateWalletUiState.PasskeyFailed(
        reasonRes = RCommon.string.create_wallet_failed_no_screen_lock,
        mainAction = PasskeyFailedAction.SET_SCREEN_LOCK,
    )
    PasskeyFailed.Unavailable -> CreateWalletUiState.PasskeyFailed(
        reasonRes = RCommon.string.create_wallet_failed_unavailable,
        mainAction = PasskeyFailedAction.CONTINUE_WITH_PHRASE,
    )
}
