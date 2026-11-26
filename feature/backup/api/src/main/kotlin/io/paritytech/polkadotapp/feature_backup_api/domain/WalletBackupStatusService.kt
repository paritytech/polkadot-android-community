package io.paritytech.polkadotapp.feature_backup_api.domain

import kotlinx.coroutines.flow.Flow

interface WalletBackupStatusService {
    fun observeStatus(): Flow<WalletBackupStatus>

    /** True for a passkey wallet whose phrase the user hasn't confirmed writing down. */
    fun observeNeedsPhraseConfirmation(): Flow<Boolean>

    /** Records that the user wrote the phrase down; does nothing unless the wallet came from a passkey. */
    suspend fun confirmPhraseWrittenDown(): Result<Unit>

    /** True on Android 13 and older for a passkey wallet, where no launch check runs. */
    suspend fun canCheckPasskeyOnRequest(): Boolean

    /**
     * Shows the passkey sheet for the wallet's passkey and records whether it was found.
     *
     * Fails with the passkey error when the sheet is cancelled or fails, and when the passkey derives another wallet;
     * those record nothing.
     */
    suspend fun checkPasskeyOnRequest(): Result<Unit>
}
