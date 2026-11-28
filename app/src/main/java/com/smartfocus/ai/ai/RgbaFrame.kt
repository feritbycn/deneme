package com.smartfocus.ai.ai

import java.nio.ByteBuffer

/** Converts packed or row-padded RGBA_8888 into Android ARGB color integers. */
object RgbaFrame {
    fun copy(source: ByteBuffer, width: Int, height: Int, rowStride: Int, pixelStride: Int, output: IntArray) {
        require(width > 0 && height > 0 && pixelStride >= 4 && rowStride.toLong() >= width.toLong()*pixelStride)
        require(output.size.toLong() >= width.toLong()*height)
        val start = source.position()
        val last = start.toLong() + (height-1L)*rowStride + (width-1L)*pixelStride + 4
        require(last <= source.limit()) { "Eksik RGBA kare: $last / ${source.limit()}" }
        for (y in 0 until height) {
            var at = start + y*rowStride
            var out = y*width
            for (x in 0 until width) {
                val r = source.get(at).toInt() and 255
                val g = source.get(at+1).toInt() and 255
                val b = source.get(at+2).toInt() and 255
                val a = source.get(at+3).toInt() and 255
                output[out++] = (a shl 24) or (r shl 16) or (g shl 8) or b
                at += pixelStride
            }
        }
    }
}
