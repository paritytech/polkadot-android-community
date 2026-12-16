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
import io.paritytech.polkadotapp.design.components.glass.scene.PaymentScene
import io.paritytech.polkadotapp.design.theme.PolkadotTheme

const val PAYMENT_ASPECT_RATIO = 1.6f

/** How a payment has gone. */
enum class PaymentMoment {
    /** On its way, with nothing known about whether it has been confirmed. */
    Sent,

    /** Sent and waiting to be confirmed: the money has arrived, dimmed, and swells and sinks slowly. */
    Confirming,

    /** Confirmed: the money rests with them at its brightest. */
    Confirmed,

    /** It did not go through: the way across closes and the money goes back to you. */
    Failed
}

/**
 * You and someone else in one vessel of glass, joined at a narrow waist. The money is a drop that goes
 * through the waist from your side to theirs, or goes back to you when [moment] says the payment failed.
 * It plays once and rests; a tap plays it again, and it can be pulled about. Size it with
 * [PAYMENT_ASPECT_RATIO].
 */
@Composable
fun PaymentPicture(modifier: Modifier, moment: PaymentMoment) {
    val isStill = rememberGlassStill()
    val scene = remember { PaymentScene(isStill) }

    SideEffect { scene.show(moment) }
    GlassStage(modifier = modifier, scene = scene, isTouchable = true, shown = moment)
}

@Preview
@Composable
private fun PaymentPicturePreview() {
    PolkadotTheme {
        PaymentPicture(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(PAYMENT_ASPECT_RATIO),
            moment = PaymentMoment.Confirmed
        )
    }
}
