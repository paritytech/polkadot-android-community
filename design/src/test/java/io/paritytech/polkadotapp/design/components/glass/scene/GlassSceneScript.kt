package io.paritytech.polkadotapp.design.components.glass.scene

import androidx.compose.ui.graphics.Color
import io.paritytech.polkadotapp.design.components.glass.engine.GlassPalette
import io.paritytech.polkadotapp.design.components.glass.engine.GlassScene
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertTrue

internal const val TEST_FRAME = 1f / 60f
internal const val TEST_DENSITY = 2.75f

private const val FNV_OFFSET = -0x340d631b7bdddcdbL
private const val FNV_PRIME = 0x100000001b3L

internal val TEST_PALETTE = GlassPalette(
    isDark = true,
    page = Color.Black,
    ink = Color.White,
    mark = Color.Gray,
    tints = persistentListOf(
        Color(0xFF9B6CFF),
        Color(0xFFFFB13D),
        Color(0xFF2FD5C4),
        Color(0xFFFF4D6A),
        Color(0xFF39D98A),
        Color(0xFF3D8BFF)
    )
)

internal fun <T : GlassScene> T.onStage(width: Float, height: Float): T = apply {
    resize(width, height)
    paint(TEST_PALETTE)
    advance(seconds = 0f, tiltX = 0f, tiltY = 0f)
}

internal fun GlassScene.run(seconds: Float) {
    repeat((seconds / TEST_FRAME).toInt()) { advance(TEST_FRAME, tiltX = 0f, tiltY = 0f) }
}

// What the shader would be handed this frame, layer by layer.
internal fun GlassScene.slots(): List<List<FloatArray>> = layers.map { layer -> layer.bodies.map { it.slots } }

// Everything the shader would be handed this frame folded into the seed, exact to the last bit.
internal fun GlassScene.digest(seed: Long = FNV_OFFSET): Long {
    var digest = seed

    for (layer in slots()) {
        digest = (digest xor layer.size.toLong()) * FNV_PRIME
        for (slots in layer) {
            for (value in slots) digest = (digest xor value.toRawBits().toLong()) * FNV_PRIME
        }
    }
    return digest
}

// A frame the shader can take: no layer over what it was built for, and no number it cannot draw.
internal fun GlassScene.assertDrawable() {
    layers.forEach { layer ->
        assertTrue("A layer holds ${layer.bodies.size}, built for ${layer.capacity}", layer.bodies.size <= layer.capacity)
        layer.bodies.forEach { body -> assertTrue("A number is not finite", body.slots.all { it.isFinite() }) }
    }
}
