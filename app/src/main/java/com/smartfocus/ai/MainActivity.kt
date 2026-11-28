package com.smartfocus.ai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material3.*
import androidx.compose.ui.graphics.Color
import com.smartfocus.ai.model.FocusRepository
import com.smartfocus.ai.ui.DashboardScreen
import com.smartfocus.ai.ui.SimulationCanvasScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        FocusRepository.initialize(applicationContext)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Color(0xFF00E5FF), background = Color(0xFF06090F), surface = Color(0xFF0D131F))) {
                var inSimulation by rememberSaveable { mutableStateOf(false) }
                BackHandler(inSimulation) { inSimulation = false }
                if (inSimulation) SimulationCanvasScreen(onBack = { inSimulation = false })
                else DashboardScreen(onOpenSimulation = { inSimulation = true })
            }
        }
    }
}
