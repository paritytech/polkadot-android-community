package io.paritytech.polkadotapp.feature_chats_impl.presentation.list.compose.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import io.paritytech.polkadotapp.feature_chats_impl.presentation.util.SearchPullGestures
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

// Past fully revealed, so a casual pull at the top of the list doesn't open search.
private val OpenThresholdPastFull = 24.dp

/**
 * Tracks how much of the reveal-on-pull-down header is currently showing.
 *
 * [offsetPx] runs from 0 (fully hidden above the viewport) to [maxOffsetPx] (fully revealed), stretching past it
 * while pulled further.
 */
@Stable
internal class SearchRevealState(private val openThresholdPastFullPx: Float) {
    var offsetPx by mutableFloatStateOf(0f)
        private set

    var maxOffsetPx by mutableFloatStateOf(0f)

    var openProgress by mutableFloatStateOf(0f)
        private set

    var isOpen by mutableStateOf(false)
        private set

    val isPastOpenThreshold: Boolean
        get() = offsetPx >= maxOffsetPx + openThresholdPastFullPx

    private var hideJob: Job? = null

    /** Applies a finger [delta] and returns the portion actually used. */
    fun drag(delta: Float): Float {
        hideJob?.cancel()

        val pull = SearchPullGestures.pull(offsetPx, maxOffsetPx)
        val target = (pull + delta).coerceAtLeast(0f)
        offsetPx = SearchPullGestures.offset(target, maxOffsetPx)

        return target - pull
    }

    /** Slides the header back out of view unless a new drag catches it. */
    suspend fun hide() {
        if (offsetPx == 0f) return

        // A drag cancels only this child job, so a caught header returns here normally.
        coroutineScope {
            hideJob = launch {
                animate(initialValue = offsetPx, targetValue = 0f) { value, _ -> offsetPx = value }
            }
        }
    }

    /** Springs the header into place, carrying on with the finger's [releaseVelocity]. */
    suspend fun open(releaseVelocity: Float) {
        isOpen = true
        val velocity = SearchPullGestures.barVelocity(releaseVelocity, offsetPx, maxOffsetPx)

        coroutineScope {
            launch {
                animate(
                    initialValue = offsetPx,
                    targetValue = maxOffsetPx,
                    initialVelocity = velocity,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioLowBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                        visibilityThreshold = 0.5f,
                    ),
                ) { value, _ -> offsetPx = value }
            }

            animate(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
            ) { progress, _ -> openProgress = progress }
        }
    }
}

// Not saveable: a screen that comes back starts with the header hidden.
@Composable
internal fun rememberSearchRevealState(): SearchRevealState {
    val openThresholdPastFullPx = with(LocalDensity.current) { OpenThresholdPastFull.toPx() }

    return remember(openThresholdPastFullPx) { SearchRevealState(openThresholdPastFullPx) }
}

/**
 * Hosts a [header] that stays hidden above [content] until the user drags downwards.
 *
 * The reveal is driven by nested scroll rather than by making the header the first list item:
 * a list shorter than the viewport has no scroll range of its own, but still forwards the whole
 * drag to [NestedScrollConnection.onPostScroll], so the gesture works with a short or empty list too.
 */
@Composable
internal fun SearchRevealContainer(
    state: SearchRevealState,
    onPulledOpen: () -> Unit,
    header: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    val connection = rememberSearchRevealConnection(state, onPulledOpen)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clipToBounds()
            .nestedScroll(connection)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .layout { measurable, constraints ->
                    val placeable = measurable.measure(constraints)
                    // Placement uses the measured height directly so the header never flashes
                    // at the top before its size is known.
                    state.maxOffsetPx = placeable.height.toFloat()

                    layout(placeable.width, placeable.height) {
                        placeable.place(0, (state.offsetPx - placeable.height).roundToInt())
                    }
                }
        ) {
            header()
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationY = state.offsetPx
                    alpha = 1f - state.openProgress
                }
        ) {
            content()
        }
    }
}

@Composable
private fun rememberSearchRevealConnection(
    state: SearchRevealState,
    onPulledOpen: () -> Unit,
): NestedScrollConnection {
    val currentOnPulledOpen by rememberUpdatedState(onPulledOpen)
    val haptics = LocalHapticFeedback.current

    return remember(state, haptics) {
        object : NestedScrollConnection {
            // Only a drag that never scrolled the list opens search; one that scrolled first can run on into the header.
            private var isPulling = false
            private var hasScrolledList = false
            private var isPulledOpen = false
            private var releaseVelocity = 0f
            private var hasClicked = false

            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                // On its way to search, nothing on the screen moves any more.
                if (state.isOpen) return available

                // Dragging up: collapse the header before the list itself starts scrolling.
                if (available.y >= 0f) return Offset.Zero

                val consumed = state.drag(available.y)
                if (source == NestedScrollSource.UserInput) clickOnReachingThreshold()

                return Offset(0f, consumed)
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                // A fling that reaches the top ends in the list's overscroll instead of revealing the header.
                if (source != NestedScrollSource.UserInput) return Offset.Zero

                if (consumed.y != 0f) hasScrolledList = true

                // Only the downward drag the list could not use reaches here — either it sits at the
                // top or it cannot scroll at all, which is exactly when the header should appear.
                if (available.y <= 0f) return Offset.Zero

                isPulling = true
                val consumed = state.drag(available.y)
                clickOnReachingThreshold()

                return Offset(0f, consumed)
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (state.isOpen) return available

                isPulledOpen = canOpen()
                isPulling = false
                hasScrolledList = false
                hasClicked = false

                // A downward fling goes into the opening spring instead of stretching the list underneath.
                releaseVelocity = if (isPulledOpen) available.y.coerceAtLeast(0f) else 0f

                return Velocity(0f, releaseVelocity)
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                // An upward flick can still push the header back below the threshold before it opens.
                val opens = isPulledOpen && state.isPastOpenThreshold
                isPulledOpen = false

                if (opens) {
                    state.open(releaseVelocity)
                    currentOnPulledOpen()
                } else if (!state.isOpen) {
                    state.hide()
                }

                return Velocity.Zero
            }

            private fun canOpen(): Boolean = isPulling && !hasScrolledList && state.isPastOpenThreshold

            private fun clickOnReachingThreshold() {
                val canOpen = canOpen()
                if (canOpen && !hasClicked) haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                hasClicked = canOpen
            }
        }
    }
}
