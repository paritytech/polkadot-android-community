package io.paritytech.polkadotapp.design.components.glass.scene

import io.paritytech.polkadotapp.design.components.glass.engine.GlassEased
import io.paritytech.polkadotapp.design.components.glass.engine.GlassFigure
import io.paritytech.polkadotapp.design.components.glass.engine.glassBox
import io.paritytech.polkadotapp.design.components.glass.engine.lerp
import kotlin.math.cos
import kotlin.math.sin

private const val PHONE_X = -760f
private const val PHONE_Y = -20f
private const val PHONE_HALF_WIDTH = 280f
private const val PHONE_HALF_HEIGHT = 480f
private const val PHONE_CORNER = 72f
private const val LEAN = 0.12f

private const val MONITOR_X = 420f
private const val SCREEN_Y = -150f
private const val SCREEN_HALF_WIDTH = 580f
private const val SCREEN_HALF_HEIGHT = 390f
private const val SCREEN_CORNER = 46f
private const val NECK_Y = 270f
private const val NECK_HALF_WIDTH = 78f
private const val NECK_HALF_HEIGHT = 175f
private const val NECK_CORNER = 12f
private const val BASE_Y = 462f
private const val BASE_HALF_WIDTH = 300f
private const val BASE_HALF_HEIGHT = 50f
private const val BASE_CORNER = 24f
private const val STAND_MELT = 18f

private const val BOB = 18f
private const val PHONE_BOB_RATE = 0.7
private const val MONITOR_BOB_RATE = 0.55
private const val MONITOR_BOB_LATER = 1.9
private const val ROCK = 0.022f
private const val ROCK_RATE = 0.5

// The bridge is two arms, one out of each device, that overlap in the middle. An arm not yet grown is a bead
// tucked inside its own device, where it changes nothing.
private const val BRIDGE_Y = -40f
private const val BRIDGE_ROOT = 240f
private const val BRIDGE_TUCK = 40f
private const val BRIDGE_OVERLAP = 110f
private const val BRIDGE_MELT = 110f
private const val APART = 120f

private const val ANSWER_AFTER_REACH = 0.3f
private const val TUG = 22f
private const val BRIDGE_BREATH = 0.05f
private const val BRIDGE_BREATH_RATE = 1.9
private const val THINNEST_GIRTH = 0.2f
private const val LONGEST_REACH = 1.15f

private const val PHONE = 0
private const val SCREEN = 1
private const val NECK = 2
private const val BASE = 3
private const val ARM_OUT = 4
private const val ARM_BACK = 5

internal class DeviceLinkGlass(
    private val lean: GlassEased,
    private val bridge: GlassEased,
    private val girth: GlassEased,
    private val apart: GlassEased,
    private val shove: GlassEased,
    private val tug: GlassEased,
    private val gulp: GlassEased
) {
    var monitorX = MONITOR_X
        private set

    // Half the height of the bridge's arms.
    var arm = BRIDGE_HALF_HEIGHT
        private set

    private var phoneBob = 0f
    private var monitorBob = 0f
    private var rock = 0f

    val screenY: Float get() = SCREEN_Y + monitorBob
    val screenEdge: Float get() = monitorX - SCREEN_HALF_WIDTH

    fun build(figure: GlassFigure, clock: Double) {
        phoneBob = BOB * sin(clock * PHONE_BOB_RATE).toFloat()
        monitorBob = BOB * sin(clock * MONITOR_BOB_RATE + MONITOR_BOB_LATER).toFloat()
        rock = ROCK * sin(clock * ROCK_RATE).toFloat()

        val angle = angle()
        val reach = bridge.value.toFloat().coerceIn(0f, LONGEST_REACH)
        val answer = ((reach - ANSWER_AFTER_REACH) / (1f - ANSWER_AFTER_REACH)).coerceAtLeast(0f)
        val away = APART * apart.value.toFloat() - TUG * tug.value.toFloat()
        val breath = 1f + BRIDGE_BREATH * sin(clock * BRIDGE_BREATH_RATE).toFloat()

        arm = breath *
            (BRIDGE_HALF_HEIGHT * girth.value.toFloat().coerceAtLeast(THINNEST_GIRTH) + gulp.value.toFloat().coerceAtLeast(0f))
        monitorX = MONITOR_X + away + shove.value.toFloat()

        // The phone leans from the middle of its lower edge.
        figure.put(
            PHONE,
            glassBox(
                x = phoneX(),
                y = phoneY(),
                halfWidth = PHONE_HALF_WIDTH,
                halfHeight = PHONE_HALF_HEIGHT,
                corner = PHONE_CORNER,
                turn = angle,
                reach = 0f
            )
        )
        figure.put(
            SCREEN,
            glassBox(
                x = monitorX,
                y = SCREEN_Y + monitorBob,
                halfWidth = SCREEN_HALF_WIDTH,
                halfHeight = SCREEN_HALF_HEIGHT,
                corner = SCREEN_CORNER,
                turn = 0f,
                reach = 0f
            )
        )
        figure.put(
            NECK,
            glassBox(monitorX, NECK_Y + monitorBob, NECK_HALF_WIDTH, NECK_HALF_HEIGHT, NECK_CORNER, turn = 0f, STAND_MELT)
        )
        figure.put(
            BASE,
            glassBox(
                x = monitorX,
                y = BASE_Y + monitorBob,
                halfWidth = BASE_HALF_WIDTH,
                halfHeight = BASE_HALF_HEIGHT,
                corner = BASE_CORNER,
                turn = 0f,
                reach = STAND_MELT
            )
        )

        val phoneEdge = phoneEdge()
        val screenEdge = monitorX - SCREEN_HALF_WIDTH
        val middle = (phoneEdge + screenEdge) / 2f
        val outFrom = phoneEdge - BRIDGE_ROOT
        val outTo = lerp(phoneEdge - BRIDGE_TUCK, middle + BRIDGE_OVERLAP, reach)
        val backFrom = screenEdge + BRIDGE_ROOT
        val backTo = lerp(screenEdge + BRIDGE_TUCK, middle - BRIDGE_OVERLAP, answer)
        val bridgeY = bridgeY()

        figure.put(
            ARM_OUT,
            glassBox(
                x = (outFrom + outTo) / 2f,
                y = bridgeY,
                halfWidth = (outTo - outFrom) / 2f,
                halfHeight = arm,
                corner = arm,
                turn = 0f,
                reach = BRIDGE_MELT * reach.coerceAtMost(1f)
            )
        )
        figure.put(
            ARM_BACK,
            glassBox(
                x = (backFrom + backTo) / 2f,
                y = bridgeY,
                halfWidth = (backFrom - backTo) / 2f,
                halfHeight = arm,
                corner = arm,
                turn = 0f,
                reach = BRIDGE_MELT * answer.coerceAtMost(1f)
            )
        )
    }

    fun angle(): Float = LEAN * lean.value.toFloat() + rock

    fun phoneX(): Float = phoneFoot() + PHONE_HALF_HEIGHT * sin(angle())

    fun phoneY(): Float = PHONE_Y + phoneBob + PHONE_HALF_HEIGHT * (1f - cos(angle()))

    // Where the leaning phone's edge is at the height of the bridge.
    fun phoneEdge(): Float = phoneFoot() + PHONE_HALF_WIDTH +
        (PHONE_Y + PHONE_HALF_HEIGHT - BRIDGE_Y) * sin(angle())

    fun bridgeY(): Float = BRIDGE_Y + (phoneBob + monitorBob) / 2f

    private fun phoneFoot(): Float = PHONE_X - APART * apart.value.toFloat() + TUG * tug.value.toFloat()

    companion object {
        const val PARTS = 6
        const val BRIDGE_HALF_HEIGHT = 95f
    }
}
