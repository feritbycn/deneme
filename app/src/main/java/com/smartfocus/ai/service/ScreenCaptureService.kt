package com.smartfocus.ai.service

import android.app.Activity
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.res.Configuration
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
import com.smartfocus.ai.ai.RgbaFrame
import com.smartfocus.ai.model.CapturePhase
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
    private var backend = "CPU"
    private var analyzedFrames = 0L
    private var wasDashboard = false
    private fun openDetector() {
        if(FocusRepository.config.value.preferGpu) {
            try { detector=ObjectDetectorHelper(this,true); backend=detector!!.delegateName; return }
            catch(e: Exception) { backend="CPU (GPU başlatılamadı: ${e.javaClass.simpleName})" }
            catch(e: LinkageError) { backend="CPU (GPU kitaplığı yok)" }
        } else backend="CPU"
        detector=ObjectDetectorHelper(this)
    }
    private fun infer(frame: Bitmap, cfg: com.smartfocus.ai.model.FocusConfig): com.smartfocus.ai.ai.DetectionResult {
        try { return detector!!.detect(frame,cfg) }
        catch(e: Exception) { if(!backend.startsWith("GPU")) throw e; switchToCpu(e) }
        catch(e: LinkageError) { if(!backend.startsWith("GPU")) throw e; switchToCpu(e) }
        return detector!!.detect(frame,cfg)
    }
    private fun switchToCpu(e: Throwable) {
        runCatching { detector?.close() }; detector=null
        backend="CPU (GPU analiz hatası: ${e.javaClass.simpleName})"
        detector=ObjectDetectorHelper(this)
    }
    private var bitmap: Bitmap? = null
    private var rgbaPixels: IntArray? = null
    private var lastPreview = 0L
    private var startedAt = 0L
    @Volatile private var failure: String? = null
    private var receivedFrames = 0L
    private var lastReceived = 0L
    private val watchdog = object : Runnable {
        override fun run() {
            if (closing) return
            val now = SystemClock.elapsedRealtime()
            if (!FocusRepository.dashboardVisible && FocusRepository.config.value.isEnabled && now - maxOf(lastReceived, startedAt) > 3500) {
                FocusRepository.updateDiagnostics { it.copy(message="Yeni kare gelmiyor; son dış sonuç korunuyor. Ekran değişmemiş veya paylaşım durmuş olabilir") }
                FocusRepository.updateTelemetry(FocusRepository.telemetry.value.copy(status="Yeni kare bekleniyor • son sonuç",framesPerSecond=0f,isLocked=false,deltaX=0f,deltaY=0f))
            }
            handler.postDelayed(this,1000)
        }
    }
    private val math = FocusMath()
    private var previous: Point? = null
    private var lastFrame = 0L
    private var fpsStart = 0L
    private var frames = 0
    private var fps = 0f
    @Volatile private var closing = false
    private val callback = object : MediaProjection.Callback() {
        override fun onStop() { if (!closing) { failure = "Ekran paylaşımı Android tarafından sonlandırıldı"; stopSelf() } }
        override fun onCapturedContentResize(width: Int, height: Int) {
            if (!closing && detector != null && width > 0 && height > 0) try { resize(width,height) }
            catch (e: Exception) { fail(e) }
        }
    }
    override fun onCreate() {
        super.onCreate()
        FocusRepository.initialize(applicationContext)
        worker = HandlerThread("FocusVision").apply { start() }
        handler = Handler(worker.looper)
    }
    @Suppress("DEPRECATION")
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == STOP) { FocusRepository.resetDiagnostics(CapturePhase.STOPPING,"Durduruluyor"); stopSelf(); return START_NOT_STICKY }
        val result = intent?.getIntExtra("RESULT_CODE", Activity.RESULT_CANCELED) ?: Activity.RESULT_CANCELED
        val data = if (Build.VERSION.SDK_INT >= 33) intent?.getParcelableExtra("DATA", Intent::class.java) else intent?.getParcelableExtra<Intent>("DATA")
        if (result != Activity.RESULT_OK || data == null) { failure="Geçerli ekran paylaşımı izni yok"; stopSelf(); return START_NOT_STICKY }
        if (projection != null) return START_NOT_STICKY
        try {
            FocusRepository.resetDiagnostics(CapturePhase.STARTING,"Model yükleniyor")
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
                    openDetector()
                    resize(w,h)
                    if(closing)return@post
                    startedAt=SystemClock.elapsedRealtime()
                    FocusRepository.updateDiagnostics { it.copy(phase=CapturePhase.RUNNING,message="İlk kare bekleniyor",captureWidth=reader?.width ?: 0,captureHeight=reader?.height ?: 0) }
                    handler.postDelayed(watchdog,1000)
                    FocusRepository.updateTelemetry(TrackingTelemetry(status="Ekran yakalama hazır",captured=true,activeDelegate=backend))
                } catch (e: Throwable) { fail(e) }
            }
        } catch (e: Exception) { fail(e) }
        return START_NOT_STICKY
    }
    @Suppress("DEPRECATION")
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if(Build.VERSION.SDK_INT>=34 || closing) return
        val metrics=android.util.DisplayMetrics()
        getSystemService(WindowManager::class.java).defaultDisplay.getRealMetrics(metrics)
        handler.post { if(!closing && detector!=null) try { resize(metrics.widthPixels,metrics.heightPixels) } catch(e: Exception) { fail(e) } }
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
        bitmap?.recycle(); bitmap=null; rgbaPixels=null
        math.reset(); previous=null
        FocusRepository.updateDiagnostics { it.copy(captureWidth=width,captureHeight=height) }
        newReader.setOnImageAvailableListener({ r ->
            val image = try { r.acquireLatestImage() } catch (_: Exception) { null } ?: return@setOnImageAvailableListener
            try {
                if (closing || reader !== r) return@setOnImageAvailableListener
                val cfg=FocusRepository.config.value
                val now=SystemClock.elapsedRealtime()
                lastReceived=now; receivedFrames++
                // Returning to the dashboard must not overwrite the last external test frame.
                if (FocusRepository.dashboardVisible) {
                    if(!wasDashboard){ wasDashboard=true; previous=null; math.reset(); fpsStart=0; frames=0; fps=0f }
                    return@setOnImageAvailableListener
                }
                if(wasDashboard){ wasDashboard=false; lastFrame=0; lastPreview=0 }
                if (now-lastFrame < 1000L/cfg.powerMode.targetFps) return@setOnImageAvailableListener
                lastFrame=now
                if (!cfg.isEnabled) {
                    previous=null; math.reset(); frames=0; fpsStart=0; fps=0f
                    FocusRepository.updateDiagnostics { it.copy(frames=receivedFrames,lastFrameMs=now,message="Duraklatıldı",rawSummary="Analiz duraklatıldı",preview=null) }
                    FocusRepository.updateTelemetry(TrackingTelemetry(status="Analiz duraklatıldı",captured=true,activeDelegate=backend))
                    return@setOnImageAvailableListener
                }
                val plane=image.planes[0]
                var bmp=bitmap
                if(bmp==null || bmp.width!=width || bmp.height!=height) {
                    bmp?.recycle(); bmp=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888); bitmap=bmp
                }
                val pixels=rgbaPixels?.takeIf{it.size==width*height} ?: IntArray(width*height).also{rgbaPixels=it}
                RgbaFrame.copy(plane.buffer,width,height,plane.rowStride,plane.pixelStride,pixels)
                bmp.setPixels(pixels,0,width,0,0,width,height)
                val step=maxOf(1,pixels.size/256)
                val dark=(0 until pixels.size step step).all { val rgb=pixels[it]; ((rgb ushr 16) and 255)<=3 && ((rgb ushr 8) and 255)<=3 && (rgb and 255)<=3 }
                analyze(bmp,dark)
            } catch (e: Throwable) { fail(e) } finally { image.close() }
        },handler)
    }
    private fun analyze(frame: Bitmap, dark: Boolean) {
        val cfg=FocusRepository.config.value
        val result=infer(frame,cfg)
        if(closing || FocusRepository.dashboardVisible || FocusRepository.diagnostics.value.phase!=CapturePhase.RUNNING || !FocusRepository.config.value.isEnabled) return
        analyzedFrames++
        val stamp=SystemClock.elapsedRealtime()
        // Keep a matching frame and result together; store only while explicitly enabled.
        val preview = if(FocusRepository.previewEnabled && (stamp-lastPreview>=1000 || FocusRepository.diagnostics.value.preview==null)) {
            lastPreview=stamp
            frame.copy(Bitmap.Config.ARGB_8888,false)
        } else null
        FocusRepository.updateDiagnostics { d ->
            if(FocusRepository.dashboardVisible || (FocusRepository.previewEnabled && preview==null)) d else d.copy(frames=receivedFrames,analyzedFrames=analyzedFrames,
                width=frame.width,height=frame.height,lastFrameMs=stamp,
                message=if(dark) "Kare çok karanlık veya siyah; içerik korunuyor olabilir" else "Dış ekran karesi analiz edildi",
                rawSummary=result.rawSummary,
                preview=if(FocusRepository.previewEnabled) preview ?: d.preview else null)
        }
        if(FocusRepository.dashboardVisible) return
        val now=SystemClock.elapsedRealtime()
        if(fpsStart==0L) fpsStart=now
        frames++
        if(now-fpsStart>=1000) { fps=frames*1000f/(now-fpsStart); frames=0; fpsStart=now }
        val eligible=result.candidates.filter{it.distanceToCenter<=cfg.focusAreaRadiusRatio}
        val target = if(cfg.autoTargetSelection) eligible.minByOrNull { it.distanceToCenter }
        else {
            val p=previous
            if(p==null) eligible.maxByOrNull { it.confidence }
            else eligible.minByOrNull { kotlin.math.hypot(it.focusPointX-p.x,it.focusPointY-p.y) }
        }
        if(target==null) {
            previous=null; math.reset()
            FocusRepository.updateTelemetry(TrackingTelemetry(detectedCount=result.candidates.size,status=if(result.candidates.isEmpty()) "Kişi bulunamadı" else "Kişi algılandı • odak alanı dışında",captured=true,framesPerSecond=fps,inferenceTimeMs=result.elapsedMs,activeDelegate=backend))
            return
        }
        val p=Point(target.focusPointX,target.focusPointY); previous=p
        val smooth=math.smooth(p,cfg.motionSmoothing)
        val delta=math.correction(smooth,cfg.horizontalSensitivity,cfg.verticalSensitivity,cfg.focusStrength,cfg.trackingSpeed)
        val control=FocusAccessibilityService.instance
        val status=when {
            FocusRepository.dashboardVisible || !cfg.automaticControl -> "Karakter algılandı • analiz modu"
            control==null -> "Erişilebilirlik izni yok"
            cfg.allowedPackage.isBlank() -> "Uygulama paketi seçilmedi"
            else -> control.requestAdjustment(delta.x,delta.y,cfg.allowedPackage)
        }
        FocusRepository.updateTelemetry(TrackingTelemetry(detectedCount=result.candidates.size,status=status,captured=true,
            framesPerSecond=fps,confidence=target.confidence,isLocked=true,targetX=smooth.x,targetY=smooth.y,
            deltaX=delta.x,deltaY=delta.y,inferenceTimeMs=result.elapsedMs,activeDelegate=backend))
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
        if(closing)return
        failure = e.message ?: e.javaClass.simpleName
        android.util.Log.e("SmartFocus","Capture failed",e)
        FocusRepository.updateTelemetry(TrackingTelemetry(status="Hata: ${e.message ?: e.javaClass.simpleName}"))
        stopSelf()
    }
    override fun onDestroy() {
        closing=true
        FocusRepository.updateConfig { it.copy(isEnabled=false,automaticControl=false) }
        FocusRepository.previewEnabled=false
        FocusRepository.resetDiagnostics(CapturePhase.STOPPING,"Kaynaklar kapatılıyor")
        handler.post {
            handler.removeCallbacks(watchdog)
            runCatching { reader?.setOnImageAvailableListener(null,null) }
            runCatching { display?.release() }; runCatching { reader?.close() }
            runCatching { projection?.unregisterCallback(callback) }; runCatching { projection?.stop() }
            runCatching { detector?.close() }; runCatching { bitmap?.recycle() }
            display=null; reader=null; projection=null; detector=null; bitmap=null
            FocusRepository.resetDiagnostics(if(failure==null) CapturePhase.IDLE else CapturePhase.ERROR, failure?.let { "Hata: $it" } ?: "Ekran analizi durdu")
            worker.quitSafely()
        }
        super.onDestroy()
    }
    override fun onBind(intent: Intent?): IBinder?=null
}
