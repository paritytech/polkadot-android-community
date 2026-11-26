package io.paritytech.polkadotapp.feature_backup_impl.presentation.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import io.paritytech.polkadotapp.design.components.button.common.PolkadotButtonStyle
import io.paritytech.polkadotapp.design.components.button.default.PolkadotTextButton
import io.paritytech.polkadotapp.design.components.surface.PolkadotSurface
import io.paritytech.polkadotapp.design.components.topbar.PolkadotTopBar
import io.paritytech.polkadotapp.design.components.topbar.rememberTopBarAction
import io.paritytech.polkadotapp.design.theme.PolkadotTheme

@Composable
fun WalletSetupScaffold(
    onBackClick: () -> Unit,
    contentAlignment: Alignment.Horizontal,
    footer: @Composable ColumnScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    PolkadotSurface {
        Column(modifier = Modifier.fillMaxSize().systemBarsPadding()) {
            PolkadotTopBar(navigationAction = rememberTopBarAction(onBackClick))

            WalletSetupBody(contentAlignment = contentAlignment, content = content)

            WalletSetupFooter(content = footer)
        }
    }
}

@Composable
private fun ColumnScope.WalletSetupBody(
    contentAlignment: Alignment.Horizontal,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = PolkadotTheme.spacings.large),
        horizontalAlignment = contentAlignment,
        content = content
    )
}

@Composable
private fun WalletSetupFooter(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(PolkadotTheme.spacings.mediumIncreased),
        verticalArrangement = Arrangement.spacedBy(PolkadotTheme.spacings.small),
        content = content
    )
}

@Composable
fun WalletSetupPrimaryButton(text: String, enabled: Boolean, loading: Boolean, onClick: () -> Unit) {
    PolkadotTextButton(
        modifier = Modifier.fillMaxWidth(),
        text = text,
        style = PolkadotButtonStyle.primary(),
        enabled = enabled && !loading,
        loading = loading,
        onClick = onClick
    )
}

@Composable
fun WalletSetupSecondaryButton(text: String, enabled: Boolean, onClick: () -> Unit) {
    PolkadotTextButton(
        modifier = Modifier.fillMaxWidth(),
        text = text,
        style = PolkadotButtonStyle.secondary(),
        enabled = enabled,
        onClick = onClick
    )
}
