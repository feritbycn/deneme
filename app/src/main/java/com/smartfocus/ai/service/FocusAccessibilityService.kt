package com.smartfocus.ai.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.graphics.Path
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.DisplayMetrics
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import com.smartfocus.ai.model.FocusRepository
import kotlin.math.abs

class FocusAccessibilityService : AccessibilityService() {
    companion object { @Volatile var instance: FocusAccessibilityService?=null; private set }
    private val main=Handler(Looper.getMainLooper())
    @Volatile private var currentPackage=""
    @Volatile private var lastResult="Hazır"
    private var lastTime=0L
    private var busy=false
    override fun onServiceConnected() { super.onServiceConnected(); instance=this; currentPackage="" }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if(event?.eventType==AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) currentPackage=event.packageName?.toString().orEmpty()
    }
    @Suppress("DEPRECATION")
    fun requestAdjustment(dx:Float,dy:Float,pkg:String):String {
        if(pkg==packageName || pkg.startsWith("com.android.") || pkg.startsWith("android.")) return "Bu uygulama için hareket kapalı"
        if(currentPackage!=pkg) return "Seçili uygulama ön planda değil"
        if(abs(dx)<.008f && abs(dy)<.008f) return "Odak merkezde"
        main.post {
            val cfg=FocusRepository.config.value
            if (!cfg.isEnabled || !cfg.automaticControl || cfg.allowedPackage!=pkg || currentPackage!=pkg || instance!==this || busy) return@post
            val now=SystemClock.elapsedRealtime()
            if(now-lastTime<100) return@post
            val m=DisplayMetrics(); getSystemService(WindowManager::class.java).defaultDisplay.getRealMetrics(m)
            if(m.widthPixels<=m.heightPixels) return@post
            val x=m.widthPixels*.65f; val y=m.heightPixels*.48f
            val endX=(x+dx*m.widthPixels*.35f).coerceIn(m.widthPixels*.35f,m.widthPixels*.85f)
            val endY=(y+dy*m.heightPixels*.35f).coerceIn(m.heightPixels*.20f,m.heightPixels*.78f)
            val path=Path().apply { moveTo(x,y); lineTo(endX,endY) }
            val gesture=GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(path,0,55)).build()
            busy=true; lastTime=now
            try {
                val sent=dispatchGesture(gesture,object:GestureResultCallback(){
                    override fun onCompleted(gestureDescription:GestureDescription?) { busy=false; lastResult="Hareket tamamlandı" }
                    override fun onCancelled(gestureDescription:GestureDescription?) { busy=false; lastResult="Hareket iptal edildi" }
                },main)
                if(!sent){busy=false;lastResult="Android hareketi kabul etmedi"}
            } catch(e:Exception){busy=false;lastResult="Hareket hatası"}
        }
        return lastResult
    }
    override fun onInterrupt() { currentPackage=""; busy=false }
    override fun onUnbind(intent:Intent?):Boolean { instance=null; currentPackage=""; main.removeCallbacksAndMessages(null); return super.onUnbind(intent) }
    override fun onDestroy(){ instance=null; main.removeCallbacksAndMessages(null); super.onDestroy() }
}
