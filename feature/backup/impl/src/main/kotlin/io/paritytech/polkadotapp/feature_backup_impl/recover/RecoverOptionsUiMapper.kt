package io.paritytech.polkadotapp.feature_backup_impl.recover

import io.paritytech.polkadotapp.feature_backup_impl.recover.model.RecoverOptionsUiState
import io.paritytech.polkadotapp.feature_backup_impl.recover.model.RestoreFailedAction
import io.paritytech.polkadotapp.common.R as RCommon

fun RecoverOptionsState.toUiState(): RecoverOptionsUiState = when (this) {
    is RecoverOptionsState.Options -> RecoverOptionsUiState.Options(isPasskeyRestoreAvailable)
    RecoverOptionsState.Restoring -> RecoverOptionsUiState.Restoring
    is RecoverOptionsState.Failed -> reason.toFailedUiState()
}

private fun RestoreFailure.toFailedUiState(): RecoverOptionsUiState.Failed = when (this) {
    RestoreFailure.PASSKEY_NOT_FOUND -> RecoverOptionsUiState.Failed(
        titleRes = RCommon.string.recover_options_failed_not_found_title,
        messageRes = RCommon.string.recover_options_failed_not_found_message,
        mainAction = RestoreFailedAction.TRY_AGAIN,
        secondaryAction = RestoreFailedAction.IMPORT_RECOVERY_PHRASE,
    )
    RestoreFailure.NO_SCREEN_LOCK -> RecoverOptionsUiState.Failed(
        titleRes = RCommon.string.recover_options_failed_title,
        messageRes = RCommon.string.recover_options_failed_no_screen_lock_message,
        mainAction = RestoreFailedAction.SET_SCREEN_LOCK,
        secondaryAction = RestoreFailedAction.TRY_AGAIN,
    )
    RestoreFailure.TRANSIENT -> RecoverOptionsUiState.Failed(
        titleRes = RCommon.string.recover_options_failed_title,
        messageRes = RCommon.string.recover_options_failed_transient_message,
        mainAction = RestoreFailedAction.TRY_AGAIN,
        secondaryAction = null,
    )
    RestoreFailure.UNAVAILABLE -> RecoverOptionsUiState.Failed(
        titleRes = RCommon.string.recover_options_failed_title,
        messageRes = RCommon.string.recover_options_failed_unavailable_message,
        mainAction = RestoreFailedAction.IMPORT_RECOVERY_PHRASE,
        secondaryAction = null,
    )
}
