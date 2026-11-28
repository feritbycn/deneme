package com.smartfocus.ai.service

import android.app.Activity
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.SystemClock
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import com.smartfocus.ai.MainActivity
import com.smartfocus.ai.ai.FocusMath
import com.smartfocus.ai.ai.ObjectDetectorHelper
import com.smartfocus.ai.ai.Point
import com.smartfocus.ai.model.FocusRepository
import com.smartfocus.ai.model.TrackingTelemetry
import kotlin.math.max
import kotlin.math.roundToInt

class ScreenCaptureService : Service() {
    companion object { const val STOP = "com.smartfocus.ai.STOP_CAPTURE" }
    private lateinit var worker: HandlerThread
    private lateinit var handler: Handler
    private var projection: MediaProjection? = null
    private var display: VirtualDisplay? = null
    private var reader: ImageReader? = null
    private var detector: ObjectDetectorHelper? = null
    private var bitmap: Bitmap? = null
    private var rowBuffer: java.nio.ByteBuffer? = null
    private val math = FocusMath()
    private var previous: Point? = null
    private var lastFrame = 0L
    private var fpsStart = 0L
    private var frames = 0
    private var fps = 0f
    @Volatile private var closing = false
    private val callback = object : MediaProjection.Callback() {
        override fun onStop() { stopSelf() }
        override fun onCapturedContentResize(width: Int, height: Int) {
            if (!closing && width > 0 && height > 0) try { resize(width,height) }
            catch (e: Exception) { fail(e) }
        }
    }
    override fun onCreate() {
        super.onCreate()
        worker = HandlerThread("FocusVision").apply { start() }
        handler = Handler(worker.looper)
    }
    @Suppress("DEPRECATION")
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == STOP) { stopSelf(); return START_NOT_STICKY }
        val result = intent?.getIntExtra("RESULT_CODE", Activity.RESULT_CANCELED) ?: Activity.RESULT_CANCELED
        val data = if (Build.VERSION.SDK_INT >= 33) intent?.getParcelableExtra("DATA", Intent::class.java) else intent?.getParcelableExtra<Intent>("DATA")
        if (result != Activity.RESULT_OK || data == null) { stopSelf(); return START_NOT_STICKY }
        if (projection != null) return START_NOT_STICKY
        try {
            notification()
            projection = getSystemService(MediaProjectionManager::class.java).getMediaProjection(result,data)
            projection!!.registerCallback(callback,handler)
            val wm = getSystemService(WindowManager::class.java)
            val metrics = android.util.DisplayMetrics()
            wm.defaultDisplay.getRealMetrics(metrics)
            val w=metrics.widthPixels; val h=metrics.heightPixels
            handler.post {
                try {
                    if(closing)return@post
                    detector = ObjectDetectorHelper(this)
                    resize(w,h)
                    FocusRepository.updateTelemetry(TrackingTelemetry(status="Ekran yakalama hazır",captured=true,activeDelegate="CPU"))
                } catch (e: Throwable) { fail(e) }
            }
        } catch (e: Exception) { fail(e) }
        return START_NOT_STICKY
    }
    private fun resize(w: Int,h: Int) {
        val scale = minOf(1f, 1280f/max(w,h))
        val width = (w*scale).roundToInt().coerceAtLeast(2)
        val height = (h*scale).roundToInt().coerceAtLeast(2)
        if (reader?.width==width && reader?.height==height) return
        val newReader = ImageReader.newInstance(width,height,PixelFormat.RGBA_8888,2)
        val density = resources.displayMetrics.densityDpi
        try {
            if (display == null) display = projection!!.createVirtualDisplay("FocusVision",width,height,density,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,newReader.surface,null,handler)
            else { display!!.resize(width,height,density); display!!.surface = newReader.surface }
        } catch (e: Exception) { newReader.close(); throw e }
        reader?.setOnImageAvailableListener(null,null); reader?.close()
        reader=newReader
        bitmap?.recycle(); bitmap=null; rowBuffer=null
        math.reset(); previous=null
        newReader.setOnImageAvailableListener({ r ->
            val image = try { r.acquireLatestImage() } catch (_: Exception) { null } ?: return@setOnImageAvailableListener
            try {
                if (closing || reader !== r) return@setOnImageAvailableListener
                val cfg=FocusRepository.config.value
                val now=SystemClock.elapsedRealtime()
                if (now-lastFrame < 1000L/cfg.powerMode.targetFps) return@setOnImageAvailableListener
                lastFrame=now
                if (!cfg.isEnabled) {
                    previous=null; math.reset(); frames=0; fpsStart=0; fps=0f
                    FocusRepository.updateTelemetry(TrackingTelemetry(status="Analiz duraklatıldı",captured=true,activeDelegate="CPU"))
                    return@setOnImageAvailableListener
                }
                val plane=image.planes[0]
                require(plane.pixelStride==4)
                val paddedWidth=plane.rowStride/plane.pixelStride
                var bmp=bitmap
                if (bmp==null || bmp.width!=paddedWidth || bmp.height!=height) {
                    bmp?.recycle(); bmp=Bitmap.createBitmap(paddedWidth,height,Bitmap.Config.ARGB_8888); bitmap=bmp
                }
                plane.buffer.rewind()
                if(plane.buffer.remaining()>=bmp.byteCount) bmp.copyPixelsFromBuffer(plane.buffer)
                else {
                    var tmp=rowBuffer
                    if(tmp==null || tmp.capacity()<bmp.byteCount){tmp=java.nio.ByteBuffer.allocateDirect(bmp.byteCount);rowBuffer=tmp}
                    tmp.clear();tmp.put(plane.buffer);tmp.position(0);tmp.limit(bmp.byteCount);bmp.copyPixelsFromBuffer(tmp)
                }
                val cropped = if(paddedWidth==width) bmp else Bitmap.createBitmap(bmp,0,0,width,height)
                try { analyze(cropped) } finally { if(cropped!==bmp) cropped.recycle() }
            } catch (e: Throwable) { fail(e) } finally { image.close() }
        },handler)
    }
    private fun analyze(frame: Bitmap) {
        val cfg=FocusRepository.config.value
        val result=detector!!.detect(frame,cfg)
        val now=SystemClock.elapsedRealtime()
        if(fpsStart==0L) fpsStart=now
        frames++
        if(now-fpsStart>=1000) { fps=frames*1000f/(now-fpsStart); frames=0; fpsStart=now }
        val target = if(cfg.autoTargetSelection) result.candidates.minByOrNull { it.distanceToCenter }
        else {
            val p=previous
            if(p==null) result.candidates.maxByOrNull { it.confidence }
            else result.candidates.minByOrNull { kotlin.math.hypot(it.focusPointX-p.x,it.focusPointY-p.y) }
        }
        if(target==null) {
            previous=null; math.reset()
            FocusRepository.updateTelemetry(TrackingTelemetry(status="Karakter bulunamadı",captured=true,framesPerSecond=fps,inferenceTimeMs=result.elapsedMs,activeDelegate="CPU"))
            return
        }
        val p=Point(target.focusPointX,target.focusPointY); previous=p
        val smooth=math.smooth(p,cfg.motionSmoothing)
        val delta=math.correction(smooth,cfg.horizontalSensitivity,cfg.verticalSensitivity,cfg.focusStrength,cfg.trackingSpeed)
        val control=FocusAccessibilityService.instance
        val status=when {
            !cfg.automaticControl -> "Karakter algılandı • analiz modu"
            control==null -> "Erişilebilirlik izni yok"
            cfg.allowedPackage.isBlank() -> "Uygulama paketi seçilmedi"
            else -> control.requestAdjustment(delta.x,delta.y,cfg.allowedPackage)
        }
        FocusRepository.updateTelemetry(TrackingTelemetry(detectedCount=result.candidates.size,status=status,captured=true,
            framesPerSecond=fps,confidence=target.confidence,isLocked=true,targetX=smooth.x,targetY=smooth.y,
            deltaX=delta.x,deltaY=delta.y,inferenceTimeMs=result.elapsedMs,activeDelegate="CPU"))
    }
    private fun notification() {
        val channel="focus_capture"
        getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel(channel,"Smart Focus ekran analizi",NotificationManager.IMPORTANCE_LOW))
        val stop=PendingIntent.getService(this,12,Intent(this,ScreenCaptureService::class.java).setAction(STOP),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val open=PendingIntent.getActivity(this,13,Intent(this,MainActivity::class.java),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n=NotificationCompat.Builder(this,channel).setSmallIcon(android.R.drawable.ic_menu_camera).setContentTitle("Smart Focus ekran analizi").setContentText("İzinli ekran yakalama etkin").setOngoing(true).setContentIntent(open).addAction(0,"Durdur",stop).build()
        startForeground(101,n,ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
    }
    private fun fail(e: Throwable) {
        android.util.Log.e("SmartFocus","Capture failed",e)
        FocusRepository.updateTelemetry(TrackingTelemetry(status="Hata: ${e.message ?: e.javaClass.simpleName}"))
        stopSelf()
    }
    override fun onDestroy() {
        closing=true
        FocusRepository.updateConfig { it.copy(isEnabled=false,automaticControl=false) }
        handler.post {
            reader?.setOnImageAvailableListener(null,null); display?.release(); reader?.close()
            projection?.unregisterCallback(callback); projection?.stop(); detector?.close(); bitmap?.recycle()
            display=null; reader=null; projection=null; detector=null; bitmap=null
            worker.quitSafely()
        }
        if (!FocusRepository.telemetry.value.status.startsWith("Hata:")) FocusRepository.updateTelemetry(TrackingTelemetry(status="Ekran analizi durdu"))
        super.onDestroy()
    }
    override fun onBind(intent: Intent?): IBinder?=null
}
