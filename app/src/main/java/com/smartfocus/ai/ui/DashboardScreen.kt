package com.smartfocus.ai.ui

import android.os.Build
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.smartfocus.ai.model.*
import java.util.Locale

@Composable
fun DashboardScreen(onOpenSimulation: () -> Unit) {
    val c by FocusRepository.config.collectAsState()
    val ready by FocusRepository.ready.collectAsState()
    val error by FocusRepository.error.collectAsState()
    val t by FocusRepository.telemetry.collectAsState()
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("SMART FOCUS AI", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
            Text("v2.0.0 • Yerel odaklama simülasyonu")
            Text("Android ${Build.VERSION.RELEASE} / API ${Build.VERSION.SDK_INT} • ${Build.MODEL}", style = MaterialTheme.typography.bodySmall)
            Text("Yalnızca bu uygulamanın kendi çizim alanında çalışır. Başka uygulamaları izlemez veya kontrol etmez.", style = MaterialTheme.typography.bodySmall)
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (!ready) { LinearProgressIndicator(Modifier.fillMaxWidth()); return@Column }
            ElevatedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Simülasyonda otomatik odaklama", Modifier.weight(1f))
                        Switch(c.isEnabled, { v -> FocusRepository.updateConfig { it.copy(isEnabled = v) } })
                    }
                    Button(onClick = onOpenSimulation, modifier = Modifier.fillMaxWidth()) { Text("Antrenman alanını aç") }
                    if (t.samples > 0) Text(String.format(Locale.US,"Son oturum: %.1f güncelleme/sn • %d ölçüm • Ortalama sapma %.3f",t.fps,t.samples,t.meanError))
                    else Text("Henüz test ölçümü yok.")
                }
            }
            Text("Performans modu", style = MaterialTheme.typography.titleMedium)
            PowerMode.entries.forEach { mode ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(c.powerMode == mode, { FocusRepository.updateConfig { it.copy(powerMode = mode) } })
                    Text("${mode.label} • ${mode.targetFps} güncelleme/sn hedefi")
                }
            }
            Text("Odak bölgesi", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FocusZone.entries.forEach { z -> FilterChip(c.focusZone == z, { FocusRepository.updateConfig { it.copy(focusZone = z) } }, { Text(z.label) }) }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("En yakın nesneyi seç", Modifier.weight(1f))
                Switch(c.autoTargetSelection, { v -> FocusRepository.updateConfig { it.copy(autoTargetSelection = v) } })
            }
            SettingSlider("Yatay hassasiyet", c.horizontalSensitivity, 0.1f..3f) { v -> FocusRepository.updateConfig { it.copy(horizontalSensitivity=v) } }
            SettingSlider("Dikey hassasiyet", c.verticalSensitivity, 0.1f..3f) { v -> FocusRepository.updateConfig { it.copy(verticalSensitivity=v) } }
            SettingSlider("Takip hızı", c.trackingSpeed, 0.1f..1f) { v -> FocusRepository.updateConfig { it.copy(trackingSpeed=v) } }
            SettingSlider("Odaklama gücü", c.focusStrength, 0.1f..1f) { v -> FocusRepository.updateConfig { it.copy(focusStrength=v) } }
            SettingSlider("Odak alanı", c.focusAreaRadiusRatio, 0.1f..0.8f) { v -> FocusRepository.updateConfig { it.copy(focusAreaRadiusRatio=v) } }
            SettingSlider("Hareket yumuşatma", c.motionSmoothing, 0f..0.95f) { v -> FocusRepository.updateConfig { it.copy(motionSmoothing=v) } }
            OutlinedButton(onClick = { FocusRepository.updateConfig { FocusConfig() } }) { Text("Varsayılana dön") }
            Text("Ayarlar cihazda saklanır. Otomatik odaklama yeni açılışta kapalı başlar.", style = MaterialTheme.typography.bodySmall)
        }
    }
}
@Composable private fun SettingSlider(title: String, value: Float, range: ClosedFloatingPointRange<Float>, change: (Float) -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text(title); Text(String.format(Locale.US,"%.2f",value)) }
        Slider(value, change, valueRange = range)
    }
}
