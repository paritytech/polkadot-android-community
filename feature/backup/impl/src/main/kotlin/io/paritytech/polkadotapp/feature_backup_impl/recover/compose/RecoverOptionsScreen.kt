package io.paritytech.polkadotapp.feature_backup_impl.recover.compose

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.paritytech.polkadotapp.design.components.bottomsheet.NovaBottomSheetSurface
import io.paritytech.polkadotapp.design.theme.PolkadotTheme
import io.paritytech.polkadotapp.feature_backup_impl.recover.RecoverOptionsActions
import io.paritytech.polkadotapp.feature_backup_impl.recover.RecoverOptionsContract
import io.paritytech.polkadotapp.feature_backup_impl.recover.RecoverOptionsState
import io.paritytech.polkadotapp.feature_backup_impl.recover.RestoreFailure
import io.paritytech.polkadotapp.feature_backup_impl.recover.compose.components.RecoverOptionsList
import io.paritytech.polkadotapp.feature_backup_impl.recover.compose.components.RestoreFailedContent
import io.paritytech.polkadotapp.feature_backup_impl.recover.compose.components.RestoringContent
import io.paritytech.polkadotapp.feature_backup_impl.recover.model.RecoverOptionsUiState
import io.paritytech.polkadotapp.feature_backup_impl.recover.toUiState

@Composable
fun RecoverOptionsScreen(contract: RecoverOptionsContract) {
    val state by contract.state.collectAsStateWithLifecycle()

    BackHandler { contract.onBackClick() }

    RecoverOptionsScreenInternal(state = state, actions = contract)
}

@Composable
private fun RecoverOptionsScreenInternal(state: RecoverOptionsUiState, actions: RecoverOptionsActions) {
    NovaBottomSheetSurface {
        AnimatedContent(targetState = state, label = "RecoverOptionsContent") { shownState ->
            when (shownState) {
                is RecoverOptionsUiState.Options -> RecoverOptionsList(state = shownState, actions = actions)
                RecoverOptionsUiState.Restoring -> RestoringContent()
                is RecoverOptionsUiState.Failed -> RestoreFailedContent(state = shownState, actions = actions)
            }
        }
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
        RecoverOptionsScreenInternal(state = state.toUiState(), actions = NoOpRecoverOptionsActions)
    }
}

private object NoOpRecoverOptionsActions : RecoverOptionsActions {
    override fun onRestoreFromPasskey() = Unit
    override fun onTryAgain() = Unit
    override fun onOpenScreenLockSettings() = Unit
    override fun onImportRecoveryPhrase() = Unit
    override fun onBackClick() = Unit
}
