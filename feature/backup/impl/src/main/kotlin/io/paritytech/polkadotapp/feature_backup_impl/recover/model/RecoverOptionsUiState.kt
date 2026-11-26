package io.paritytech.polkadotapp.feature_backup_impl.recover.model

import androidx.annotation.StringRes

sealed interface RecoverOptionsUiState {
    data class Options(val isPasskeyRestoreAvailable: Boolean) : RecoverOptionsUiState

    data object Restoring : RecoverOptionsUiState

    data class Failed(
        @param:StringRes val titleRes: Int,
        @param:StringRes val messageRes: Int,
        val mainAction: RestoreFailedAction,
        val secondaryAction: RestoreFailedAction?,
    ) : RecoverOptionsUiState
}

enum class RestoreFailedAction {
    TRY_AGAIN,
    SET_SCREEN_LOCK,
    IMPORT_RECOVERY_PHRASE,
}
