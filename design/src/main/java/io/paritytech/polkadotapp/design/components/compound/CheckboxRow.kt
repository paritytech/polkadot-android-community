package io.paritytech.polkadotapp.design.components.compound

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import io.paritytech.polkadotapp.design.components.spacer.HorizontalSpacer
import io.paritytech.polkadotapp.design.components.text.NovaText
import io.paritytech.polkadotapp.design.theme.PolkadotTheme

// The whole row is the touch target; a null onClick shows the checkbox as is but read-only.
@Composable
fun PolkadotCheckboxRow(
    modifier: Modifier = Modifier,
    text: String,
    checked: Boolean,
    enabled: Boolean,
    onClick: (() -> Unit)?,
) {
    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = enabled && onClick != null) { onClick?.invoke() }
                .padding(vertical = PolkadotTheme.spacings.small),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CheckboxWithLabel(text = text, checked = checked, enabled = enabled)
        }
    }
}

@Composable
private fun CheckboxWithLabel(text: String, checked: Boolean, enabled: Boolean) {
    PolkadotCheckBox(checked = checked, onCheckedChange = null, enabled = enabled)

    HorizontalSpacer { extraMedium }

    NovaText(text = text, style = PolkadotTheme.typography.body.large, color = PolkadotTheme.colors.fg.primary)
}

