package io.paritytech.polkadotapp.feature_settings_impl.presentation.backup.status.compose.components

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.paritytech.polkadotapp.design.components.button.common.PolkadotButtonStyle
import io.paritytech.polkadotapp.design.components.button.default.PolkadotTextButton
import io.paritytech.polkadotapp.design.components.icon.NovaIcon
import io.paritytech.polkadotapp.design.components.icon.NovaIcons
import io.paritytech.polkadotapp.design.components.icon.vectors.ShieldCheck
import io.paritytech.polkadotapp.design.components.icon.vectors.ShieldOutlined
import io.paritytech.polkadotapp.design.components.icon.vectors.WarningFilled
import io.paritytech.polkadotapp.design.theme.PolkadotTheme
import io.paritytech.polkadotapp.feature_backup_api.domain.WalletBackupStatus
import io.paritytech.polkadotapp.feature_settings_impl.presentation.backup.status.models.BackupStatusUiState
import io.paritytech.polkadotapp.feature_settings_impl.presentation.backup.status.models.PasskeyCheckUiState
import io.paritytech.polkadotapp.common.R as RCommon

@Composable
fun BackupStatusContent(
    state: BackupStatusUiState,
    onCheckPasskey: () -> Unit,
    onSecretPhraseAction: () -> Unit,
) {
    BackupStatusStateContent(
        image = { StatusIcon(state.status) },
        header = stringResource(state.status.headerRes()),
        description = stringResource(state.status.descriptionRes()),
        note = statusNote(state),
        footerContent = {
            if (state.passkeyCheck !is PasskeyCheckUiState.Hidden) {
                PolkadotTextButton(
                    modifier = Modifier.fillMaxWidth(),
                    text = stringResource(RCommon.string.settings_backup_check_passkey_action),
                    style = PolkadotButtonStyle.secondary(),
                    loading = state.passkeyCheck is PasskeyCheckUiState.Checking,
                    onClick = onCheckPasskey
                )
            }

            PolkadotTextButton(
                modifier = Modifier.fillMaxWidth(),
                text = stringResource(RCommon.string.settings_backup_secret_phrase_action),
                style = recoveryPhraseButtonStyle(state.status),
                onClick = onSecretPhraseAction
            )
        }
    )
}

@Composable
private fun StatusIcon(status: WalletBackupStatus) {
    NovaIcon(
        modifier = Modifier.size(56.dp),
        imageVector = status.icon(),
        tint = status.iconTint()
    )
}

@Composable
private fun statusNote(state: BackupStatusUiState): String? {
    val lastCheckedText = (state.passkeyCheck as? PasskeyCheckUiState.Available)?.lastCheckedText

    return when {
        state.status is WalletBackupStatus.PasskeyMissing ->
            stringResource(RCommon.string.settings_backup_passkey_missing_note)
        lastCheckedText != null ->
            stringResource(RCommon.string.settings_backup_passkey_last_checked, lastCheckedText)
        else -> null
    }
}

@Composable
private fun recoveryPhraseButtonStyle(status: WalletBackupStatus): PolkadotButtonStyle = when (status) {
    WalletBackupStatus.PasskeyMissing -> PolkadotButtonStyle.primary()
    else -> PolkadotButtonStyle.secondary()
}

@Composable
private fun WalletBackupStatus.iconTint(): Color = when (this) {
    WalletBackupStatus.PasskeyMissing -> PolkadotTheme.colors.fg.warning
    else -> PolkadotTheme.colors.fg.primary
}

private fun WalletBackupStatus.icon(): ImageVector = when (this) {
    is WalletBackupStatus.BackedUpWithPasskey -> NovaIcons.ShieldCheck
    WalletBackupStatus.BackedUpWithPhrase -> NovaIcons.ShieldCheck
    WalletBackupStatus.PasskeyMissing -> NovaIcons.WarningFilled
    WalletBackupStatus.ImportedPhrase -> NovaIcons.ShieldOutlined
}

@StringRes
private fun WalletBackupStatus.headerRes(): Int = when (this) {
    is WalletBackupStatus.BackedUpWithPasskey -> RCommon.string.settings_backup_passkey_header
    WalletBackupStatus.BackedUpWithPhrase -> RCommon.string.settings_backup_phrase_header
    WalletBackupStatus.PasskeyMissing -> RCommon.string.settings_backup_passkey_missing_header
    WalletBackupStatus.ImportedPhrase -> RCommon.string.settings_backup_imported_phrase_header
}

@StringRes
private fun WalletBackupStatus.descriptionRes(): Int = when (this) {
    is WalletBackupStatus.BackedUpWithPasskey -> RCommon.string.settings_backup_passkey_description
    WalletBackupStatus.BackedUpWithPhrase -> RCommon.string.settings_backup_phrase_description
    WalletBackupStatus.PasskeyMissing -> RCommon.string.settings_backup_passkey_missing_description
    WalletBackupStatus.ImportedPhrase -> RCommon.string.settings_backup_imported_phrase_description
}
