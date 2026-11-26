package io.paritytech.polkadotapp.feature_backup_api.domain

import kotlinx.coroutines.flow.Flow
import kotlin.time.Instant

/** How the wallet is backed up, derived from what the app recorded when the wallet was made. */
sealed interface WalletBackupStatus {
    /** The wallet's passkey was found at [lastFoundAt]. */
    data class BackedUpWithPasskey(val lastFoundAt: Instant) : WalletBackupStatus

    /** A phrase the app made, or a passkey wallet whose phrase the user confirmed writing down. */
    data object BackedUpWithPhrase : WalletBackupStatus

    /** The passkey wasn't found and the phrase isn't confirmed; the only status that warns. */
    data object PasskeyMissing : WalletBackupStatus

    /** A phrase the user brought, including every wallet made before backups were recorded. */
    data object ImportedPhrase : WalletBackupStatus
}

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
