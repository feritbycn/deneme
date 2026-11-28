package com.smartfocus.ai.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smartfocus.ai.model.FocusRepository
import kotlinx.coroutines.delay
import kotlin.math.hypot
import kotlin.math.sin

data class SimCharacter(
    val id: Int,
    var worldX: Float,
    var worldY: Float,
    var depthScale: Float,
    var speedX: Float,
    var phase: Float
)

@Composable
fun SimulationCanvasScreen(onBack: () -> Unit) {
    val config by FocusRepository.config.collectAsState()
    var cameraX by remember { mutableFloatStateOf(0f) }
    var cameraY by remember { mutableFloatStateOf(0f) }
    var lockedTargetId by remember { mutableStateOf<Int?>(null) }

    val characters = remember {
        mutableStateListOf(
            SimCharacter(1, -180f, -20f, 1.35f, 3.2f, 0f),
            SimCharacter(2, 240f, 40f, 0.65f, -2.4f, 1.5f),
            SimCharacter(3, 60f, -70f, 0.95f, 4.5f, 3.1f)
        )
    }

    LaunchedEffect(config) {
        var tick = 0f
        while (true) {
            delay(16L)
            tick += 0.04f

            characters.forEach { ch ->
                ch.worldX += ch.speedX
                ch.worldY += sin(tick * 2f + ch.phase) * 2.2f
                if (ch.worldX > 480f || ch.worldX < -480f) {
                    ch.speedX = -ch.speedX
                }
            }

            if (config.isEnabled) {
                val visibleCandidates = characters.filter { ch ->
                    val screenRelX = ch.worldX - cameraX
                    val screenRelY = ch.worldY - cameraY
                    hypot(screenRelX, screenRelY) < (500f * config.focusAreaRadiusRatio * 2f)
                }

                val target = if (config.autoTargetSelection) {
                    visibleCandidates.minByOrNull { hypot(it.worldX - cameraX, it.worldY - cameraY) }
                } else {
                    visibleCandidates.firstOrNull { it.id == lockedTargetId } ?: visibleCandidates.firstOrNull()
                }

                if (target != null) {
                    lockedTargetId = target.id
                    val charHeight = 140f * target.depthScale
                    val zoneOffsetY = (config.focusZone.verticalRatio - 0.5f) * charHeight

                    val desiredX = target.worldX
                    val desiredY = target.worldY + zoneOffsetY

                    val deltaX = (desiredX - cameraX) * config.horizontalSensitivity
                    val deltaY = (desiredY - cameraY) * config.verticalSensitivity

                    val responsiveness = (config.trackingSpeed * config.focusStrength * (1f - config.motionSmoothing * 0.7f))
                        .coerceIn(0.03f, 0.85f)

                    cameraX += deltaX * responsiveness
                    cameraY += deltaY * responsiveness
                } else {
                    lockedTargetId = null
                }
            } else {
                lockedTargetId = null
            }
        }
    }

    val neonBlue = Color(0xFF00E5FF)
    val neonGreen = Color(0xFF00FF88)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF05080D))
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    cameraX -= dragAmount.x
                    cameraY -= dragAmount.y
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val centerX = size.width / 2f
            val centerY = size.height / 2f

            val gridStep = 80f
            val offsetX = (-cameraX) % gridStep
            val offsetY = (-cameraY) % gridStep
            for (x in -2..20) {
                drawLine(
                    color = Color(0x1A00E5FF),
                    start = Offset(x * gridStep + offsetX, 0f),
                    end = Offset(x * gridStep + offsetX, size.height),
                    strokeWidth = 1f
                )
            }
            for (y in -2..12) {
                drawLine(
                    color = Color(0x1A00E5FF),
                    start = Offset(0f, y * gridStep + offsetY),
                    end = Offset(size.width, y * gridStep + offsetY),
                    strokeWidth = 1f
                )
            }

            characters.forEach { ch ->
                val sx = centerX + (ch.worldX - cameraX)
                val sy = centerY + (ch.worldY - cameraY)
                val w = 52f * ch.depthScale
                val h = 140f * ch.depthScale
                val isLocked = (ch.id == lockedTargetId) && config.isEnabled

                val headRadius = w * 0.28f
                drawCircle(
                    color = if (isLocked) neonGreen else Color(0xFF4A90E2),
                    radius = headRadius,
                    center = Offset(sx, sy - h * 0.38f)
                )
                drawRect(
                    color = if (isLocked) neonGreen.copy(alpha = 0.75f) else Color(0xFF2B5876),
                    topLeft = Offset(sx - w * 0.35f, sy - h * 0.24f),
                    size = Size(w * 0.7f, h * 0.48f)
                )

                drawRect(
                    color = if (isLocked) neonGreen else neonBlue.copy(alpha = 0.5f),
                    topLeft = Offset(sx - w / 2f, sy - h / 2f),
                    size = Size(w, h),
                    style = Stroke(width = if (isLocked) 3.dp.toPx() else 1.5.dp.toPx())
                )

                if (isLocked) {
                    val focusPointY = (sy - h / 2f) + (h * config.focusZone.verticalRatio)
                    drawCircle(color = Color.Red, radius = 6.dp.toPx(), center = Offset(sx, focusPointY))
                    drawLine(
                        color = neonGreen,
                        start = Offset(centerX, centerY),
                        end = Offset(sx, focusPointY),
                        strokeWidth = 2.dp.toPx()
                    )
                }
            }

            val focusRadiusPx = size.width * config.focusAreaRadiusRatio
            drawCircle(
                color = neonBlue.copy(alpha = 0.35f),
                radius = focusRadiusPx,
                center = Offset(centerX, centerY),
                style = Stroke(
                    width = 2.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(15f, 15f), 0f)
                )
            )

            drawLine(neonBlue, Offset(centerX - 20f, centerY), Offset(centerX + 20f, centerY), 3f)
            drawLine(neonBlue, Offset(centerX, centerY - 20f), Offset(centerX, centerY + 20f), 3f)
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .background(Color(0xCC0A0F18), RoundedCornerShape(10.dp))
                    .border(1.dp, neonBlue, RoundedCornerShape(10.dp))
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Text("3B SİMÜLASYON ORTAMI", color = neonBlue, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text(
                    if (lockedTargetId != null) "HEDEF KİLİTLENDİ: Karakter #$lockedTargetId (${config.focusZone.label})"
                    else "Ekrana dokunup sürükleyerek kamerayı kaydırın",
                    color = Color.White,
                    fontSize = 11.sp
                )
            }

            Button(
                onClick = onBack,
                colors = ButtonDefaults.buttonColors(containerColor = neonBlue, contentColor = Color.Black)
            ) {
                Text("Kontrol Paneline Dön", fontWeight = FontWeight.Bold)
            }
        }
    }
}
