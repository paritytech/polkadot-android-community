package io.paritytech.polkadotapp.feature_settings_impl.presentation.backup.status.models

import androidx.compose.runtime.Immutable
import io.paritytech.polkadotapp.feature_backup_api.domain.WalletBackupStatus

@Immutable
data class BackupStatusUiState(
    val status: WalletBackupStatus,
    val passkeyCheck: PasskeyCheckUiState,
)

sealed interface PasskeyCheckUiState {
    data object Hidden : PasskeyCheckUiState

    data class Available(val lastCheckedText: String?) : PasskeyCheckUiState

    data object Checking : PasskeyCheckUiState
}
