package io.paritytech.polkadotapp.feature_backup_impl.recover.compose.components

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.paritytech.polkadotapp.design.components.spacer.VerticalSpacer
import io.paritytech.polkadotapp.design.components.text.NovaText
import io.paritytech.polkadotapp.design.theme.PolkadotTheme
import io.paritytech.polkadotapp.feature_backup_impl.presentation.common.WalletSetupPrimaryButton
import io.paritytech.polkadotapp.feature_backup_impl.presentation.common.WalletSetupSecondaryButton
import io.paritytech.polkadotapp.feature_backup_impl.recover.RecoverOptionsActions
import io.paritytech.polkadotapp.feature_backup_impl.recover.model.RecoverOptionsUiState
import io.paritytech.polkadotapp.feature_backup_impl.recover.model.RestoreFailedAction
import io.paritytech.polkadotapp.common.R as RCommon

@Composable
fun RestoreFailedContent(state: RecoverOptionsUiState.Failed, actions: RecoverOptionsActions) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                vertical = PolkadotTheme.spacings.large,
                horizontal = PolkadotTheme.spacings.mediumIncreased
            ),
        verticalArrangement = Arrangement.spacedBy(PolkadotTheme.spacings.small)
    ) {
        NovaText(
            text = stringResource(state.titleRes),
            style = PolkadotTheme.typography.title.large,
            color = PolkadotTheme.colors.fg.primary
        )
        NovaText(
            text = stringResource(state.messageRes),
            style = PolkadotTheme.typography.body.large,
            color = PolkadotTheme.colors.fg.secondary
        )

        VerticalSpacer { mediumIncreased }

        WalletSetupPrimaryButton(
            text = stringResource(state.mainAction.textRes()),
            enabled = true,
            loading = false,
            onClick = { actions.perform(state.mainAction) }
        )

        if (state.secondaryAction != null) {
            WalletSetupSecondaryButton(
                text = stringResource(state.secondaryAction.textRes()),
                enabled = true,
                onClick = { actions.perform(state.secondaryAction) }
            )
        }
    }
}

@StringRes
private fun RestoreFailedAction.textRes(): Int = when (this) {
    RestoreFailedAction.TRY_AGAIN -> RCommon.string.passkey_try_again_action
    RestoreFailedAction.SET_SCREEN_LOCK -> RCommon.string.passkey_set_screen_lock_action
    RestoreFailedAction.IMPORT_RECOVERY_PHRASE -> RCommon.string.create_or_recover_options_recover_phrase_action_title
}

private fun RecoverOptionsActions.perform(action: RestoreFailedAction) {
    when (action) {
        RestoreFailedAction.TRY_AGAIN -> onTryAgain()
        RestoreFailedAction.SET_SCREEN_LOCK -> onOpenScreenLockSettings()
        RestoreFailedAction.IMPORT_RECOVERY_PHRASE -> onImportRecoveryPhrase()
    }
}
