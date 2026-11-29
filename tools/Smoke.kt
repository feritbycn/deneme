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
    val a=ImageBox(0f,0f,1f,1f); val b=ImageBox(.1f,.1f,.9f,.9f); val c=ImageBox(1f,0f,2f,1f)
    check(a.iou(a)==1f);check(a.iou(c)==0f);check(kotlin.math.abs(a.iou(b)-.64f)<.0001f)
    check(DetectionGeometry.suppress(listOf(b to .5f,a to .9f,c to .8f),{it.second},{it.first})==listOf(a to .9f,c to .8f))
    check(DetectionGeometry.suppress(emptyList<ImageBox>(),{1f},{it}).isEmpty())
    check(DetectionGeometry.broad(ImageBox(.02f,.04f,.98f,.96f)))
    check(!DetectionGeometry.broad(ImageBox(.35f,.01f,.65f,.99f)))
    val d=ImageBox(.2f,.2f,.4f,.8f);val e=ImageBox(.23f,.28f,.37f,.68f);val f=ImageBox(.38f,.2f,.58f,.8f)
    check(DetectionGeometry.duplicate(d,e));check(!DetectionGeometry.duplicate(d,f))
    check(DetectionGeometry.suppress(listOf(e,d,f),{if(it==d) .9f else .7f},{it})==listOf(d,f))
    check(DetectionGeometry.suppress(listOf(ImageBox(Float.NaN,0f,1f,1f),ImageBox(.5f,0f,.2f,1f)),{1f},{it}).isEmpty())
    println("PASS: 19 pure Kotlin checks (4 math; 4 RGBA; 11 detection geometry)")
}
