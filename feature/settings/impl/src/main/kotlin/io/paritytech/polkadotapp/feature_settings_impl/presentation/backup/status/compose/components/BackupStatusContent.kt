package io.paritytech.polkadotapp.feature_settings_impl.presentation.backup.status.compose.components

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.paritytech.polkadotapp.design.components.button.common.PolkadotButtonStyle
import io.paritytech.polkadotapp.design.components.button.default.PolkadotTextButton
import io.paritytech.polkadotapp.design.components.glass.PASSKEY_ASPECT_RATIO
import io.paritytech.polkadotapp.design.components.glass.PasskeyMoment
import io.paritytech.polkadotapp.design.components.glass.PasskeyPicture
import io.paritytech.polkadotapp.design.utils.fitAspectRatio
import io.paritytech.polkadotapp.feature_settings_impl.presentation.backup.status.models.BackupStatusKind
import io.paritytech.polkadotapp.feature_settings_impl.presentation.backup.status.models.BackupStatusUiState
import io.paritytech.polkadotapp.feature_settings_impl.presentation.backup.status.models.PasskeyCheckUiState
import io.paritytech.polkadotapp.common.R as RCommon

private val PictureWidth = 224.dp

@Composable
fun BackupStatusContent(
    state: BackupStatusUiState,
    onCheckPasskey: () -> Unit,
    onSecretPhraseAction: () -> Unit,
) {
    BackupStatusStateContent(
        image = {
            PasskeyPicture(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .widthIn(max = PictureWidth)
                    .fitAspectRatio(PASSKEY_ASPECT_RATIO),
                moment = state.status.moment(),
                isTouchable = true
            )
        },
        header = stringResource(state.status.headerRes()),
        description = stringResource(state.status.descriptionRes()),
        note = statusNote(state),
        footerContent = {
            BackupStatusActions(
                state = state,
                onCheckPasskey = onCheckPasskey,
                onSecretPhraseAction = onSecretPhraseAction
            )
        }
    )
}

@Composable
private fun BackupStatusActions(
    state: BackupStatusUiState,
    onCheckPasskey: () -> Unit,
    onSecretPhraseAction: () -> Unit,
) {
    if (state.passkeyCheck !is PasskeyCheckUiState.Hidden) {
        CheckPasskeyButton(isChecking = state.passkeyCheck is PasskeyCheckUiState.Checking, onClick = onCheckPasskey)
    }

    PolkadotTextButton(
        modifier = Modifier.fillMaxWidth(),
        text = stringResource(RCommon.string.settings_backup_secret_phrase_action),
        style = recoveryPhraseButtonStyle(state.status),
        onClick = onSecretPhraseAction
    )
}

@Composable
private fun CheckPasskeyButton(isChecking: Boolean, onClick: () -> Unit) {
    PolkadotTextButton(
        modifier = Modifier.fillMaxWidth(),
        text = stringResource(RCommon.string.settings_backup_check_passkey_action),
        style = PolkadotButtonStyle.secondary(),
        loading = isChecking,
        onClick = onClick
    )
}

@Composable
private fun statusNote(state: BackupStatusUiState): String? {
    val lastCheckedText = (state.passkeyCheck as? PasskeyCheckUiState.Available)?.lastCheckedText

    return when {
        state.status == BackupStatusKind.PASSKEY_MISSING ->
            stringResource(RCommon.string.settings_backup_passkey_missing_note)
        lastCheckedText != null ->
            stringResource(RCommon.string.settings_backup_passkey_last_checked, lastCheckedText)
        else -> null
    }
}

@Composable
private fun recoveryPhraseButtonStyle(status: BackupStatusKind): PolkadotButtonStyle = when (status) {
    BackupStatusKind.PASSKEY_MISSING -> PolkadotButtonStyle.primary()
    else -> PolkadotButtonStyle.secondary()
}

private fun BackupStatusKind.moment(): PasskeyMoment = when (this) {
    BackupStatusKind.BACKED_UP_WITH_PASSKEY -> PasskeyMoment.Key
    BackupStatusKind.BACKED_UP_WITH_PHRASE -> PasskeyMoment.Beads
    BackupStatusKind.PASSKEY_MISSING -> PasskeyMoment.Apart
    BackupStatusKind.IMPORTED_PHRASE -> PasskeyMoment.Beads
}

@StringRes
private fun BackupStatusKind.headerRes(): Int = when (this) {
    BackupStatusKind.BACKED_UP_WITH_PASSKEY -> RCommon.string.settings_backup_passkey_header
    BackupStatusKind.BACKED_UP_WITH_PHRASE -> RCommon.string.settings_backup_phrase_header
    BackupStatusKind.PASSKEY_MISSING -> RCommon.string.settings_backup_passkey_missing_header
    BackupStatusKind.IMPORTED_PHRASE -> RCommon.string.settings_backup_imported_phrase_header
}

@StringRes
private fun BackupStatusKind.descriptionRes(): Int = when (this) {
    BackupStatusKind.BACKED_UP_WITH_PASSKEY -> RCommon.string.settings_backup_passkey_description
    BackupStatusKind.BACKED_UP_WITH_PHRASE -> RCommon.string.settings_backup_phrase_description
    BackupStatusKind.PASSKEY_MISSING -> RCommon.string.settings_backup_passkey_missing_description
    BackupStatusKind.IMPORTED_PHRASE -> RCommon.string.settings_backup_imported_phrase_description
}
