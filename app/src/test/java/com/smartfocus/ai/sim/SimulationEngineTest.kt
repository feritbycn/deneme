package com.smartfocus.ai.sim
import org.junit.Test
import org.junit.Assert.*
class SimulationEngineTest {
    private val options = Options(true,1f,1f,0.7f,0.8f,0.8f,0.4f,0.18f,false)
    @Test fun staticConverges() {
        val e=SimulationEngine(); val initial=e.step(0.016f,Scenario.STATIC,options).error!!
        var last=initial; repeat(400) { last=e.step(0.016f,Scenario.STATIC,options).error!! }
        assertTrue(last < initial && last < 0.001f)
    }
    @Test fun disabledDoesNotMove() { val e=SimulationEngine(); repeat(120) { assertEquals(Point(0f,0f),e.step(0.016f,Scenario.MOVING,options.copy(enabled=false)).camera) } }
    @Test fun manualOverrides() { val e=SimulationEngine(); e.drag(0.2f,0.1f); val f=e.step(0.016f,Scenario.STATIC,options); assertNull(f.selected); assertEquals(Point(-0.2f,-0.1f),f.camera) }
    @Test fun noTargetOutsideArea() { val e=SimulationEngine(); e.drag(-2f,-2f); repeat(60) { val f=e.step(0.016f,Scenario.STATIC,options.copy(radius=0.1f)); assertNull(f.selected) } }
    @Test fun longSessionFinite() { val e=SimulationEngine(); repeat(108000) { val f=e.step(1f/60,Scenario.MIXED,options); assertTrue(f.camera.x.isFinite() && f.camera.y.isFinite()) } }
}
