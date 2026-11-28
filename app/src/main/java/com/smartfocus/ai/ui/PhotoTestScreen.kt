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
fun PhotoTestScreen(onBack: () -> Unit) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var report by remember { mutableStateOf<PhotoReport?>(null) }
    var running by remember { mutableStateOf(false) }
    var useGpu by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("Galeriden normal bir kişi fotoğrafı seç.") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if(uri!=null && !running) {
            running=true; report=null; message="Model çalışıyor…"
            val gpu = useGpu
            val cfg = FocusRepository.config.value
            scope.launch {
                try {
                    report = withContext(Dispatchers.IO) {
                        val source = ImageDecoder.createSource(context.contentResolver,uri)
                        val bmp=ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                            decoder.allocator=ImageDecoder.ALLOCATOR_SOFTWARE
                            decoder.isMutableRequired=true
                            val w=info.size.width; val h=info.size.height
                            val factor=minOf(1f,1280f/maxOf(w,h))
                            decoder.setTargetSize((w*factor).roundToInt().coerceAtLeast(1),(h*factor).roundToInt().coerceAtLeast(1))
                        }
                        var delegate = "CPU"
                        val result = if(gpu) {
                            try { ObjectDetectorHelper(context,true).use { delegate="GPU delegate (kısmi olabilir)"; it.detectPhoto(bmp,cfg) } }
                            catch(e: Exception) { delegate="GPU başarısız; CPU: ${e.javaClass.simpleName}"; ObjectDetectorHelper(context).use { it.detectPhoto(bmp,cfg) } }
                            catch(e: LinkageError) { delegate="GPU kitaplığı kullanılamadı; CPU"; ObjectDetectorHelper(context).use { it.detectPhoto(bmp,cfg) } }
                        } else ObjectDetectorHelper(context).use { it.detectPhoto(bmp,cfg) }
                        val canvas=Canvas(bmp)
                        val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply{color=AndroidColor.GREEN;style=Paint.Style.STROKE;strokeWidth=3f}
                        result.candidates.forEach { d -> val r=d.boundingBox;canvas.drawRect(r.left*bmp.width,r.top*bmp.height,r.right*bmp.width,r.bottom*bmp.height,paint) }
                        PhotoReport(bmp,"Model çalıştı • $delegate • ${result.elapsedMs} ms\nKişi: ${result.candidates.size} • eşik: ${(cfg.confidenceThreshold*100).toInt()}%\n${result.rawSummary}")
                    }
                    message=report?.text.orEmpty()
                } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                catch (e: Throwable) { message="Test hatası: ${e.javaClass.simpleName}: ${e.message.orEmpty()}" }
                finally { running=false }
            }
        }
    }
    Column(Modifier.fillMaxSize().systemBarsPadding().padding(16.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick=onBack) { Text("Geri") }
            Text("Bağımsız fotoğraf testi",style=MaterialTheme.typography.headlineSmall)
        }
        Text("Bu test ekran paylaşımından ve otomatik kontrolden bağımsızdır. Fotoğraf cihazda işlenir, kaydedilmez.")
        Row { Checkbox(checked=useGpu,onCheckedChange={useGpu=it},enabled=!running); Text("GPU dene (desteklenmezse CPU)") }
        Button(onClick={picker.launch("image/*")},enabled=!running) { Text("Fotoğraf seç") }
        if(running) LinearProgressIndicator(Modifier.fillMaxWidth())
        Text(message)
        report?.let { Image(it.bitmap.asImageBitmap(),contentDescription="Fotoğraf algılama sonucu",modifier=Modifier.fillMaxWidth().heightIn(max=360.dp)) }
    }
}
