package com.smartfocus.ai.ai
import org.junit.Test
import org.junit.Assert.*
class DetectionGeometryTest {
    @Test fun identicalAndSeparate() {
        val a=ImageBox(0f,0f,1f,1f)
        assertEquals(1f,a.iou(a),0.0001f)
        assertEquals(0f,a.iou(ImageBox(1f,0f,2f,1f)),0.0001f)
    }
    @Test fun keepHighestAndSeparate() {
        val a=ImageBox(0f,0f,1f,1f); val b=ImageBox(.1f,.1f,.9f,.9f); val c=ImageBox(1f,0f,2f,1f)
        assertEquals(listOf(a to .9f,c to .8f),DetectionGeometry.suppress(listOf(b to .5f,a to .9f,c to .8f),{it.second},{it.first}))
    }
    @Test fun empty() { assertTrue(DetectionGeometry.suppress(emptyList<ImageBox>(),{1f},{it}).isEmpty()) }
    @Test fun broadAmbiguousButNotTallPortrait() {
        assertTrue(DetectionGeometry.broad(ImageBox(.02f,.04f,.98f,.96f)))
        assertFalse(DetectionGeometry.broad(ImageBox(.35f,.01f,.65f,.99f)))
    }
    @Test fun nestedDuplicateAndAdjacentPeople() {
        val a=ImageBox(.2f,.2f,.4f,.8f)
        val b=ImageBox(.23f,.28f,.37f,.68f)
        val c=ImageBox(.38f,.2f,.58f,.8f)
        assertTrue(DetectionGeometry.duplicate(a,b))
        assertFalse(DetectionGeometry.duplicate(a,c))
        assertEquals(listOf(a,c),DetectionGeometry.suppress(listOf(b,a,c),{if(it==a) .9f else .7f},{it}))
    }
    @Test fun badBoxesIgnored() {
        assertTrue(DetectionGeometry.suppress(listOf(ImageBox(Float.NaN,0f,1f,1f),ImageBox(.5f,0f,.2f,1f)),{1f},{it}).isEmpty())
    }
}
