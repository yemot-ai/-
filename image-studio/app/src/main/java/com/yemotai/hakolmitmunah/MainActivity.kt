package com.yemotai.hakolmitmunah

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as NativeCanvas
import android.graphics.Color as NativeColor
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Path as NativePath
import android.graphics.Rect
import android.graphics.RectF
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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = NativeColor.rgb(10, 16, 29)
        window.navigationBarColor = NativeColor.rgb(10, 16, 29)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(
                primary = Color(0xFF70D7C7),
                secondary = Color(0xFFFFC96B),
                background = Color(0xFF0A101D),
                surface = Color(0xFF172235)
            )) { HaKolStudio() }
        }
    }
}

@Composable
private fun HaKolStudio() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var layers by remember { mutableStateOf<List<EditorLayer>>(emptyList()) }
    var selectedId by remember { mutableStateOf<String?>(null) }
    var tool by remember { mutableStateOf(StudioTool.SELECT) }
    var status by remember { mutableStateOf("בחר תמונה והתחל ליצור") }
    var busy by remember { mutableStateOf(false) }
    var textDraft by remember { mutableStateOf("") }
    var brushColor by remember { mutableIntStateOf(NativeColor.WHITE) }
    var brushWidth by remember { mutableFloatStateOf(0.008f) }
    var textSize by remember { mutableFloatStateOf(0.065f) }
    var backgroundColor by remember { mutableIntStateOf(NativeColor.WHITE) }
    var showLayerPanel by remember { mutableStateOf(true) }
    val selectedPhoto = layers.filterIsInstance<PhotoLayer>().firstOrNull { it.id == selectedId }
    val selectedText = layers.filterIsInstance<TextLayer>().firstOrNull { it.id == selectedId }

    fun changeLayer(id: String, transform: (EditorLayer) -> EditorLayer) {
        layers = layers.map { if (it.id == id) transform(it) else it }
    }

    val photosPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(12)
    ) { uris ->
        if (uris.isNotEmpty()) scope.launch {
            busy = true
            try {
                val loaded = withContext(Dispatchers.IO) { uris.mapNotNull { decodeBitmap(context, it) } }
                if (loaded.isEmpty()) status = "לא ניתן לפתוח את התמונות שנבחרו"
                else {
                    val baseExists = layers.filterIsInstance<PhotoLayer>().any { it.isBase }
                    val newLayers = loaded.mapIndexed { index, bitmap ->
                        val makeBase = !baseExists && index == 0
                        PhotoLayer(
                            id = newId(), bitmap = bitmap,
                            x = if (makeBase) 0.5f else 0.25f + (index % 3) * 0.25f,
                            y = if (makeBase) 0.5f else 0.28f + (index % 3) * 0.20f,
                            scale = if (makeBase) 1f else 0.36f, isBase = makeBase
                        )
                    }
                    layers = layers + newLayers
                    selectedId = newLayers.last().id
                    status = "נטענו ${loaded.size} תמונות כשכבות עצמאיות"
                }
            } catch (e: Exception) {
                status = "שגיאה בפתיחת תמונות: ${e.message ?: "לא ידועה"}"
            } finally { busy = false }
        }
    }

    val preview = remember(layers, backgroundColor) {
        if (layers.isEmpty()) null else renderScene(layers, 1000, 1000, backgroundColor)
    }

    Column(Modifier.fillMaxSize().background(Color(0xFF0A101D)).verticalScroll(rememberScrollState())) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("הכל מתמונה", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                Text("סטודיו יצירה ועריכת תמונות · עובד במכשיר", color = Color(0xFF9EACC2), fontSize = 11.sp)
            }
            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Color(0xFF70D7C7), modifier = Modifier.size(30.dp))
        }

        Box(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp).aspectRatio(1f)
                .clip(RoundedCornerShape(22.dp)).background(Color(0xFF172235))
                .border(1.dp, Color(0xFF2C405C), RoundedCornerShape(22.dp))
        ) {
            if (preview != null) {
                Canvas(Modifier.fillMaxSize().padding(8.dp).pointerInput(layers, tool, selectedId) {
                    var draggingId: String? = null
                    detectDragGestures(
                        onDragStart = { offset ->
                            val nx = (offset.x / size.width).coerceIn(0f, 1f)
                            val ny = (offset.y / size.height).coerceIn(0f, 1f)
                            if (tool == StudioTool.DRAW) {
                                val id = newId()
                                draggingId = id
                                selectedId = id
                                layers = layers + BrushLayer(id, listOf(BrushPoint(nx, ny)), brushColor, brushWidth)
                            } else {
                                draggingId = findLayerAt(layers, nx, ny)
                                selectedId = draggingId
                            }
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            val id = draggingId ?: return@detectDragGestures
                            if (tool == StudioTool.DRAW) {
                                val nx = (change.position.x / size.width).coerceIn(0f, 1f)
                                val ny = (change.position.y / size.height).coerceIn(0f, 1f)
                                layers = layers.map { layer ->
                                    if (layer.id == id && layer is BrushLayer) layer.copy(points = layer.points + BrushPoint(nx, ny)) else layer
                                }
                            } else {
                                val dx = dragAmount.x / size.width
                                val dy = dragAmount.y / size.height
                                layers = layers.map { layer ->
                                    if (layer.id != id) layer else when (layer) {
                                        is PhotoLayer -> if (layer.isBase) layer else layer.copy(
                                            x = (layer.x + dx).coerceIn(-0.3f, 1.3f),
                                            y = (layer.y + dy).coerceIn(-0.3f, 1.3f)
                                        )
                                        is TextLayer -> layer.copy(
                                            x = (layer.x + dx).coerceIn(-0.3f, 1.3f),
                                            y = (layer.y + dy).coerceIn(-0.3f, 1.3f)
                                        )
                                        is BrushLayer -> layer
                                    }
                                }
                            }
                        }
                    )
                }) {
                    drawIntoCanvas { canvas ->
                        canvas.nativeCanvas.drawBitmap(
                            preview, null, RectF(0f, 0f, size.width, size.height),
                            Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                        )
                    }
                }
                Text(
                    if (tool == StudioTool.DRAW) "מצב ציור · גרור על התמונה" else "בחירה · גרור שכבת טקסט או תמונה",
                    color = Color(0xFFB8C9D7), fontSize = 10.sp,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp)
                        .clip(RoundedCornerShape(20.dp)).background(Color(0xAA0A101D))
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                )
            } else {
                Column(Modifier.align(Alignment.Center).padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, tint = Color(0xFF70D7C7), modifier = Modifier.size(52.dp))
                    Text("היצירה שלך מתחילה כאן", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text("פתח תמונה כדי להוסיף שכבות, טקסט, ציור והסרת רקע ב-AI", color = Color(0xFF9EACC2), fontSize = 12.sp)
                }
            }
            if (busy) CircularProgressIndicator(Modifier.align(Alignment.Center), color = Color(0xFF70D7C7))
        }

        Text(status, color = Color(0xFF9EACC2), fontSize = 11.sp, modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp))

        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { photosPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    enabled = !busy, modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.AddPhotoAlternate, contentDescription = null)
                    Spacer(Modifier.width(5.dp))
                    Text("הוספת תמונות")
                }
                FilledTonalButton(
                    onClick = {
                        val target = selectedPhoto ?: layers.filterIsInstance<PhotoLayer>().firstOrNull { it.isBase }
                        if (target == null) status = "בחר תמונה תחילה"
                        else scope.launch {
                            busy = true
                            status = "ה-AI המקומי מפריד בין האדם לרקע…"
                            try {
                                val cutout = OfflineBackgroundRemover.remove(context, target.bitmap)
                                changeLayer(target.id) { old -> if (old is PhotoLayer) old.copy(bitmap = cutout) else old }
                                selectedId = target.id
                                status = "הפרדת הרקע הושלמה במכשיר. ניתן להוסיף תמונה ולייצא PNG שקוף."
                            } catch (e: Exception) {
                                status = "הסרת הרקע נכשלה: ${e.message ?: "בדוק שהמודל המשולב קיים"}"
                            } finally { busy = false }
                        }
                    },
                    enabled = !busy && layers.filterIsInstance<PhotoLayer>().isNotEmpty(),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.ContentCut, contentDescription = null)
                    Spacer(Modifier.width(5.dp))
                    Text("הסרת רקע AI")
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        tool = if (tool == StudioTool.DRAW) StudioTool.SELECT else StudioTool.DRAW
                        status = if (tool == StudioTool.DRAW) "מצב ציור פעיל" else "מצב בחירה פעיל"
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Brush, contentDescription = null)
                    Spacer(Modifier.width(5.dp))
                    Text(if (tool == StudioTool.DRAW) "בחירה" else "ציור")
                }
                OutlinedButton(
                    onClick = { showLayerPanel = !showLayerPanel },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Layers, contentDescription = null)
                    Spacer(Modifier.width(5.dp))
                    Text("שכבות")
                }
            }
        }

        Column(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (tool == StudioTool.DRAW) StudioCard("כלי ציור") {
                Text("צבע מברשת", color = Color(0xFFB8C9D7), fontSize = 12.sp)
                ColorPalette(brushColor) { brushColor = it }
                Text("עובי המברשת: ${(brushWidth * 1000).toInt()}", color = Color.White, fontSize = 12.sp)
                Slider(value = brushWidth, onValueChange = { brushWidth = it }, valueRange = 0.002f..0.03f)
                OutlinedButton(onClick = {
                    layers = layers.filterNot { it is BrushLayer }
                    selectedId = null
                    status = "שכבות הציור הוסרו"
                }) { Text("ניקוי ציור") }
            }

            StudioCard("הוספת ועיצוב טקסט") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = textDraft, onValueChange = { textDraft = it },
                        label = { Text("כתוב טקסט") }, modifier = Modifier.weight(1f),
                        singleLine = false,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
                    )
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = {
                        if (textDraft.isNotBlank()) {
                            val layer = TextLayer(newId(), textDraft.trim(), size = textSize)
                            layers = layers + layer
                            selectedId = layer.id
                            textDraft = ""
                            tool = StudioTool.SELECT
                            status = "נוספה שכבת טקסט. אפשר לגרור אותה במיקום חופשי."
                        }
                    }, enabled = textDraft.isNotBlank()) { Text("הוסף") }
                }
                Text("גודל טקסט", color = Color(0xFFB8C9D7), fontSize = 12.sp)
                Slider(value = textSize, onValueChange = {
                    textSize = it
                    selectedText?.let { layer ->
                        changeLayer(layer.id) { old -> if (old is TextLayer) old.copy(size = it) else old }
                    }
                }, valueRange = 0.025f..0.14f)
                selectedText?.let { layer ->
                    Text("עיצוב השכבה הנבחרת", color = Color(0xFF70D7C7), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    ColorPalette(layer.color) { color -> changeLayer(layer.id) { old -> if (old is TextLayer) old.copy(color = color) else old } }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = layer.bold, onClick = { changeLayer(layer.id) { old -> if (old is TextLayer) old.copy(bold = !old.bold) else old } }, label = { Text("מודגש") })
                        FilterChip(selected = layer.outline, onClick = { changeLayer(layer.id) { old -> if (old is TextLayer) old.copy(outline = !old.outline) else old } }, label = { Text("קו מתאר") })
                        OutlinedButton(onClick = { changeLayer(layer.id) { old -> if (old is TextLayer) old.copy(rotation = old.rotation + 5f) else old } }) { Text("סיבוב ↻") }
                    }
                }
            }

            selectedPhoto?.let { photo ->
                StudioCard("עריכת שכבת תמונה") {
                    Text("גודל השכבה", color = Color(0xFFB8C9D7), fontSize = 12.sp)
                    Slider(value = photo.scale.coerceIn(0.08f, 1.2f), onValueChange = { value ->
                        changeLayer(photo.id) { old -> if (old is PhotoLayer && !old.isBase) old.copy(scale = value) else old }
                    }, valueRange = 0.08f..1.2f)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { changeLayer(photo.id) { old -> if (old is PhotoLayer) old.copy(rotation = old.rotation - 15f) else old } }) { Text("↶ סיבוב") }
                        OutlinedButton(onClick = { changeLayer(photo.id) { old -> if (old is PhotoLayer) old.copy(rotation = old.rotation + 15f) else old } }) { Text("סיבוב ↷") }
                        OutlinedButton(onClick = {
                            if (!photo.isBase) {
                                layers = layers.filterNot { it.id == photo.id }
                                selectedId = null
                            } else status = "תמונת הבסיס נשארת בקנבס"
                        }) { Text("מחיקה") }
                    }
                }
            }

            if (showLayerPanel && layers.isNotEmpty()) StudioCard("ניהול שכבות · ${layers.size}") {
                layers.forEachIndexed { index, layer ->
                    val label = when (layer) {
                        is PhotoLayer -> if (layer.isBase) "תמונת בסיס" else "תמונה ${index + 1}"
                        is TextLayer -> "טקסט: ${layer.text.take(18)}"
                        is BrushLayer -> "ציור ${index + 1}"
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = selectedId == layer.id, onClick = { selectedId = layer.id })
                        Text(label, color = if (selectedId == layer.id) Color(0xFF70D7C7) else Color.White, modifier = Modifier.weight(1f), fontSize = 12.sp, maxLines = 1)
                        TextButton(onClick = {
                            if (index > 0) {
                                val copy = layers.toMutableList()
                                val item = copy.removeAt(index)
                                copy.add(index - 1, item)
                                layers = copy
                            }
                        }) { Text("↑") }
                        TextButton(onClick = {
                            if (index < layers.lastIndex) {
                                val copy = layers.toMutableList()
                                val item = copy.removeAt(index)
                                copy.add(index + 1, item)
                                layers = copy
                            }
                        }) { Text("↓") }
                        TextButton(onClick = {
                            layers = layers.filterNot { it.id == layer.id }
                            if (selectedId == layer.id) selectedId = null
                        }) { Text("✕", color = Color(0xFFFF8B8B)) }
                    }
                }
            }

            StudioCard("קולאז׳ · תבניות מוכנות") {
                Text("בחר כמה תמונות ואז בחר פריסה. אפשר להמשיך להזיז ולשנות כל תמונה כשכבה נפרדת.", color = Color(0xFF9EACC2), fontSize = 11.sp)
                val templates = listOf("רשת 2×2", "רשת 3×3", "רצועה", "אנכי", "תמונה מרכזית", "פסיפס")
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    templates.forEachIndexed { index, name ->
                        FilterChip(selected = false, onClick = {
                            if (layers.filterIsInstance<PhotoLayer>().size < 2) status = "לקולאז׳ יש לבחור לפחות שתי תמונות"
                            else {
                                layers = applyCollageTemplate(layers, index)
                                backgroundColor = NativeColor.WHITE
                                tool = StudioTool.SELECT
                                status = "תבנית קולאז׳ הוחלה. כל תמונה נשארה שכבה עצמאית."
                            }
                        }, label = { Text(name) })
                    }
                }
            }

            StudioCard("פילטרים ותיקונים") {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    listOf("מקורי", "חי", "שחור־לבן", "חם", "וינטג׳").forEachIndexed { index, title ->
                        OutlinedButton(onClick = {
                            val target = selectedPhoto ?: layers.filterIsInstance<PhotoLayer>().firstOrNull { it.isBase }
                            if (target == null) status = "בחר שכבת תמונה"
                            else {
                                val adjusted = applyFilter(target.bitmap, index)
                                changeLayer(target.id) { old -> if (old is PhotoLayer) old.copy(bitmap = adjusted) else old }
                                status = "הפילטר הוחל על השכבה הנבחרת"
                            }
                        }) { Text(title) }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        val target = selectedPhoto ?: layers.filterIsInstance<PhotoLayer>().firstOrNull { it.isBase }
                        if (target != null) changeLayer(target.id) { old ->
                            if (old is PhotoLayer) old.copy(bitmap = rotateBitmap(old.bitmap) ?: old.bitmap) else old
                        }
                    }) { Text("סיבוב 90°") }
                    OutlinedButton(onClick = {
                        val target = selectedPhoto ?: layers.filterIsInstance<PhotoLayer>().firstOrNull { it.isBase }
                        if (target != null) changeLayer(target.id) { old ->
                            if (old is PhotoLayer) old.copy(bitmap = cropSquare(old.bitmap) ?: old.bitmap) else old
                        }
                    }) { Text("חיתוך ריבוע") }
                }
            }

            StudioCard("רקע הקנבס") {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(NativeColor.WHITE, NativeColor.BLACK, NativeColor.rgb(18, 32, 54), NativeColor.rgb(239, 224, 198), NativeColor.rgb(112, 215, 199), NativeColor.TRANSPARENT).forEach { color ->
                        Box(
                            Modifier.size(32.dp).clip(CircleShape).background(Color(color))
                                .border(if (backgroundColor == color) 2.dp else 1.dp, Color(0xFF70D7C7), CircleShape)
                                .clickable { backgroundColor = color }
                        )
                    }
                    Text("כולל שקוף", color = Color(0xFF9EACC2), fontSize = 11.sp)
                }
            }

            StudioCard("שמירה וייצוא") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Button(onClick = {
                        scope.launch {
                            busy = true
                            try {
                                val bitmap = withContext(Dispatchers.Default) {
                                    renderScene(layers, 1800, 1800, if (backgroundColor == NativeColor.TRANSPARENT) NativeColor.WHITE else backgroundColor)
                                }
                                status = if (saveImage(context, bitmap, false)) "התמונה נשמרה בגלריה" else "השמירה נכשלה"
                            } catch (e: Exception) { status = "שגיאה בייצוא: ${e.message}" }
                            finally { busy = false }
                        }
                    }, enabled = layers.isNotEmpty() && !busy, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Download, contentDescription = null); Spacer(Modifier.width(5.dp)); Text("ייצוא JPG")
                    }
                    OutlinedButton(onClick = {
                        scope.launch {
                            busy = true
                            try {
                                val bitmap = withContext(Dispatchers.Default) { renderScene(layers, 1800, 1800, NativeColor.TRANSPARENT) }
                                status = if (saveImage(context, bitmap, true)) "קובץ PNG נשמר עם שקיפות" else "שמירת PNG נכשלה"
                            } catch (e: Exception) { status = "שגיאה בייצוא: ${e.message}" }
                            finally { busy = false }
                        }
                    }, enabled = layers.isNotEmpty() && !busy, modifier = Modifier.weight(1f)) { Text("PNG שקוף") }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    OutlinedButton(onClick = {
                        scope.launch {
                            busy = true
                            val result = withContext(Dispatchers.IO) { runCatching { ProjectStore.save(context, layers, backgroundColor) } }
                            status = if (result.isSuccess) "הפרויקט נשמר. אפשר לפתוח אותו שוב גם אחרי סגירת האפליקציה." else "שמירת הפרויקט נכשלה"
                            busy = false
                        }
                    }, enabled = layers.isNotEmpty() && !busy, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Save, contentDescription = null); Spacer(Modifier.width(5.dp)); Text("שמירת פרויקט")
                    }
                    OutlinedButton(onClick = {
                        scope.launch {
                            busy = true
                            val project = withContext(Dispatchers.IO) { ProjectStore.load(context) }
                            if (project == null) status = "לא נמצא פרויקט שמור"
                            else {
                                layers = project.layers
                                backgroundColor = project.backgroundColor
                                selectedId = layers.lastOrNull()?.id
                                status = "הפרויקט נטען לעריכה"
                            }
                            busy = false
                        }
                    }, enabled = !busy, modifier = Modifier.weight(1f)) { Text("פתיחת פרויקט") }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun StudioCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
            .background(Color(0xFF172235)).border(1.dp, Color(0xFF2B3D56), RoundedCornerShape(18.dp))
            .padding(13.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        content()
    }
}

@Composable
private fun ColorPalette(selected: Int, onPick: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        listOf(
            NativeColor.WHITE, NativeColor.BLACK, NativeColor.RED, NativeColor.YELLOW,
            NativeColor.CYAN, NativeColor.BLUE, NativeColor.MAGENTA,
            NativeColor.rgb(255, 151, 71), NativeColor.rgb(112, 215, 199)
        ).forEach { color ->
            Box(
                Modifier.size(29.dp).clip(CircleShape).background(Color(color))
                    .border(if (selected == color) 3.dp else 1.dp, if (selected == color) Color(0xFF70D7C7) else Color(0xFF73849A), CircleShape)
                    .clickable { onPick(color) }
            )
        }
    }
}

private fun newId(): String = java.util.UUID.randomUUID().toString()

private fun decodeBitmap(context: Context, uri: Uri): Bitmap? = try {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    var sample = 1
    while (bounds.outWidth / sample > 2400 || bounds.outHeight / sample > 2400) sample *= 2
    val options = BitmapFactory.Options().apply { inSampleSize = sample; inPreferredConfig = Bitmap.Config.ARGB_8888 }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
} catch (_: Exception) { null }

private fun renderScene(layers: List<EditorLayer>, width: Int, height: Int, background: Int): Bitmap {
    val output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = NativeCanvas(output)
    canvas.drawColor(background)
    val photos = layers.filterIsInstance<PhotoLayer>().filter { it.visible }
    val base = photos.firstOrNull { it.isBase }
    if (base != null) {
        val scale = min(width.toFloat() / base.bitmap.width, height.toFloat() / base.bitmap.height)
        val dw = base.bitmap.width * scale
        val dh = base.bitmap.height * scale
        val dst = RectF((width - dw) / 2f, (height - dh) / 2f, (width + dw) / 2f, (height + dh) / 2f)
        canvas.drawBitmap(base.bitmap, Rect(0, 0, base.bitmap.width, base.bitmap.height), dst, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
    }

    layers.filter { it.visible && !(it is PhotoLayer && it.isBase) }.forEach { layer ->
        when (layer) {
            is PhotoLayer -> {
                val bitmap = layer.bitmap
                val dw = (width * layer.scale).coerceIn(30f, width * 2f)
                val dh = dw * bitmap.height.toFloat() / bitmap.width
                val cx = layer.x * width
                val cy = layer.y * height
                val dst = RectF(cx - dw / 2f, cy - dh / 2f, cx + dw / 2f, cy + dh / 2f)
                val save = canvas.save()
                canvas.rotate(layer.rotation, cx, cy)
                canvas.clipPath(NativePath().apply { addRoundRect(dst, 18f, 18f, NativePath.Direction.CW) })
                canvas.drawBitmap(bitmap, Rect(0, 0, bitmap.width, bitmap.height), dst, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
                canvas.restoreToCount(save)
            }
            is TextLayer -> {
                val cx = layer.x * width
                val cy = layer.y * height
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = layer.color
                    textAlign = Paint.Align.CENTER
                    textSize = (layer.size * width).coerceIn(12f, 260f)
                    typeface = android.graphics.Typeface.create("sans-serif", if (layer.bold) android.graphics.Typeface.BOLD else android.graphics.Typeface.NORMAL)
                    setShadowLayer(if (layer.outline) 0f else 4f, 2f, 2f, NativeColor.BLACK)
                }
                val lines = layer.text.split("\n")
                val lineHeight = paint.textSize * 1.18f
                val startY = cy - (lines.size - 1) * lineHeight / 2f
                val save = canvas.save()
                canvas.rotate(layer.rotation, cx, cy)
                lines.forEachIndexed { index, line ->
                    val y = startY + index * lineHeight
                    if (layer.outline) {
                        val stroke = Paint(paint).apply {
                            style = Paint.Style.STROKE
                            strokeWidth = max(2f, paint.textSize * 0.045f)
                            color = NativeColor.BLACK
                        }
                        canvas.drawText(line, cx, y, stroke)
                    }
                    canvas.drawText(line, cx, y, paint)
                }
                canvas.restoreToCount(save)
            }
            is BrushLayer -> if (layer.points.isNotEmpty()) {
                val path = NativePath()
                path.moveTo(layer.points.first().x * width, layer.points.first().y * height)
                layer.points.drop(1).forEach { path.lineTo(it.x * width, it.y * height) }
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = layer.color
                    style = Paint.Style.STROKE
                    strokeWidth = (layer.width * width).coerceAtLeast(2f)
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                }
                canvas.drawPath(path, paint)
                if (layer.points.size == 1) canvas.drawCircle(
                    layer.points[0].x * width, layer.points[0].y * height, paint.strokeWidth / 2f,
                    Paint(paint).apply { style = Paint.Style.FILL }
                )
            }
        }
    }
    return output
}

private fun findLayerAt(layers: List<EditorLayer>, x: Float, y: Float): String? =
    layers.asReversed().firstOrNull { layer ->
        when (layer) {
            is PhotoLayer -> !layer.isBase && abs(x - layer.x) < layer.scale * 0.6f && abs(y - layer.y) < layer.scale * 0.8f
            is TextLayer -> abs(x - layer.x) < 0.3f && abs(y - layer.y) < layer.size * 2.5f
            is BrushLayer -> layer.points.any { abs(x - it.x) < 0.06f && abs(y - it.y) < 0.06f }
        }
    }?.id

private fun applyCollageTemplate(layers: List<EditorLayer>, template: Int): List<EditorLayer> {
    val photos = layers.filterIsInstance<PhotoLayer>()
    if (photos.size < 2) return layers
    val positions = photos.indices.map { index ->
        when (template) {
            0 -> {
                val cols = 2; val rows = (photos.size + 1) / 2
                Triple((index % cols + 0.5f) / cols, (index / cols + 0.5f) / rows, if (photos.size > 4) 0.30f else 0.44f)
            }
            1 -> {
                val cols = 3; val rows = (photos.size + 2) / 3
                Triple((index % cols + 0.5f) / cols, (index / cols + 0.5f) / rows, 0.29f)
            }
            2 -> Triple((index + 0.5f) / photos.size, 0.5f, (0.88f / photos.size).coerceAtLeast(0.14f))
            3 -> Triple(0.5f, (index + 0.5f) / photos.size, (0.86f / photos.size).coerceAtLeast(0.14f))
            4 -> if (index == 0) Triple(0.5f, 0.42f, 0.78f) else Triple((index - 0.5f) / (photos.size - 1).coerceAtLeast(1), 0.83f, 0.19f)
            else -> {
                val cols = if (index % 2 == 0) 2 else 3
                val rows = if (cols == 2) 2 else 3
                Triple(((index % rows) + 0.5f) / rows, ((index / rows) + 0.5f) / 3f, 0.31f)
            }
        }
    }
    var photoIndex = 0
    return layers.map { layer ->
        if (layer is PhotoLayer) {
            val (x, y, scale) = positions[photoIndex++]
            layer.copy(x = x, y = y, scale = scale, rotation = 0f, isBase = false)
        } else layer
    }
}

private fun applyFilter(source: Bitmap, filter: Int): Bitmap {
    if (filter == 0) return source
    val saturation = when (filter) { 2 -> 0f; 3 -> 0.9f; 4 -> 0.7f; else -> 1.2f }
    val contrast = when (filter) { 1 -> 1.18f; 2 -> 1.08f; 4 -> 0.92f; else -> 1f }
    val brightness = when (filter) { 3 -> 9f; 4 -> 7f; else -> 0f }
    val matrix = ColorMatrix().apply { setSaturation(saturation) }
    matrix.postConcat(ColorMatrix(floatArrayOf(
        contrast, 0f, 0f, 0f, brightness, 0f, contrast, 0f, 0f, brightness,
        0f, 0f, contrast, 0f, brightness, 0f, 0f, 0f, 1f, 0f
    )))
    val output = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
    NativeCanvas(output).drawBitmap(source, 0f, 0f, Paint(Paint.ANTI_ALIAS_FLAG).apply { colorFilter = ColorMatrixColorFilter(matrix) })
    return output
}

private fun rotateBitmap(source: Bitmap): Bitmap? = try {
    val matrix = android.graphics.Matrix().apply { postRotate(90f) }
    Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
} catch (_: Exception) { null }

private fun cropSquare(source: Bitmap): Bitmap? = try {
    val side = min(source.width, source.height)
    Bitmap.createBitmap(source, (source.width - side) / 2, (source.height - side) / 2, side, side)
} catch (_: Exception) { null }

private fun saveImage(context: Context, bitmap: Bitmap, png: Boolean): Boolean {
    return try {
        val ext = if (png) "png" else "jpg"
        val name = "HaKolMiTmunah_${System.currentTimeMillis()}.$ext"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, if (png) "image/png" else "image/jpeg")
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/HaKolMiTmunah")
        }
        val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
        val format = if (png) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
        context.contentResolver.openOutputStream(uri)?.use { bitmap.compress(format, if (png) 100 else 95, it) } ?: false
    } catch (_: Exception) { false }
}
