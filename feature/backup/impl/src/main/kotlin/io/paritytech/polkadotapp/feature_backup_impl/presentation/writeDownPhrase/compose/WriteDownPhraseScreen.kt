package io.paritytech.polkadotapp.feature_backup_impl.presentation.writeDownPhrase.compose

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.paritytech.polkadotapp.design.components.compound.PolkadotCheckBox
import io.paritytech.polkadotapp.design.components.mnemonic.Mnemonic
import io.paritytech.polkadotapp.design.components.mnemonic.model.Word
import io.paritytech.polkadotapp.design.components.spacer.HorizontalSpacer
import io.paritytech.polkadotapp.design.components.spacer.VerticalSpacer
import io.paritytech.polkadotapp.design.components.text.NovaText
import io.paritytech.polkadotapp.design.theme.PolkadotTheme
import io.paritytech.polkadotapp.feature_backup_impl.presentation.common.WalletSetupPrimaryButton
import io.paritytech.polkadotapp.feature_backup_impl.presentation.common.WalletSetupScaffold
import io.paritytech.polkadotapp.feature_backup_impl.presentation.writeDownPhrase.WriteDownPhraseActions
import io.paritytech.polkadotapp.feature_backup_impl.presentation.writeDownPhrase.WriteDownPhraseContract
import io.paritytech.polkadotapp.feature_backup_impl.presentation.writeDownPhrase.model.WriteDownPhraseUiState
import kotlinx.collections.immutable.toImmutableList
import io.paritytech.polkadotapp.common.R as RCommon

private const val PREVIEW_WORD_COUNT = 12

@Composable
fun WriteDownPhraseScreen(contract: WriteDownPhraseContract) {
    val state by contract.state.collectAsStateWithLifecycle()

    BackHandler { contract.onBackClick() }

    WriteDownPhraseScreenInternal(state = state, actions = contract)
}

@Composable
private fun WriteDownPhraseScreenInternal(state: WriteDownPhraseUiState, actions: WriteDownPhraseActions) {
    WalletSetupScaffold(
        onBackClick = actions::onBackClick,
        contentAlignment = Alignment.Start,
        footer = { PhraseFooter(state = state, actions = actions) }
    ) {
        PhraseIntro()

        VerticalSpacer { extraLarge }

        Mnemonic(mnemonic = state.words)
    }
}

@Composable
private fun PhraseIntro() {
    NovaText(
        text = stringResource(RCommon.string.write_down_phrase_title),
        style = PolkadotTheme.typography.headline.large,
        color = PolkadotTheme.colors.fg.primary
    )

    VerticalSpacer { extraMedium }

    NovaText(
        text = stringResource(RCommon.string.write_down_phrase_description),
        style = PolkadotTheme.typography.body.large,
        color = PolkadotTheme.colors.fg.secondary
    )
}

@Composable
private fun PhraseFooter(state: WriteDownPhraseUiState, actions: WriteDownPhraseActions) {
    PhraseWrittenDownRow(state = state, actions = actions)

    WalletSetupPrimaryButton(
        text = stringResource(RCommon.string.common_continue),
        enabled = state.isContinueEnabled,
        loading = state.isSaving,
        onClick = actions::onContinue
    )
}

@Composable
private fun PhraseWrittenDownRow(state: WriteDownPhraseUiState, actions: WriteDownPhraseActions) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !state.isSaving) { actions.onConfirmedChange(!state.isConfirmed) }
            .padding(vertical = PolkadotTheme.spacings.small),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PolkadotCheckBox(checked = state.isConfirmed, onCheckedChange = null, enabled = !state.isSaving)

        HorizontalSpacer { extraMedium }

        NovaText(
            text = stringResource(RCommon.string.write_down_phrase_confirmation),
            style = PolkadotTheme.typography.body.large,
            color = PolkadotTheme.colors.fg.primary
        )
    }
}

@Preview
@Composable
private fun WriteDownPhraseScreenPreview() {
    val words = List(PREVIEW_WORD_COUNT) { Word(it + 1, "word${it + 1}") }.toImmutableList()

    PolkadotTheme {
        WriteDownPhraseScreenInternal(
            state = WriteDownPhraseUiState(
                words = words,
                isConfirmed = false,
                isContinueEnabled = false,
                isSaving = false
            ),
            actions = NoOpWriteDownPhraseActions
        )
    }
}

private object NoOpWriteDownPhraseActions : WriteDownPhraseActions {
    override fun onConfirmedChange(isConfirmed: Boolean) = Unit
    override fun onContinue() = Unit
    override fun onBackClick() = Unit
}
