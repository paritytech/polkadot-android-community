package io.paritytech.polkadotapp.design.components.glass.scene

// `shared` is how many of the drops the phone holds have a copy on the other device.
internal class DeviceLinkBeat(
    val lean: Double,
    val bridge: Double,
    val girth: Double,
    val apart: Double,
    val shared: Int,
    val isCodeShown: Boolean,
    val pulse: Double
)

internal class DeviceLinkStep(val beat: DeviceLinkBeat, val seconds: Double)

internal object DeviceLinkStory {
    // You, and four of your people.
    const val EVERYONE = 5

    val ALONE = DeviceLinkBeat(
        lean = 0.0,
        bridge = 0.0,
        girth = 1.0,
        apart = 0.0,
        shared = 0,
        isCodeShown = true,
        pulse = 0.0
    )
    val LEANING = DeviceLinkBeat(
        lean = 1.0,
        bridge = 0.0,
        girth = 1.0,
        apart = 0.0,
        shared = 0,
        isCodeShown = true,
        pulse = 0.0
    )
    val BRIDGED = DeviceLinkBeat(
        lean = 1.0,
        bridge = 1.0,
        girth = 1.0,
        apart = 0.0,
        shared = 0,
        isCodeShown = true,
        pulse = 0.0
    )
    val CROSSING = DeviceLinkBeat(
        lean = 1.0,
        bridge = 1.0,
        girth = 1.0,
        apart = 0.0,
        shared = 1,
        isCodeShown = true,
        pulse = 0.0
    )
    val STREAMING = DeviceLinkBeat(
        lean = 0.0,
        bridge = 1.0,
        girth = 1.0,
        apart = 0.0,
        shared = EVERYONE,
        isCodeShown = false,
        pulse = 0.0
    )
    val IN_STEP = DeviceLinkBeat(
        lean = 0.0,
        bridge = 1.0,
        girth = 1.0,
        apart = 0.0,
        shared = EVERYONE,
        isCodeShown = false,
        pulse = 1.0
    )
    val STRAINED = DeviceLinkBeat(
        lean = 0.0,
        bridge = 1.0,
        girth = 0.45,
        apart = 1.0,
        shared = EVERYONE,
        isCodeShown = false,
        pulse = 0.0
    )
    val SEVERED = DeviceLinkBeat(
        lean = 0.0,
        bridge = 0.0,
        girth = 0.45,
        apart = 1.0,
        shared = 0,
        isCodeShown = false,
        pulse = 0.0
    )

    // Played round and round where nothing is linked yet, so it ends on the beat it began with.
    val WHOLE = listOf(
        DeviceLinkStep(ALONE, seconds = 1.6),
        DeviceLinkStep(LEANING, seconds = 0.6),
        DeviceLinkStep(BRIDGED, seconds = 1.1),
        DeviceLinkStep(CROSSING, seconds = 2.3),
        DeviceLinkStep(STREAMING, seconds = 5.4),
        DeviceLinkStep(ALONE, seconds = 1.5)
    )
}
