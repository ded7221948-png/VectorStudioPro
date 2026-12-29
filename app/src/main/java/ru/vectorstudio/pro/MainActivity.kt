package ru.vectorstudio.pro

import android.content.Context
import android.graphics.Paint as AndroidPaint
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { VectorStudioApp() } }
    }
}

private data class VectorObject(
    val id: Long,
    val type: String,
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float,
    val points: List<Offset> = emptyList(),
    val stroke: Int = 0xFF20242B.toInt(),
    val fill: Int = 0x00000000,
    val strokeWidth: Float = 5f,
    val text: String = "Текст",
    val pathData: String = ""
)

private val palette = listOf(
    0xFF20242B.toInt(), 0xFFE53935.toInt(), 0xFF1E88E5.toInt(),
    0xFF43A047.toInt(), 0xFFFFB300.toInt(), 0xFF8E24AA.toInt(),
    0xFFFFFFFF.toInt(), 0xFF795548.toInt(), 0xFF00ACC1.toInt()
)

@Composable
private fun VectorStudioApp() {
    val context = LocalContext.current
    var objects by remember { mutableStateOf(emptyList<VectorObject>()) }
    var selectedId by remember { mutableStateOf<Long?>(null) }
    var tool by remember { mutableStateOf("Выбор") }
    var selectedColor by remember { mutableIntStateOf(palette.first()) }
    var fillEnabled by remember { mutableStateOf(false) }
    var strokeWidth by remember { mutableFloatStateOf(5f) }
    var draft by remember { mutableStateOf<VectorObject?>(null) }
    var status by remember { mutableStateOf("Готово") }
    val undoStack = remember { mutableStateListOf<List<VectorObject>>() }
    val redoStack = remember { mutableStateListOf<List<VectorObject>>() }

    fun saveHistory() {
        undoStack.add(objects)
        if (undoStack.size > 40) undoStack.removeAt(0)
        redoStack.clear()
    }

    fun undo() {
        if (undoStack.isNotEmpty()) {
            redoStack.add(objects)
            objects = undoStack.removeAt(undoStack.lastIndex)
            selectedId = null
            status = "Действие отменено"
        }
    }

    fun redo() {
        if (redoStack.isNotEmpty()) {
            undoStack.add(objects)
            objects = redoStack.removeAt(redoStack.lastIndex)
            selectedId = null
            status = "Действие возвращено"
        }
    }

    val saveLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("image/svg+xml")
    ) { uri -> if (uri != null) {
        runCatching { writeSvg(context, uri, objects) }
            .onSuccess { status = "SVG сохранён" }
            .onFailure { status = "Не удалось сохранить: ${it.message}" }
    } }

    val openLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) {
        runCatching { readSvg(context, uri) }
            .onSuccess { imported ->
                saveHistory()
                objects = imported
                selectedId = null
                status = "Импортировано объектов: ${imported.size}"
            }
            .onFailure { status = "Не удалось открыть SVG: ${it.message}" }
    } }

    Column(
        Modifier.fillMaxSize().background(Color(0xFFE9EDF2)).padding(8.dp)
    ) {
        Row(
            Modifier.fillMaxWidth().background(Color(0xFF202B3C), RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("VECTOR STUDIO PRO", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Text("Векторный редактор", color = Color(0xFFB9C7D8), fontSize = 11.sp)
            }
            Text("SVG", color = Color(0xFF9FE3C0), fontWeight = FontWeight.Bold)
        }

        Spacer(Modifier.height(8.dp))
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ToolButton("Выбор", tool == "Выбор") { tool = "Выбор" }
            ToolButton("Кисть", tool == "Кисть") { tool = "Кисть" }
            ToolButton("Линия", tool == "Линия") { tool = "Линия" }
            ToolButton("Прямоуг.", tool == "Прямоуг.") { tool = "Прямоуг." }
            ToolButton("Эллипс", tool == "Эллипс") { tool = "Эллипс" }
            ToolButton("Текст", tool == "Текст") {
                saveHistory()
                val id = System.nanoTime()
                objects = objects + VectorObject(id, "text", 80f, 80f, 180f, 50f, stroke = selectedColor, text = "Ваш текст")
                selectedId = id
                tool = "Выбор"
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SmallAction("Открыть SVG") { openLauncher.launch(arrayOf("image/svg+xml", "text/xml", "application/octet-stream")) }
            SmallAction("Сохранить SVG") { saveLauncher.launch("vector-studio.svg") }
            SmallAction("↶") { undo() }
            SmallAction("↷") { redo() }
            SmallAction("Удалить") {
                if (selectedId != null) {
                    saveHistory()
                    objects = objects.filterNot { it.id == selectedId }
                    selectedId = null
                }
            }
            SmallAction("Очистить") {
                if (objects.isNotEmpty()) {
                    saveHistory()
                    objects = emptyList()
                    selectedId = null
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Box(
            Modifier.weight(1f).fillMaxWidth()
                .background(Color(0xFFD8DEE7), RoundedCornerShape(10.dp))
                .padding(10.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                Modifier.fillMaxSize()
                    .background(Color(0xFFBFC8D4), RoundedCornerShape(4.dp))
                    .pointerInput(tool, objects, selectedId, selectedColor, strokeWidth, fillEnabled) {
                        var start = Offset.Zero
                        var movingId: Long? = null
                        var previous = Offset.Zero
                        detectDragGestures(
                            onDragStart = { point ->
                                start = point
                                previous = point
                                if (tool == "Выбор") {
                                    val hit = objects.asReversed().firstOrNull { hitTest(it, point) }
                                    movingId = hit?.id
                                    selectedId = hit?.id
                                    if (hit != null) saveHistory()
                                } else {
                                    val type = when (tool) {
                                        "Кисть" -> "free"
                                        "Линия" -> "line"
                                        "Прямоуг." -> "rect"
                                        "Эллипс" -> "ellipse"
                                        else -> "free"
                                    }
                                    draft = VectorObject(
                                        System.nanoTime(), type, point.x, point.y, 0f, 0f,
                                        points = if (type == "free") listOf(point) else emptyList(),
                                        stroke = selectedColor,
                                        fill = if (fillEnabled && type in listOf("rect", "ellipse")) selectedColor else 0x00000000,
                                        strokeWidth = strokeWidth
                                    )
                                }
                            },
                            onDrag = { change, amount ->
                                change.consume()
                                if (tool == "Выбор") {
                                    val id = movingId
                                    if (id != null) {
                                        objects = objects.map { obj ->
                                            if (obj.id == id) obj.copy(x = obj.x + amount.x, y = obj.y + amount.y) else obj
                                        }
                                    }
                                } else {
                                    val d = draft
                                    if (d != null) {
                                        draft = if (d.type == "free") d.copy(points = d.points + change.position)
                                        else d.copy(x = min(start.x, change.position.x), y = min(start.y, change.position.y),
                                            w = kotlin.math.abs(change.position.x - start.x), h = kotlin.math.abs(change.position.y - start.y))
                                    }
                                }
                                previous = change.position
                            },
                            onDragEnd = {
                                val d = draft
                                if (d != null) {
                                    saveHistory()
                                    objects = objects + d
                                    selectedId = d.id
                                    draft = null
                                }
                                movingId = null
                            },
                            onDragCancel = { draft = null; movingId = null }
                        )
                    }
            ) {
                // White artboard centered in the work area.
                drawRect(Color.White, topLeft = Offset(18f, 18f), size = androidx.compose.ui.geometry.Size(size.width - 36f, size.height - 36f))
                val all = objects + listOfNotNull(draft)
                all.forEach { obj ->
                    val strokeColor = Color(obj.stroke)
                    val fillColor = Color(obj.fill)
                    val rect = Rect(obj.x, obj.y, obj.x + obj.w, obj.y + obj.h)
                    when (obj.type) {
                        "rect" -> {
                            if (fillColor.alpha > 0f) drawRect(fillColor, topLeft = rect.topLeft, size = rect.size)
                            drawRect(strokeColor, topLeft = rect.topLeft, size = rect.size, style = Stroke(obj.strokeWidth))
                        }
                        "ellipse" -> {
                            if (fillColor.alpha > 0f) drawOval(fillColor, topLeft = rect.topLeft, size = rect.size)
                            drawOval(strokeColor, topLeft = rect.topLeft, size = rect.size, style = Stroke(obj.strokeWidth))
                        }
                        "line" -> drawLine(strokeColor, Offset(obj.x, obj.y), Offset(obj.x + obj.w, obj.y + obj.h), obj.strokeWidth, cap = StrokeCap.Round)
                        "free" -> if (obj.points.size > 1) {
                            val path = Path().apply {
                                moveTo(obj.points.first().x, obj.points.first().y)
                                obj.points.drop(1).forEach { lineTo(it.x, it.y) }
                            }
                            drawPath(path, strokeColor, style = Stroke(obj.strokeWidth, cap = StrokeCap.Round))
                        }
                        "svgpath" -> {
                            val scale = min((size.width - 80f) / 616f, (size.height - 80f) / 177f)
                            val left = (size.width - 616f * scale) / 2f
                            val top = (size.height - 177f * scale) / 2f
                            drawPath(parseLogoPath(obj.pathData, scale, left, top), fillColor)
                        }
                        "text" -> {
                            drawContext.canvas.nativeCanvas.drawText(
                                obj.text, obj.x, obj.y + 32f,
                                AndroidPaint().apply { color = obj.stroke; textSize = 34f; isAntiAlias = true }
                            )
                        }
                    }
                    if (obj.id == selectedId) {
                        drawRect(Color(0xFF1976D2), topLeft = Offset(obj.x - 7f, obj.y - 7f),
                            size = androidx.compose.ui.geometry.Size(max(14f, obj.w + 14f), max(14f, obj.h + 14f)),
                            style = Stroke(2f))
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Column(
            Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(10.dp)).padding(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Цвет обводки", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.width(10.dp))
                palette.forEach { color ->
                    Box(
                        Modifier.padding(end = 6.dp).size(27.dp)
                            .background(Color(color), CircleShape)
                            .border(if (selectedColor == color) 3.dp else 1.dp, if (selectedColor == color) Color(0xFF1976D2) else Color.LightGray, CircleShape)
                            .clickable {
                                selectedColor = color
                                if (selectedId != null) {
                                    saveHistory()
                                    objects = objects.map { if (it.id == selectedId) it.copy(stroke = color) else it }
                                }
                            }
                    )
                }
            }
            Spacer(Modifier.height(7.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Толщина", fontSize = 12.sp)
                Slider(value = strokeWidth, onValueChange = { strokeWidth = it }, valueRange = 1f..24f, modifier = Modifier.weight(1f))
                Text(String.format(Locale.US, "%.0f", strokeWidth), fontSize = 12.sp)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = fillEnabled, onCheckedChange = { fillEnabled = it })
                Text("Заливка для новых фигур", fontSize = 12.sp)
                Spacer(Modifier.weight(1f))
                Text("${objects.size} объектов", fontSize = 12.sp, color = Color.DarkGray)
            }
        }
        Text(status, Modifier.padding(start = 4.dp, top = 4.dp), fontSize = 11.sp, color = Color(0xFF596579))
    }
}

@Composable
private fun ToolButton(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        color = if (selected) Color(0xFF245A91) else Color.White,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Text(label, Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            color = if (selected) Color.White else Color(0xFF263445), fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun SmallAction(label: String, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
        Text(label, fontSize = 11.sp)
    }
}

private fun hitTest(obj: VectorObject, p: Offset): Boolean {
    val left = min(obj.x, obj.x + obj.w) - 16f
    val top = min(obj.y, obj.y + obj.h) - 16f
    val right = max(obj.x, obj.x + obj.w) + 16f
    val bottom = max(obj.y, obj.y + obj.h) + 16f
    if (obj.type == "free" && obj.points.isNotEmpty()) {
        val minX = obj.points.minOf { it.x } - 18f
        val maxX = obj.points.maxOf { it.x } + 18f
        val minY = obj.points.minOf { it.y } - 18f
        val maxY = obj.points.maxOf { it.y } + 18f
        return p.x in minX..maxX && p.y in minY..maxY
    }
    return p.x in left..right && p.y in top..bottom
}

private fun writeSvg(context: Context, uri: Uri, objects: List<VectorObject>) {
    val body = buildString {
        objects.forEach { o ->
            val stroke = String.format("#%06X", 0xFFFFFF and o.stroke)
            val fill = if ((o.fill ushr 24) == 0) "none" else String.format("#%06X", 0xFFFFFF and o.fill)
            val common = "stroke=\"$stroke\" stroke-width=\"${o.strokeWidth}\" fill=\"$fill\""
            when (o.type) {
                "rect" -> append("<rect x=\"${o.x}\" y=\"${o.y}\" width=\"${o.w}\" height=\"${o.h}\" $common />")
                "ellipse" -> append("<ellipse cx=\"${o.x + o.w / 2}\" cy=\"${o.y + o.h / 2}\" rx=\"${o.w / 2}\" ry=\"${o.h / 2}\" $common />")
                "line" -> append("<line x1=\"${o.x}\" y1=\"${o.y}\" x2=\"${o.x + o.w}\" y2=\"${o.y + o.h}\" stroke=\"$stroke\" stroke-width=\"${o.strokeWidth}\" />")
                "free" -> if (o.points.isNotEmpty()) {
                    val d = o.points.joinToString(" ") { "${it.x},${it.y}" }
                    append("<polyline points=\"$d\" fill=\"none\" stroke=\"$stroke\" stroke-width=\"${o.strokeWidth}\" stroke-linecap=\"round\" />")
                }
                "text" -> append("<text x=\"${o.x}\" y=\"${o.y + 32}\" fill=\"$stroke\" font-size=\"34\">${escapeXml(o.text)}</text>")
            }
        }
    }
    val svg = "<?xml version=\"1.0\" encoding=\"UTF-8\"?><svg xmlns=\"http://www.w3.org/2000/svg\" width=\"1000\" height=\"700\" viewBox=\"0 0 1000 700\">$body</svg>"
    context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(svg) }
        ?: error("Не удалось открыть файл для записи")
}

private fun readSvg(context: Context, uri: Uri): List<VectorObject> {
    val xml = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
        ?: error("Не удалось прочитать файл")
    val result = mutableListOf<VectorObject>()
    fun attr(tag: String, name: String, default: String = "0"): Float =
        Regex("$name\\s*=\\s*[\"']([^\\\"']+)[\\\"']").find(tag)?.groupValues?.get(1)?.toFloatOrNull() ?: default.toFloat()
    fun color(tag: String, name: String, default: Int): Int {
        val value = Regex("$name\\s*=\\s*[\"']([^\\\"']+)[\\\"']").find(tag)?.groupValues?.get(1) ?: return default
        if (value == "none") return 0
        return runCatching { android.graphics.Color.parseColor(value) }.getOrDefault(default)
    }
    Regex("<path\\b[^>]*>").findAll(xml).forEach { match ->
        val tag = match.value
        val d = Regex("d\\s*=\\s*[\"']([^\\\"']+)[\\\"']").find(tag)?.groupValues?.get(1) ?: return@forEach
        val fill = color(tag, "fill", 0xFF20242B.toInt())
        result.add(VectorObject(System.nanoTime() + result.size, "svgpath", 0f, 0f, 616f, 177f,
            stroke = 0x00000000, fill = fill, strokeWidth = 0f, pathData = d))
    }
    Regex("<(rect|ellipse|circle|line)\\b[^>]*/?>").findAll(xml).forEach { match ->
        val tag = match.value
        val type = match.groupValues[1]
        val id = System.nanoTime() + result.size
        val stroke = color(tag, "stroke", 0xFF20242B.toInt())
        val fill = color(tag, "fill", 0x00000000)
        val sw = attr(tag, "stroke-width", "5")
        val obj = when (type) {
            "rect" -> VectorObject(id, "rect", attr(tag, "x"), attr(tag, "y"), attr(tag, "width"), attr(tag, "height"), stroke = stroke, fill = fill, strokeWidth = sw)
            "ellipse" -> {
                val rx = attr(tag, "rx"); val ry = attr(tag, "ry")
                VectorObject(id, "ellipse", attr(tag, "cx") - rx, attr(tag, "cy") - ry, rx * 2, ry * 2, stroke = stroke, fill = fill, strokeWidth = sw)
            }
            "circle" -> {
                val r = attr(tag, "r")
                VectorObject(id, "ellipse", attr(tag, "cx") - r, attr(tag, "cy") - r, r * 2, r * 2, stroke = stroke, fill = fill, strokeWidth = sw)
            }
            else -> VectorObject(id, "line", attr(tag, "x1"), attr(tag, "y1"), attr(tag, "x2") - attr(tag, "x1"), attr(tag, "y2") - attr(tag, "y1"), stroke = stroke, strokeWidth = sw)
        }
        result.add(obj)
    }
    return result
}


private fun parseLogoPath(data: String, scale: Float, left: Float, top: Float): Path {
    val tokens = Regex("""[A-Za-z]|[-+]?(?:\d*\.?)\d+(?:[eE][-+]?\d+)?""").findAll(data).map { it.value }.toList()
    val path = Path().apply { fillType = androidx.compose.ui.graphics.PathFillType.EvenOdd }
    var i = 0
    var command = ' '
    var x = 0f
    var y = 0f
    while (i < tokens.size) {
        if (tokens[i].length == 1 && tokens[i][0].isLetter()) {
            command = tokens[i++][0]
            if (command == 'Z' || command == 'z') { path.close(); continue }
        }
        when (command) {
            'M', 'm' -> {
                if (i + 1 >= tokens.size) break
                val a = tokens[i++].toFloat(); val b = tokens[i++].toFloat()
                x = if (command == 'm') x + a else a
                y = if (command == 'm') y + b else b
                path.moveTo(left + x * scale, top + y * scale)
                command = if (command == 'm') 'l' else 'L'
            }
            'C', 'c' -> {
                if (i + 5 >= tokens.size) break
                val v = FloatArray(6) { tokens[i++].toFloat() }
                val relative = command == 'c'
                val x1 = if (relative) x + v[0] else v[0]
                val y1 = if (relative) y + v[1] else v[1]
                val x2 = if (relative) x + v[2] else v[2]
                val y2 = if (relative) y + v[3] else v[3]
                val nx = if (relative) x + v[4] else v[4]
                val ny = if (relative) y + v[5] else v[5]
                path.cubicTo(left + x1 * scale, top + y1 * scale, left + x2 * scale, top + y2 * scale, left + nx * scale, top + ny * scale)
                x = nx; y = ny
            }
            'L', 'l' -> {
                if (i + 1 >= tokens.size) break
                val a = tokens[i++].toFloat(); val b = tokens[i++].toFloat()
                x = if (command == 'l') x + a else a
                y = if (command == 'l') y + b else b
                path.lineTo(left + x * scale, top + y * scale)
            }
            else -> break
        }
    }
    return path
}

private fun escapeXml(value: String): String = value
    .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
