package io.paritytech.polkadotapp.feature_settings_impl.presentation.backup.mnemonic.compose

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.paritytech.polkadotapp.design.components.compound.PolkadotCheckBox
import io.paritytech.polkadotapp.design.components.spacer.HorizontalSpacer
import io.paritytech.polkadotapp.design.components.text.NovaText
import io.paritytech.polkadotapp.design.theme.PolkadotTheme
import io.paritytech.polkadotapp.feature_settings_impl.presentation.backup.mnemonic.models.WrittenDownCheckUiState
import io.paritytech.polkadotapp.common.R as RCommon

@Composable
fun WrittenDownCheckRow(
    state: WrittenDownCheckUiState,
    enabled: Boolean,
    onTicked: () -> Unit,
) {
    when (state) {
        WrittenDownCheckUiState.Hidden -> Unit
        WrittenDownCheckUiState.Unticked ->
            WrittenDownCheckbox(isTicked = false, enabled = enabled, onTicked = onTicked)
        WrittenDownCheckUiState.Ticked ->
            WrittenDownCheckbox(isTicked = true, enabled = false, onTicked = onTicked)
    }
}

@Composable
private fun WrittenDownCheckbox(
    isTicked: Boolean,
    enabled: Boolean,
    onTicked: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onTicked)
            .padding(vertical = PolkadotTheme.spacings.small),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PolkadotCheckBox(checked = isTicked, onCheckedChange = null, enabled = enabled || isTicked)

        HorizontalSpacer { extraMedium }

        NovaText(
            text = stringResource(RCommon.string.settings_mnemonic_reveal_written_down),
            style = PolkadotTheme.typography.body.large,
            color = PolkadotTheme.colors.fg.primary
        )
    }
}
