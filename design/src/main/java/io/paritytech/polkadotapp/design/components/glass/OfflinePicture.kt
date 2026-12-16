package io.paritytech.polkadotapp.design.components.glass

import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import io.paritytech.polkadotapp.design.components.glass.engine.GlassStage
import io.paritytech.polkadotapp.design.components.glass.engine.rememberGlassStill
import io.paritytech.polkadotapp.design.components.glass.scene.OfflineScene
import io.paritytech.polkadotapp.design.theme.PolkadotTheme

const val OFFLINE_ASPECT_RATIO = 1.3f

/**
 * Waiting for a connection: arcs of glass over your drop that reach out one after another and die back from
 * the outside in. It can be pulled about. Size it with [OFFLINE_ASPECT_RATIO].
 */
@Composable
fun OfflinePicture(modifier: Modifier) {
    val isStill = rememberGlassStill()
    val scene = remember { OfflineScene(isStill) }

    GlassStage(modifier = modifier, scene = scene, isTouchable = true)
}

@Preview
@Composable
private fun OfflinePicturePreview() {
    PolkadotTheme {
        OfflinePicture(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(OFFLINE_ASPECT_RATIO)
        )
    }
}
