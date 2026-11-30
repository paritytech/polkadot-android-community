package io.paritytech.polkadotapp.app.root.navigation.backup

import android.content.Context
import android.content.Intent
import android.provider.Settings
import dagger.hilt.android.qualifiers.ApplicationContext
import io.paritytech.polkadotapp.app.R
import io.paritytech.polkadotapp.app.root.navigation.BaseNavigator
import io.paritytech.polkadotapp.app.root.navigation.NavigationHolder
import io.paritytech.polkadotapp.feature_backup_api.mnemonic.model.ConfirmMnemonicPayload
import io.paritytech.polkadotapp.feature_backup_api.presentation.CreateWalletPayload
import io.paritytech.polkadotapp.feature_backup_impl.BackupRouter
import io.paritytech.polkadotapp.feature_backup_impl.mnemonic.confirm.ConfirmMnemonicFragment
import io.paritytech.polkadotapp.tools_authentication_api.domain.screenLockSettingsIntent
import javax.inject.Inject

class BackupNavigator @Inject constructor(
    navigationHolder: NavigationHolder,
    @param:ApplicationContext
    private val context: Context
) : BaseNavigator(navigationHolder), BackupRouter {
    override fun openSyncSettings() {
        startSystemScreen(Intent(Settings.ACTION_SYNC_SETTINGS))
    }

    override fun openRecoverMnemonic() {
        performNavigation(R.id.action_recover_options_to_recoverMnemonicFragment)
    }

    override fun openWriteDownPhrase() {
        performNavigation(R.id.action_create_wallet_to_writeDownPhraseFragment)
    }

    override fun openScreenLockSettings() {
        startSystemScreen(screenLockSettingsIntent())
    }

    override fun openConfirmMnemonic(payload: ConfirmMnemonicPayload) {
        performNavigation(
            actionId = R.id.action_write_down_phrase_to_confirmMnemonicFragment,
            args = ConfirmMnemonicFragment.createBundle(payload),
        )
    }

    override fun returnToBackupStatus() {
        popBackstack(R.id.BackupStatusFragment)
    }

    override fun returnCreatedWallet() {
        backToWithResult(R.id.claimUsernameFragment, CreateWalletPayload.REQUEST_KEY, CreateWalletPayload.Result.CREATED)
    }

    private fun startSystemScreen(intent: Intent) {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
