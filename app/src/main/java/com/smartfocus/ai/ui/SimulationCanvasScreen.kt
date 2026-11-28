package com.smartfocus.ai.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.smartfocus.ai.model.*
import com.smartfocus.ai.sim.*
import java.util.Locale
import kotlin.math.min

@Composable
fun SimulationCanvasScreen(onBack: () -> Unit) {
    val config by FocusRepository.config.collectAsState()
    var scenario by remember { mutableStateOf(Scenario.MOVING) }
    var running by remember { mutableStateOf(true) }
    var reset by remember { mutableIntStateOf(0) }
    val engine = remember { SimulationEngine() }
    val currentConfig by rememberUpdatedState(config)
    var frame by remember { mutableStateOf(Frame(emptyList(), Point(0f,0f), null,null)) }
    var stats by remember { mutableStateOf(TrackingTelemetry()) }
    LaunchedEffect(scenario, reset) { engine.reset(); stats = TrackingTelemetry() }
    LaunchedEffect(running, scenario, reset) {
        if (!running) return@LaunchedEffect
        var previous = 0L
        var lastUpdate = 0L
        var start = 0L
        var updates = 0
        var count = stats.samples
        var total = stats.meanError * count
        while (true) {
            withFrameNanos { now ->
                val c = currentConfig
                if (start == 0L) start = now
                val interval = 1_000_000_000L / c.powerMode.targetFps
                if (lastUpdate == 0L || now-lastUpdate >= interval-1_000_000L) {
                    val dt = if (previous == 0L) 0f else (now-previous)/1_000_000_000f
                    previous = now; lastUpdate = now
                    val options = Options(c.isEnabled,c.horizontalSensitivity,c.verticalSensitivity,c.trackingSpeed,c.focusStrength,c.focusAreaRadiusRatio,c.motionSmoothing,c.focusZone.verticalRatio,c.autoTargetSelection)
                    frame = engine.step(dt,scenario,options)
                    frame.error?.let { count++; total += it }
                    updates++
                    if (now-start >= 500_000_000L) {
                        stats = TrackingTelemetry(fps = updates/((now-start)/1_000_000_000f), samples = count, meanError = if(count==0) 0f else total/count)
                        FocusRepository.updateTelemetry(stats)
                        start = now; updates = 0
                    }
                }
            }
        }
    }
    val cyan = Color(0xFF00E5FF)
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Odaklama simülasyonu", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                OutlinedButton(onClick = onBack) { Text("Geri") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) { Scenario.entries.forEach { s -> FilterChip(scenario == s,{ scenario=s },{ Text(s.title) }) } }
            Canvas(Modifier.weight(1f).fillMaxWidth().background(Color(0xFF050A11)).pointerInput(running) {
                detectDragGestures { change, amount ->
                    change.consume()
                    if(running) { val scale = min(size.width,size.height).coerceAtLeast(1).toFloat()/1.7f; engine.drag(amount.x/scale, amount.y/scale) }
                }
            }) {
                val center = Offset(size.width/2,size.height/2)
                val scale = min(size.width,size.height)/1.7f
                for (i in -12..12) {
                    val x = center.x + (i*0.15f-frame.camera.x)*scale
                    val y = center.y + (i*0.15f-frame.camera.y)*scale
                    drawLine(Color(0xFF12202D),Offset(x,0f),Offset(x,size.height))
                    drawLine(Color(0xFF12202D),Offset(0f,y),Offset(size.width,y))
                }
                drawCircle(cyan.copy(alpha=0.35f),config.focusAreaRadiusRatio*scale,center,style=Stroke(2f))
                for (marker in frame.markers) {
                    val pos = center + Offset((marker.position.x-frame.camera.x)*scale,(marker.position.y-frame.camera.y)*scale)
                    val r = marker.size*scale/2
                    val color = if(marker.id==frame.selected) Color(0xFF44FF9B) else Color(0xFF508CDE)
                    drawRect(color.copy(alpha=0.22f),pos-Offset(r*0.6f,r),Size(r*1.2f,r*2))
                    drawRect(color,pos-Offset(r*0.6f,r),Size(r*1.2f,r*2),style=Stroke(2f))
                    drawCircle(color,r*0.25f,pos-Offset(0f,r*0.55f))
                    drawCircle(color,r*0.25f,pos+Offset(0f,r*0.3f))
                }
                drawLine(cyan,center-Offset(10f,0f),center+Offset(10f,0f),2f)
                drawLine(cyan,center-Offset(0f,10f),center+Offset(0f,10f),2f)
            }
            Text(String.format(Locale.US,"%.1f güncelleme/sn | Ölçüm: %d | Ort. sapma: %.3f",stats.fps,stats.samples,stats.meanError),style=MaterialTheme.typography.bodySmall)
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                Switch(config.isEnabled,{ v -> FocusRepository.updateConfig { it.copy(isEnabled=v) } })
                Text("Otomatik",Modifier.weight(1f))
                OutlinedButton(onClick={running=!running}) { Text(if(running) "Duraklat" else "Devam") }
                OutlinedButton(onClick={reset++; running=true}) { Text("Sıfırla") }
            }
        }
    }
}
