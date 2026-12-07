package io.paritytech.polkadotapp.feature_backup_impl.presentation.createWallet.compose.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.paritytech.polkadotapp.design.components.button.default.PolkadotTextButton
import io.paritytech.polkadotapp.common.R as RCommon

@Composable
fun CreateWalletIntro(
    onCreatePasskey: () -> Unit,
    onUsePhrase: () -> Unit,
) {
    PasskeyHeader(
        title = stringResource(RCommon.string.create_wallet_intro_title),
        description = stringResource(RCommon.string.create_wallet_intro_description)
    )

    CreateWalletHugButtons {
        PolkadotTextButton(
            modifier = Modifier.fillMaxWidth(),
            text = stringResource(RCommon.string.create_wallet_intro_action),
            onClick = onCreatePasskey
        )

        UsePhraseTextButton(onUsePhrase = onUsePhrase)
    }
}
