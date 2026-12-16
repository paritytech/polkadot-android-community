package io.paritytech.polkadotapp.design.components.glass

import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import io.paritytech.polkadotapp.design.components.glass.engine.GlassStage
import io.paritytech.polkadotapp.design.components.glass.engine.rememberGlassStill
import io.paritytech.polkadotapp.design.components.glass.scene.BlockedScene
import io.paritytech.polkadotapp.design.theme.PolkadotTheme

const val BLOCKED_ASPECT_RATIO = 1.3f

/**
 * Your bubble with your people in it, and someone outside who presses on its edge and is not let in. For a
 * list of blocked people that has nobody on it. Anything in it can be pulled about. Size it with
 * [BLOCKED_ASPECT_RATIO].
 */
@Composable
fun BlockedPicture(modifier: Modifier) {
    val isStill = rememberGlassStill()
    val scene = remember { BlockedScene(isStill) }

    GlassStage(modifier = modifier, scene = scene, isTouchable = true)
}

@Preview
@Composable
private fun BlockedPicturePreview() {
    PolkadotTheme {
        BlockedPicture(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(BLOCKED_ASPECT_RATIO)
        )
    }
}
