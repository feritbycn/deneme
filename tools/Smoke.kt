import com.smartfocus.ai.sim.*
fun main() {
    val o=Options(true,1f,1f,0.7f,0.8f,0.8f,0.4f,0.18f,false)
    val e=SimulationEngine(); val start=e.step(0.016f,Scenario.STATIC,o).error!!
    var end=start; repeat(400){end=e.step(0.016f,Scenario.STATIC,o).error!!}; check(end<0.001f && end<start); println("PASS static convergence")
    e.reset(); repeat(120){check(e.step(0.016f,Scenario.MOVING,o.copy(enabled=false)).camera==Point(0f,0f))}; println("PASS disabled")
    e.drag(0.2f,0.1f); val manual=e.step(0.016f,Scenario.STATIC,o); check(manual.selected==null && manual.camera==Point(-0.2f,-0.1f)); println("PASS manual override")
    e.reset(); e.drag(-2f,-2f); repeat(60){check(e.step(0.016f,Scenario.STATIC,o.copy(radius=0.1f)).selected==null)}; println("PASS no target")
    e.reset(); repeat(108000){val f=e.step(1f/60,Scenario.MIXED,o); check(f.camera.x.isFinite()&&f.camera.y.isFinite())}; println("PASS 108000 simulated steps (30 minutes at 60 steps/s; not device runtime)")
}
