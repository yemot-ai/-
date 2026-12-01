package com.yemotai.hakolmitmunah

import android.content.ContentValues
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as NCanvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Color as NColor
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min

private data class PhotoItem(val uri: Uri, val bitmap: Bitmap, val zoom: Float = 1f, val panX: Float = 0f, val panY: Float = 0f)
private data class Cell(val x: Float, val y: Float, val w: Float, val h: Float)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = NColor.rgb(12, 18, 31)
        window.navigationBarColor = NColor.rgb(12, 18, 31)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(
                primary = Color(0xFF79DCCB), secondary = Color(0xFFFFC978),
                background = Color(0xFF0C121F), surface = Color(0xFF182438)
            )) { CollageStudio() }
        }
    }
}

@Composable
private fun CollageStudio() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var photos by remember { mutableStateOf<List<PhotoItem>>(emptyList()) }
    var selected by remember { mutableIntStateOf(0) }
    var template by remember { mutableIntStateOf(0) }
    var ratio by remember { mutableIntStateOf(0) }
    var gap by remember { mutableFloatStateOf(12f) }
    var corner by remember { mutableFloatStateOf(18f) }
    var border by remember { mutableFloatStateOf(0f) }
    var borderColor by remember { mutableIntStateOf(NColor.WHITE) }
    var background by remember { mutableIntStateOf(NColor.WHITE) }
    var status by remember { mutableStateOf("הוסיפו תמונות ובחרו תבנית") }
    var busy by remember { mutableStateOf(false) }
    var showPhotoTools by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(20)) { uris ->
        if (uris.isNotEmpty()) scope.launch {
            busy = true
            try {
                val decoded = withContext(Dispatchers.IO) { uris.mapNotNull { uri ->
                    runCatching { decode(context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }) }.getOrNull()?.let { PhotoItem(uri, it) }
                } }
                photos = (photos + decoded).take(20)
                selected = (photos.size - 1).coerceAtLeast(0)
                status = "נוספו ${decoded.size} תמונות · סך הכול ${photos.size}"
            } catch (e: Exception) { status = "לא ניתן לטעון את התמונות" }
            finally { busy = false }
        }
    }

    val cells = remember(photos.size, template) { makeCells(photos.size, template) }
    val preview = remember(photos, cells, ratio, gap, corner, border, borderColor, background) {
        if (photos.isEmpty()) null else renderCollage(photos, cells, ratioWidth(ratio), ratioHeight(ratio), gap, corner, border, borderColor, background, 900)
    }

    Column(Modifier.fillMaxSize().background(Color(0xFF0C121F)).verticalScroll(rememberScrollState())) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 15.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("קולאז׳ סטודיו", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Text("יוצרים קולאז׳ים מעוצבים בכמה צעדים", color = Color(0xFF9EACC2), fontSize = 12.sp)
            }
            Icon(Icons.Default.GridView, contentDescription = null, tint = Color(0xFF79DCCB), modifier = Modifier.size(30.dp))
        }

        Box(Modifier.fillMaxWidth().padding(horizontal = 14.dp).clip(RoundedCornerShape(22.dp))
            .background(Color(0xFF182438)).border(1.dp, Color(0xFF30425C), RoundedCornerShape(22.dp))
            .padding(10.dp), contentAlignment = Alignment.Center) {
            if (preview != null) {
                Canvas(Modifier.fillMaxWidth().aspectRatio(ratioWidth(ratio).toFloat() / ratioHeight(ratio)).pointerInput(photos, selected) {
                    detectTapGestures { p ->
                        if (cells.isNotEmpty()) {
                            val nx = p.x / size.width; val ny = p.y / size.height
                            val hit = cells.indexOfLast { nx >= it.x && nx <= it.x + it.w && ny >= it.y && ny <= it.y + it.h }
                            if (hit >= 0) selected = hit
                        }
                    }
                }.pointerInput(photos, selected) {
                    detectDragGestures { change, drag ->
                        change.consume()
                        if (selected in photos.indices) {
                            val old = photos[selected]
                            photos = photos.toMutableList().also { it[selected] = old.copy(panX = (old.panX + drag.x / size.width).coerceIn(-0.8f, 0.8f), panY = (old.panY + drag.y / size.height).coerceIn(-0.8f, 0.8f)) }
                        }
                    }
                }) {
                    drawIntoCanvas { c -> c.nativeCanvas.drawBitmap(preview, null, RectF(0f, 0f, size.width, size.height), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)) }
                }
                Text("הקישו על תמונה לבחירה · גררו לשינוי החיתוך", color = Color(0xFFB8C9D7), fontSize = 10.sp,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp).clip(CircleShape).background(Color(0xAA0C121F)).padding(horizontal = 10.dp, vertical = 5.dp))
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(30.dp)) {
                    Icon(Icons.Default.AddPhotoAlternate, null, tint = Color(0xFF79DCCB), modifier = Modifier.size(52.dp))
                    Text("הקולאז׳ הבא שלך מתחיל כאן", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Text("אפשר לשלב עד 20 תמונות בכל יצירה", color = Color(0xFF9EACC2), fontSize = 12.sp)
                }
            }
            if (busy) CircularProgressIndicator(color = Color(0xFF79DCCB))
        }
        Text(status, color = Color(0xFF9EACC2), fontSize = 11.sp, modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp))

        Column(Modifier.padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, enabled = !busy, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.AddPhotoAlternate, null); Spacer(Modifier.width(6.dp)); Text("הוספת תמונות")
                }
                OutlinedButton(onClick = { if (selected in photos.indices) { photos = photos.toMutableList().also { it.removeAt(selected) }; selected = (selected - 1).coerceAtLeast(0) } }, enabled = photos.isNotEmpty(), modifier = Modifier.weight(1f)) { Text("הסרת תמונה") }
            }

            Panel("בחירת תבנית · ${photos.size} תמונות") {
                val names = listOf("רשת קלאסית", "רשת צפופה", "תמונה מובילה", "פס אופקי", "פס אנכי", "מגזין", "לבנים", "א-סימטרי", "שלוש תמונות", "רצועות")
                names.forEachIndexed { i, name ->
                    FilterChip(selected = template == i, onClick = { template = i }, label = { Text(name) })
                }
                Text("התבנית מסתדרת אוטומטית לפי מספר התמונות שנבחרו.", color = Color(0xFF9EACC2), fontSize = 11.sp)
            }

            Panel("גודל ויחס תמונה") {
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    listOf("ריבוע", "4:5", "3:4", "16:9", "9:16").forEachIndexed { i, name ->
                        FilterChip(selected = ratio == i, onClick = { ratio = i }, label = { Text(name) })
                    }
                }
            }

            Panel("רווחים, פינות ומסגרות") {
                SettingSlider("רווח בין תמונות", gap, 0f..36f) { gap = it }
                SettingSlider("עיגול פינות", corner, 0f..48f) { corner = it }
                SettingSlider("עובי מסגרת", border, 0f..20f) { border = it }
                Text("צבע מסגרת", color = Color.White, fontSize = 12.sp)
                Palette(borderColor) { borderColor = it }
            }

            Panel("רקע הקולאז׳") {
                Palette(background) { background = it }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("לבן" to NColor.WHITE, "שחור" to NColor.BLACK, "שקוף" to NColor.TRANSPARENT).forEach { (name, color) ->
                        FilterChip(selected = background == color, onClick = { background = color }, label = { Text(name) })
                    }
                }
            }

            Panel("עריכת תמונה נבחרת") {
                if (photos.isEmpty()) Text("בחרו תמונות כדי לערוך כל תמונה בנפרד", color = Color(0xFF9EACC2), fontSize = 12.sp)
                else {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        photos.forEachIndexed { i, p ->
                            Box(Modifier.size(54.dp).clip(RoundedCornerShape(9.dp)).border(if (selected == i) 3.dp else 1.dp, if (selected == i) Color(0xFF79DCCB) else Color.Gray, RoundedCornerShape(9.dp)).clickable { selected = i }) {
                                androidx.compose.foundation.Image(bitmap = androidx.compose.ui.graphics.asImageBitmap(p.bitmap), contentDescription = null, modifier = Modifier.fillMaxSize())
                            }
                        }
                    }
                    val p = photos.getOrNull(selected)
                    if (p != null) {
                        SettingSlider("זום וחיתוך", p.zoom, 1f..3f) { v -> updatePhoto(photos, selected) { it.copy(zoom = v) }.also { photos = it } }
                        SettingSlider("מיקום אופקי", p.panX, -0.8f..0.8f) { v -> updatePhoto(photos, selected) { it.copy(panX = v) }.also { photos = it } }
                        SettingSlider("מיקום אנכי", p.panY, -0.8f..0.8f) { v -> updatePhoto(photos, selected) { it.copy(panY = v) }.also { photos = it } }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { if (selected > 0) { val a = photos.toMutableList(); val x = a.removeAt(selected); a.add(selected - 1, x); photos = a; selected-- } }, enabled = selected > 0) { Text("הזזת תמונה ←") }
                            OutlinedButton(onClick = { if (selected < photos.lastIndex) { val a = photos.toMutableList(); val x = a.removeAt(selected); a.add(selected + 1, x); photos = a; selected++ } }, enabled = selected < photos.lastIndex) { Text("הזזת תמונה →") }
                        }
                        Text("הגדלה, מיקום וחיתוך נשמרים בנפרד לכל תמונה.", color = Color(0xFF9EACC2), fontSize = 11.sp)
                    }
                }
            }

            Panel("ייצוא באיכות גבוהה") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(onClick = {
                        if (photos.isNotEmpty()) scope.launch {
                            busy = true
                            val ok = withContext(Dispatchers.IO) { runCatching {
                                val b = renderCollage(photos, cells, ratioWidth(ratio), ratioHeight(ratio), gap, corner, border, borderColor, if (background == NColor.TRANSPARENT) NColor.WHITE else background, 2400)
                                save(context, b, false)
                            }.getOrDefault(false) }
                            status = if (ok) "הקולאז׳ נשמר בגלריה באיכות גבוהה" else "שמירת הקולאז׳ נכשלה"
                            busy = false
                        }
                    }, enabled = photos.isNotEmpty() && !busy, modifier = Modifier.weight(1f)) { Icon(Icons.Default.Download, null); Text("שמירת JPG") }
                    OutlinedButton(onClick = {
                        if (photos.isNotEmpty()) scope.launch {
                            busy = true
                            val ok = withContext(Dispatchers.IO) { runCatching {
                                val b = renderCollage(photos, cells, ratioWidth(ratio), ratioHeight(ratio), gap, corner, border, borderColor, NColor.TRANSPARENT, 2400)
                                save(context, b, true)
                            }.getOrDefault(false) }
                            status = if (ok) "PNG נשמר עם רקע שקוף" else "שמירת PNG נכשלה"
                            busy = false
                        }
                    }, enabled = photos.isNotEmpty() && !busy, modifier = Modifier.weight(1f)) { Text("PNG שקוף") }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable private fun Panel(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color(0xFF182438)).border(1.dp, Color(0xFF30425C), RoundedCornerShape(18.dp)).padding(13.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Text(title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        content()
    }
}
@Composable private fun SettingSlider(title: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Column {
        Text("$title · ${"%.2f".format(value)}", color = Color(0xFFB8C9D7), fontSize = 12.sp)
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}
@Composable private fun Palette(selected: Int, onPick: (Int) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        listOf(NColor.WHITE, NColor.BLACK, NColor.rgb(20,34,55), NColor.rgb(238,220,194), NColor.rgb(121,220,203), NColor.RED, NColor.BLUE, NColor.YELLOW, NColor.MAGENTA, NColor.CYAN).forEach { c ->
            Box(Modifier.size(30.dp).clip(CircleShape).background(Color(c)).border(if (c == selected) 3.dp else 1.dp, Color(0xFF79DCCB), CircleShape).clickable { onPick(c) })
        }
    }
}
private fun updatePhoto(list: List<PhotoItem>, index: Int, change: (PhotoItem) -> PhotoItem): List<PhotoItem> =
    list.toMutableList().also { if (index in it.indices) it[index] = change(it[index]) }

private fun decode(input: Bitmap?): Bitmap? {
    if (input == null) return null
    val scale = min(1f, 2200f / max(input.width, input.height))
    if (scale >= 1f) return input
    return Bitmap.createScaledBitmap(input, (input.width * scale).toInt(), (input.height * scale).toInt(), true)
}
private fun ratioWidth(i: Int) = when(i) { 1 -> 4; 2 -> 3; 3 -> 16; 4 -> 9; else -> 1 }
private fun ratioHeight(i: Int) = when(i) { 1 -> 5; 2 -> 4; 3 -> 9; 4 -> 16; else -> 1 }

private fun makeCells(count: Int, template: Int): List<Cell> {
    if (count <= 0) return emptyList()
    if (count == 1) return listOf(Cell(0f,0f,1f,1f))
    val n = count
    return when(template) {
        2 -> if (n == 2) listOf(Cell(0f,0f,0.62f,1f), Cell(0.64f,0f,0.36f,1f)) else {
            listOf(Cell(0f,0f,0.66f,0.66f)) + (1 until n).map { i -> Cell(0.68f, ((i-1).toFloat()/(n-1)), 0.32f, (1f/(n-1)).coerceAtMost(0.5f)) }
        }
        3 -> gridCells(n, 1, n)
        4 -> gridCells(n, n, 1)
        5 -> if (n == 2) listOf(Cell(0f,0f,0.58f,1f),Cell(0.60f,0f,0.40f,1f)) else gridCells(n,2,(n+1)/2)
        6 -> masonryCells(n)
        7 -> if(n >= 4) listOf(Cell(0f,0f,0.66f,0.49f),Cell(0.68f,0f,0.32f,0.49f),Cell(0f,0.51f,0.32f,0.49f),Cell(0.34f,0.51f,0.66f,0.49f)) + (4 until n).map { j -> Cell(((j-4)%3)*0.333f, 0.76f + ((j-4)/3)*0.12f, 0.32f, 0.11f) } else gridCells(n,2,1)
        8 -> if(n >= 3) listOf(Cell(0f,0f,0.5f,0.5f),Cell(0.5f,0f,0.5f,0.5f),Cell(0f,0.5f,1f,0.5f)) + (3 until n).map { j -> Cell(((j-3)%3)*0.333f, 0.84f + ((j-3)/3)*0.08f, 0.32f, 0.07f) } else gridCells(n,2,1)
        9 -> gridCells(n, 1, n)
        else -> gridCells(n, kotlin.math.ceil(kotlin.math.sqrt(n.toDouble())).toInt(), kotlin.math.ceil(n.toDouble()/kotlin.math.ceil(kotlin.math.sqrt(n.toDouble()))).toInt())
    }
}
private fun gridCells(n: Int, cols: Int, rows: Int): List<Cell> = (0 until n).map { i ->
    val w = 1f/cols; val h = 1f/rows
    Cell((i%cols)*w,(i/cols)*h,w,h)
}
private fun masonryCells(n: Int): List<Cell> {
    if (n == 2) return listOf(Cell(0f,0f,0.5f,1f),Cell(0.5f,0f,0.5f,1f))
    val result = mutableListOf<Cell>()
    for (i in 0 until n) {
        val col = i%2; val row = i/2
        val rows = (n+1)/2
        result += Cell(col*0.5f, row.toFloat()/rows, 0.5f, 1f/rows)
    }
    return result
}

private fun renderCollage(photos: List<PhotoItem>, cells: List<Cell>, rw: Int, rh: Int, gap: Float, radius: Float, border: Float, borderColor: Int, bg: Int, size: Int): Bitmap {
    val w = size * rw / max(rw,rh); val h = size * rh / max(rw,rh)
    val out = Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888)
    val canvas = NCanvas(out)
    canvas.drawColor(bg)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    photos.forEachIndexed { i, photo ->
        val cell = cells.getOrNull(i) ?: return@forEachIndexed
        val inset = gap * size / 900f / 2f
        val rect = RectF(cell.x*w+inset,cell.y*h+inset,(cell.x+cell.w)*w-inset,(cell.y+cell.h)*h-inset)
        val path = Path().apply { addRoundRect(rect, radius*size/900f, radius*size/900f, Path.Direction.CW) }
        val save = canvas.save()
        canvas.clipPath(path)
        val bmp = photo.bitmap
        val base = max(rect.width()/bmp.width, rect.height()/bmp.height) * photo.zoom
        val dw = bmp.width*base; val dh = bmp.height*base
        val cx = rect.centerX() + photo.panX*rect.width()
        val cy = rect.centerY() + photo.panY*rect.height()
        canvas.drawBitmap(bmp,null,RectF(cx-dw/2,cy-dh/2,cx+dw/2,cy+dh/2),paint)
        canvas.restoreToCount(save)
        if (border > 0f) {
            val bp = Paint(Paint.ANTI_ALIAS_FLAG).apply { style=Paint.Style.STROKE; color=borderColor; strokeWidth=border*size/900f }
            canvas.drawPath(path,bp)
        }
    }
    return out
}
private fun save(context: android.content.Context, bitmap: Bitmap, png: Boolean): Boolean {
    return try {
        val ext = if(png) "png" else "jpg"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME,"Collage_${System.currentTimeMillis()}.$ext")
            put(MediaStore.Images.Media.MIME_TYPE,if(png) "image/png" else "image/jpeg")
            put(MediaStore.Images.Media.RELATIVE_PATH,"Pictures/CollageStudio")
        }
        val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,values) ?: return false
        context.contentResolver.openOutputStream(uri)?.use { bitmap.compress(if(png) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG,96,it) } ?: false
    } catch(_:Exception) { false }
}
