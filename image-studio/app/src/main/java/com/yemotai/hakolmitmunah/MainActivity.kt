package com.yemotai.hakolmitmunah

import android.content.ContentValues
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material3.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(12, 18, 31)
        window.navigationBarColor = android.graphics.Color.rgb(12, 18, 31)
        setContent { MaterialTheme(colorScheme = darkColorScheme(
            primary = Color(0xFF70D7C7),
            secondary = Color(0xFFFFC96B),
            background = Color(0xFF0C121F),
            surface = Color(0xFF172235)
        )) { PhotoStudioApp() } }
    }
}

@Composable
private fun PhotoStudioApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var original by remember { mutableStateOf<Bitmap?>(null) }
    var current by remember { mutableStateOf<Bitmap?>(null) }
    var collageImages by remember { mutableStateOf<List<Bitmap>>(emptyList()) }
    var mode by remember { mutableStateOf("edit") }
    var brightness by remember { mutableFloatStateOf(0f) }
    var contrast by remember { mutableFloatStateOf(1f) }
    var saturation by remember { mutableFloatStateOf(1f) }
    var message by remember { mutableStateOf("בחר תמונה כדי להתחיל ליצור") }
    var busy by remember { mutableStateOf(false) }
    var overlayText by remember { mutableStateOf("") }
    var textLayers by remember { mutableStateOf(listOf<String>()) }
    var collageGap by remember { mutableFloatStateOf(14f) }
    var collageColumns by remember { mutableIntStateOf(2) }
    var collageCorner by remember { mutableFloatStateOf(18f) }
    var collageBackground by remember { mutableStateOf(AndroidColor.WHITE) }
    var collageRatio by remember { mutableStateOf("ריבוע") }

    val singlePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            busy = true
            val bmp = withContext(Dispatchers.IO) { decodeBitmap(context, uri) }
            original = bmp
            current = bmp
            brightness = 0f; contrast = 1f; saturation = 1f
            message = if (bmp != null) "התמונה נטענה בהצלחה" else "לא ניתן לפתוח את התמונה"
            busy = false
        }
    }
    val multiPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(9)) { uris ->
        if (uris.isNotEmpty()) scope.launch {
            busy = true
            val loaded = withContext(Dispatchers.IO) { uris.mapNotNull { decodeBitmap(context, it) } }
            collageImages = loaded
            mode = "collage"
            message = "נטענו ${loaded.size} תמונות לקולאז׳"
            busy = false
        }
    }

    Column(Modifier.fillMaxSize().background(Color(0xFF0C121F))) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("הכל מתמונה", color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("סטודיו יצירה ועריכת תמונות", color = Color(0xFF9EACC2), style = MaterialTheme.typography.labelMedium)
            }
            Box(Modifier.size(42.dp).clip(CircleShape).background(Color(0xFF233A59)), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Color(0xFF70D7C7))
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ModeButton("עריכת תמונה", mode == "edit", Modifier.weight(1f)) { mode = "edit" }
            ModeButton("קולאז׳", mode == "collage", Modifier.weight(1f)) { mode = "collage" }
        }
        Box(Modifier.weight(1f).fillMaxWidth().padding(16.dp).clip(RoundedCornerShape(24.dp)).background(Color(0xFF172235)), contentAlignment = Alignment.Center) {
            val preview = if (mode == "collage") makeCollagePreview(collageImages, collageGap.toInt(), collageColumns, collageCorner, collageBackground, collageRatio) else current
            val displayPreview = if (mode == "edit" && preview != null) renderTextLayers(preview, textLayers) else preview
            if (displayPreview != null) {
                Image(displayPreview.asImageBitmap(), contentDescription = "תצוגה מקדימה", modifier = Modifier.fillMaxSize().padding(8.dp), contentScale = ContentScale.Fit)
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(24.dp)) {
                    Icon(if (mode == "collage") Icons.Default.Collections else Icons.Default.AddPhotoAlternate, contentDescription = null, tint = Color(0xFF70D7C7), modifier = Modifier.size(54.dp))
                    Text(if (mode == "collage") "בחר מספר תמונות ליצירת קולאז׳" else "היצירה שלך מתחילה כאן", color = Color.White, fontWeight = FontWeight.SemiBold)
                    Text("כל העיבוד והשמירה מתבצעים במכשיר", color = Color(0xFF9EACC2), style = MaterialTheme.typography.bodySmall)
                }
            }
            if (busy) CircularProgressIndicator(color = Color(0xFF70D7C7), modifier = Modifier.align(Alignment.Center))
        }
        Text(message, color = Color(0xFF9EACC2), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 20.dp))
        if (mode == "collage") {
            Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("עיצוב הקולאז׳", color = Color.White, fontWeight = FontWeight.Bold)
                Text("פריסת תמונות", color = Color(0xFF9EACC2), style = MaterialTheme.typography.labelSmall)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(1, 2, 3).forEach { count ->
                        FilterChip(selected = collageColumns == count, onClick = { collageColumns = count }, label = { Text(count.toString() + " טורים") })
                    }
                }
                Text("מרווח בין התמונות: " + collageGap.toInt() + " px", color = Color.White, style = MaterialTheme.typography.bodySmall)
                Slider(value = collageGap, onValueChange = { collageGap = it }, valueRange = 0f..48f)
                Text("עיגול פינות: " + collageCorner.toInt(), color = Color.White, style = MaterialTheme.typography.bodySmall)
                Slider(value = collageCorner, onValueChange = { collageCorner = it }, valueRange = 0f..64f)
                Text("יחס תמונה", color = Color(0xFF9EACC2), style = MaterialTheme.typography.labelSmall)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("ריבוע", "לרוחב", "לאורך").forEach { ratio ->
                        FilterChip(selected = collageRatio == ratio, onClick = { collageRatio = ratio }, label = { Text(ratio) })
                    }
                }
                Text("צבע רקע", color = Color(0xFF9EACC2), style = MaterialTheme.typography.labelSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    listOf(AndroidColor.WHITE, AndroidColor.BLACK, AndroidColor.rgb(18, 32, 54), AndroidColor.rgb(239, 224, 198), AndroidColor.rgb(112, 215, 199)).forEach { color ->
                        Surface(onClick = { collageBackground = color }, modifier = Modifier.size(30.dp), color = Color(color), shape = CircleShape, border = if (collageBackground == color) androidx.compose.foundation.BorderStroke(2.dp, Color(0xFF70D7C7)) else null) {}
                    }
                }
            }
        }
        if (mode == "edit" && original != null) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { current?.let { current = rotateBitmap(it) } }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.RotateRight, contentDescription = null); Spacer(Modifier.width(4.dp)); Text("סיבוב")
                    }
                    OutlinedButton(onClick = { current?.let { current = cropSquare(it) } }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Crop, contentDescription = null); Spacer(Modifier.width(4.dp)); Text("חיתוך ריבוע")
                    }
                    OutlinedButton(onClick = { current = original; brightness=0f; contrast=1f; saturation=1f; textLayers=emptyList() }, modifier = Modifier.weight(1f)) {
                        Text("איפוס")
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = overlayText, onValueChange = { overlayText = it }, label = { Text("טקסט להוספה") }, modifier = Modifier.weight(1f), singleLine = true)
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = { if (overlayText.isNotBlank()) { textLayers = textLayers + overlayText.trim(); overlayText = "" } }, enabled = overlayText.isNotBlank()) { Text("הוסף") }
                }
                if (textLayers.isNotEmpty()) {
                    Text("שכבות טקסט: ${textLayers.size}", color = Color(0xFF70D7C7), style = MaterialTheme.typography.labelMedium)
                    textLayers.forEachIndexed { i, layer ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(layer, color = Color.White, modifier = Modifier.weight(1f), maxLines = 1)
                            TextButton(onClick = { textLayers = textLayers.filterIndexed { index, _ -> index != i } }) { Text("הסר") }
                        }
                    }
                }
                Adjustment("בהירות", brightness, -80f, 80f) { brightness = it; current = renderAdjusted(original!!, brightness, contrast, saturation) }
                Adjustment("ניגודיות", contrast, 0.5f, 1.8f) { contrast = it; current = renderAdjusted(original!!, brightness, contrast, saturation) }
                Adjustment("רוויה", saturation, 0f, 2f) { saturation = it; current = renderAdjusted(original!!, brightness, contrast, saturation) }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = false, onClick = { brightness=0f; contrast=1f; saturation=1f; current=original }, label = { Text("מקורי") })
                    FilterChip(selected = false, onClick = { contrast=1.25f; saturation=1.2f; current=renderAdjusted(original!!, brightness, contrast, saturation) }, label = { Text("חי") })
                    FilterChip(selected = false, onClick = { saturation=0f; contrast=1.1f; current=renderAdjusted(original!!, brightness, contrast, saturation) }, label = { Text("שחור לבן") })
                    FilterChip(selected = false, onClick = { contrast=0.9f; saturation=0.65f; brightness=8f; current=renderAdjusted(original!!, brightness, contrast, saturation) }, label = { Text("וינטג׳") })
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = { if (mode == "collage") multiPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) else singlePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, modifier = Modifier.weight(1f), enabled = !busy) {
                Icon(if (mode == "collage") Icons.Default.Collections else Icons.Default.AddPhotoAlternate, contentDescription = null)
                Spacer(Modifier.width(6.dp)); Text(if (mode == "collage") "בחירת תמונות" else "פתיחת תמונה")
            }
            Button(onClick = {
                scope.launch {
                    busy = true
                    val output = withContext(Dispatchers.IO) { if (mode == "collage") makeCollage(collageImages, collageGap.toInt(), collageColumns, collageCorner, collageBackground, collageRatio) else current?.let { renderTextLayers(it, textLayers) } }
                    val ok = output?.let { saveBitmap(context, it) } ?: false
                    message = if (ok) "נשמר בהצלחה בגלריה" else "לא ניתן לשמור כרגע"
                    busy = false
                }
            }, modifier = Modifier.weight(1f), enabled = !busy && (if (mode == "collage") collageImages.size >= 2 else current != null)) {
                Icon(Icons.Default.Download, contentDescription = null)
                Spacer(Modifier.width(6.dp)); Text("שמירה")
            }
        }
    }
}

@Composable
private fun ModeButton(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    FilledTonalButton(onClick = onClick, modifier = modifier, colors = ButtonDefaults.filledTonalButtonColors(
        containerColor = if (selected) Color(0xFF244D58) else Color(0xFF172235),
        contentColor = if (selected) Color(0xFF8CE8D8) else Color(0xFFB8C4D6)
    )) { Text(label, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal) }
}

@Composable
private fun Adjustment(label: String, value: Float, min: Float, max: Float, onChange: (Float) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Color.White, modifier = Modifier.width(76.dp), style = MaterialTheme.typography.bodySmall)
        Slider(value = value, onValueChange = onChange, valueRange = min..max, modifier = Modifier.weight(1f))
    }
}

private fun decodeBitmap(context: android.content.Context, uri: Uri): Bitmap? = try {
    context.contentResolver.openInputStream(uri)?.use { input ->
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        var sample = 1
        while (opts.outWidth / sample > 2400 || opts.outHeight / sample > 2400) sample *= 2
        val decode = BitmapFactory.Options().apply { inSampleSize = sample; inPreferredConfig = Bitmap.Config.ARGB_8888 }
        BitmapFactory.decodeStream(input, null, decode)
    }
} catch (_: Exception) { null }

private fun renderAdjusted(source: Bitmap, brightness: Float, contrast: Float, saturation: Float): Bitmap? = try {
    val result = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
    val sat = ColorMatrix().apply { setSaturation(saturation) }
    val c = contrast
    val b = brightness
    val adjust = ColorMatrix(floatArrayOf(
        c,0f,0f,0f,b, 0f,c,0f,0f,b, 0f,0f,c,0f,b, 0f,0f,0f,1f,0f
    ))
    sat.postConcat(adjust)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { colorFilter = ColorMatrixColorFilter(sat) }
    AndroidCanvas(result).drawBitmap(source, 0f, 0f, paint)
    result
} catch (_: Exception) { null }

private fun makeCollagePreview(images: List<Bitmap>, gap: Int, columns: Int, corner: Float, background: Int, ratio: String): Bitmap? = if (images.size >= 2) makeCollage(images, gap, columns, corner, background, ratio) else null

private fun makeCollage(images: List<Bitmap>, gap: Int = 14, columns: Int = 2, corner: Float = 18f, background: Int = AndroidColor.WHITE, ratio: String = "ריבוע"): Bitmap? {
    return try {
        if (images.size < 2) null else {
            val w = if (ratio == "לאורך") 1000 else if (ratio == "לרוחב") 1400 else 1200
            val h = if (ratio == "לאורך") 1400 else if (ratio == "לרוחב") 1000 else 1200
            val output = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = AndroidCanvas(output)
            canvas.drawColor(background)
            val safeGap = gap.coerceIn(0, 64)
            val cols = columns.coerceIn(1, 3)
            val rows = (images.size + cols - 1) / cols
            val cellW = (w - safeGap * (cols + 1)) / cols
            val cellH = (h - safeGap * (rows + 1)) / rows
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            images.take(9).forEachIndexed { index, bmp ->
                val col = index % cols; val row = index / cols
                val left = safeGap + col * (cellW + safeGap); val top = safeGap + row * (cellH + safeGap)
                val src = centerCropRect(bmp.width, bmp.height, cellW, cellH)
                val rect = RectF(left.toFloat(), top.toFloat(), (left+cellW).toFloat(), (top+cellH).toFloat())
                val save = canvas.save()
                val path = android.graphics.Path().apply { addRoundRect(rect, corner.coerceIn(0f, 80f), corner.coerceIn(0f, 80f), android.graphics.Path.Direction.CW) }
                canvas.clipPath(path)
                canvas.drawBitmap(bmp, src, rect, paint)
                canvas.restoreToCount(save)
            }
            output
        }
    } catch (_: Exception) { null }
}

private fun centerCropRect(sw: Int, sh: Int, dw: Int, dh: Int): Rect {
    val sourceRatio = sw.toFloat() / sh
    val destRatio = dw.toFloat() / dh
    return if (sourceRatio > destRatio) {
        val width = (sh * destRatio).toInt()
        Rect((sw-width)/2, 0, (sw+width)/2, sh)
    } else {
        val height = (sw / destRatio).toInt()
        Rect(0, (sh-height)/2, sw, (sh+height)/2)
    }
}


private fun rotateBitmap(source: Bitmap): Bitmap? = try {
    val out = Bitmap.createBitmap(source.height, source.width, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(out)
    val matrix = android.graphics.Matrix().apply { postTranslate(-source.width / 2f, -source.height / 2f); postRotate(90f); postTranslate(out.width / 2f, out.height / 2f) }
    canvas.drawBitmap(source, matrix, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
    out
} catch (_: Exception) { null }

private fun cropSquare(source: Bitmap): Bitmap? = try {
    val side = min(source.width, source.height)
    val left = (source.width - side) / 2
    val top = (source.height - side) / 2
    Bitmap.createBitmap(source, left, top, side, side)
} catch (_: Exception) { null }

private fun renderTextLayers(source: Bitmap, layers: List<String>): Bitmap = try {
    if (layers.isEmpty()) source else {
        val out = source.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = AndroidCanvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.WHITE
            textAlign = Paint.Align.CENTER
            textSize = max(34f, source.width * 0.065f)
            typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD)
            setShadowLayer(5f, 2f, 2f, AndroidColor.BLACK)
        }
        val lineHeight = paint.textSize * 1.35f
        val startY = source.height * 0.78f - (layers.size - 1) * lineHeight / 2f
        layers.forEachIndexed { index, text -> canvas.drawText(text, source.width / 2f, startY + index * lineHeight, paint) }
        out
    }
} catch (_: Exception) { source }

private fun saveBitmap(context: android.content.Context, bitmap: Bitmap): Boolean {
    return try {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "HaKolMiTmunah_${System.currentTimeMillis()}.jpg")
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/HaKolMiTmunah")
        }
        val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        if (uri == null) false else context.contentResolver.openOutputStream(uri)?.use {
            bitmap.compress(Bitmap.CompressFormat.JPEG, 94, it)
        } ?: false
    } catch (_: Exception) { false }
}
