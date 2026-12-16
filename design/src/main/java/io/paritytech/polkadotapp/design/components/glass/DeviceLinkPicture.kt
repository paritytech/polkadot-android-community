package io.paritytech.polkadotapp.design.components.glass

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.paritytech.polkadotapp.design.components.glass.engine.GlassStage
import io.paritytech.polkadotapp.design.components.glass.engine.rememberGlassStill
import io.paritytech.polkadotapp.design.components.glass.scene.DeviceLinkScene
import io.paritytech.polkadotapp.design.theme.PolkadotTheme
import io.paritytech.polkadotapp.design.utils.fitAspectRatio

const val DEVICE_LINK_ASPECT_RATIO = 1.8f

private val SheetWidth = 264.dp

/** How far linking this phone to another device has come. */
enum class DeviceLinkMoment {
    /** Nothing linked yet: the whole story plays, over and over. */
    Inviting,

    /** The other device has asked to be let in: it knocks, and the phone nods back. */
    Asking,

    /** The code is being checked: a bridge grows between the two. */
    Verifying,

    /** The other device is being let in: a copy of you goes over the bridge. */
    Registering,

    /** Linked and catching up: your people follow you over, and both sides beat in step. */
    Syncing,

    /** Linked, and about to be asked whether to stay so: the two pull apart and the bridge thins. */
    Parting,

    /** The link is being taken away: the bridge snaps and the copies go. */
    Removing
}

/**
 * This phone and another device as glass. The pale drop the phone holds is you and the colored ones are your
 * people; linking grows a bridge between the two and sends a copy of each across. Keep it in the composition
 * as [moment] changes, so that it can move from one to the next. It can be pulled about when [isTouchable].
 * Size it with [DEVICE_LINK_ASPECT_RATIO].
 */
@Composable
fun DeviceLinkPicture(modifier: Modifier, moment: DeviceLinkMoment, isTouchable: Boolean) {
    val isStill = rememberGlassStill()
    val scene = remember { DeviceLinkScene(isStill) }

    SideEffect { scene.show(moment) }
    GlassStage(modifier = modifier, scene = scene, isTouchable = isTouchable, shown = moment)
}

/**
 * [DeviceLinkPicture] as it sits above the text of a sheet: small, smaller still where [modifier] leaves it
 * less room than it would like, and not for touching.
 */
@Composable
fun DeviceLinkSheetPicture(modifier: Modifier = Modifier, moment: DeviceLinkMoment) {
    Box(modifier = modifier) {
        DeviceLinkPicture(
            modifier = Modifier
                .widthIn(max = SheetWidth)
                .fitAspectRatio(DEVICE_LINK_ASPECT_RATIO),
            moment = moment,
            isTouchable = false
        )
    }
}

@Preview
@Composable
private fun DeviceLinkPicturePreview() {
    PolkadotTheme {
        DeviceLinkPicture(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(DEVICE_LINK_ASPECT_RATIO),
            moment = DeviceLinkMoment.Inviting,
            isTouchable = false
        )
    }
}
