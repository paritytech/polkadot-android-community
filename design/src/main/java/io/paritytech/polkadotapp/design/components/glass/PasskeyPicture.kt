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
import io.paritytech.polkadotapp.design.components.glass.scene.PasskeyScene
import io.paritytech.polkadotapp.design.theme.PolkadotTheme

const val PASSKEY_ASPECT_RATIO = 1f

/** What has become of setting up a passkey. */
enum class PasskeyMoment {
    /** Nothing asked yet: a key. */
    Key,

    /** The phone is asking for the passkey: the key turns. */
    Turning,

    /** Stopped on purpose: the key in two pieces, at rest. */
    Apart,

    /** It did not go through: the key freshly snapped, its pieces trying to meet again. */
    Snapped,

    /** The phone has no screen lock: a padlock hanging open. */
    Unlocked,

    /** The password manager is locked: a padlock that will not give. */
    Locked,

    /** Passkeys cannot be used here: the key melts into the beads of a recovery phrase. */
    Beads
}

/**
 * One piece of glass that is a key, a broken key, a padlock or a handful of beads, and flows from one into
 * the next as [moment] changes. Keep it in the composition across those changes or it has nothing to flow
 * from. Size it with [PASSKEY_ASPECT_RATIO]. It can be pulled about when [isTouchable], which a small one in
 * a sheet should not be.
 */
@Composable
fun PasskeyPicture(modifier: Modifier, moment: PasskeyMoment, isTouchable: Boolean) {
    val isStill = rememberGlassStill()
    val scene = remember { PasskeyScene(isStill) }

    SideEffect { scene.show(moment) }
    GlassStage(modifier = modifier, scene = scene, isTouchable = isTouchable, shown = moment)
}

@Preview
@Composable
private fun PasskeyPicturePreview() {
    PolkadotTheme {
        PasskeyPicture(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(PASSKEY_ASPECT_RATIO),
            moment = PasskeyMoment.Key,
            isTouchable = false
        )
    }
}
