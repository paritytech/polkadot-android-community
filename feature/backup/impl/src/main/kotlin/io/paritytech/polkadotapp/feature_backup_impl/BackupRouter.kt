package io.paritytech.polkadotapp.feature_backup_impl

import io.paritytech.polkadotapp.common.presentation.navigation.ReturnableRouter
import io.paritytech.polkadotapp.feature_backup_api.mnemonic.model.ConfirmMnemonicPayload

interface BackupRouter : ReturnableRouter {
    fun openRecoverMnemonic()

    fun openWriteDownPhrase()

    fun openScreenLockSettings()

    fun openConfirmMnemonic(payload: ConfirmMnemonicPayload)

    fun returnCreatedWallet()

    fun returnToBackupStatus()
}
