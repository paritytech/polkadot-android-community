package io.paritytech.polkadotapp.design.components.glass

import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import io.paritytech.polkadotapp.design.components.glass.engine.GlassStage
import io.paritytech.polkadotapp.design.components.glass.engine.rememberGlassStill
import io.paritytech.polkadotapp.design.components.glass.scene.QueueScene
import io.paritytech.polkadotapp.design.theme.PolkadotTheme

const val QUEUE_ASPECT_RATIO = 0.8f

/**
 * A waiting line as an hourglass of two bubbles melted together: what is still ahead of you drips from the
 * upper one into the lower, and you wait on top of it. [progress] runs from 0, the whole line still ahead, to
 * 1, your turn. It can be pulled about. Size it with [QUEUE_ASPECT_RATIO].
 */
@Composable
fun QueuePicture(modifier: Modifier, progress: Float) {
    val isStill = rememberGlassStill()
    val scene = remember { QueueScene(isStill) }

    SideEffect { scene.show(progress) }
    GlassStage(modifier = modifier, scene = scene, isTouchable = true, shown = progress)
}

@Preview
@Composable
private fun QueuePicturePreview() {
    PolkadotTheme {
        QueuePicture(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(QUEUE_ASPECT_RATIO),
            progress = 0.4f
        )
    }
}
