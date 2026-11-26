package io.paritytech.polkadotapp.feature_backup_impl.presentation.createWallet.compose.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import io.paritytech.polkadotapp.design.components.icon.NovaIcons
import io.paritytech.polkadotapp.design.components.icon.vectors.WarningOutlined
import io.paritytech.polkadotapp.design.theme.PolkadotTheme
import io.paritytech.polkadotapp.feature_backup_impl.presentation.common.PasskeyRetryAction
import io.paritytech.polkadotapp.feature_backup_impl.presentation.common.WalletSetupPrimaryButton
import io.paritytech.polkadotapp.feature_backup_impl.presentation.common.WalletSetupScaffold
import io.paritytech.polkadotapp.feature_backup_impl.presentation.common.WalletSetupSecondaryButton
import io.paritytech.polkadotapp.feature_backup_impl.presentation.common.text
import io.paritytech.polkadotapp.feature_backup_impl.presentation.createWallet.CreateWalletActions
import io.paritytech.polkadotapp.feature_backup_impl.presentation.createWallet.model.CreateWalletUiState
import io.paritytech.polkadotapp.feature_backup_impl.presentation.createWallet.model.PasskeyFailedAction
import io.paritytech.polkadotapp.feature_backup_impl.presentation.createWallet.model.PasskeyFailureReason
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
            description = state.reason.description()
        )
    }
}

@Composable
private fun PasskeyFailedButtons(mainAction: PasskeyFailedAction, actions: CreateWalletActions) {
    WalletSetupPrimaryButton(
        text = mainAction.text(),
        enabled = true,
        loading = false,
        onClick = { actions.perform(mainAction) }
    )

    if (mainAction is PasskeyFailedAction.Retry) {
        WalletSetupSecondaryButton(
            text = stringResource(RCommon.string.create_wallet_use_phrase_action),
            enabled = true,
            onClick = actions::onUsePhrase
        )
    }
}

@Composable
private fun PasskeyFailureReason.description(): String {
    val descriptionRes = when (this) {
        PasskeyFailureReason.CANCELLED -> RCommon.string.create_wallet_failed_cancelled
        PasskeyFailureReason.TRANSIENT -> RCommon.string.create_wallet_failed_transient
        PasskeyFailureReason.NO_SCREEN_LOCK -> RCommon.string.create_wallet_failed_no_screen_lock
        PasskeyFailureReason.UNAVAILABLE -> RCommon.string.create_wallet_failed_unavailable
    }

    return stringResource(descriptionRes)
}

@Composable
private fun PasskeyFailedAction.text(): String = when (this) {
    is PasskeyFailedAction.Retry -> action.text()
    PasskeyFailedAction.ContinueWithPhrase -> stringResource(RCommon.string.common_continue)
}

private fun CreateWalletActions.perform(action: PasskeyFailedAction) {
    when (action) {
        is PasskeyFailedAction.Retry -> retry(action.action)
        PasskeyFailedAction.ContinueWithPhrase -> onUsePhrase()
    }
}

private fun CreateWalletActions.retry(action: PasskeyRetryAction) {
    when (action) {
        PasskeyRetryAction.TRY_AGAIN -> onCreatePasskey()
        PasskeyRetryAction.SET_SCREEN_LOCK -> onOpenScreenLockSettings()
    }
}
