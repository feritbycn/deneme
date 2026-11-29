package com.smartfocus.ai.ai

import kotlin.math.abs

/** Normalized image rectangle, independent of Android. */
data class ImageBox(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width: Float get() = (right-left).coerceAtLeast(0f)
    val height: Float get() = (bottom-top).coerceAtLeast(0f)
    val area: Float get() = width*height
    val centerX: Float get() = (left+right)/2f
    val centerY: Float get() = (top+bottom)/2f
    val valid: Boolean get() = listOf(left,top,right,bottom).all{it.isFinite()} && width>0f && height>0f
    fun intersection(other: ImageBox): Float =
        (minOf(right,other.right)-maxOf(left,other.left)).coerceAtLeast(0f)*
        (minOf(bottom,other.bottom)-maxOf(top,other.top)).coerceAtLeast(0f)
    fun iou(other: ImageBox): Float {
        val overlap=intersection(other)
        val union=area+other.area-overlap
        return if(union>0f) overlap/union else 0f
    }
    fun containment(other: ImageBox): Float {
        val smaller=minOf(area,other.area)
        return if(smaller>0f) intersection(other)/smaller else 0f
    }
}
object DetectionGeometry {
    /** Near-full-frame proposals are ambiguous, not reliable individual counts.
     * Do not reject a close-up on height alone. */
    fun broad(box: ImageBox): Boolean = box.width>=.85f && box.height>=.75f
    fun duplicate(a: ImageBox,b: ImageBox,threshold: Float=.45f): Boolean {
        if(!a.valid || !b.valid) return false
        if(a.iou(b)>=threshold) return true
        val similarArea=minOf(a.area,b.area)/maxOf(a.area,b.area)>=.35f
        val aligned=abs(a.centerX-b.centerX)<=.28f*maxOf(a.width,b.width) &&
            abs(a.centerY-b.centerY)<=.28f*maxOf(a.height,b.height)
        return similarArea && aligned && a.containment(b)>=.82f
    }
    fun <T> suppress(items: List<T>, score: (T)->Float, box: (T)->ImageBox, threshold: Float=.45f): List<T> {
        val kept=mutableListOf<T>()
        for(item in items.filter{box(it).valid && score(it).isFinite()}.sortedByDescending(score))
            if(kept.none{duplicate(box(it),box(item),threshold)}) kept.add(item)
        return kept
    }
}
