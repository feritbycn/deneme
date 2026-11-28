package com.smartfocus.ai.ai

import kotlin.math.hypot

data class Point(val x: Float, val y: Float)

/** Pure, bounded correction calculation. No prediction when detections disappear. */
class FocusMath {
    private var last: Point? = null
    fun reset() { last = null }
    fun smooth(target: Point, smoothing: Float): Point {
        val previous = last
        val alpha = (1f-smoothing).coerceIn(.05f,1f)
        val next = if (previous == null || hypot(target.x-previous.x,target.y-previous.y)>.18f) target
        else Point(previous.x + (target.x-previous.x)*alpha, previous.y+(target.y-previous.y)*alpha)
        last = next
        return next
    }
    fun correction(p: Point, horizontal: Float, vertical: Float, strength: Float, speed: Float): Point = Point(
        ((p.x-.5f)*horizontal*strength*speed).coerceIn(-.2f,.2f),
        ((p.y-.5f)*vertical*strength*speed).coerceIn(-.2f,.2f)
    )
}
