package io.paritytech.polkadotapp.feature_backup_impl.presentation.createWallet.compose.components

import androidx.compose.runtime.Composable
import io.paritytech.polkadotapp.design.components.spacer.VerticalSpacer
import io.paritytech.polkadotapp.feature_backup_impl.presentation.common.WalletSetupTexts

@Composable
fun PasskeyHeader(title: String, description: String) {
    WalletSetupTexts(title = title, description = description)

    VerticalSpacer { large }
}
