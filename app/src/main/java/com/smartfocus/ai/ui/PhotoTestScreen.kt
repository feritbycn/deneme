package com.smartfocus.ai.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.Color as AndroidColor
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.smartfocus.ai.ai.ObjectDetectorHelper
import com.smartfocus.ai.model.FocusRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private data class PhotoReport(val bitmap: Bitmap, val text: String)

@Composable
fun PhotoTestScreen(onBack: () -> Unit, initialFrame: Bitmap? = null) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var report by remember { mutableStateOf<PhotoReport?>(null) }
    var sourceFrame by remember { mutableStateOf(initialFrame) }
    var running by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("Galeriden fotoğraf seç veya son yakalanan kareyi karşılaştır.") }
    fun runComparison(uri: Uri? = null) {
        if(running || (uri==null && sourceFrame==null)) return
        running=true; report=null; message="Aynı görüntü CPU ve GPU ile karşılaştırılıyor…"
        val cfg=FocusRepository.config.value
        val previous=sourceFrame
        scope.launch {
            try {
                val output=withContext(Dispatchers.IO) {
                    val bmp=if(uri!=null) {
                        ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver,uri)) { decoder,info,_ ->
                            decoder.allocator=ImageDecoder.ALLOCATOR_SOFTWARE
                            val w=info.size.width; val h=info.size.height
                            val factor=minOf(1f,1280f/maxOf(w,h))
                            decoder.setTargetSize((w*factor).roundToInt().coerceAtLeast(1),(h*factor).roundToInt().coerceAtLeast(1))
                        }
                    } else requireNotNull(previous)
                    val cpu=ObjectDetectorHelper(context).use { it.detectPhoto(bmp,cfg) }
                    val gpu=runCatching { ObjectDetectorHelper(context,true).use { it.detectPhoto(bmp,cfg) } }
                    val result=gpu.getOrNull() ?: cpu
                    val annotated=bmp.copy(Bitmap.Config.ARGB_8888,true) ?: error("Görüntü kopyalanamadı")
                    val canvas=Canvas(annotated)
                    val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply{color=AndroidColor.GREEN;style=Paint.Style.STROKE;strokeWidth=3f}
                    result.candidates.forEach { d -> val r=d.boundingBox;canvas.drawRect(r.left*bmp.width,r.top*bmp.height,r.right*bmp.width,r.bottom*bmp.height,paint) }
                    val details="Kare: ${bmp.width} × ${bmp.height}\nCPU: ${cpu.elapsedMs} ms • ${cpu.candidates.size} kişi\n${cpu.rawSummary}\n\n"+
                        (gpu.getOrNull()?.let { "GPU delegate (kısmi olabilir): ${it.elapsedMs} ms • ${it.candidates.size} kişi\n${it.rawSummary}" }
                            ?: "GPU kullanılamadı: ${gpu.exceptionOrNull()?.javaClass?.simpleName} • ${gpu.exceptionOrNull()?.message.orEmpty()}")+
                        "\nÇerçeveler: ${if(gpu.isSuccess) "GPU" else "CPU"} sonucu."
                    Pair(bmp,PhotoReport(annotated,details))
                }
                sourceFrame=output.first; report=output.second;message=output.second.text
            } catch(e: kotlinx.coroutines.CancellationException){throw e}
            catch(e: Throwable){message="Test hatası: ${e.javaClass.simpleName}: ${e.message.orEmpty()}"}
            finally{running=false}
        }
    }
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.GetContent()){uri:Uri?-> if(uri!=null) runComparison(uri)}
    LaunchedEffect(initialFrame){if(initialFrame!=null) runComparison()}
    Column(Modifier.fillMaxSize().systemBarsPadding().padding(16.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick=onBack){Text("Geri")}
            Text("Bağımsız fotoğraf testi",style=MaterialTheme.typography.headlineSmall,color=MaterialTheme.colorScheme.onBackground)
        }
        Text("Her iki motor aynı görüntüyü ve eşiği kullanır. Fotoğraf yalnız cihaz belleğinde işlenir.",color=MaterialTheme.colorScheme.onBackground)
        Row(horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            Button(onClick={picker.launch("image/*")},enabled=!running){Text("Fotoğraf seç")}
            OutlinedButton(onClick={runComparison()},enabled=!running && sourceFrame!=null){Text("Tekrar karşılaştır")}
        }
        if(running) LinearProgressIndicator(Modifier.fillMaxWidth())
        Text(message,color=MaterialTheme.colorScheme.onBackground)
        report?.let { Image(it.bitmap.asImageBitmap(),contentDescription="Fotoğraf algılama sonucu",modifier=Modifier.fillMaxWidth().heightIn(max=360.dp)) }
    }
}
