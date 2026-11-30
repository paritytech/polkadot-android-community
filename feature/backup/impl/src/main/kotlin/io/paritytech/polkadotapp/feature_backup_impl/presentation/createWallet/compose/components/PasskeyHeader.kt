package io.paritytech.polkadotapp.feature_backup_impl.presentation.createWallet.compose.components

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.paritytech.polkadotapp.design.components.icon.NovaIcon
import io.paritytech.polkadotapp.design.components.spacer.VerticalSpacer
import io.paritytech.polkadotapp.design.components.text.NovaText
import io.paritytech.polkadotapp.design.theme.PolkadotTheme

private val HEADER_ICON_SIZE = 64.dp

@Composable
fun PasskeyHeader(icon: ImageVector, iconTint: Color, title: String, description: String) {
    VerticalSpacer { extraLarge }

    NovaIcon(modifier = Modifier.size(HEADER_ICON_SIZE), imageVector = icon, tint = iconTint)

    VerticalSpacer { large }

    PasskeyHeaderTexts(title = title, description = description)
}

@Composable
private fun PasskeyHeaderTexts(title: String, description: String) {
    NovaText(
        text = title,
        style = PolkadotTheme.typography.headline.large,
        color = PolkadotTheme.colors.fg.primary,
        textAlign = TextAlign.Center
    )

    VerticalSpacer { extraMedium }

    NovaText(
        text = description,
        style = PolkadotTheme.typography.body.large,
        color = PolkadotTheme.colors.fg.secondary,
        textAlign = TextAlign.Center
    )
}
