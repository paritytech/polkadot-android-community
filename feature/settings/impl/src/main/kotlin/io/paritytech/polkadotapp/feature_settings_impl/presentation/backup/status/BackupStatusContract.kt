package io.paritytech.polkadotapp.feature_settings_impl.presentation.backup.status

import io.paritytech.polkadotapp.common.presentation.loading.LoadingState
import io.paritytech.polkadotapp.feature_settings_impl.presentation.backup.status.models.BackupStatusUiState
import kotlinx.coroutines.flow.StateFlow

interface BackupStatusContract {
    val state: StateFlow<LoadingState<BackupStatusUiState>>

    fun back()
    fun onShowMnemonic()
    fun onCheckPasskey()
}
