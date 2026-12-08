package io.paritytech.polkadotapp.design.components.glass.scene

import io.paritytech.polkadotapp.design.components.glass.engine.GlassEased
import io.paritytech.polkadotapp.design.components.glass.engine.GlassLens
import io.paritytech.polkadotapp.design.components.glass.engine.GlassSpring
import kotlin.math.IEEErem
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin

// Distances are in radii of the big bubble that is you, measured from its middle.

// The crowd keeps under the top of the stage, in from its sides and no lower than the top of the big bubble.
private const val CROWD = 5
private const val CEILING = -1.98
private const val FLOOR = -1.0
private const val SIDE = 1.4
private const val KEEP_OUT = 1.45
private const val WALL = 9.0
private const val MILL = 0.16
private const val MILL_DRAG = 1.6
private const val MILL_SPACING = 0.72
private const val MILL_SPREAD = 2.5
private const val NEWCOMER_SPREAD = 0.618034

private const val MILL_RATE_X = 0.37
private const val MILL_RATE_Y = 0.33
private const val MILL_SECOND_RATE_X = 0.61
private const val MILL_SECOND_RATE_Y = 0.53

private const val INSIDE_MOST = 6

private const val FIRST_JOIN_SECONDS = 1.6
private const val JOIN_EVERY_SECONDS = 5.0
private const val SWAP_EVERY_SECONDS = 8.0
private const val CROSS_SECONDS = 2.4
private const val CROSS_EASE = 2.2
private const val NEWCOMER_AFTER_SECONDS = 2.8
private const val DRAIN_SECONDS = 0.9
private const val GONE = 0.03

// The distance from your middle at which your edge shows each drop twice, once as it is and once spread
// along the rim beyond it: a head and shoulders.
private const val SEAT = 0.57
private const val SEAT_PULL = 3.0
private const val SEAT_SLIDE = 1.2
private const val PERSONAL_SPACE = 1.1
private const val PUSH = 14.0
private const val PUSH_MOST = 0.05
private const val SPACING = 0.5
private const val SPREAD = 1.0
private const val DRAG = 2.8
private const val WANDER = 0.06
private const val SWIRL = 0.12
private const val TILT_PULL = 0.12
private const val MIN_AWAY = 1e-6

private const val WANDER_RATE_X = 0.31
private const val WANDER_RATE_Y = 0.27
private const val WANDER_SECOND_RATE_X = 0.53
private const val WANDER_SECOND_RATE_Y = 0.47

// A wander is two waves on each axis. A person's temper sets theirs apart from everyone else's.
private const val SECOND_WAVE = 0.6
private const val TEMPER_SCALE_Y = 1.3
private const val TEMPER_SCALE_SECOND_X = 1.7
private const val TEMPER_SCALE_SECOND_Y = 2.9
private const val FIRST_TEMPER = 0.9
private const val TEMPER_STEP = 2.4

private const val JOIN_SHOVE = 80.0
private const val JOIN_STRETCH = 0.32
private const val JOIN_SQUEEZE = 1.4

private const val INK_STIFFNESS = 80.0
private const val INK_DAMPING = 0.72
private const val SIZE_STIFFNESS = 26.0
private const val FILL_STIFFNESS = 22.0
private const val FILL_DAMPING = 0.55

// Four, and turned off the upright: with you in the middle, three read as a face.
private val STILL_SEAT_ANGLES = doubleArrayOf(0.35, 1.9, 3.5, 5.0)
private val CROWD_STARTS = doubleArrayOf(-1.25, -1.8, -0.5, -1.62, 0.2, -1.93, 0.85, -1.58, 1.35, -1.2)

internal enum class ContactBubbleStage { Spare, Milling, Crossing, Inside, Fading }

// The drop trails its bead on a spring, so that the bead reads as holding something rather than as a disc.
internal class ContactBubble(val lens: GlassLens, val ink: GlassLens, val temper: Double) {
    var stage = ContactBubbleStage.Spare
    var since = 0.0
    var x = 0.0
    var y = 0.0
    var velocityX = 0.0
    var velocityY = 0.0
    var fromX = 0.0
    var fromY = 0.0
    var tint = 0
    var growsAt = 0.0
    var seat = 0.0

    val size = GlassEased(SIZE_STIFFNESS, damping = 1.0)
    val fill = GlassEased(FILL_STIFFNESS, FILL_DAMPING)

    private val spring = GlassSpring()
    private var inkX = 0.0
    private var inkY = 0.0
    private var inkVelocityX = 0.0
    private var inkVelocityY = 0.0
    private var isInkPlaced = false

    init {
        ink.pose.parent = lens.pose
    }

    // In pixels. The drop never falls further behind its bead than `slack`.
    fun trail(targetX: Float, targetY: Float, seconds: Double, slack: Float) {
        if (isInkPlaced && seconds > 0.0) {
            spring.solve(INK_STIFFNESS, INK_DAMPING, seconds)

            val nextX = spring.position(inkX, inkVelocityX, targetX.toDouble())
            val nextY = spring.position(inkY, inkVelocityY, targetY.toDouble())

            inkVelocityX = spring.velocity(inkX, inkVelocityX, targetX.toDouble())
            inkVelocityY = spring.velocity(inkY, inkVelocityY, targetY.toDouble())
            inkX = nextX
            inkY = nextY
        } else if (!isInkPlaced) {
            inkX = targetX.toDouble()
            inkY = targetY.toDouble()
            isInkPlaced = true
        }

        val behind = hypot(inkX - targetX, inkY - targetY)
        if (behind > slack) {
            inkX = targetX + (inkX - targetX) * slack / behind
            inkY = targetY + (inkY - targetY) * slack / behind
        }
        ink.pose.centerX = inkX.toFloat()
        ink.pose.centerY = inkY.toFloat()
    }
}

internal class ContactBubblesCrowd(private val you: GlassLens, isStill: Boolean) {
    val pool = List(POOL) { index ->
        val person = GlassPerson(index)

        ContactBubble(person.bead, person.ink, temper = FIRST_TEMPER + index * TEMPER_STEP)
    }

    // Whoever your edge is reaching out for.
    var arriving: ContactBubble? = null

    var held: ContactBubble? = null

    private val ring = ArrayList<ContactBubble>(POOL)
    private var nextJoin = FIRST_JOIN_SECONDS
    private var newcomers = 0
    private var nextTint = 0
    private var clock = 0.0

    // What pushes the bubble being worked out, summed up before it is carried along.
    private var pushX = 0.0
    private var pushY = 0.0

    init {
        for (index in 0 until CROWD) {
            enlist(pool[index], CROWD_STARTS[index * 2], CROWD_STARTS[index * 2 + 1], size = 1.0, growsAt = 0.0)
        }
        if (isStill) {
            for (index in STILL_SEAT_ANGLES.indices) {
                pool[CROWD + index].run {
                    stage = ContactBubbleStage.Inside
                    x = SEAT * cos(STILL_SEAT_ANGLES[index])
                    y = SEAT * sin(STILL_SEAT_ANGLES[index])
                    tint = nextTint++
                    size.snap(1.0)
                    fill.snap(1.0)
                    lens.pose.parent = you.pose
                }
            }
        }
    }

    fun advance(now: Double, step: Double, tiltX: Float, tiltY: Float) {
        clock = now
        callNext()
        seat()
        pool.forEach { move(it, step, tiltX, tiltY) }
    }

    private fun enlist(bubble: ContactBubble, x: Double, y: Double, size: Double, growsAt: Double) {
        bubble.stage = ContactBubbleStage.Milling
        bubble.x = x
        bubble.y = y
        bubble.velocityX = 0.0
        bubble.velocityY = 0.0
        bubble.growsAt = growsAt
        bubble.size.snap(size)
        bubble.fill.snap(0.0)
        bubble.lens.pose.parent = null
    }

    private fun callNext() {
        val isFree = pool.none { it.stage == ContactBubbleStage.Crossing }
        val next = pool
            .takeIf { clock >= nextJoin && isFree }
            ?.filter { it.stage == ContactBubbleStage.Milling && it !== held && it.size.value > READY }
            ?.minByOrNull { hypot(it.x, it.y) }

        if (next != null) {
            val inside = pool.count { it.stage == ContactBubbleStage.Inside }

            next.stage = ContactBubbleStage.Crossing
            next.since = clock
            next.fromX = next.x
            next.fromY = next.y
            next.tint = nextTint++
            arriving = next

            // Each newcomer turns up under the top of the stage, well away from where the last one did.
            pool.firstOrNull { it.stage == ContactBubbleStage.Spare }?.let { spare ->
                val across = (newcomers++ * NEWCOMER_SPREAD).mod(1.0) * 2.0 - 1.0

                enlist(spare, across * SIDE, CEILING, size = 0.0, growsAt = clock + NEWCOMER_AFTER_SECONDS)
            }
            if (inside >= INSIDE_MOST) {
                pool.filter { it.stage == ContactBubbleStage.Inside && it !== held }.minByOrNull { it.since }?.let { oldest ->
                    oldest.stage = ContactBubbleStage.Fading
                    oldest.since = clock
                    oldest.fill.target = 0.0
                }
            }
            nextJoin = clock + if (inside + 1 >= INSIDE_MOST) SWAP_EVERY_SECONDS else JOIN_EVERY_SECONDS
        }
    }

    // The places are spread evenly round you. While someone is arriving they line up with that person, so
    // the others have made room by the time they are through; otherwise they sit wherever asks the least
    // moving of everyone.
    private fun seat() {
        ring.clear()
        pool.filterTo(ring) { it.stage == ContactBubbleStage.Inside || it.stage == ContactBubbleStage.Crossing }
        ring.sortBy { atan2(it.y, it.x) }
        if (ring.isNotEmpty()) {
            val gap = 2.0 * PI / ring.size
            val guest = ring.indexOfFirst { it.stage == ContactBubbleStage.Crossing }
            val turn = if (guest >= 0) {
                atan2(ring[guest].y, ring[guest].x) - guest * gap
            } else {
                var sines = 0.0
                var cosines = 0.0

                ring.forEachIndexed { index, bubble ->
                    val off = atan2(bubble.y, bubble.x) - index * gap

                    sines += sin(off)
                    cosines += cos(off)
                }
                atan2(sines, cosines)
            }

            ring.forEachIndexed { index, bubble -> bubble.seat = turn + index * gap }
        }
    }

    private fun move(bubble: ContactBubble, step: Double, tiltX: Float, tiltY: Float) {
        bubble.size.advance(step)
        bubble.fill.advance(step)
        when (bubble.stage) {
            ContactBubbleStage.Milling -> {
                if (clock >= bubble.growsAt) bubble.size.target = 1.0
                mill(bubble, step, tiltX, tiltY)
            }

            ContactBubbleStage.Crossing -> cross(bubble)

            ContactBubbleStage.Inside -> float(bubble, step, tiltX, tiltY)

            ContactBubbleStage.Fading -> {
                float(bubble, step, tiltX, tiltY)
                if (clock - bubble.since > DRAIN_SECONDS) bubble.size.target = 0.0
                if (bubble.size.target == 0.0 && bubble.size.value < GONE) bubble.stage = ContactBubbleStage.Spare
            }

            ContactBubbleStage.Spare -> Unit
        }
    }

    private fun mill(bubble: ContactBubble, step: Double, tiltX: Float, tiltY: Float) {
        if (bubble === held) {
            bubble.velocityX = 0.0
            bubble.velocityY = 0.0
        } else {
            val away = hypot(bubble.x, bubble.y)

            wander(bubble.temper, MILL, MILL_RATE_X, MILL_RATE_Y, MILL_SECOND_RATE_X, MILL_SECOND_RATE_Y)
            pushX += WALL * ((-SIDE - bubble.x).coerceAtLeast(0.0) - (bubble.x - SIDE).coerceAtLeast(0.0))
            pushY += WALL * ((CEILING - bubble.y).coerceAtLeast(0.0) - (bubble.y - FLOOR).coerceAtLeast(0.0))
            pushX -= TILT_PULL * tiltX
            pushY += TILT_PULL * tiltY
            if (away > 0.0 && away < KEEP_OUT) {
                pushX += WALL * (KEEP_OUT - away) * bubble.x / away
                pushY += WALL * (KEEP_OUT - away) * bubble.y / away
            }
            keepApart(bubble, MILL_SPACING, MILL_SPREAD) {
                it.stage == ContactBubbleStage.Milling || it.stage == ContactBubbleStage.Crossing
            }
            carry(bubble, MILL_DRAG, step)
        }
    }

    // Drawn in slowly at first and faster the nearer it gets, the way something falling in would be.
    private fun cross(bubble: ContactBubble) {
        val along = ((clock - bubble.since) / CROSS_SECONDS).coerceIn(0.0, 1.0)
        val away = hypot(bubble.fromX, bubble.fromY)
        val left = 1.0 - (away - 1.0) * along.pow(CROSS_EASE) / away

        bubble.x = bubble.fromX * left
        bubble.y = bubble.fromY * left
        if (along >= 1.0) {
            val inX = -bubble.fromX / away
            val inY = -bubble.fromY / away
            val fall = CROSS_EASE * (away - 1.0) / CROSS_SECONDS

            bubble.stage = ContactBubbleStage.Inside
            bubble.since = clock
            bubble.velocityX = inX * fall
            bubble.velocityY = inY * fall
            bubble.fill.target = 1.0
            bubble.lens.pose.parent = you.pose
            bubble.lens.pose.kick(clock, inX, inY, shove = 0.0, stretch = JOIN_SQUEEZE)
            you.pose.kick(clock, inX, inY, JOIN_SHOVE, JOIN_STRETCH)
        }
    }

    private fun float(bubble: ContactBubble, step: Double, tiltX: Float, tiltY: Float) {
        if (bubble === held) {
            bubble.velocityX = 0.0
            bubble.velocityY = 0.0
        } else {
            val away = hypot(bubble.x, bubble.y).coerceAtLeast(MIN_AWAY)
            val outX = bubble.x / away
            val outY = bubble.y / away
            val out = SEAT_PULL * (SEAT - away)
            val along = if (bubble.stage == ContactBubbleStage.Inside) {
                SEAT_SLIDE * SEAT * (bubble.seat - atan2(bubble.y, bubble.x)).IEEErem(2.0 * PI) + SWIRL
            } else {
                0.0
            }

            wander(bubble.temper, WANDER, WANDER_RATE_X, WANDER_RATE_Y, WANDER_SECOND_RATE_X, WANDER_SECOND_RATE_Y)
            pushX += out * outX - along * outY - TILT_PULL * tiltX
            pushY += out * outY + along * outX + TILT_PULL * tiltY
            keepApart(bubble, SPACING, SPREAD) {
                it.stage == ContactBubbleStage.Inside || it.stage == ContactBubbleStage.Fading
            }
            carry(bubble, DRAG, step)
        }
    }

    // Two waves on each axis that never fall into step, so that no bubble's wander repeats itself. `mood`
    // sets one bubble off from the next.
    private fun wander(mood: Double, reach: Double, rateX: Double, rateY: Double, secondRateX: Double, secondRateY: Double) {
        pushX = reach * (sin(clock * rateX + mood) +
            SECOND_WAVE * sin(clock * secondRateX + mood * TEMPER_SCALE_SECOND_X))
        pushY = reach * (cos(clock * rateY + mood * TEMPER_SCALE_Y) +
            SECOND_WAVE * sin(clock * secondRateY + mood * TEMPER_SCALE_SECOND_Y))
    }

    // Neighbors nearer than `spacing` shove the bubble away, and harder still once they would overlap.
    private inline fun keepApart(bubble: ContactBubble, spacing: Double, spread: Double, isNeighbor: (ContactBubble) -> Boolean) {
        for (other in pool) {
            if (other !== bubble && isNeighbor(other)) {
                val apartX = bubble.x - other.x
                val apartY = bubble.y - other.y
                val apart = hypot(apartX, apartY)
                val room = BUBBLE_RADIUS * (bubble.size.value + other.size.value) * PERSONAL_SPACE

                if (apart < spacing && apart > 0.0) {
                    val shove = spread * (spacing - apart) + PUSH * (room - apart).coerceIn(0.0, PUSH_MOST)

                    pushX += shove * apartX / apart
                    pushY += shove * apartY / apart
                }
            }
        }
    }

    private fun carry(bubble: ContactBubble, drag: Double, step: Double) {
        bubble.velocityX += (pushX - drag * bubble.velocityX) * step
        bubble.velocityY += (pushY - drag * bubble.velocityY) * step
        bubble.x += bubble.velocityX * step
        bubble.y += bubble.velocityY * step
    }

    companion object {
        const val POOL = CROWD + INSIDE_MOST + 2
        const val BUBBLE_RADIUS = 0.22

        // How nearly full grown someone has to be before they can be called in or caught.
        const val READY = 0.95
    }
}
