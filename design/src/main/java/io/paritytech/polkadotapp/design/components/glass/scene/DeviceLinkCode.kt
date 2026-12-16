package io.paritytech.polkadotapp.design.components.glass.scene

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.DrawStyle
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import io.paritytech.polkadotapp.design.components.glass.engine.GlassPose

// A QR code as the app draws its own, all in dots. CODE_CELL is in the units of the glass the code lies
// under. Every other measure is in cells: where a ring's middle is, its radius, its width, a dot's radius.
private const val CODE_SIDE = 13
private const val CODE_CELL = 35f
private const val CODE_DOT = 0.4f
private const val FINDER_MIDDLE = 2f
private const val FINDER_RADIUS = 2.02f
private const val FINDER_RING = 0.95f
private const val FINDER_BALL = 0.95f
private const val MARKER_AT = 10f
private const val MARKER_RADIUS = 1.05f
private const val MARKER_RING = 0.6f

// Pairs of column and row: where each finder starts, and which single cells are lit, the two dotted lines
// first and then the scatter round the marker.
private val FINDERS = intArrayOf(0, 0, 8, 0, 0, 8)
private val CODE_DOTS = intArrayOf(
    6, 0, 6, 2, 6, 4, 6, 6, 6, 8, 6, 10, 6, 12,
    0, 6, 2, 6, 4, 6, 8, 6, 10, 6, 12, 6,
    7, 7, 9, 7, 11, 7, 8, 8, 12, 8, 7, 9, 12, 10, 7, 11, 8, 12, 10, 12, 12, 12
)

// (`middleX`, `middleY`) is in the units of the glass the code lies under, which `pose` turns into places
// on screen. Every mark grows from nothing as `strength` goes from 0 to 1.
internal fun DrawScope.drawDeviceLinkCode(
    color: Color,
    pose: GlassPose,
    middleX: Float,
    middleY: Float,
    unit: Float,
    strength: Float
) {
    val finderRing = Stroke(FINDER_RING * CODE_CELL * unit * strength)
    val markerRing = Stroke(MARKER_RING * CODE_CELL * unit * strength)

    fun dot(column: Float, row: Float, radius: Float, style: DrawStyle) {
        val x = middleX + (column - (CODE_SIDE - 1) / 2f) * CODE_CELL
        val y = middleY + (row - (CODE_SIDE - 1) / 2f) * CODE_CELL

        drawCircle(
            color = color,
            radius = radius * CODE_CELL * unit * strength,
            center = Offset(pose.screenX(x, y), pose.screenY(x, y)),
            alpha = strength,
            style = style
        )
    }

    for (at in FINDERS.indices step 2) {
        val column = FINDERS[at] + FINDER_MIDDLE
        val row = FINDERS[at + 1] + FINDER_MIDDLE

        dot(column, row, FINDER_RADIUS, finderRing)
        dot(column, row, FINDER_BALL, Fill)
    }
    dot(MARKER_AT, MARKER_AT, MARKER_RADIUS, markerRing)
    dot(MARKER_AT, MARKER_AT, CODE_DOT, Fill)
    for (at in CODE_DOTS.indices step 2) {
        dot(CODE_DOTS[at].toFloat(), CODE_DOTS[at + 1].toFloat(), CODE_DOT, Fill)
    }
}
