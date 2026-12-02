package io.paritytech.polkadotapp.feature_chats_impl.presentation.chatSearch.compose.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.rememberScrollableState
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import io.paritytech.polkadotapp.feature_chats_impl.presentation.util.SearchPullGestures
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

// As far as the chat list's search bar travels into view, so closing takes the same pull as revealing it.
private val CloseDistance = 72.dp

@Stable
internal class PullToCloseState(private val closeDistancePx: Float) {
    var offsetPx by mutableFloatStateOf(0f)
        private set

    var closeProgress by mutableFloatStateOf(0f)
        private set

    var isClosing by mutableStateOf(false)
        private set

    val isPastCloseThreshold: Boolean
        get() = offsetPx >= closeDistancePx

    private var springBackJob: Job? = null

    /** Applies a finger [delta] and returns the portion actually used. */
    fun drag(delta: Float): Float {
        springBackJob?.cancel()

        val pull = SearchPullGestures.pull(offsetPx, closeDistancePx)
        val target = (pull + delta).coerceAtLeast(0f)
        offsetPx = SearchPullGestures.offset(target, closeDistancePx)

        return target - pull
    }

    /** Springs the content back into place unless a new drag catches it. */
    suspend fun springBack() {
        if (offsetPx == 0f) return

        // A drag cancels only this child job, so caught content returns here normally.
        coroutineScope {
            springBackJob = launch {
                animate(initialValue = offsetPx, targetValue = 0f) { value, _ -> offsetPx = value }
            }
        }
    }

    /** Springs the content up out of view, back where the search bar came from, while it fades out. */
    suspend fun close() {
        if (isClosing) return

        isClosing = true
        springBackJob?.cancel()
        val fromOffsetPx = offsetPx

        animate(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        ) { progress, _ ->
            offsetPx = fromOffsetPx + (-closeDistancePx - fromOffsetPx) * progress
            closeProgress = progress
        }
    }
}

@Composable
internal fun rememberPullToCloseState(): PullToCloseState {
    val closeDistancePx = with(LocalDensity.current) { CloseDistance.toPx() }

    return remember(closeDistancePx) { PullToCloseState(closeDistancePx) }
}

@Composable
internal fun PullToCloseContainer(
    state: PullToCloseState,
    onPullStarted: () -> Unit,
    onPulledClosed: () -> Unit,
    content: @Composable () -> Unit,
) {
    val connection = rememberPullToCloseConnection(state, onPullStarted, onPulledClosed)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(connection)
            // Parts that cannot scroll themselves, like the search bar or an empty state, still forward their drags.
            .scrollable(rememberScrollableState { 0f }, Orientation.Vertical)
            .graphicsLayer {
                translationY = state.offsetPx
                alpha = 1f - state.closeProgress
            }
    ) {
        content()
    }
}

@Composable
private fun rememberPullToCloseConnection(
    state: PullToCloseState,
    onPullStarted: () -> Unit,
    onPulledClosed: () -> Unit,
): NestedScrollConnection {
    val currentOnPullStarted by rememberUpdatedState(onPullStarted)
    val currentOnPulledClosed by rememberUpdatedState(onPulledClosed)
    val haptics = LocalHapticFeedback.current

    return remember(state, haptics) {
        object : NestedScrollConnection {
            // Only a drag that never scrolled a list closes search; one that scrolled first can run on into the pull.
            private var isPulling = false
            private var hasScrolledList = false
            private var isPulledClosed = false
            private var hasClicked = false

            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                // On its way out, nothing on the screen moves any more.
                if (state.isClosing) return available

                // Dragging up: undo the pull before a list starts scrolling.
                if (available.y >= 0f) return Offset.Zero

                val consumed = state.drag(available.y)
                if (source == NestedScrollSource.UserInput) clickOnReachingThreshold()

                return Offset(0f, consumed)
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                // A fling that reaches the top ends in the list's overscroll instead of pulling the content.
                if (source != NestedScrollSource.UserInput) return Offset.Zero

                if (consumed.y != 0f) hasScrolledList = true

                if (available.y <= 0f) return Offset.Zero

                if (!isPulling) {
                    isPulling = true
                    currentOnPullStarted()
                }

                val consumed = state.drag(available.y)
                clickOnReachingThreshold()

                return Offset(0f, consumed)
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (state.isClosing) return available

                isPulledClosed = canClose()
                isPulling = false
                hasScrolledList = false
                hasClicked = false

                // A downward fling would only stretch a list underneath the closing content.
                return if (isPulledClosed && available.y > 0f) available else Velocity.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                // An upward flick can still push the content back before it closes.
                val closes = isPulledClosed && state.isPastCloseThreshold
                isPulledClosed = false

                if (closes) {
                    // Leaving right away lets the screen underneath come back while the content springs away.
                    currentOnPulledClosed()
                    state.close()
                } else if (!state.isClosing) {
                    state.springBack()
                }

                return Velocity.Zero
            }

            private fun canClose(): Boolean = isPulling && !hasScrolledList && state.isPastCloseThreshold

            private fun clickOnReachingThreshold() {
                val canClose = canClose()
                if (canClose && !hasClicked) haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                hasClicked = canClose
            }
        }
    }
}
