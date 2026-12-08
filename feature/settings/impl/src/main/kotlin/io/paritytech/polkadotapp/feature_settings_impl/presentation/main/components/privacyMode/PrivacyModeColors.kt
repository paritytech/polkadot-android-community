package io.paritytech.polkadotapp.feature_settings_impl.presentation.main.components.privacyMode

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

@Immutable
internal data class ModeColors(val onDark: Color, val onLight: Color)

// The design's per-mode shades; none of them exists as a palette token.
internal object PrivacyModeColors {
    val Fastest = ModeColors(onDark = Color(0xFFF59E0B), onLight = Color(0xFFCF5408))
    val Balanced = ModeColors(onDark = Color(0xFF7EEC6A), onLight = Color(0xFF10AA49))
    val MostPrivate = ModeColors(onDark = Color(0xFF8640FF), onLight = Color(0xFF461F8A))
}
