package io.paritytech.polkadotapp.feature_settings_impl.presentation.backup.mnemonic.compose

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.paritytech.polkadotapp.design.components.compound.PolkadotCheckboxRow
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
        WrittenDownCheckUiState.Ticked -> WrittenDownCheckbox(isTicked = true, enabled = true, onTicked = null)
    }
}

@Composable
private fun WrittenDownCheckbox(isTicked: Boolean, enabled: Boolean, onTicked: (() -> Unit)?) {
    PolkadotCheckboxRow(
        text = stringResource(RCommon.string.settings_mnemonic_reveal_written_down),
        checked = isTicked,
        enabled = enabled,
        onClick = onTicked
    )
}
