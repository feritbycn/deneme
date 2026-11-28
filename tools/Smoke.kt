import com.smartfocus.ai.ai.*
fun main(){val m=FocusMath();check(m.correction(Point(.5f,.5f),1f,1f,1f,1f)==Point(0f,0f));check(m.correction(Point(1f,0f),3f,3f,1f,1f)==Point(.2f,-.2f));m.smooth(Point(.5f,.5f),.5f);check(kotlin.math.abs(m.smooth(Point(.6f,.6f),.5f).x-.55f)<.0001f);m.reset();check(m.smooth(Point(.4f,.4f),.9f)==Point(.4f,.4f));println("PASS 4 pure Kotlin checks")}
