package com.smartfocus.ai

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionConfig
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import com.smartfocus.ai.model.FocusRepository
import com.smartfocus.ai.model.CapturePhase
import com.smartfocus.ai.ui.PhotoTestScreen
import com.smartfocus.ai.service.FloatingControlService
import com.smartfocus.ai.service.ScreenCaptureService
import com.smartfocus.ai.ui.DashboardScreen
import com.smartfocus.ai.ui.SimulationCanvasScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        FocusRepository.initialize(applicationContext)
        setContent {
            var inSimulation by remember { mutableStateOf(false) }
            var inPhoto by remember { mutableStateOf(false) }
            val appList=remember {
                @Suppress("DEPRECATION")
                packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0)
                    .filter{it.activityInfo.packageName!=packageName}
                    .distinctBy{it.activityInfo.packageName}
                    .map{Pair(it.loadLabel(packageManager).toString(),it.activityInfo.packageName)}.sortedBy{it.first.lowercase()}
            }
            val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
            val projectionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
                val data=result.data
                if (result.resultCode == Activity.RESULT_OK && data!=null) {
                    FocusRepository.resetDiagnostics(CapturePhase.STARTING,"Ekran paylaşımı başlatılıyor")
                    FocusRepository.updateConfig { it.copy(isEnabled=true,automaticControl=false) }
                    try { startForegroundService(Intent(this,ScreenCaptureService::class.java).apply { putExtra("RESULT_CODE",result.resultCode);putExtra("DATA",data) }) }
                    catch(e: Exception) { FocusRepository.updateConfig { it.copy(isEnabled=false,automaticControl=false) }; FocusRepository.resetDiagnostics(CapturePhase.ERROR,"Servis başlatılamadı: ${e.message}") }
                } else {
                    FocusRepository.updateConfig { it.copy(isEnabled=false,automaticControl=false) }
                    FocusRepository.resetDiagnostics(CapturePhase.IDLE,"Ekran izni verilmedi")
                }
            }
            val overlayLauncher=rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
                if(Settings.canDrawOverlays(this)) startForegroundService(Intent(this,FloatingControlService::class.java))
            }
            MaterialTheme(colorScheme=darkColorScheme()) {
                if(inPhoto) PhotoTestScreen(onBack={inPhoto=false})
                else if(inSimulation) SimulationCanvasScreen(onBack={inSimulation=false})
                else DashboardScreen(
                    appList=appList,
                    onRequestScreenCapture={
                        val manager=getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                        val phase=FocusRepository.diagnostics.value.phase
                        if(phase==CapturePhase.RUNNING || phase==CapturePhase.STARTING) {
                            FocusRepository.resetDiagnostics(CapturePhase.STOPPING,"Durduruluyor")
                            stopService(Intent(this,ScreenCaptureService::class.java))
                        } else if(phase==CapturePhase.IDLE || phase==CapturePhase.ERROR) {
                            FocusRepository.resetDiagnostics(CapturePhase.REQUESTING,"Ekran paylaşımı izni bekleniyor")
                            val request=if(Build.VERSION.SDK_INT>=34) manager.createScreenCaptureIntent(MediaProjectionConfig.createConfigForDefaultDisplay()) else manager.createScreenCaptureIntent()
                            try { projectionLauncher.launch(request) } catch(e: Exception) { FocusRepository.resetDiagnostics(CapturePhase.ERROR,"Ekran izni başlatılamadı: ${e.message}") }
                        }
                    },
                    onStartFloatingPanel={
                        if(!Settings.canDrawOverlays(this)) overlayLauncher.launch(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:$packageName")))
                        else startForegroundService(Intent(this,FloatingControlService::class.java))
                    },
                    onOpenAccessibilitySettings={startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))},
                    onOpenPhoto={
                        stopService(Intent(this,ScreenCaptureService::class.java)); stopService(Intent(this,FloatingControlService::class.java));
                        FocusRepository.updateConfig{it.copy(isEnabled=false,automaticControl=false)};inPhoto=true
                    },
                    onOpenSimulation={
                        stopService(Intent(this,ScreenCaptureService::class.java)); stopService(Intent(this,FloatingControlService::class.java));
                        FocusRepository.updateConfig{it.copy(automaticControl=false)};inSimulation=true
                    },
                    onNotificationPermission={if(Build.VERSION.SDK_INT>=33)notificationPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)}
                )
            }
        }
    }
}
