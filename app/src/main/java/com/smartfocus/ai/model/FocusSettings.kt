package com.smartfocus.ai.model

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.io.IOException

private val Context.focusStore by preferencesDataStore("focus_settings")

enum class FocusZone(val label: String, val verticalRatio: Float) {
    TOP("Üst", 0.18f), MIDDLE("Orta", 0.42f), CENTER("Merkez", 0.50f)
}
enum class PowerMode(val label: String, val targetFps: Int) {
    BATTERY_SAVER("Tasarruf", 20), BALANCED("Dengeli", 30), PERFORMANCE("Performans", 60)
}
data class FocusConfig(
    val isEnabled: Boolean = false,
    val horizontalSensitivity: Float = 1.2f,
    val verticalSensitivity: Float = 1.0f,
    val trackingSpeed: Float = 0.65f,
    val focusStrength: Float = 0.80f,
    val focusAreaRadiusRatio: Float = 0.35f,
    val focusZone: FocusZone = FocusZone.MIDDLE,
    val motionSmoothing: Float = 0.45f,
    val autoTargetSelection: Boolean = true,
    val powerMode: PowerMode = PowerMode.BALANCED
)
data class TrackingTelemetry(val fps: Float = 0f, val samples: Int = 0, val meanError: Float = 0f, val activeDelegate: String = "Yerel simülasyon", val inferenceTimeMs: Long = 0L)

object FocusRepository {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _config = MutableStateFlow(FocusConfig())
    val config = _config.asStateFlow()
    private val _telemetry = MutableStateFlow(TrackingTelemetry())
    val telemetry = _telemetry.asStateFlow()
    private val _ready = MutableStateFlow(false)
    val ready = _ready.asStateFlow()
    private val _error = MutableStateFlow<String?>(null)
    val error = _error.asStateFlow()
    private var started = false
    private val changes = kotlinx.coroutines.channels.Channel<FocusConfig>(kotlinx.coroutines.channels.Channel.CONFLATED)
    private val h = floatPreferencesKey("horizontal")
    private val v = floatPreferencesKey("vertical")
    private val speed = floatPreferencesKey("speed")
    private val strength = floatPreferencesKey("strength")
    private val area = floatPreferencesKey("area")
    private val smooth = floatPreferencesKey("smooth")
    private val zone = stringPreferencesKey("zone")
    private val power = stringPreferencesKey("power")
    private val auto = booleanPreferencesKey("auto")
    fun initialize(context: Context) {
        if (started) return
        started = true
        val store = context.applicationContext.focusStore
        scope.launch {
            try {
                val p = store.data.first()
                val d = FocusConfig()
                fun f(key: Preferences.Key<Float>, default: Float, min: Float, max: Float): Float = p[key]?.takeIf { it.isFinite() }?.coerceIn(min, max) ?: default
                _config.value = d.copy(horizontalSensitivity = f(h,d.horizontalSensitivity,0.1f,3f), verticalSensitivity = f(v,d.verticalSensitivity,0.1f,3f), trackingSpeed = f(speed,d.trackingSpeed,0.1f,1f), focusStrength = f(strength,d.focusStrength,0.1f,1f), focusAreaRadiusRatio = f(area,d.focusAreaRadiusRatio,0.1f,0.8f), motionSmoothing = f(smooth,d.motionSmoothing,0f,0.95f), focusZone = FocusZone.entries.firstOrNull { it.name == p[zone] } ?: d.focusZone, powerMode = PowerMode.entries.firstOrNull { it.name == p[power] } ?: d.powerMode, autoTargetSelection = p[auto] ?: d.autoTargetSelection)
            } catch (e: IOException) { _error.value = "Ayarlar okunamadı: ${e.message}" }
            finally { _ready.value = true }
            for (c in changes) {
                try {
                    store.edit { p ->
                        p[h] = c.horizontalSensitivity; p[v] = c.verticalSensitivity; p[speed] = c.trackingSpeed; p[strength] = c.focusStrength; p[area] = c.focusAreaRadiusRatio; p[smooth] = c.motionSmoothing; p[zone] = c.focusZone.name; p[power] = c.powerMode.name; p[auto] = c.autoTargetSelection
                    }
                    _error.value = null
                } catch (e: IOException) { _error.value = "Ayarlar kaydedilemedi: ${e.message}" }
            }
        }
    }
    fun updateConfig(transform: (FocusConfig) -> FocusConfig) {
        if (!_ready.value) return
        _config.update(transform)
        changes.trySend(_config.value)
    }
    fun updateTelemetry(telemetry: TrackingTelemetry) { _telemetry.value = telemetry }
}
