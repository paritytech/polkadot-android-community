package io.paritytech.polkadotapp.design.components.glass

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.paritytech.polkadotapp.design.components.glass.engine.GlassControl
import io.paritytech.polkadotapp.design.components.glass.engine.rememberGlassStill
import io.paritytech.polkadotapp.design.components.glass.scene.GlassSwitchScene
import io.paritytech.polkadotapp.design.components.glass.scene.glassSwitchHeight
import io.paritytech.polkadotapp.design.components.icon.NovaIcons
import io.paritytech.polkadotapp.design.components.icon.vectors.BoltCircleFilled
import io.paritytech.polkadotapp.design.components.icon.vectors.ShieldHalf
import io.paritytech.polkadotapp.design.components.icon.vectors.VisibilityOffOutlined
import io.paritytech.polkadotapp.design.configs.colors.AvatarColorScheme
import io.paritytech.polkadotapp.design.theme.PolkadotTheme
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

private val Outset = 8.dp

// Everything a switch shows besides where its lens is, so that it is drawn again when any of it changes.
private data class GlassSwitchShown(
    val options: ImmutableList<GlassSwitchOption>,
    val names: List<TextLayoutResult>,
    val surface: Color
)

/**
 * One of the choices of a [GlassSwitchPicture]: its [icon], its [label], and the color its place takes when
 * it is the one chosen, [color] on a dark theme and [colorOnLight] on a light one.
 */
@Immutable
data class GlassSwitchOption(val icon: ImageVector, val label: String, val color: Color, val colorOnLight: Color)

/**
 * A switch between a few named [options], in glass: one recessed bar with a place for each, showing its
 * icon and its label, and a lens resting on the chosen one. Only that place has a color. It only draws.
 * [position] is where the lens is, from 0 on the first option to the last one's index, and may be read
 * every frame; touch, sound and what a screen reader hears belong to the control this is put in.
 *
 * It is as wide as [modifier] makes it and as tall as an icon above a line of [labelStyle], whose own color
 * is not used. [surface] is the color behind the bar.
 */
@Composable
fun GlassSwitchPicture(
    modifier: Modifier,
    position: () -> Float,
    options: ImmutableList<GlassSwitchOption>,
    labelStyle: TextStyle,
    surface: Color
) {
    val isStill = rememberGlassStill()
    val isMirrored = LocalLayoutDirection.current == LayoutDirection.Rtl
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val icons = options.map { rememberVectorPainter(it.icon) }
    val names = remember(measurer, options, labelStyle) {
        options.map { measurer.measure(it.label, labelStyle, softWrap = false, maxLines = 1) }
    }
    val currentPosition by rememberUpdatedState(position)
    val scene = remember(density, options.size, isMirrored) {
        GlassSwitchScene(
            isStill = isStill,
            isMirrored = isMirrored,
            optionCount = options.size,
            dp = density.density,
            outset = with(density) { Outset.toPx() },
            position = { currentPosition() }
        )
    }
    val isMoving = remember(scene) { { scene.isMoving } }
    val tallestName = names.maxOf { it.size.height }.toFloat()
    val height = with(density) { glassSwitchHeight(tallestName, dp = density.density).toDp() }

    SideEffect { scene.show(options, icons, names, surface) }
    Box(modifier = modifier) {
        GlassControl(
            modifier = Modifier
                .fillMaxWidth()
                .height(height),
            scene = scene,
            outset = Outset,
            shown = GlassSwitchShown(options, names, surface),
            isMoving = isMoving
        )
    }
}

@Preview
@Composable
private fun GlassSwitchPicturePreview() {
    PolkadotTheme {
        GlassSwitchPicture(
            modifier = Modifier.fillMaxWidth(),
            position = { 1f },
            options = persistentListOf(
                GlassSwitchOption(
                    icon = NovaIcons.BoltCircleFilled,
                    label = "Fastest",
                    color = AvatarColorScheme.Topaz.background,
                    colorOnLight = AvatarColorScheme.Topaz.background
                ),
                GlassSwitchOption(
                    icon = NovaIcons.ShieldHalf,
                    label = "Balanced",
                    color = AvatarColorScheme.Emerald.background,
                    colorOnLight = AvatarColorScheme.Emerald.background
                ),
                GlassSwitchOption(
                    icon = NovaIcons.VisibilityOffOutlined,
                    label = "Most private",
                    color = AvatarColorScheme.Amethyst.background,
                    colorOnLight = AvatarColorScheme.Amethyst.background
                )
            ),
            labelStyle = PolkadotTheme.typography.label.smallEmphasized,
            surface = PolkadotTheme.colors.bg.surface.container
        )
    }
}
