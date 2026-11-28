package com.smartfocus.ai.ai
import org.junit.Assert.*
import org.junit.Test
class FocusMathTest {
    @Test fun centerIsZero(){assertEquals(Point(0f,0f),FocusMath().correction(Point(.5f,.5f),1f,1f,1f,1f))}
    @Test fun correctionIsBounded(){assertEquals(Point(.2f,-.2f),FocusMath().correction(Point(1f,0f),3f,3f,1f,1f))}
    @Test fun resetClearsPrevious(){val m=FocusMath();m.smooth(Point(.4f,.4f),.9f);m.reset();assertEquals(Point(.5f,.5f),m.smooth(Point(.5f,.5f),.9f))}
    @Test fun smoothingMovesTowards(){val m=FocusMath();m.smooth(Point(.5f,.5f),.5f);assertEquals(.55f,m.smooth(Point(.6f,.6f),.5f).x,.0001f)}
}
