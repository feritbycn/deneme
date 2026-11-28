import com.smartfocus.ai.ai.*
import java.nio.ByteBuffer
fun main(){
    val m=FocusMath()
    check(m.correction(Point(.5f,.5f),1f,1f,1f,1f)==Point(0f,0f))
    check(m.correction(Point(1f,0f),3f,3f,1f,1f)==Point(.2f,-.2f))
    m.smooth(Point(.5f,.5f),.5f);check(kotlin.math.abs(m.smooth(Point(.6f,.6f),.5f).x-.55f)<.0001f)
    m.reset();check(m.smooth(Point(.4f,.4f),.9f)==Point(.4f,.4f))
    val out=IntArray(2)
    RgbaFrame.copy(ByteBuffer.wrap(byteArrayOf(-1,0,0,-1,0,-1,0,-1)),2,1,8,4,out)
    check(out.contentEquals(intArrayOf(0xffff0000.toInt(),0xff00ff00.toInt())))
    RgbaFrame.copy(ByteBuffer.wrap(byteArrayOf(0,0,-1,-1,99,99,99,99,-1,-1,-1,-1)),1,2,8,4,out)
    check(out.contentEquals(intArrayOf(0xff0000ff.toInt(),0xffffffff.toInt())))
    val offset=ByteBuffer.wrap(byteArrayOf(99,1,2,3,4)).apply{position(1)}
    RgbaFrame.copy(offset,1,1,4,4,out); check(out[0]==0x04010203)
    check(runCatching{RgbaFrame.copy(ByteBuffer.allocate(3),1,1,4,4,out)}.exceptionOrNull() is IllegalArgumentException)
    println("PASS: 8 pure Kotlin checks (4 existing math; 4 RGBA stride/color/offset/length)")
}
