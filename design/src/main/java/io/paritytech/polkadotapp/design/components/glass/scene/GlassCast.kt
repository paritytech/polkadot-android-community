package io.paritytech.polkadotapp.design.components.glass.scene

import io.paritytech.polkadotapp.design.components.glass.engine.GlassLens

private const val YOU_PHASE = 1.3
private const val SHELL_SWAY = 0.4
private const val FIRST_BEAD_PHASE = 3.1
private const val BEAD_PHASE_STEP = 1.7
private const val FIRST_INK_PHASE = 5.9
private const val INK_PHASE_STEP = 2.3

// The same characters turn up in several pictures, and move the same way in each.

// The dot that is you.
internal fun glassYou(): GlassLens = GlassLens(phase = YOU_PHASE, sway = 1.0)

// The big bubble that is you with everyone inside it. It wobbles less than a small one, or it would slosh.
internal fun glassShell(): GlassLens = GlassLens(phase = 0.0, sway = SHELL_SWAY)

// Someone else: a bead with a dot of their color riding in it. `index` sets each off from the last, so that
// no two of a crowd breathe in step.
internal class GlassPerson(index: Int) {
    val bead = GlassLens(phase = FIRST_BEAD_PHASE + index * BEAD_PHASE_STEP, sway = 1.0)
    val ink = GlassLens(phase = FIRST_INK_PHASE + index * INK_PHASE_STEP, sway = 1.0)

    init {
        ink.pose.parent = bead.pose
    }
}
