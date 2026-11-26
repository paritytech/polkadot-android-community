package io.paritytech.polkadotapp.feature_backup_impl.recover

import io.paritytech.polkadotapp.feature_backup_impl.recover.model.RecoverOptionsUiState
import kotlinx.coroutines.flow.StateFlow

interface RecoverOptionsContract : RecoverOptionsActions {
    val state: StateFlow<RecoverOptionsUiState>
}

interface RecoverOptionsActions {
    fun onRestoreFromPasskey()

    fun onTryAgain()

    fun onOpenScreenLockSettings()

    fun onImportRecoveryPhrase()

    fun onBackClick()
}
