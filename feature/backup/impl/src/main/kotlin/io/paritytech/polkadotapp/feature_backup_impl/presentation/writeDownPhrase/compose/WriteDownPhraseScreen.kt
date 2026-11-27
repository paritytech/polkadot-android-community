package io.paritytech.polkadotapp.feature_backup_impl.presentation.writeDownPhrase.compose

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import io.paritytech.polkadotapp.design.components.mnemonic.Mnemonic
import io.paritytech.polkadotapp.design.components.mnemonic.model.Word
import io.paritytech.polkadotapp.design.components.spacer.VerticalSpacer
import io.paritytech.polkadotapp.design.components.text.NovaText
import io.paritytech.polkadotapp.design.theme.PolkadotTheme
import io.paritytech.polkadotapp.feature_backup_impl.presentation.common.WalletSetupPrimaryButton
import io.paritytech.polkadotapp.feature_backup_impl.presentation.common.WalletSetupScaffold
import io.paritytech.polkadotapp.feature_backup_impl.presentation.writeDownPhrase.WriteDownPhraseViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import io.paritytech.polkadotapp.common.R as RCommon

private const val PREVIEW_WORD_COUNT = 12

@Composable
fun WriteDownPhraseScreen(viewModel: WriteDownPhraseViewModel) {
    BackHandler { viewModel.onBackClick() }

    WriteDownPhraseScreenInternal(
        words = viewModel.words,
        onWrittenDown = viewModel::onWrittenDown,
        onBackClick = viewModel::onBackClick,
    )
}

@Composable
private fun WriteDownPhraseScreenInternal(
    words: ImmutableList<Word>,
    onWrittenDown: () -> Unit,
    onBackClick: () -> Unit,
) {
    WalletSetupScaffold(
        onBackClick = onBackClick,
        contentAlignment = Alignment.Start,
        footer = {
            WalletSetupPrimaryButton(
                text = stringResource(RCommon.string.phrase_written_down_action),
                enabled = true,
                loading = false,
                onClick = onWrittenDown
            )
        }
    ) {
        PhraseIntro()

        VerticalSpacer { extraLarge }

        Mnemonic(mnemonic = words)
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

@Preview
@Composable
private fun WriteDownPhraseScreenPreview() {
    val words = List(PREVIEW_WORD_COUNT) { Word(it + 1, "word${it + 1}") }.toImmutableList()

    PolkadotTheme {
        WriteDownPhraseScreenInternal(words = words, onWrittenDown = {}, onBackClick = {})
    }
}
