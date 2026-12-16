package io.paritytech.polkadotapp.design.utils

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import kotlin.math.min

/**
 * Conditionally applies a modifier based on a nullable value.
 * If the value is not null, applies the onNotNull modifier with the value.
 */
@Composable
fun <T : Any> Modifier.conditionalNotNull(
    value: T?,
    onNotNull: @Composable Modifier.(T) -> Modifier,
): Modifier = value?.let { onNotNull(it) } ?: this

inline fun Modifier.modifyIf(
    condition: Boolean,
    modification: Modifier.() -> Modifier,
): Modifier =
    if (condition) {
        modification()
    } else {
        this
    }

/**
 * Sizes the content to the largest width-to-height [ratio] that fits the space it is given, and to nothing
 * when there is no room. Unlike `aspectRatio`, it never measures larger than it may and spills over whatever
 * is next to it.
 */
fun Modifier.fitAspectRatio(ratio: Float): Modifier {
    require(ratio > 0f) { "The ratio has to be positive, not $ratio" }

    return layout { measurable, constraints ->
        val size = largestOfRatio(ratio, constraints)
        val placeable = measurable.measure(Constraints.fixed(size.width, size.height))

        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }
}

internal fun largestOfRatio(ratio: Float, constraints: Constraints): IntSize {
    val byWidth = if (constraints.hasBoundedWidth) constraints.maxWidth.toFloat() else Float.POSITIVE_INFINITY
    val byHeight = if (constraints.hasBoundedHeight) constraints.maxHeight * ratio else Float.POSITIVE_INFINITY
    val width = min(byWidth, byHeight).takeIf { it.isFinite() } ?: 0f

    return IntSize(width.toInt(), (width / ratio).toInt())
}
