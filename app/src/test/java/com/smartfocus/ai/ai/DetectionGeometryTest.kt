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
}
