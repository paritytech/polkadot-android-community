package io.paritytech.polkadotapp.design.components.glass.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private val STAGE_UNIFORMS = setOf("uSource", "uStage", "uCount")

class GlassProgramTest {
    @Test
    fun `shader is sized for the bodies its layer holds`() {
        val source = glassShaderSource(GlassKind.Orbs, capacity = 7)

        assertTrue(source.startsWith("const int LENSES = 7;"))
    }

    @Test
    fun `shader ends with the outline of its own kind`() {
        assertTrue(glassShaderSource(GlassKind.Orbs, capacity = 1).endsWith(GLASS_ORBS_SHADER))
        assertTrue(glassShaderSource(GlassKind.Figure, capacity = 1).endsWith(GLASS_FIGURE_SHADER))
    }

    @Test
    fun `shader declares what the stage and every field of its kind set`() {
        GlassKind.entries.forEach { kind ->
            val declared = glassUniforms(glassShaderSource(kind, capacity = 1))
            val set = STAGE_UNIFORMS + kind.fields.map { it.uniform }

            assertEquals("$kind", set, declared)
        }
    }

    @Test
    fun `figure shader takes as many parts as a figure can have`() {
        assertTrue("const int PARTS = $GLASS_PARTS_MOST;" in GLASS_FIGURE_SHADER)
    }
}
