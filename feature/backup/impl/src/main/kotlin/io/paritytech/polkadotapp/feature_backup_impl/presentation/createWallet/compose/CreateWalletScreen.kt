package io.paritytech.polkadotapp.feature_backup_impl.presentation.createWallet.compose

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.paritytech.polkadotapp.design.theme.PolkadotTheme
import io.paritytech.polkadotapp.feature_backup_impl.presentation.createWallet.CreateWalletActions
import io.paritytech.polkadotapp.feature_backup_impl.presentation.createWallet.CreateWalletContract
import io.paritytech.polkadotapp.feature_backup_impl.presentation.createWallet.CreateWalletState
import io.paritytech.polkadotapp.feature_backup_impl.presentation.createWallet.compose.components.CreateWalletIntro
import io.paritytech.polkadotapp.feature_backup_impl.presentation.createWallet.compose.components.PasskeyFailedContent
import io.paritytech.polkadotapp.feature_backup_impl.presentation.createWallet.model.CreateWalletUiState
import io.paritytech.polkadotapp.feature_backup_impl.presentation.createWallet.toUiState

@Composable
fun CreateWalletScreen(contract: CreateWalletContract) {
    val state by contract.state.collectAsStateWithLifecycle()

    BackHandler { contract.onBackClick() }

    CreateWalletScreenInternal(state = state, actions = contract)
}

@Composable
private fun CreateWalletScreenInternal(state: CreateWalletUiState, actions: CreateWalletActions) {
    when (state) {
        is CreateWalletUiState.Intro -> CreateWalletIntro(state = state, actions = actions)
        is CreateWalletUiState.PasskeyFailed -> PasskeyFailedContent(state = state, actions = actions)
    }
}

private class CreateWalletPreviewStates : PreviewParameterProvider<CreateWalletState> {
    override val values: Sequence<CreateWalletState> = sequenceOf(
        CreateWalletState.Intro,
        CreateWalletState.CreatingPasskey,
        CreateWalletState.PasskeyFailed.Cancelled,
        CreateWalletState.PasskeyFailed.Transient,
        CreateWalletState.PasskeyFailed.NoScreenLock,
        CreateWalletState.PasskeyFailed.Unavailable,
    )
}

@Preview
@Composable
private fun CreateWalletScreenPreview(
    @PreviewParameter(CreateWalletPreviewStates::class) state: CreateWalletState,
) {
    PolkadotTheme {
        CreateWalletScreenInternal(state = state.toUiState(), actions = NoOpCreateWalletActions)
    }
}

private object NoOpCreateWalletActions : CreateWalletActions {
    override fun onCreatePasskey() = Unit
    override fun onOpenScreenLockSettings() = Unit
    override fun onUsePhrase() = Unit
    override fun onBackClick() = Unit
}
