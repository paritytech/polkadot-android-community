package io.paritytech.polkadotapp.design.components.glass.engine

internal class GlassEased(var stiffness: Double, private val damping: Double) {
    var value = 0.0
        private set
    var target = 0.0

    private val spring = GlassSpring()
    private var velocity = 0.0

    fun snap(to: Double) {
        value = to
        target = to
        velocity = 0.0
    }

    // In the number's own units a second.
    fun push(by: Double) {
        velocity += by
    }

    fun advance(seconds: Double) {
        if (seconds > 0.0) {
            spring.solve(stiffness, damping, seconds)

            val next = spring.position(value, velocity, target)

            velocity = spring.velocity(value, velocity, target)
            value = next
        }
    }
}

internal class GlassEase(size: Int, private val stiffness: Double, private val damping: Double) {
    val values = DoubleArray(size)
    val targets = DoubleArray(size)

    private val spring = GlassSpring()
    private val velocities = DoubleArray(size)

    fun snap() {
        targets.copyInto(values)
        velocities.fill(0.0)
    }

    fun advance(seconds: Double) {
        if (seconds > 0.0) {
            spring.solve(stiffness, damping, seconds)
            for (index in values.indices) {
                val next = spring.position(values[index], velocities[index], targets[index])

                velocities[index] = spring.velocity(values[index], velocities[index], targets[index])
                values[index] = next
            }
        }
    }
}

internal fun lerp(from: Float, to: Float, amount: Float): Float = from + (to - from) * amount

internal fun smooth(amount: Float): Float = amount.coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }
