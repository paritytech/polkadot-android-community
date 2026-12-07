package io.paritytech.polkadotapp.feature_backup_impl.presentation.createWallet.compose

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.paritytech.polkadotapp.design.components.glass.PASSKEY_ASPECT_RATIO
import io.paritytech.polkadotapp.design.components.glass.PasskeyMoment
import io.paritytech.polkadotapp.design.components.glass.PasskeyPicture
import io.paritytech.polkadotapp.design.components.spacer.VerticalSpacer
import io.paritytech.polkadotapp.design.theme.PolkadotTheme
import io.paritytech.polkadotapp.feature_backup_impl.presentation.common.PasskeyRetryAction
import io.paritytech.polkadotapp.feature_backup_impl.presentation.createWallet.CreateWalletState
import io.paritytech.polkadotapp.feature_backup_impl.presentation.createWallet.CreateWalletViewModel
import io.paritytech.polkadotapp.feature_backup_impl.presentation.createWallet.compose.components.CreateWalletIntro
import io.paritytech.polkadotapp.feature_backup_impl.presentation.createWallet.compose.components.CreateWalletScaffold
import io.paritytech.polkadotapp.feature_backup_impl.presentation.createWallet.compose.components.PasskeyFailedContent
import io.paritytech.polkadotapp.feature_backup_impl.presentation.createWallet.compose.components.WaitingForPasskeyContent
import io.paritytech.polkadotapp.feature_backup_impl.presentation.createWallet.model.CreateWalletUiState
import io.paritytech.polkadotapp.feature_backup_impl.presentation.createWallet.model.PasskeyFailureReason
import io.paritytech.polkadotapp.feature_backup_impl.presentation.createWallet.toUiState

private val PictureWidth = 248.dp

@Composable
fun CreateWalletScreen(viewModel: CreateWalletViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    BackHandler { viewModel.onBackClick() }

    CreateWalletScreenInternal(
        state = state,
        onCreatePasskey = viewModel::onCreatePasskey,
        onRetry = viewModel::onRetry,
        onOpenChrome = viewModel::onOpenChrome,
        onUsePhrase = viewModel::onUsePhrase,
        onBackClick = viewModel::onBackClick,
    )
}

@Composable
private fun CreateWalletScreenInternal(
    state: CreateWalletUiState,
    onCreatePasskey: () -> Unit,
    onRetry: (PasskeyRetryAction) -> Unit,
    onOpenChrome: () -> Unit,
    onUsePhrase: () -> Unit,
    onBackClick: () -> Unit,
) {
    // The picture is drawn once for every state, so that it can flow from one into the next.
    CreateWalletScaffold(onBackClick = onBackClick) {
        PasskeyPicture(
            modifier = Modifier
                .width(PictureWidth)
                .aspectRatio(PASSKEY_ASPECT_RATIO),
            moment = state.moment,
            isTouchable = true
        )

        VerticalSpacer { small }

        when (state) {
            CreateWalletUiState.Intro -> CreateWalletIntro(
                onCreatePasskey = onCreatePasskey,
                onUsePhrase = onUsePhrase,
            )
            CreateWalletUiState.WaitingForPasskey -> WaitingForPasskeyContent()
            is CreateWalletUiState.PasskeyFailed -> PasskeyFailedContent(
                state = state,
                onRetry = onRetry,
                onOpenChrome = onOpenChrome,
                onUsePhrase = onUsePhrase,
            )
        }
    }
}

private val CreateWalletUiState.moment: PasskeyMoment
    get() = when (this) {
        CreateWalletUiState.Intro -> PasskeyMoment.Key
        CreateWalletUiState.WaitingForPasskey -> PasskeyMoment.Turning
        is CreateWalletUiState.PasskeyFailed -> when (reason) {
            PasskeyFailureReason.CANCELLED -> PasskeyMoment.Apart
            PasskeyFailureReason.TRANSIENT -> PasskeyMoment.Snapped
            PasskeyFailureReason.NO_SCREEN_LOCK -> PasskeyMoment.Unlocked
            PasskeyFailureReason.PASSWORD_MANAGER_LOCKED -> PasskeyMoment.Locked
            PasskeyFailureReason.UNAVAILABLE -> PasskeyMoment.Beads
        }
    }

private class CreateWalletPreviewStates : PreviewParameterProvider<CreateWalletState> {
    override val values: Sequence<CreateWalletState> = sequenceOf(
        CreateWalletState.Intro,
        CreateWalletState.CreatingPasskey,
        CreateWalletState.PasskeyFailed.Cancelled,
        CreateWalletState.PasskeyFailed.Transient,
        CreateWalletState.PasskeyFailed.NoScreenLock,
        CreateWalletState.PasskeyFailed.PasswordManagerLocked(isUnlockingInChrome = false),
        CreateWalletState.PasskeyFailed.Unavailable,
    )
}

@Preview
@Composable
private fun CreateWalletScreenPreview(
    @PreviewParameter(CreateWalletPreviewStates::class) state: CreateWalletState,
) {
    PolkadotTheme {
        CreateWalletScreenInternal(
            state = state.toUiState(),
            onCreatePasskey = {},
            onRetry = {},
            onOpenChrome = {},
            onUsePhrase = {},
            onBackClick = {},
        )
    }
}
