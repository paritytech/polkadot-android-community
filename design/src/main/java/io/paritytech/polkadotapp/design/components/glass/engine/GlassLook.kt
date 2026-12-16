package io.paritytech.polkadotapp.design.components.glass.engine

import androidx.compose.ui.graphics.luminance

internal const val GLASS_REFRACTION = 190f
internal const val GLASS_DISPERSION = 4f
internal const val GLASS_DEVICE_HARDNESS = 0.4f
internal const val GLASS_OBJECT_LIGHT_SHADOW = 1.5f

private const val SHELL_REFRACTION = 250f
private const val OBJECT_DISPERSION = 10f
private const val BEAD_DISPERSION = 8f
private const val BEAD_SHADOW = 2f
private const val BEAD_HIGHLIGHTS = 1.8f

private const val MAX_REFRACTION = 350f
private const val MAX_DISPERSION = 12f
private const val MAX_SHADOW = 2f
private const val MAX_HIGHLIGHTS = 3f

private const val SHADOW_DARK = 0.24f
private const val SHADOW_LIGHT = 0.12f
private const val SHINE_DARK = 1f
private const val SHINE_LIGHT = 0.4f
private const val HALO_AMOUNT_DARK = 0f
private const val HALO_AMOUNT_LIGHT = 0.12f
private const val HALO_WIDTH_DARK = 240f
private const val HALO_WIDTH_LIGHT = 180f
private const val HALO_OFFSET_DARK = 60f
private const val HALO_OFFSET_LIGHT = 12.5f
private const val HALO_GRAY_DARK = 1f
private const val HALO_GRAY_LIGHT = 0f
private const val FACE_LIFT_DARK = 0f
private const val FACE_LIFT_SMALL_DARK = 0.03f
private const val FACE_LIFT_LIGHT = 0.05f
private const val FACE_SHADE = 0.08f
private const val RIM_GLOW_DARK = 0.05f
private const val RIM_GLOW_SMALL_DARK = 0.07f
private const val RIM_GLOW_LIGHT = 0.008f
private const val EDGE_LIGHT_DARK = 0.8f
private const val INK_HIGHLIGHTS = 2.2f
private const val INK_RIM_GLOW = 0.018f

private val BLACK = floatArrayOf(0f, 0f, 0f)

// `hardness` narrows the rim: 0 leaves the rolled edge of a bubble, which bends what is under it for 100
// units inward, and toward 1 it thins to a line, for a thing with hard edges. `edgeLight` is how bright a
// line of light runs all the way round the outline.
internal data class GlassLook(
    val bend: Float,
    val fringe: Float,
    val shadow: Float,
    val shine: Float,
    val haloAmount: Float,
    val haloWidth: Float,
    val haloOffset: Float,
    val haloGray: Float,
    val faceLift: Float,
    val faceShade: Float,
    val rimGlow: Float,
    val hardness: Float,
    val edgeLight: Float
)

// The two looks are ported from Glassen's `orb::appearance`. `shadow` and `highlights` multiply the look's
// own values; `refraction` and `dispersion` are in the lens's units. Both have a bubble's edge.
//
// The line of light round the dark look is ours, as is a glow inside its rim nearly three times as wide as
// Glassen's: its dark glass is made to sit over bright things and has little to show for itself on a dark
// page.
//
// Glassen sizes its highlights by the lens, so on a lens a few dozen pixels across they are thinner than a
// pixel and clear glass all but vanishes on a dark page. `isSmall` widens the glow along the rim and lifts
// the face a little to make up for it.
internal fun glassLook(
    isDark: Boolean,
    isSmall: Boolean,
    refraction: Float,
    dispersion: Float,
    shadow: Float,
    highlights: Float
): GlassLook {
    val shade = shadow.coerceIn(0f, MAX_SHADOW)
    val gloss = highlights.coerceIn(0f, MAX_HIGHLIGHTS)

    return GlassLook(
        bend = refraction.coerceIn(0f, MAX_REFRACTION),
        fringe = dispersion.coerceIn(0f, MAX_DISPERSION),
        shadow = shade * if (isDark) SHADOW_DARK else SHADOW_LIGHT,
        shine = gloss * if (isDark) SHINE_DARK else SHINE_LIGHT,
        haloAmount = shade * if (isDark) HALO_AMOUNT_DARK else HALO_AMOUNT_LIGHT,
        haloWidth = if (isDark) HALO_WIDTH_DARK else HALO_WIDTH_LIGHT,
        haloOffset = if (isDark) HALO_OFFSET_DARK else HALO_OFFSET_LIGHT,
        haloGray = if (isDark) HALO_GRAY_DARK else HALO_GRAY_LIGHT,
        faceLift = when {
            !isDark -> FACE_LIFT_LIGHT
            isSmall -> FACE_LIFT_SMALL_DARK
            else -> FACE_LIFT_DARK
        },
        faceShade = FACE_SHADE,
        rimGlow = when {
            !isDark -> RIM_GLOW_LIGHT
            isSmall -> RIM_GLOW_SMALL_DARK
            else -> RIM_GLOW_DARK
        },
        hardness = 0f,
        edgeLight = if (isDark) EDGE_LIGHT_DARK else 0f
    )
}

// The big bubble that is you with everyone inside it.
internal fun glassShellLook(isDark: Boolean): GlassLook = glassLook(
    isDark,
    isSmall = false,
    SHELL_REFRACTION,
    OBJECT_DISPERSION,
    shadow = 1f,
    highlights = 1f
)

// A bubble small enough to need more of everything to be seen.
internal fun glassBeadLook(isDark: Boolean): GlassLook = glassLook(
    isDark,
    isSmall = true,
    GLASS_REFRACTION,
    BEAD_DISPERSION,
    BEAD_SHADOW,
    BEAD_HIGHLIGHTS
)

// A clear thing standing by itself: a key, an hourglass, a mark. On a light page it is shown by its shadow,
// which is laid on heavier there.
internal fun glassObjectLook(isDark: Boolean): GlassLook =
    glassObjectLook(isDark, SHELL_REFRACTION, OBJECT_DISPERSION, GLASS_OBJECT_LIGHT_SHADOW)

internal fun glassObjectLook(isDark: Boolean, refraction: Float, dispersion: Float, lightShadow: Float): GlassLook = glassLook(
    isDark,
    isSmall = true,
    refraction,
    dispersion,
    shadow = if (isDark) 1f else lightShadow,
    highlights = 1f
)

// A phone or a computer is a solid thing: a narrower rim than a bubble's, and it bends less.
internal fun glassDeviceLook(isDark: Boolean, lightShadow: Float): GlassLook =
    glassObjectLook(isDark, GLASS_REFRACTION, OBJECT_DISPERSION, lightShadow).copy(hardness = GLASS_DEVICE_HARDNESS)

// A drop of color under the glass. It is lit as Glassen lights dark glass on every theme, only brighter, with
// neither the line of light round it nor the wider glow inside its rim: those are for glass with nothing in
// it.
internal fun glassInkLook(): GlassLook = glassLook(
    isDark = true,
    isSmall = false,
    GLASS_REFRACTION,
    GLASS_DISPERSION,
    shadow = 1f,
    highlights = INK_HIGHLIGHTS
).copy(edgeLight = 0f, rimGlow = INK_RIM_GLOW)

// What stands in for the empty pixels under clear glass. On a dark page that is black, as Glassen has it. On
// a light one it is the page's own color, let out by as much as the light look's lift and shade take back,
// so that glass with nothing in it is as clear on a tinted page as on a white one.
internal fun glassBackdrop(palette: GlassPalette): FloatArray = if (palette.isDark) {
    BLACK
} else {
    val back = FACE_SHADE * palette.page.luminance() - FACE_LIFT_LIGHT

    floatArrayOf(
        (palette.page.red + back).coerceAtMost(1f),
        (palette.page.green + back).coerceAtMost(1f),
        (palette.page.blue + back).coerceAtMost(1f)
    )
}
