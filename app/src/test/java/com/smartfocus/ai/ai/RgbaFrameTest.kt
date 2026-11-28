package com.smartfocus.ai.ai

import java.nio.ByteBuffer
import org.junit.Assert.assertArrayEquals
import org.junit.Test

class RgbaFrameTest {
    @Test fun packedColors() {
        val output=IntArray(2)
        RgbaFrame.copy(ByteBuffer.wrap(byteArrayOf(-1,0,0,-1,0,-1,0,-1)),2,1,8,4,output)
        assertArrayEquals(intArrayOf(0xffff0000.toInt(),0xff00ff00.toInt()),output)
    }
    @Test fun paddedRowsWithoutFinalPadding() {
        val output=IntArray(2)
        RgbaFrame.copy(ByteBuffer.wrap(byteArrayOf(0,0,-1,-1,99,99,99,99,-1,-1,-1,-1)),1,2,8,4,output)
        assertArrayEquals(intArrayOf(0xff0000ff.toInt(),0xffffffff.toInt()),output)
    }
    @Test fun nonzeroBufferOffset() {
        val buffer=ByteBuffer.wrap(byteArrayOf(99,1,2,3,4)).apply{position(1)}
        val output=IntArray(1)
        RgbaFrame.copy(buffer,1,1,4,4,output)
        assertArrayEquals(intArrayOf(0x04010203),output)
    }
    @Test(expected=IllegalArgumentException::class) fun truncatedFrame() {
        RgbaFrame.copy(ByteBuffer.allocate(3),1,1,4,4,IntArray(1))
    }
}
