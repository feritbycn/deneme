package com.smartfocus.ai.sim

import kotlin.math.*

data class Point(val x: Float, val y: Float) {
    operator fun plus(other: Point) = Point(x + other.x, y + other.y)
    operator fun minus(other: Point) = Point(x - other.x, y - other.y)
    operator fun times(scale: Float) = Point(x * scale, y * scale)
    fun length() = hypot(x, y)
}
data class Marker(val id: Int, val position: Point, val size: Float)
data class Frame(val markers: List<Marker>, val camera: Point, val selected: Int?, val error: Float?)
enum class Scenario(val title: String) { STATIC("Sabit"), MOVING("Hareketli"), MIXED("Farklı uzaklıklar") }
data class Options(val enabled: Boolean, val horizontal: Float, val vertical: Float, val speed: Float, val strength: Float, val radius: Float, val smoothing: Float, val zone: Float, val auto: Boolean)

class SimulationEngine {
    private var elapsed = 0f
    private var camera = Point(0f,0f)
    private var selected: Int? = null
    private var manual = 0f
    fun reset() { elapsed = 0f; camera = Point(0f,0f); selected = null; manual = 0f }
    fun drag(dx: Float, dy: Float) { camera = Point((camera.x - dx).coerceIn(-2f,2f), (camera.y - dy).coerceIn(-2f,2f)); manual = 0.4f; selected = null }
    fun step(seconds: Float, scenario: Scenario, options: Options): Frame {
        val dt = seconds.coerceIn(0f,0.1f)
        elapsed += dt
        manual = (manual-dt).coerceAtLeast(0f)
        val moving = scenario != Scenario.STATIC
        val markers = (0..2).map { i ->
            val phase = elapsed*(0.7f+i*0.18f)+i*1.8f
            val x = (i-1)*0.48f + if (moving) sin(phase)*0.24f else 0f
            val y = if (moving) cos(phase*0.8f)*0.17f else (i-1)*0.10f
            Marker(i+1, Point(x,y), if (scenario == Scenario.MIXED) 0.12f+i*0.09f else 0.20f)
        }
        val available = markers.filter { (it.position-camera).length() <= options.radius }
        val target = if (options.enabled && manual <= 0f) {
            if (!options.auto) available.firstOrNull { it.id == selected } ?: available.minByOrNull { (it.position-camera).length() }
            else available.minByOrNull { (it.position-camera).length() }
        } else null
        selected = target?.id
        val destination = target?.let { it.position + Point(0f, (options.zone-0.5f)*it.size) }
        if (destination != null) {
            val delta = destination-camera
            val gain = (options.speed*options.strength*(1f-options.smoothing*0.7f)*8f).coerceIn(0.05f,12f)
            val alpha = 1f-exp(-gain*dt)
            camera += Point(delta.x*(alpha*options.horizontal).coerceIn(0f,1f), delta.y*(alpha*options.vertical).coerceIn(0f,1f))
        }
        return Frame(markers, camera, selected, destination?.let { (it-camera).length() })
    }
}
