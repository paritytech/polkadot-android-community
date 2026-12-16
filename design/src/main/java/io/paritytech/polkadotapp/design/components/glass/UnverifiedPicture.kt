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
import io.paritytech.polkadotapp.design.components.glass.scene.UnverifiedScene
import io.paritytech.polkadotapp.design.theme.PolkadotTheme

const val UNVERIFIED_ASPECT_RATIO = 1f

/** Why this phone has no seal. */
enum class UnverifiedMoment {
    /** The phone has no way of being verified: the seal never closes. */
    Unsupported,

    /** The check ran and did not pass: the seal closes, then breaks. */
    Failed
}

/**
 * This phone and the seal of glass that would vouch for it. [moment] picks the seal: one that winds round,
 * stops short of closing and lets go, or one that closes and then breaks in two. It can be pulled about. Size
 * it with [UNVERIFIED_ASPECT_RATIO].
 */
@Composable
fun UnverifiedPicture(modifier: Modifier, moment: UnverifiedMoment) {
    val isStill = rememberGlassStill()
    val scene = remember { UnverifiedScene(isStill) }

    SideEffect { scene.show(moment) }
    GlassStage(modifier = modifier, scene = scene, isTouchable = true, shown = moment)
}

@Preview
@Composable
private fun UnverifiedPicturePreview() {
    PolkadotTheme {
        UnverifiedPicture(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(UNVERIFIED_ASPECT_RATIO),
            moment = UnverifiedMoment.Unsupported
        )
    }
}
