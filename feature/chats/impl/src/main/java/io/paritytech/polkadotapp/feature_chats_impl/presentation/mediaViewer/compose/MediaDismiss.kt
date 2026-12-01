package io.paritytech.polkadotapp.feature_chats_impl.presentation.mediaViewer.compose

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.draggable2D
import androidx.compose.foundation.gestures.rememberDraggable2DState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.hypot
import kotlin.math.roundToInt

private val DismissFadeDistance = 200.dp
private const val DISMISS_PROGRESS_THRESHOLD = 0.5f
private const val MAX_DRAG_SHRINK = 0.3f
private val MinFlingVelocity = 125.dp // per second

// How far a release keeps travelling, using the exponential deceleration iOS applies to scrolling and flicks.
// 0.998 is the scroll-view rate; this sits a bit snappier so a slow release does not dismiss by accident.
private const val DECELERATION_RATE = 0.995f
private const val MILLIS_PER_SECOND = 1000f

// A little bounce is earned here: the snap back always follows a gesture that carried momentum.
private val SnapBackSpring = spring(
    dampingRatio = 0.8f,
    stiffness = Spring.StiffnessMediumLow,
    visibilityThreshold = Offset.VisibilityThreshold
)

private fun projectMomentum(velocityPxPerSecond: Float): Float {
    return velocityPxPerSecond / MILLIS_PER_SECOND * DECELERATION_RATE / (1f - DECELERATION_RATE)
}

// Moves and resizes the media's own layout bounds (not just its pixels), so a shared-element morph
// started mid-gesture begins exactly where the media is drawn.
@Stable
class MediaDismissState(
    private val fadeDistancePx: Float,
    aspectRatio: Float?,
    // Lays the media out at its fitted rect even at rest (videos), instead of filling the viewport (zoomable images).
    private val fitToMedia: Boolean
) {
    var aspectRatio by mutableStateOf(aspectRatio)
    var closingBounds by mutableStateOf<Rect?>(null)
    var isDragging by mutableStateOf(false)
        private set

    internal val drag = Animatable(Offset.Zero, Offset.VectorConverter)

    val progress: Float
        get() = (drag.value.getDistance() / fadeDistancePx).coerceIn(0f, 1f)

    internal fun onDragStart() {
        isDragging = true
    }

    internal fun onDragStop() {
        isDragging = false
    }

    // Dismisses when the flick would carry the media past the threshold, unless it is being thrown back towards the centre.
    internal fun shouldDismiss(velocity: Velocity, minFlingVelocityPx: Float): Boolean {
        val offset = drag.value
        val isThrownBack = offset.x * velocity.x + offset.y * velocity.y < 0f &&
            hypot(velocity.x, velocity.y) > minFlingVelocityPx
        val projected = offset + Offset(projectMomentum(velocity.x), projectMomentum(velocity.y))

        return !isThrownBack && projected.getDistance() / fadeDistancePx >= DISMISS_PROGRESS_THRESHOLD
    }

    internal fun boundsIn(viewport: Size): Rect? {
        val closing = closingBounds
        return when {
            closing != null -> closing
            !isDragging && drag.value == Offset.Zero -> if (fitToMedia && aspectRatio != null) {
                fitAspectRatio(aspectRatio, viewport)
            } else {
                null
            }
            else -> {
                val fitted = fitAspectRatio(aspectRatio, viewport)
                val scale = 1f - progress * MAX_DRAG_SHRINK
                val size = Size(fitted.width * scale, fitted.height * scale)
                val center = fitted.center + drag.value
                Rect(offset = Offset(center.x - size.width / 2f, center.y - size.height / 2f), size = size)
            }
        }
    }
}

// The rect a ContentScale.Fit media of the given aspect ratio occupies inside [viewport]; the whole viewport if unknown.
internal fun fitAspectRatio(aspectRatio: Float?, viewport: Size): Rect {
    if (aspectRatio == null || aspectRatio <= 0f) return Rect(Offset.Zero, viewport)

    val viewportRatio = viewport.width / viewport.height
    val size = if (aspectRatio > viewportRatio) {
        Size(viewport.width, viewport.width / aspectRatio)
    } else {
        Size(viewport.height * aspectRatio, viewport.height)
    }
    return Rect(offset = Offset((viewport.width - size.width) / 2f, (viewport.height - size.height) / 2f), size = size)
}

@Composable
fun rememberMediaDismissState(key: Any, aspectRatio: Float?, fitToMedia: Boolean): MediaDismissState {
    val fadeDistancePx = with(LocalDensity.current) { DismissFadeDistance.toPx() }
    return remember(key, fadeDistancePx) { MediaDismissState(fadeDistancePx, aspectRatio, fitToMedia) }
}

// Release handling follows the physical-momentum model: the gesture's velocity decides the outcome (projected
// landing point, direction) and is handed to whatever animates next, so there is no seam between finger and motion.
//
// While the media is still morphing (e.g. the open animation is settling), the shared element dictates its bounds and
// would ignore the drag layout. Movement is not applied until it lands, so the drag picks the media up from where it
// is; a release still counts, and closing then redirects the running morph.
@Composable
fun Modifier.mediaDismissDrag(
    state: MediaDismissState,
    isMorphing: () -> Boolean,
    onDismiss: (Velocity) -> Unit
): Modifier {
    val scope = rememberCoroutineScope()
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    val currentIsMorphing by rememberUpdatedState(isMorphing)
    val minFlingVelocityPx = with(LocalDensity.current) { MinFlingVelocity.toPx() }
    val draggableState = rememberDraggable2DState { delta ->
        if (!currentIsMorphing()) {
            scope.launch { state.drag.snapTo(state.drag.value + delta) }
        }
    }

    return draggable2D(
        state = draggableState,
        onDragStarted = { state.onDragStart() },
        onDragStopped = { velocity ->
            scope.launch {
                state.onDragStop()
                if (state.shouldDismiss(velocity, minFlingVelocityPx)) {
                    currentOnDismiss(velocity)
                } else {
                    state.drag.animateTo(Offset.Zero, SnapBackSpring, initialVelocity = Offset(velocity.x, velocity.y))
                }
            }
        }
    )
}

fun Modifier.mediaDismissLayout(state: MediaDismissState): Modifier = layout { measurable, constraints ->
    val viewport = Size(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())
    val bounds = state.boundsIn(viewport)

    if (bounds == null) {
        val placeable = measurable.measure(constraints)
        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    } else {
        val placeable = measurable.measure(
            Constraints.fixed(bounds.width.roundToInt().coerceAtLeast(1), bounds.height.roundToInt().coerceAtLeast(1))
        )
        layout(constraints.maxWidth, constraints.maxHeight) {
            placeable.place(bounds.left.roundToInt(), bounds.top.roundToInt())
        }
    }
}
