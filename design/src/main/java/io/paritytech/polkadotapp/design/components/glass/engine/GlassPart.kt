package io.paritytech.polkadotapp.design.components.glass.engine

import kotlin.math.hypot

internal const val GLASS_PART_ARC = -1f

// One piece of a glass figure, in the figure's own units and measured from its middle: a box `halfWidth` by
// `halfHeight` with rounded corners, turned by `turn` radians (clockwise on screen).
//
// `hollow` runs from 0, solid, toward 1, a hole that leaves no wall. `cutAt` slices it straight across: only
// what lies less than that far from its middle, in the direction `cutTurn` points, is kept. `reach` is how
// far apart this part and the ones before it still melt into one outline.
internal class GlassPart(
    val x: Float,
    val y: Float,
    val turn: Float,
    val halfWidth: Float,
    val halfHeight: Float,
    val corner: Float,
    val hollow: Float,
    val cutTurn: Float,
    val cutAt: Float,
    val reach: Float
)

internal fun glassBox(
    x: Float,
    y: Float,
    halfWidth: Float,
    halfHeight: Float,
    corner: Float,
    turn: Float,
    reach: Float
) = GlassPart(
    x = x,
    y = y,
    turn = turn,
    halfWidth = halfWidth,
    halfHeight = halfHeight,
    corner = corner,
    hollow = 0f,
    cutTurn = 0f,
    cutAt = hypot(halfWidth, halfHeight),
    reach = reach
)

// A band `wall` thick with round ends, bent about (`x`, `y`) so that its middle line runs `radius` out and
// `sweep` radians to either side of straight up. With no sweep it is a disc, and at half a turn each way its
// ends meet and it is a ring. A part stays an arc or a box: it cannot flow from one into the other.
internal fun glassArc(x: Float, y: Float, radius: Float, wall: Float, sweep: Float, turn: Float, reach: Float) = GlassPart(
    x = x,
    y = y,
    turn = turn,
    halfWidth = radius,
    halfHeight = wall / 2f,
    corner = GLASS_PART_ARC,
    hollow = 0f,
    cutTurn = sweep,
    cutAt = 0f,
    reach = reach
)
