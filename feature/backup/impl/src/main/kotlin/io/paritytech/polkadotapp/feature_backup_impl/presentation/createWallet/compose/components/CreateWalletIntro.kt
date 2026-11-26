package io.paritytech.polkadotapp.feature_backup_impl.presentation.createWallet.compose.components

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import io.paritytech.polkadotapp.design.components.icon.NovaIcon
import io.paritytech.polkadotapp.design.components.icon.NovaIcons
import io.paritytech.polkadotapp.design.components.icon.vectors.Cloud
import io.paritytech.polkadotapp.design.components.icon.vectors.Edit
import io.paritytech.polkadotapp.design.components.icon.vectors.Fingerprint
import io.paritytech.polkadotapp.design.components.icon.vectors.ShieldLock
import io.paritytech.polkadotapp.design.components.icon.vectors.SyncArrowsOutlined
import io.paritytech.polkadotapp.design.components.spacer.HorizontalSpacer
import io.paritytech.polkadotapp.design.components.spacer.VerticalSpacer
import io.paritytech.polkadotapp.design.components.text.NovaText
import io.paritytech.polkadotapp.design.theme.PolkadotTheme
import io.paritytech.polkadotapp.feature_backup_impl.presentation.common.WalletSetupPrimaryButton
import io.paritytech.polkadotapp.feature_backup_impl.presentation.common.WalletSetupScaffold
import io.paritytech.polkadotapp.feature_backup_impl.presentation.common.WalletSetupSecondaryButton
import io.paritytech.polkadotapp.feature_backup_impl.presentation.createWallet.CreateWalletActions
import io.paritytech.polkadotapp.feature_backup_impl.presentation.createWallet.model.CreateWalletUiState
import io.paritytech.polkadotapp.common.R as RCommon

@Composable
fun CreateWalletIntro(state: CreateWalletUiState.Intro, actions: CreateWalletActions) {
    WalletSetupScaffold(
        onBackClick = actions::onBackClick,
        contentAlignment = Alignment.CenterHorizontally,
        footer = { IntroButtons(isCreating = state.isCreating, actions = actions) }
    ) {
        PasskeyHeader(
            icon = NovaIcons.ShieldLock,
            iconTint = PolkadotTheme.colors.fg.primary,
            title = stringResource(RCommon.string.create_wallet_intro_title),
            description = stringResource(RCommon.string.create_wallet_intro_description)
        )

        VerticalSpacer { extraLarge }

        PasskeyFacts()
    }
}

@Composable
private fun PasskeyFacts() {
    PasskeyFact(icon = NovaIcons.Edit, textRes = RCommon.string.create_wallet_fact_nothing_to_write)
    PasskeyFact(icon = NovaIcons.Cloud, textRes = RCommon.string.create_wallet_fact_password_manager)
    PasskeyFact(icon = NovaIcons.SyncArrowsOutlined, textRes = RCommon.string.create_wallet_fact_restores_anywhere)
    PasskeyFact(icon = NovaIcons.Fingerprint, textRes = RCommon.string.create_wallet_fact_fingerprint)
}

@Composable
private fun PasskeyFact(icon: ImageVector, @StringRes textRes: Int) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        NovaIcon(imageVector = icon, tint = PolkadotTheme.colors.fg.secondary)

        HorizontalSpacer { extraMedium }

        NovaText(
            text = stringResource(textRes),
            style = PolkadotTheme.typography.body.large,
            color = PolkadotTheme.colors.fg.primary
        )
    }

    VerticalSpacer { extraMedium }
}

@Composable
private fun IntroButtons(isCreating: Boolean, actions: CreateWalletActions) {
    WalletSetupPrimaryButton(
        text = stringResource(RCommon.string.create_wallet_create_passkey_action),
        enabled = true,
        loading = isCreating,
        onClick = actions::onCreatePasskey
    )

    WalletSetupSecondaryButton(
        text = stringResource(RCommon.string.common_cancel),
        enabled = !isCreating,
        onClick = actions::onBackClick
    )
}
