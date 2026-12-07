package io.paritytech.polkadotapp.feature_backup_impl.recover.compose

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.progressSemantics
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.paritytech.polkadotapp.design.components.bottomsheet.NovaBottomSheetSurface
import io.paritytech.polkadotapp.design.components.glass.PASSKEY_ASPECT_RATIO
import io.paritytech.polkadotapp.design.components.glass.PasskeyMoment
import io.paritytech.polkadotapp.design.components.glass.PasskeyPicture
import io.paritytech.polkadotapp.design.components.spacer.VerticalSpacer
import io.paritytech.polkadotapp.design.theme.PolkadotTheme
import io.paritytech.polkadotapp.feature_backup_impl.presentation.common.PasskeyRetryAction
import io.paritytech.polkadotapp.feature_backup_impl.recover.RecoverOptionsState
import io.paritytech.polkadotapp.feature_backup_impl.recover.RecoverOptionsViewModel
import io.paritytech.polkadotapp.feature_backup_impl.recover.RestoreFailure
import io.paritytech.polkadotapp.feature_backup_impl.recover.compose.components.RecoverOptionsList
import io.paritytech.polkadotapp.feature_backup_impl.recover.compose.components.RestoreFailedContent
import io.paritytech.polkadotapp.feature_backup_impl.recover.model.RecoverOptionsUiState
import io.paritytech.polkadotapp.feature_backup_impl.recover.toUiState

private val PictureWidth = 208.dp

@Composable
fun RecoverOptionsScreen(viewModel: RecoverOptionsViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    BackHandler { viewModel.onBackClick() }

    RecoverOptionsScreenInternal(
        state = state,
        onRestoreFromPasskey = viewModel::onRestoreFromPasskey,
        onRetry = viewModel::onRetry,
        onImportRecoveryPhrase = viewModel::onImportRecoveryPhrase,
        onBackClick = viewModel::onBackClick,
    )
}

@Composable
private fun RecoverOptionsScreenInternal(
    state: RecoverOptionsUiState,
    onRestoreFromPasskey: () -> Unit,
    onRetry: (PasskeyRetryAction) -> Unit,
    onImportRecoveryPhrase: () -> Unit,
    onBackClick: () -> Unit,
) {
    NovaBottomSheetSurface {
        Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            RecoverPicture(moment = state.moment, isRestoring = state == RecoverOptionsUiState.Restoring)

            AnimatedContent(targetState = state, label = "RecoverOptionsContent") { shownState ->
                when (shownState) {
                    is RecoverOptionsUiState.Options -> RecoverOptionsList(
                        state = shownState,
                        onRestoreFromPasskey = onRestoreFromPasskey,
                        onImportRecoveryPhrase = onImportRecoveryPhrase,
                        onClose = onBackClick,
                    )
                    RecoverOptionsUiState.Restoring -> VerticalSpacer { large }
                    is RecoverOptionsUiState.Failed -> RestoreFailedContent(
                        state = shownState,
                        onRetry = onRetry,
                        onImportRecoveryPhrase = onImportRecoveryPhrase,
                    )
                }
            }
        }
    }
}

// The picture is drawn once for the states that have one, so that it can flow from one into the next. It
// holds on to the last of them while the sheet goes back to its options, to have something to show as it
// leaves.
@Composable
private fun RecoverPicture(moment: PasskeyMoment?, isRestoring: Boolean) {
    var shownMoment by remember { mutableStateOf(PasskeyMoment.Turning) }

    shownMoment = moment ?: shownMoment
    AnimatedVisibility(visible = moment != null) {
        PasskeyPicture(
            modifier = Modifier
                .padding(top = PolkadotTheme.spacings.large)
                .width(PictureWidth)
                .aspectRatio(PASSKEY_ASPECT_RATIO)
                .then(if (isRestoring) Modifier.progressSemantics() else Modifier),
            moment = shownMoment,
            isTouchable = false
        )
    }
}

private val RecoverOptionsUiState.moment: PasskeyMoment?
    get() = when (this) {
        is RecoverOptionsUiState.Options -> null
        RecoverOptionsUiState.Restoring -> PasskeyMoment.Turning
        is RecoverOptionsUiState.Failed -> when (reason) {
            RestoreFailure.PASSKEY_NOT_FOUND -> PasskeyMoment.Apart
            RestoreFailure.NO_SCREEN_LOCK -> PasskeyMoment.Unlocked
            RestoreFailure.TRANSIENT -> PasskeyMoment.Snapped
            RestoreFailure.UNAVAILABLE -> PasskeyMoment.Beads
        }
    }

private class RecoverOptionsPreviewStates : PreviewParameterProvider<RecoverOptionsState> {
    override val values: Sequence<RecoverOptionsState> = sequenceOf(
        RecoverOptionsState.Options(isPasskeyRestoreAvailable = true),
        RecoverOptionsState.Options(isPasskeyRestoreAvailable = false),
        RecoverOptionsState.Restoring,
    ) + RestoreFailure.entries.map { RecoverOptionsState.Failed(it) }
}

@Preview
@Composable
private fun RecoverOptionsScreenPreview(
    @PreviewParameter(RecoverOptionsPreviewStates::class) state: RecoverOptionsState,
) {
    PolkadotTheme {
        RecoverOptionsScreenInternal(
            state = state.toUiState(),
            onRestoreFromPasskey = {},
            onRetry = {},
            onImportRecoveryPhrase = {},
            onBackClick = {},
        )
    }
}
