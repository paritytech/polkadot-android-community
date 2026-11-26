package io.paritytech.polkadotapp.feature_backup_impl.presentation.createWallet.compose.components

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import io.paritytech.polkadotapp.design.components.icon.NovaIcons
import io.paritytech.polkadotapp.design.components.icon.vectors.WarningOutlined
import io.paritytech.polkadotapp.design.theme.PolkadotTheme
import io.paritytech.polkadotapp.feature_backup_impl.presentation.common.WalletSetupPrimaryButton
import io.paritytech.polkadotapp.feature_backup_impl.presentation.common.WalletSetupScaffold
import io.paritytech.polkadotapp.feature_backup_impl.presentation.common.WalletSetupSecondaryButton
import io.paritytech.polkadotapp.feature_backup_impl.presentation.createWallet.CreateWalletActions
import io.paritytech.polkadotapp.feature_backup_impl.presentation.createWallet.model.CreateWalletUiState
import io.paritytech.polkadotapp.feature_backup_impl.presentation.createWallet.model.PasskeyFailedAction
import io.paritytech.polkadotapp.common.R as RCommon

@Composable
fun PasskeyFailedContent(state: CreateWalletUiState.PasskeyFailed, actions: CreateWalletActions) {
    WalletSetupScaffold(
        onBackClick = actions::onBackClick,
        contentAlignment = Alignment.CenterHorizontally,
        footer = { PasskeyFailedButtons(mainAction = state.mainAction, actions = actions) }
    ) {
        PasskeyHeader(
            icon = NovaIcons.WarningOutlined,
            iconTint = PolkadotTheme.colors.fg.warning,
            title = stringResource(RCommon.string.create_wallet_failed_title),
            description = stringResource(state.reasonRes)
        )
    }
}

@Composable
private fun PasskeyFailedButtons(mainAction: PasskeyFailedAction, actions: CreateWalletActions) {
    when (mainAction) {
        PasskeyFailedAction.TRY_AGAIN -> MainActionButton(RCommon.string.create_wallet_try_again_action, actions::onCreatePasskey)
        PasskeyFailedAction.SET_SCREEN_LOCK -> MainActionButton(RCommon.string.create_wallet_set_screen_lock_action, actions::onOpenScreenLockSettings)
        PasskeyFailedAction.CONTINUE_WITH_PHRASE -> MainActionButton(RCommon.string.common_continue, actions::onUsePhrase)
    }

    if (mainAction != PasskeyFailedAction.CONTINUE_WITH_PHRASE) {
        WalletSetupSecondaryButton(
            text = stringResource(RCommon.string.create_wallet_use_phrase_action),
            enabled = true,
            onClick = actions::onUsePhrase
        )
    }
}

@Composable
private fun MainActionButton(@StringRes textRes: Int, onClick: () -> Unit) {
    WalletSetupPrimaryButton(text = stringResource(textRes), enabled = true, loading = false, onClick = onClick)
}
