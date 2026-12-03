package io.paritytech.polkadotapp.feature_chats_impl.presentation.util

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import io.paritytech.polkadotapp.design.components.icon.NovaIcon
import io.paritytech.polkadotapp.design.theme.PolkadotTheme

private val IconSize = 24.dp
private val MaxBlurRadius = 6.dp

// The icons overlap in the middle of the morph, so it never shows an empty slot.
private const val FromFadeOutEnd = 0.6f
private const val ToFadeInStart = 0.4f

/** Blurs [from] away while [to] comes into focus in its place, as [progress] runs from 0 to 1. */
@Composable
internal fun BlurMorphIcon(
    from: ImageVector,
    to: ImageVector,
    progress: () -> Float,
) {
    Box(contentAlignment = Alignment.Center) {
        BlurringIcon(icon = from, visibility = { 1f - (progress() / FromFadeOutEnd).coerceIn(0f, 1f) })
        BlurringIcon(icon = to, visibility = { ((progress() - ToFadeInStart) / (1f - ToFadeInStart)).coerceIn(0f, 1f) })
    }
}

@Composable
private fun BlurringIcon(icon: ImageVector, visibility: () -> Float) {
    Box(
        modifier = Modifier
            // Room around the icon for the blur to spread into, which the layer would otherwise cut off.
            .requiredSize(IconSize + MaxBlurRadius * 2)
            .graphicsLayer {
                val shown = visibility()
                val radius = MaxBlurRadius.toPx() * (1f - shown)

                alpha = shown
                // Blur only applies from Android 12; older devices just fade.
                renderEffect = if (radius > 0f && shown > 0f) BlurEffect(radius, radius, TileMode.Decal) else null
            },
        contentAlignment = Alignment.Center,
    ) {
        NovaIcon(imageVector = icon, tint = PolkadotTheme.colors.fg.primary)
    }
}
