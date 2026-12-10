package io.paritytech.polkadotapp.design.components.glass.engine

import android.animation.ValueAnimator
import android.os.Build
import android.os.PowerManager
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.LongState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import io.paritytech.polkadotapp.design.configs.colors.AvatarColorScheme
import io.paritytech.polkadotapp.design.theme.PolkadotTheme
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.first
import kotlin.math.max

private const val NANOS_PER_SECOND = 1e9f
private const val SHORTEST_FRAME_NANOS = 10_000_000L
private const val DARK_BELOW_LUMINANCE = 0.4f
private const val LIT_WHITE = 0.18f
private const val MIN_CHANNEL = 0.001f
private const val FAINTEST_ALPHA = 1f / 255f
private const val FLAT_OUTLINE_ALPHA = 0.4f

private val FlatStroke = 1.5.dp
private val SmallestPicture = 48.dp

// The design system has no yellow of its own, and its amber leans to orange.
private val Yellow = Color(0xFFFFEE33)

@Composable
internal fun rememberGlassStill(): Boolean {
    val context = LocalContext.current

    return remember(context) {
        val isSavingBattery = context.getSystemService(PowerManager::class.java)?.isPowerSaveMode == true

        !ValueAnimator.areAnimatorsEnabled() || isSavingBattery
    }
}

// Shows a scene in glass and keeps it moving: it gives the scene the theme's colors, the time between
// frames, the lean of the phone and, when touchable, the finger.
//
// Android 13 and later bend the picture through the glass in a shader, one nested layer for each of the
// scene's. Earlier releases have no runtime shaders and get the same arrangement drawn flat, as does a phone
// on which the shader does not compile.
//
// Held still, nothing moves on its own and nothing can be pulled, so the stage draws again only when `shown`,
// whatever the scene was last told to show, changes. `onTap` is told where a finger came down and lifted
// again without going anywhere, pulled or not.
@Composable
internal fun GlassStage(
    modifier: Modifier,
    scene: GlassScene,
    isTouchable: Boolean,
    shown: Any? = null,
    onTap: ((Offset) -> Unit)? = null
) {
    Stage(
        modifier = modifier,
        scene = scene,
        isTouchable = isTouchable,
        outset = 0.dp,
        shown = shown,
        isMoving = null,
        onTap = onTap
    )
}

// Shows a scene that is a control rather than a picture, which changes three things. It follows where it
// stands even when pictures are held still, because that is not decoration. It asks for frames only while
// `isMoving` holds, and does not lean with the phone, so a control left alone costs nothing; `isMoving` is
// asked again whenever state it reads changes. And its glass may reach `outset` past its bounds on every
// side, for a lens that is drawn out as it moves. Touch is left to the control. Drawn flat, the scene's paint
// is all there is, so a control's scene has to show where it stands in paint alone.
@Composable
internal fun GlassControl(modifier: Modifier, scene: GlassScene, outset: Dp, shown: Any?, isMoving: () -> Boolean) {
    Stage(
        modifier = modifier,
        scene = scene,
        isTouchable = false,
        outset = outset,
        shown = shown,
        isMoving = isMoving,
        onTap = null
    )
}

@Composable
private fun Stage(
    modifier: Modifier,
    scene: GlassScene,
    isTouchable: Boolean,
    outset: Dp,
    shown: Any?,
    isMoving: (() -> Boolean)?,
    onTap: ((Offset) -> Unit)?
) {
    val currentOnTap by rememberUpdatedState(onTap)
    val palette = rememberGlassPalette()
    val isAdrift = !rememberGlassStill() && isMoving == null
    val tilt = rememberGlassTilt(isEnabled = isAdrift)
    val frame = remember { mutableLongStateOf(0L) }

    LaunchedEffect(scene, palette) {
        scene.paint(palette)
        scene.advance(seconds = 0f, tilt.x, tilt.y)
        frame.longValue++
    }
    if (isAdrift) {
        LaunchedEffect(scene, tilt) {
            var previous = 0L
            while (true) {
                withFrameNanos { now ->
                    // Glass adrift gains nothing from the fastest screens, so on those every other frame is
                    // let go by.
                    if (now - previous >= SHORTEST_FRAME_NANOS) {
                        val seconds = if (previous == 0L) 0f else (now - previous) / NANOS_PER_SECOND

                        previous = now
                        tilt.advance(seconds)
                        scene.advance(seconds, tilt.x, tilt.y)
                        frame.longValue = now
                    }
                }
            }
        }
    } else {
        LaunchedEffect(scene, shown) {
            scene.advance(seconds = 0f, tilt.x, tilt.y)
            frame.longValue++
        }
    }
    if (isMoving != null) {
        LaunchedEffect(scene, isMoving) {
            while (true) {
                snapshotFlow(isMoving).first { it }

                var previous = 0L
                while (isMoving()) {
                    withFrameNanos { now ->
                        val seconds = if (previous == 0L) 0f else (now - previous) / NANOS_PER_SECOND

                        previous = now
                        scene.advance(seconds, tilt.x, tilt.y)
                        frame.longValue = now
                    }
                }
            }
        }
    }

    val passes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        remember(scene) { glassPassesFor(scene.layers) }
    } else {
        null
    }

    Box(modifier = modifier) {
        Box(
            modifier = Modifier
                .outset(outset)
                .fillMaxSize()
                .onSizeChanged { size ->
                    scene.resize(size.width.toFloat(), size.height.toFloat())
                    scene.advance(seconds = 0f, tilt.x, tilt.y)
                    frame.longValue++
                }
                .then(
                    when {
                        isTouchable && isAdrift -> Modifier.pull(scene) { currentOnTap?.invoke(it) }
                        onTap != null -> Modifier.pointerInput(Unit) { detectTapGestures { currentOnTap?.invoke(it) } }
                        else -> Modifier
                    }
                )
                // Squeezed for room, a picture is a smudge before it is nothing, so it is left out sooner.
                .drawWithContent {
                    val smallest = if (isMoving == null) SmallestPicture.toPx() else 1f

                    if (size.minDimension >= smallest) drawContent()
                }
        ) {
            if (passes != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                GlassLayers(scene, passes, depth = passes.lastIndex, frame, palette)
            } else {
                FlatLayers(scene, frame, palette)
            }
        }
    }
}

@Composable
private fun rememberGlassPalette(): GlassPalette {
    val page = PolkadotTheme.colors.bg.surface.main
    val ink = PolkadotTheme.colors.fg.primary
    val mark = PolkadotTheme.colors.fg.secondary
    val isDark = page.luminance() < DARK_BELOW_LUMINANCE
    // What drops come in, six that are easy to tell from one another: hot pink, yellow, turquoise and purple
    // first, for a picture with only a few, then green and orange. Ruby is a dark red until it is lit, so it
    // is lit on every theme.
    val pink = AvatarColorScheme.Ruby.background.lit()
    val others = listOf(
        Yellow,
        AvatarColorScheme.Turquoise.background,
        AvatarColorScheme.Amethyst.background,
        AvatarColorScheme.Emerald.background,
        AvatarColorScheme.Topaz.background
    )
    val tints = (listOf(pink) + others.map { if (isDark) it.lit() else it }).toImmutableList()

    return remember(page, ink, mark, tints) { GlassPalette(isDark, page, ink, mark, tints) }
}

// Null when any layer's shader does not compile, so that a picture is all glass or all flat.
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun glassPassesFor(layers: List<GlassLayer>): ImmutableList<GlassPass>? =
    layers.map { newGlassPass(it.kind, it.capacity) }.takeIf { null !in it }?.filterNotNull()?.toImmutableList()

// Each layer of glass wraps the ones beneath it, so that it bends the picture they have finished.
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun GlassLayers(
    scene: GlassScene,
    passes: ImmutableList<GlassPass>,
    depth: Int,
    frame: LongState,
    palette: GlassPalette
) {
    val glass = Modifier
        .fillMaxSize()
        .glassPass(passes[depth], frame) { scene.layers[depth].bodies }

    if (depth > 0) {
        Box(modifier = glass) {
            GlassLayers(scene, passes, depth - 1, frame, palette)
        }
    } else {
        Canvas(modifier = glass) {
            frame.longValue
            // The platform never shows a layer that draws nothing, so under everything the innermost layer
            // is given the faintest fill there is, in the page's own color so that it cannot show.
            drawRect(palette.page.copy(alpha = FAINTEST_ALPHA))
            scene.drawBeneath(this, palette)
        }
    }
}

@Composable
private fun FlatLayers(scene: GlassScene, frame: LongState, palette: GlassPalette) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        frame.longValue

        val outline = palette.mark.copy(alpha = FLAT_OUTLINE_ALPHA)
        val strokeWidth = FlatStroke.toPx()

        scene.layers.forEach { layer ->
            layer.bodies.forEach { it.drawFlat(this, outline, strokeWidth, layer.isFilled) }
        }
        scene.drawBeneath(this, palette)
    }
}

// Lays the stage out this much larger than its place on every side, without taking any more room.
private fun Modifier.outset(by: Dp): Modifier = layout { measurable, constraints ->
    val extra = by.roundToPx()
    val placeable = measurable.measure(constraints.offset(horizontal = 2 * extra, vertical = 2 * extra))

    layout(placeable.width - 2 * extra, placeable.height - 2 * extra) { placeable.place(-extra, -extra) }
}

private fun Modifier.pull(scene: GlassScene, onTap: (Offset) -> Unit): Modifier = pointerInput(scene) {
    val tracker = VelocityTracker()

    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)

        if (scene.grab(down.position.x, down.position.y)) {
            var farthest = 0f

            tracker.resetTracking()
            tracker.addPosition(down.uptimeMillis, down.position)
            val isLifted = drag(down.id) { change ->
                farthest = max(farthest, (change.position - down.position).getDistance())
                tracker.addPosition(change.uptimeMillis, change.position)
                scene.pull(
                    x = change.position.x - down.position.x,
                    y = change.position.y - down.position.y,
                    density = density
                )
                change.consume()
            }

            val velocity = tracker.calculateVelocity()
            scene.release(velocity.x, velocity.y, density)
            if (isLifted && farthest < viewConfiguration.touchSlop) onTap(down.position)
        }
    }
}

// On dark glass a drop is lit, not inked: as bright as its hue goes, with a little white in it, so that the
// rim has every color to split it into.
private fun Color.lit(): Color {
    val top = max(red, max(green, blue)).coerceAtLeast(MIN_CHANNEL)

    return lerp(Color(red / top, green / top, blue / top), Color.White, LIT_WHITE)
}
