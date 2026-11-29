package com.smartfocus.ai.model

import android.content.Context
import android.graphics.Bitmap
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class FocusZone(val label: String, val verticalRatio: Float) {
    TOP("Üst (Baş)", 0.18f),
    MIDDLE("Orta (Gövde)", 0.42f),
    CENTER("Merkez", 0.50f)
}

enum class PowerMode(val label: String, val targetFps: Int, val inputSize: Int) {
    PERFORMANCE("Performans", 30, 300),
    BALANCED("Dengeli", 20, 300),
    BATTERY_SAVER("Pil tasarrufu", 10, 300)
}

data class FocusConfig(
    val isEnabled: Boolean = false,
    val automaticControl: Boolean = false,
    val allowedPackage: String = "",
    val confidenceThreshold: Float = 0.35f,
    val horizontalSensitivity: Float = 1.2f,
    val verticalSensitivity: Float = 1.0f,
    val trackingSpeed: Float = 0.65f,
    val focusStrength: Float = 0.80f,
    val focusAreaRadiusRatio: Float = 0.35f,
    val focusZone: FocusZone = FocusZone.MIDDLE,
    val motionSmoothing: Float = 0.45f,
    val autoTargetSelection: Boolean = true,
    val preferGpu: Boolean = true,
    val powerMode: PowerMode = PowerMode.BALANCED
)

enum class CapturePhase(val label: String) {
    IDLE("Kapalı"), REQUESTING("İzin bekleniyor"), STARTING("Başlatılıyor"), RUNNING("Çalışıyor"), STOPPING("Durduruluyor"), ERROR("Hata")
}

data class CaptureDiagnostics(
    val phase: CapturePhase = CapturePhase.IDLE,
    val message: String = "Hazır",
    val frames: Long = 0,
    val lastFrameMs: Long = 0,
    val width: Int = 0,
    val height: Int = 0,
    val rawSummary: String = "Henüz analiz yok",
    val preview: Bitmap? = null,
    val analyzedFrames: Long = 0,
    val captureWidth: Int = 0,
    val captureHeight: Int = 0
)

data class TrackingTelemetry(
    val detectedCount: Int = 0,
    val status: String = "Ekran izni bekleniyor",
    val captured: Boolean = false,
    val framesPerSecond: Float = 0f,
    val confidence: Float = 0f,
    val isLocked: Boolean = false,
    val targetX: Float = 0.5f,
    val targetY: Float = 0.5f,
    val deltaX: Float = 0f,
    val deltaY: Float = 0f,
    val inferenceTimeMs: Long = 0L,
    val activeDelegate: String = "Hazır"
)

object FocusRepository {
    private val _config = MutableStateFlow(FocusConfig())
    val config: StateFlow<FocusConfig> = _config.asStateFlow()

    private val _telemetry = MutableStateFlow(TrackingTelemetry())
    val telemetry: StateFlow<TrackingTelemetry> = _telemetry.asStateFlow()

    private val _diagnostics = MutableStateFlow(CaptureDiagnostics())
    val diagnostics: StateFlow<CaptureDiagnostics> = _diagnostics.asStateFlow()
    @Volatile var previewEnabled = false
    @Volatile var dashboardVisible = false
    fun updateDiagnostics(transform: (CaptureDiagnostics) -> CaptureDiagnostics) { _diagnostics.update(transform) }
    fun resetDiagnostics(phase: CapturePhase = CapturePhase.IDLE, message: String = "Hazır") {
        _diagnostics.value = CaptureDiagnostics(phase = phase, message = message)
        _telemetry.value = TrackingTelemetry(status = message)
    }

    private var prefs: SharedPreferences?=null
    @Synchronized fun initialize(context: Context) {
        if(prefs!=null)return
        val p=context.getSharedPreferences("focus_settings",Context.MODE_PRIVATE)
        prefs=p
        _config.value=FocusConfig(
            allowedPackage=p.getString("pkg", "").orEmpty(),
            horizontalSensitivity=p.getFloat("h",1.2f).coerceIn(.1f,3f),verticalSensitivity=p.getFloat("v",1f).coerceIn(.1f,3f),
            trackingSpeed=p.getFloat("speed",.65f).coerceIn(.1f,1f),focusStrength=p.getFloat("strength",.8f).coerceIn(.1f,1f),
            focusAreaRadiusRatio=p.getFloat("area",.35f).coerceIn(.1f,.8f),motionSmoothing=p.getFloat("smooth",.45f).coerceIn(0f,.95f),
            confidenceThreshold=p.getFloat("confidence",.35f).coerceIn(.15f,.85f),autoTargetSelection=p.getBoolean("autoSelect",true),
            focusZone=runCatching{FocusZone.valueOf(p.getString("zone","MIDDLE")!!)}.getOrDefault(FocusZone.MIDDLE),
            preferGpu=p.getBoolean("preferGpu",true),
            powerMode=runCatching{PowerMode.valueOf(p.getString("power","BALANCED")!!)}.getOrDefault(PowerMode.BALANCED))
    }
    @Synchronized fun updateConfig(transform: (FocusConfig) -> FocusConfig) {
        val old=_config.value
        val c=transform(old); _config.value=c
        if(old.isEnabled && !c.isEnabled && _diagnostics.value.phase==CapturePhase.RUNNING) {
            _telemetry.value=TrackingTelemetry(status="Analiz duraklatıldı",captured=true,activeDelegate="CPU")
            _diagnostics.update { it.copy(message="Duraklatıldı",rawSummary="Analiz duraklatıldı",preview=null) }
        }
        prefs?.edit()?.putString("pkg",c.allowedPackage)?.putFloat("h",c.horizontalSensitivity)?.putFloat("v",c.verticalSensitivity)
            ?.putFloat("speed",c.trackingSpeed)?.putFloat("strength",c.focusStrength)?.putFloat("area",c.focusAreaRadiusRatio)
            ?.putFloat("smooth",c.motionSmoothing)?.putFloat("confidence",c.confidenceThreshold)?.putBoolean("autoSelect",c.autoTargetSelection)
            ?.putBoolean("preferGpu",c.preferGpu)?.putString("zone",c.focusZone.name)?.putString("power",c.powerMode.name)?.apply()
    }

    fun updateTelemetry(telemetry: TrackingTelemetry) {
        _telemetry.value = telemetry
    }
}
