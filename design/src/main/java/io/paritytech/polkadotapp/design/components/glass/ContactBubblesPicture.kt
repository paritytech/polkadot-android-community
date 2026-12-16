package io.paritytech.polkadotapp.design.components.glass

import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import io.paritytech.polkadotapp.design.components.glass.engine.GlassStage
import io.paritytech.polkadotapp.design.components.glass.engine.rememberGlassStill
import io.paritytech.polkadotapp.design.components.glass.scene.ContactBubblesScene
import io.paritytech.polkadotapp.design.theme.PolkadotTheme

const val CONTACT_BUBBLES_ASPECT_RATIO = 1f

/**
 * You as one large bubble of glass, with the people you have not added yet milling about above it, each
 * marked with a plus. Every few seconds one of them is drawn in and takes on a color. Anything in it can be
 * pulled about, and a tap on a plus calls [onAddClick]. Size it with [CONTACT_BUBBLES_ASPECT_RATIO].
 */
@Composable
fun ContactBubblesPicture(modifier: Modifier, onAddClick: () -> Unit) {
    val isStill = rememberGlassStill()
    val scene = remember { ContactBubblesScene(isStill) }

    GlassStage(
        modifier = modifier,
        scene = scene,
        isTouchable = true,
        onTap = { at -> if (scene.isOnPlus(at.x, at.y)) onAddClick() }
    )
}

@Preview
@Composable
private fun ContactBubblesPicturePreview() {
    PolkadotTheme {
        ContactBubblesPicture(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(CONTACT_BUBBLES_ASPECT_RATIO),
            onAddClick = {}
        )
    }
}
