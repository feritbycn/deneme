package com.smartfocus.ai.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.smartfocus.ai.MainActivity
import com.smartfocus.ai.model.FocusRepository
import com.smartfocus.ai.model.CapturePhase

class FloatingControlService:Service(){
    private val handler=Handler(Looper.getMainLooper())
    private lateinit var wm:WindowManager
    private var panel:LinearLayout?=null
    private lateinit var status:TextView
    private lateinit var toggle:Button
    private val refresh=object:Runnable{
        override fun run(){
            if(panel==null)return
            val t=FocusRepository.telemetry.value; val cfg=FocusRepository.config.value
            val d=FocusRepository.diagnostics.value
            status.text=if(d.phase==CapturePhase.RUNNING && cfg.isEnabled) "${t.status}\n${t.detectedCount} karakter • ${t.framesPerSecond.toInt()} FPS • ${t.inferenceTimeMs} ms" else if(d.phase==CapturePhase.RUNNING) "Analiz duraklatıldı" else d.message
            toggle.text=if(d.phase!=CapturePhase.RUNNING) "UYGULAMAYI AÇ" else if(cfg.isEnabled) "DURAKLAT" else "DEVAM ET"
            handler.postDelayed(this,250)
        }
    }
    override fun onCreate(){
        super.onCreate(); wm=getSystemService(WindowManager::class.java)
        val channel="focus_panel"
        getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel(channel,"Smart Focus panel",NotificationManager.IMPORTANCE_LOW))
        val pending=PendingIntent.getActivity(this,20,Intent(this,MainActivity::class.java),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        startForeground(102,NotificationCompat.Builder(this,channel).setContentTitle("Smart Focus kontrol paneli").setSmallIcon(android.R.drawable.ic_menu_view).setContentIntent(pending).setOngoing(true).build())
        if(!Settings.canDrawOverlays(this)){stopSelf();return}
        val root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(12,8,12,8);background=GradientDrawable().apply{setColor(Color.argb(225,12,23,36));cornerRadius=18f;setStroke(2,Color.CYAN)}}
        val lp=WindowManager.LayoutParams((210*resources.displayMetrics.density).toInt(),WindowManager.LayoutParams.WRAP_CONTENT,WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,PixelFormat.TRANSLUCENT).apply{gravity=Gravity.TOP or Gravity.START;x=12;y=90}
        val title=TextView(this).apply{text="SMART FOCUS  •  Sürükle";setTextColor(Color.CYAN);textSize=12f}
        var sx=0f;var sy=0f;var ox=0;var oy=0
        title.setOnTouchListener{_,ev->when(ev.actionMasked){MotionEvent.ACTION_DOWN->{sx=ev.rawX;sy=ev.rawY;ox=lp.x;oy=lp.y;true};MotionEvent.ACTION_MOVE->{lp.x=(ox+ev.rawX-sx).toInt().coerceAtLeast(0);lp.y=(oy+ev.rawY-sy).toInt().coerceAtLeast(0);wm.updateViewLayout(root,lp);true};else->true}}
        status=TextView(this).apply{setTextColor(Color.WHITE);textSize=11f}
        toggle=Button(this).apply{setOnClickListener{if(FocusRepository.diagnostics.value.phase==CapturePhase.RUNNING) FocusRepository.updateConfig{it.copy(isEnabled=!it.isEnabled,automaticControl=false)} else startActivity(Intent(this@FloatingControlService,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))}}
        val stop=Button(this).apply{text="KAPAT";setOnClickListener{FocusRepository.updateConfig{it.copy(isEnabled=false,automaticControl=false)};stopService(Intent(this@FloatingControlService,ScreenCaptureService::class.java));stopSelf()}}
        root.addView(title);root.addView(status);root.addView(toggle);root.addView(stop)
        try{wm.addView(root,lp);panel=root;handler.post(refresh)}catch(e:Exception){stopSelf()}
    }
    override fun onStartCommand(intent:Intent?,flags:Int,startId:Int)=START_NOT_STICKY
    override fun onDestroy(){handler.removeCallbacksAndMessages(null);panel?.let{runCatching{wm.removeView(it)}};panel=null;super.onDestroy()}
    override fun onBind(intent:Intent?):IBinder?=null
}
