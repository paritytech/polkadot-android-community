package io.paritytech.polkadotapp.design.components.glass.scene

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import io.paritytech.polkadotapp.design.components.glass.GlassSwitchOption
import io.paritytech.polkadotapp.design.components.glass.engine.GLASS_LENS_UNITS
import io.paritytech.polkadotapp.design.components.glass.engine.GLASS_MAX_STEP_SECONDS
import io.paritytech.polkadotapp.design.components.glass.engine.GlassEased
import io.paritytech.polkadotapp.design.components.glass.engine.GlassFigure
import io.paritytech.polkadotapp.design.components.glass.engine.GlassKind
import io.paritytech.polkadotapp.design.components.glass.engine.GlassLayer
import io.paritytech.polkadotapp.design.components.glass.engine.GlassLook
import io.paritytech.polkadotapp.design.components.glass.engine.GlassPalette
import io.paritytech.polkadotapp.design.components.glass.engine.GlassScene
import io.paritytech.polkadotapp.design.components.glass.engine.glassBox
import io.paritytech.polkadotapp.design.components.glass.engine.glassLight
import io.paritytech.polkadotapp.design.components.glass.engine.glassLook
import io.paritytech.polkadotapp.design.components.glass.engine.smooth
import io.paritytech.polkadotapp.design.components.glass.engine.toFloats
import kotlin.math.abs
import kotlin.math.pow

// Sizes are in dp. The lens lies LENS_INSET inside the bar all round, its corners concentric with the bar's.
private const val BAR_CORNER = 20f
private const val LENS_INSET = 4f
private const val LENS_PADDING = 8f
private const val ICON_SIZE = 22f
private const val ICON_GAP = 2f
private const val NAME_MARGIN = 6f
private const val SMALLEST_NAME = 0.7f

// In places: a place has all of its color while the lens is within CHOSEN_WITHIN of it and none of it
// CHOSEN_OVER further on, which is by the time the lens is half way to the next place.
private const val CHOSEN_WITHIN = 0.15f
private const val CHOSEN_OVER = 0.35f

// The lens draws out along the bar by up to MAX_STRETCH of its size, at FULL_STRETCH_SPEED dp a second.
private const val MAX_STRETCH = 0.1
private const val FULL_STRETCH_SPEED = 900f
private const val NARROWING = 0.45f
private const val STRETCH_STIFFNESS = 260.0
private const val STRETCH_DAMPING = 0.9
private const val STRETCH_AT_REST = 0.0005

private const val PLATE_LIFT_DARK = 0.07f
private const val TINT_DARK = 0.3f
private const val TINT_LIGHT = 0.16f
private const val ACCENT_LIFT_DARK = 0.15f
private const val SHADOW_SPREAD = 4f
private const val SHADOW_DROP = 2f
private const val SHADOW_RINGS = 6
private const val SHADOW_DARK = 0.45f
private const val SHADOW_LIGHT = 0.1f

private const val MIDDLE = 0.5f

// How tall a switch is, in pixels, when the tallest of its names is `nameHeight` pixels.
internal fun glassSwitchHeight(nameHeight: Float, dp: Float): Float =
    (2f * (LENS_INSET + LENS_PADDING) + ICON_SIZE + ICON_GAP) * dp + nameHeight

// `position` runs from 0 at the first place to `optionCount - 1` at the last. A still switch follows it all
// the same: only the drift of the light and the lens's stretch are gone. `dp` is how many pixels there are
// to one, and `outset` how far past the bar the stage reaches on every side, in pixels.
//
// One layer, the lens. Everything else is paint beneath it, which is also the whole of the switch where
// glass cannot be drawn.
internal class GlassSwitchScene(
    private val isStill: Boolean,
    private val isMirrored: Boolean,
    private val optionCount: Int,
    private val dp: Float,
    private val outset: Float,
    private val position: () -> Float
) : GlassScene {
    // Nothing pulls the lens about but the control, so it has no stretch of its own.
    private val lens = GlassFigure(partCount = 1, stretchPerUnit = 0.0)
    private val drawn = GlassEased(STRETCH_STIFFNESS, STRETCH_DAMPING)

    override val layers = listOf(
        GlassLayer(GlassKind.Figure, capacity = 1, isFilled = false, bodies = listOf(lens))
    )

    // How much of its color each place has, from 0 to 1.
    val chosen = FloatArray(optionCount)

    var lensHalfWidth = 0f
        private set
    var lensHalfHeight = 0f
        private set

    // Whether another frame would show anything new.
    val isMoving: Boolean
        get() {
            val isElsewhere = place() != at

            return isDrawable && (isElsewhere || abs(drawn.value) > STRETCH_AT_REST || drawn.target != 0.0)
        }

    private val barOutline by lazy(LazyThreadSafetyMode.NONE) { Path() }
    private val lensOutline by lazy(LazyThreadSafetyMode.NONE) { Path() }
    private val iconColors = Array(optionCount) { Color.Unspecified }
    private val iconFilters = arrayOfNulls<ColorFilter>(optionCount)

    private var options: List<GlassSwitchOption> = emptyList()
    private var icons: List<Painter> = emptyList()
    private var names: List<TextLayoutResult> = emptyList()
    private var card = Color.Transparent
    private var cardFloats = floatArrayOf(0f, 0f, 0f)
    private var plate = Color.Transparent
    private var tints: List<Color> = emptyList()
    private var accents: List<Color> = emptyList()
    private var shadow = Color.Transparent

    private var palette: GlassPalette? = null
    private var look: GlassLook? = null
    private var width = 0f
    private var height = 0f
    private var clock = 0.0
    private var at = 0f
    private var lastAt = Float.NaN
    private var isDrawable = false

    init {
        require(optionCount >= 2) { "A switch has at least 2 options" }
    }

    // `card` is the color of the surface behind the bar.
    fun show(options: List<GlassSwitchOption>, icons: List<Painter>, names: List<TextLayoutResult>, card: Color) {
        if (options != this.options || card != this.card) {
            this.options = options
            this.card = card
            cardFloats = card.toFloats()
            repaint()
        }
        this.icons = icons
        this.names = names
    }

    override fun resize(width: Float, height: Float) {
        this.width = width
        this.height = height
    }

    override fun paint(palette: GlassPalette) {
        this.palette = palette
        // The lens casts nothing of its own: at its size the shader's shadow would fall outside the control.
        look = glassLook(
            palette.isDark,
            isSmall = true,
            refraction = 70f,
            dispersion = 4f,
            shadow = 0f,
            highlights = 1.2f
        )
        repaint()
    }

    override fun advance(seconds: Float, tiltX: Float, tiltY: Float) {
        val glass = look
        val restHalfWidth = placeWidth() / 2f - LENS_INSET * dp
        val restHalfHeight = (height - 2f * outset) / 2f - LENS_INSET * dp

        isDrawable = glass != null && options.size == optionCount && restHalfWidth > 0f && restHalfHeight > 0f
        if (glass != null && isDrawable) {
            val step = seconds.coerceIn(0f, GLASS_MAX_STEP_SECONDS).toDouble()

            if (!isStill) clock += step
            at = place()

            val speed = if (step > 0.0 && !lastAt.isNaN()) (at - lastAt) / step.toFloat() * placeWidth() / dp else 0f
            val light = glassLight(clock, tiltX)

            lastAt = at
            if (!isStill) drawn.target = (speed / FULL_STRETCH_SPEED).coerceIn(-1f, 1f) * MAX_STRETCH
            drawn.advance(step)
            for (place in 0 until optionCount) {
                chosen[place] = smooth((CHOSEN_WITHIN + CHOSEN_OVER - abs(at - place)) / CHOSEN_OVER)
            }

            val stretch = abs(drawn.value).toFloat()
            // The optics were drawn for glass that many units from its middle to its edge, which here is
            // half the lens's height: the bend at the rim then stays clear of the icon and the name.
            val unit = restHalfHeight / GLASS_LENS_UNITS

            lens.put(
                0,
                glassBox(
                    x = 0f,
                    y = 0f,
                    halfWidth = restHalfWidth / unit,
                    halfHeight = GLASS_LENS_UNITS,
                    corner = lensCorner() / unit,
                    turn = 0f,
                    reach = 0f
                )
            )
            lens.pose.centerX = lensX()
            lens.pose.centerY = height / 2f
            lens.pose.unit = unit
            lens.pose.squash(alongX = 1f, alongY = 0f, along = 1f + stretch, across = 1f - stretch * NARROWING)
            lensHalfWidth = restHalfWidth * (1f + stretch)
            lensHalfHeight = restHalfHeight * (1f - stretch * NARROWING)
            lens.settle(clock, isStill, light, glass, cardFloats)
        }
    }

    override fun grab(x: Float, y: Float): Boolean = false

    override fun pull(x: Float, y: Float, density: Float) = Unit

    override fun release(velocityX: Float, velocityY: Float, density: Float) = Unit

    override fun drawBeneath(scope: DrawScope, palette: GlassPalette) {
        if (options.size == optionCount && lensHalfWidth > 0f && tints.size == optionCount) {
            barOutline.rewind()
            barOutline.addRoundRect(
                RoundRect(
                    left = outset,
                    top = outset,
                    right = width - outset,
                    bottom = height - outset,
                    cornerRadius = CornerRadius(BAR_CORNER * dp)
                )
            )
            scope.drawPath(barOutline, palette.page)
            drawShadowAndPlate(scope)
            for (place in 0 until optionCount) drawIconAndName(scope, palette, place)
        }
    }

    // The shadow is kept to the bar and cut away under the lens, where it would be seen through the glass.
    private fun drawShadowAndPlate(scope: DrawScope) {
        val x = lensX()
        val middle = height / 2f
        val nearest = nearest()
        val cornerX = lensCorner() * lensHalfWidth / (placeWidth() / 2f - LENS_INSET * dp)
        val cornerY = lensCorner() * lensHalfHeight / ((height - 2f * outset) / 2f - LENS_INSET * dp)

        lensOutline.rewind()
        lensOutline.addRoundRect(
            RoundRect(
                left = x - lensHalfWidth,
                top = middle - lensHalfHeight,
                right = x + lensHalfWidth,
                bottom = middle + lensHalfHeight,
                cornerRadius = CornerRadius(cornerX, cornerY)
            )
        )
        scope.clipPath(barOutline) {
            clipPath(lensOutline, ClipOp.Difference) {
                for (ring in 1..SHADOW_RINGS) {
                    val out = SHADOW_SPREAD * dp * ring / SHADOW_RINGS

                    drawRoundRect(
                        color = shadow,
                        topLeft = Offset(x - lensHalfWidth - out, middle - lensHalfHeight - out + SHADOW_DROP * dp),
                        size = Size(2f * (lensHalfWidth + out), 2f * (lensHalfHeight + out)),
                        cornerRadius = CornerRadius(cornerX + out, cornerY + out)
                    )
                }
            }
        }
        scope.drawPath(lensOutline, lerp(plate, tints[nearest], chosen[nearest]))
    }

    private fun drawIconAndName(scope: DrawScope, palette: GlassPalette, place: Int) {
        val middle = middleOf(place.toFloat())
        val name = names.getOrNull(place)
        val nameHeight = names.maxOfOrNull { it.size.height } ?: 0
        val top = (height - ICON_SIZE * dp - ICON_GAP * dp - nameHeight) / 2f
        val side = ICON_SIZE * dp
        val icon = icons.getOrNull(place)

        if (icon != null) {
            val color = lerp(palette.mark, accents[place], chosen[place])

            if (color != iconColors[place]) {
                iconColors[place] = color
                iconFilters[place] = ColorFilter.tint(color)
            }
            scope.translate(middle - side / 2f, top) {
                with(icon) { draw(Size(side, side), colorFilter = iconFilters[place]) }
            }
        }
        if (name != null && name.size.width > 0) {
            val room = placeWidth() - 2f * NAME_MARGIN * dp
            val fit = (room / name.size.width).coerceIn(SMALLEST_NAME, 1f)
            val nameTop = top + side + ICON_GAP * dp + (nameHeight - name.size.height) / 2f

            scope.scale(fit, fit, pivot = Offset(middle, nameTop + name.size.height / 2f)) {
                drawText(
                    textLayoutResult = name,
                    color = lerp(palette.mark, palette.ink, chosen[place]),
                    topLeft = Offset(middle - name.size.width / 2f, nameTop)
                )
            }
        }
    }

    private fun repaint() {
        val colors = palette

        if (colors != null) {
            val dark = if (colors.isDark) SHADOW_DARK else SHADOW_LIGHT
            val tint = if (colors.isDark) TINT_DARK else TINT_LIGHT

            plate = if (colors.isDark) lerp(card, colors.ink, PLATE_LIFT_DARK) else card
            accents = options.map {
                if (colors.isDark) lerp(it.color, Color.White, ACCENT_LIFT_DARK) else it.colorOnLight
            }
            tints = options.map { lerp(plate, if (colors.isDark) it.color else it.colorOnLight, tint) }
            // The alpha of one ring, such that all of them stacked are as dark as `dark`.
            shadow = Color.Black.copy(alpha = 1f - (1f - dark).pow(1f / SHADOW_RINGS))
            iconColors.fill(Color.Unspecified)
        }
    }

    private fun nearest(): Int = (at + MIDDLE).toInt().coerceIn(0, optionCount - 1)

    private fun placeWidth(): Float = (width - 2f * outset) / optionCount

    private fun place(): Float = position().coerceIn(0f, (optionCount - 1).toFloat())

    private fun lensX(): Float = middleOf(at)

    private fun middleOf(place: Float): Float =
        outset + ((if (isMirrored) optionCount - 1 - place else place) + MIDDLE) * placeWidth()

    private fun lensCorner(): Float = (BAR_CORNER - LENS_INSET) * dp
}
