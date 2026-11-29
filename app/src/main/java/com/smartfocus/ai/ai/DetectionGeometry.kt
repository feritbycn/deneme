package com.smartfocus.ai.ai

/** Normalized image rectangle, independent of Android. */
data class ImageBox(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val area: Float get() = (right-left).coerceAtLeast(0f)*(bottom-top).coerceAtLeast(0f)
    fun iou(other: ImageBox): Float {
        val overlap=(minOf(right,other.right)-maxOf(left,other.left)).coerceAtLeast(0f)*
            (minOf(bottom,other.bottom)-maxOf(top,other.top)).coerceAtLeast(0f)
        val union=area+other.area-overlap
        return if(union>0f) overlap/union else 0f
    }
}
object DetectionGeometry {
    fun <T> suppress(items: List<T>, score: (T)->Float, box: (T)->ImageBox, threshold: Float=.50f): List<T> {
        val kept=mutableListOf<T>()
        for(item in items.sortedByDescending(score)) if(kept.none{box(it).iou(box(item))>=threshold}) kept.add(item)
        return kept
    }
}
