package com.smartfocus.ai.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.os.SystemClock
import com.smartfocus.ai.model.FocusConfig
import org.tensorflow.lite.DataType
import org.tensorflow.lite.Interpreter
import org.tensorflow.lite.gpu.GpuDelegate
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel
import kotlin.math.hypot
import kotlin.math.min

/** SSD MobileNet COCO model. Construct, run and close on the same worker thread. */
class ObjectDetectorHelper(context: Context, useGpu: Boolean = false) : AutoCloseable {
    private val interpreter: Interpreter
    private var gpuDelegate: GpuDelegate? = null
    private val side = 300
    private val scaled = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
    private val canvas = Canvas(scaled)
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val pixels = IntArray(side * side)
    private val input = ByteBuffer.allocateDirect(side * side * 3).order(ByteOrder.nativeOrder())
    private val boxes = Array(1) { Array(10) { FloatArray(4) } }
    private val classes = Array(1) { FloatArray(10) }
    private val scores = Array(1) { FloatArray(10) }
    private val count = FloatArray(1)

    init {
        val mapped = context.assets.openFd("detect.tflite").use { fd ->
            FileInputStream(fd.fileDescriptor).use { stream ->
                stream.channel.map(FileChannel.MapMode.READ_ONLY, fd.startOffset, fd.declaredLength)
            }
        }
        val options=Interpreter.Options().setNumThreads(3)
        try {
            if(useGpu) { gpuDelegate=GpuDelegate(); options.addDelegate(gpuDelegate!!) }
            interpreter = Interpreter(mapped,options)
        } catch(e: Throwable) { gpuDelegate?.close(); scaled.recycle(); throw e }
        try {
            require(interpreter.getInputTensor(0).shape().contentEquals(intArrayOf(1, 300, 300, 3)))
            require(interpreter.getInputTensor(0).dataType() == DataType.UINT8)
            require(interpreter.outputTensorCount == 4)
            require(interpreter.getOutputTensor(0).shape().contentEquals(intArrayOf(1, 10, 4)))
            require(interpreter.getOutputTensor(1).shape().contentEquals(intArrayOf(1, 10)))
            require(interpreter.getOutputTensor(2).shape().contentEquals(intArrayOf(1, 10)))
            require(interpreter.getOutputTensor(3).shape().contentEquals(intArrayOf(1)))
        } catch (e: Throwable) { interpreter.close(); gpuDelegate?.close(); scaled.recycle(); throw e }
    }

    private var rawSummary = ""
    val delegateName: String get() = if(gpuDelegate!=null) "GPU delegate (kısmi olabilir)" else "CPU"
    // The photo and capture paths deliberately share the identical full-frame preprocessing.
    fun detectPhoto(frame: Bitmap, config: FocusConfig): DetectionResult = detect(frame,config)
    fun detect(frame: Bitmap, config: FocusConfig): DetectionResult {
        val start=SystemClock.elapsedRealtime()
        val results=infer(frame,Rect(0,0,frame.width,frame.height),config)
        return DetectionResult(results,SystemClock.elapsedRealtime()-start,rawSummary)
    }

    private fun infer(frame: Bitmap, region: Rect, config: FocusConfig): List<DetectedCharacter> {
        val ratio = min(side.toFloat() / region.width(), side.toFloat() / region.height())
        val dw = region.width() * ratio
        val dh = region.height() * ratio
        val padX = (side - dw) / 2f
        val padY = (side - dh) / 2f
        canvas.drawColor(Color.BLACK)
        canvas.drawBitmap(frame, region, RectF(padX, padY, padX+dw, padY+dh), paint)
        scaled.getPixels(pixels, 0, side, 0, 0, side, side)
        input.clear()
        for (p in pixels) {
            input.put((p shr 16).toByte()); input.put((p shr 8).toByte()); input.put(p.toByte())
        }
        input.rewind()
        interpreter.runForMultipleInputsOutputs(arrayOf(input), mapOf<Int, Any>(0 to boxes, 1 to classes, 2 to scores, 3 to count))
        val n = if(count[0].isFinite()) count[0].toInt().coerceIn(0,10) else 0
        rawSummary = "Ham çıktı: $n • " + (0 until n).joinToString(" | ") { i ->
            "sınıf ${classes[0][i]}: ${if(scores[0][i].isFinite()) (scores[0][i]*100).toInt() else 0}%"
        }
        val result = ArrayList<DetectedCharacter>()
        var broadRejected = 0
        var invalidRejected = 0
        fun fx(x: Float) = ((region.left+(x*side-padX)/ratio)/frame.width).coerceIn(0f,1f)
        fun fy(y: Float) = ((region.top+(y*side-padY)/ratio)/frame.height).coerceIn(0f,1f)
        for (i in 0 until n) {
            val score = scores[0][i]
            if (!score.isFinite() || score < config.confidenceThreshold || !classes[0][i].isFinite() || classes[0][i].toInt() != 0) continue
            val b = boxes[0][i]
            if (b.any { !it.isFinite() }) { invalidRejected++; continue }
            val rect = RectF(fx(b[1]), fy(b[0]), fx(b[3]), fy(b[2]))
            if (rect.width() < .008f || rect.height() < .015f) { invalidRejected++; continue }
            val geometry = ImageBox(rect.left, rect.top, rect.right, rect.bottom)
            if (DetectionGeometry.broad(geometry)) { broadRejected++; continue }
            val x = rect.centerX()
            val y = rect.top + rect.height()*config.focusZone.verticalRatio
            val d = hypot(x-.5f, y-.5f)
            result.add(DetectedCharacter(rect, score, x, y, d))
        }
        val unique=DetectionGeometry.suppress(result,{it.confidence},{d->
            val r=d.boundingBox; ImageBox(r.left,r.top,r.right,r.bottom)
        })
        rawSummary += "\nKişi adayları: ${result.size+broadRejected+invalidRejected} • Çok geniş/belirsiz: $broadRejected • Geçersiz: $invalidRejected • Tekrar: ${result.size-unique.size} • Kalan kutu: ${unique.size} • Eşik: ${(config.confidenceThreshold*100).toInt()}%"
        return unique
    }

    override fun close() { try { interpreter.close() } finally { try { gpuDelegate?.close() } finally { scaled.recycle() } } }
}

data class DetectedCharacter(val boundingBox: RectF, val confidence: Float, val focusPointX: Float, val focusPointY: Float, val distanceToCenter: Float)
data class DetectionResult(val candidates: List<DetectedCharacter>, val elapsedMs: Long, val rawSummary: String = "")
