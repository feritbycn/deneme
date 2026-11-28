package com.smartfocus.ai.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smartfocus.ai.model.FocusRepository
import com.smartfocus.ai.model.FocusZone
import com.smartfocus.ai.model.PowerMode
import java.util.Locale

@Composable
fun DashboardScreen(
    appList: List<Pair<String,String>>,
    onRequestScreenCapture: () -> Unit,
    onStartFloatingPanel: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenSimulation: () -> Unit,
    onNotificationPermission: () -> Unit
) {
    val config by FocusRepository.config.collectAsState()
    val telemetry by FocusRepository.telemetry.collectAsState()
    var chooseApp by remember{mutableStateOf(false)}
    if(chooseApp) AlertDialog(onDismissRequest={chooseApp=false}, title={Text("İzinli uygulamayı seç")}, text={
        Column(Modifier.heightIn(max=240.dp).verticalScroll(rememberScrollState())){
            appList.forEach{app->TextButton(onClick={FocusRepository.updateConfig{it.copy(allowedPackage=app.second,automaticControl=false)};chooseApp=false},modifier=Modifier.fillMaxWidth()){Text(app.first+" • "+app.second)}}
        }
    }, confirmButton={TextButton(onClick={chooseApp=false}){Text("Kapat")}})

    val bgBlack = Color(0xFF06090F)
    val cardDark = Color(0xFF0D131F)
    val neonBlue = Color(0xFF00E5FF)

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(bgBlack)
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(
            modifier = Modifier
                .weight(0.42f)
                .fillMaxHeight()
                .background(cardDark, RoundedCornerShape(16.dp))
                .border(1.dp, neonBlue.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column {
                Text("SMART FOCUS AI", color = neonBlue, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                Text("v3.0 • Android 10–16", color = Color.Gray, fontSize = 11.sp)
                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF121B2B), RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Ekran Analizi", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text(
                            "${telemetry.activeDelegate} • ${telemetry.inferenceTimeMs} ms • ${telemetry.framesPerSecond.toInt()} FPS",
                            color = neonBlue,
                            fontSize = 11.sp
                        )
                    }
                    Switch(
                        checked = config.isEnabled,
                        onCheckedChange = { v -> FocusRepository.updateConfig { it.copy(isEnabled = v) } },
                        colors = SwitchDefaults.colors(checkedThumbColor = neonBlue)
                    )
                }

                Text(telemetry.status, color = neonBlue, fontSize = 12.sp)
                Text("Algılanan: ${telemetry.detectedCount} | Güven: ${(telemetry.confidence*100).toInt()}%", color = Color.White, fontSize=11.sp)
                Spacer(Modifier.height(12.dp))

                Text("Çalışma Modu", color = Color.LightGray, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.padding(top = 6.dp)) {
                    PowerMode.entries.forEach { mode ->
                        FilterChip(
                            selected = config.powerMode == mode,
                            onClick = { FocusRepository.updateConfig { it.copy(powerMode = mode) } },
                            label = { Text(mode.label, fontSize = 11.sp) }
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Otomatik Hedef Seçimi (Merkeze En Yakın)", color = Color.White, fontSize = 12.sp)
                    Checkbox(
                        checked = config.autoTargetSelection,
                        onCheckedChange = { v -> FocusRepository.updateConfig { it.copy(autoTargetSelection = v) } }
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onOpenSimulation,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = neonBlue, contentColor = Color.Black)
                ) {
                    Text("3B Simülasyon Ortamını Başlat", fontWeight = FontWeight.Bold)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onRequestScreenCapture, modifier = Modifier.weight(1f)) {
                        Text(if (telemetry.captured) "Ekran analizini durdur" else "Ekran analizi başlat", color = neonBlue, fontSize = 11.sp)
                    }
                    OutlinedButton(onClick = onStartFloatingPanel, modifier = Modifier.weight(1f)) {
                        Text("Yüzen Paneli Aç", color = neonBlue, fontSize = 11.sp)
                    }
                }
                OutlinedButton(onClick = onOpenAccessibilitySettings, modifier = Modifier.fillMaxWidth()) {
                    Text("Erişilebilirlik ayarları", color = Color.LightGray, fontSize = 11.sp)
                }
                OutlinedButton(onClick = onNotificationPermission, modifier = Modifier.fillMaxWidth()) { Text("Bildirim izni") }
            }
        }

        Column(
            modifier = Modifier
                .weight(0.58f)
                .fillMaxHeight()
                .background(cardDark, RoundedCornerShape(16.dp))
                .border(1.dp, neonBlue.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("ODAKLAMA VE TAKİP KALİBRASYONU", color = neonBlue, fontWeight = FontWeight.Bold, fontSize = 14.sp)

            OutlinedButton(onClick={chooseApp=true},modifier=Modifier.fillMaxWidth()){Text("Yüklü uygulamalardan seç")}
            OutlinedTextField(value=config.allowedPackage, onValueChange={v -> FocusRepository.updateConfig{it.copy(allowedPackage=v.trim(),automaticControl=false)}}, label={Text("İzinli uygulamanın paket adı")}, modifier=Modifier.fillMaxWidth(),singleLine=true)
            Row(verticalAlignment=Alignment.CenterVertically, horizontalArrangement=Arrangement.SpaceBetween, modifier=Modifier.fillMaxWidth()) {
                Text("Deneysel otomatik hareket", color=Color.White, fontSize=12.sp)
                Switch(checked=config.automaticControl, enabled=config.allowedPackage.isNotBlank(),onCheckedChange={v->FocusRepository.updateConfig{it.copy(automaticControl=v)}})
            }
            Text("Yalnızca açıkça izin verilen oyunlarda kullan. Hareketler dokunmaları kesebilir; oyunların kabul etmesi garanti değildir.",color=Color.LightGray,fontSize=11.sp)
            SettingSlider("Algılama güven eşiği",config.confidenceThreshold,0.15f..0.85f,neonBlue){v->FocusRepository.updateConfig{it.copy(confidenceThreshold=v)}}
            Text("Karakter Odak Bölgesi", color = Color.White, fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FocusZone.entries.forEach { zone ->
                    FilterChip(
                        selected = config.focusZone == zone,
                        onClick = { FocusRepository.updateConfig { it.copy(focusZone = zone) } },
                        label = { Text(zone.label, fontSize = 12.sp) }
                    )
                }
            }

            SettingSlider("Yatay Hassasiyet", config.horizontalSensitivity, 0.1f..3.0f, neonBlue) { v ->
                FocusRepository.updateConfig { it.copy(horizontalSensitivity = v) }
            }
            SettingSlider("Dikey Hassasiyet", config.verticalSensitivity, 0.1f..3.0f, neonBlue) { v ->
                FocusRepository.updateConfig { it.copy(verticalSensitivity = v) }
            }
            SettingSlider("Takip Hızı", config.trackingSpeed, 0.1f..1.0f, neonBlue) { v ->
                FocusRepository.updateConfig { it.copy(trackingSpeed = v) }
            }
            SettingSlider("Odaklama Gücü", config.focusStrength, 0.1f..1.0f, neonBlue) { v ->
                FocusRepository.updateConfig { it.copy(focusStrength = v) }
            }
            SettingSlider("Odaklama Alanı Genişliği", config.focusAreaRadiusRatio, 0.1f..0.8f, neonBlue) { v ->
                FocusRepository.updateConfig { it.copy(focusAreaRadiusRatio = v) }
            }
            SettingSlider("Hareket Yumuşatma (EMA)", config.motionSmoothing, 0.0f..0.95f, neonBlue) { v ->
                FocusRepository.updateConfig { it.copy(motionSmoothing = v) }
            }
        }
    }
}

@Composable
private fun SettingSlider(
    title: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    accent: Color,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, color = Color.LightGray, fontSize = 12.sp)
            Text(String.format(Locale.US, "%.2f", value), color = accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent)
        )
    }
}
