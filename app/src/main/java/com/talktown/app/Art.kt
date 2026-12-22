package com.talktown.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

// ================================================================ Art Studio — drawing and colouring

private class Paint(val key: String, val en: String, val sw: String, val color: Color)

private val paints = listOf(
    Paint("red", "red", "rangi nyekundu", Color(0xFFE53935)),
    Paint("orange", "orange", "rangi ya chungwa", Color(0xFFFB8C00)),
    Paint("yellow", "yellow", "rangi ya manjano", Color(0xFFFDD835)),
    Paint("lightgreen", "light green", "rangi ya kijani hafifu", Color(0xFF8BC34A)),
    Paint("green", "green", "rangi ya kijani", Color(0xFF2E9E4F)),
    Paint("lightblue", "light blue", "rangi ya samawati", Color(0xFF81D4FA)),
    Paint("blue", "blue", "rangi ya bluu", Color(0xFF1E88E5)),
    Paint("indigo", "indigo", "rangi ya nili", Color(0xFF3949AB)),
    Paint("purple", "purple", "rangi ya zambarau", Color(0xFF8E24AA)),
    Paint("pink", "pink", "rangi ya waridi", Color(0xFFF48FB1)),
    Paint("brown", "brown", "rangi ya kahawia", Color(0xFF795548)),
    Paint("tan", "light brown", "rangi ya kahawia hafifu", Color(0xFFD7B28A)),
    Paint("grey", "grey", "rangi ya kijivu", Color(0xFF9E9E9E)),
    Paint("black", "black", "rangi nyeusi", Color(0xFF212121)),
    Paint("white", "white", "rangi nyeupe", Color(0xFFFFFFFF)),
)
private fun paint(key: String) = paints.first { it.key == key }
private fun Paint.label() = tr(en, sw)

@Composable
private fun PaintRow(selected: Color, onPick: (Paint) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(horizontal = 10.dp)) {
        items(paints) { p ->
            val sel = p.color == selected
            Box(
                Modifier.size(if (sel) 46.dp else 38.dp).shadow(3.dp, CircleShape).clip(CircleShape).background(p.color)
                    .border(if (sel) 4.dp else 1.dp, if (sel) Palette.Ink else Color(0x33000000), CircleShape)
                    .clickable { onPick(p) },
            )
        }
    }
}

// ---------------------------------------------------------------- Shapes in a 0..1 square (used by lessons and colouring pages)

private typealias Poly = List<Offset>

private fun circle(cx: Float, cy: Float, r: Float, ry: Float = r): Poly =
    (0..36).map { i -> val a = i * Math.PI * 2 / 36; Offset(cx + r * cos(a).toFloat(), cy + ry * sin(a).toFloat()) }
private fun rect(l: Float, t: Float, r: Float, b: Float): Poly = listOf(Offset(l, t), Offset(r, t), Offset(r, b), Offset(l, b), Offset(l, t))
private fun poly(vararg xy: Float): Poly = xy.toList().chunked(2).map { Offset(it[0], it[1]) }.let { it + it.first() }
private fun line(x1: Float, y1: Float, x2: Float, y2: Float): Poly = listOf(Offset(x1, y1), Offset(x2, y2))

/** Maps the 0..1 square into the middle of the canvas. */
private fun DrawScope.place(p: Offset): Offset {
    val side = min(size.width, size.height)
    return Offset((size.width - side) / 2 + p.x * side, (size.height - side) / 2 + p.y * side)
}
private fun DrawScope.pathOf(shape: Poly): Path = Path().apply {
    shape.forEachIndexed { i, pt -> val o = place(pt); if (i == 0) moveTo(o.x, o.y) else lineTo(o.x, o.y) }
}

private fun inside(shape: Poly, p: Offset): Boolean {
    var hit = false
    var j = shape.size - 1
    for (i in shape.indices) {
        val a = shape[i]
        val b = shape[j]
        if ((a.y > p.y) != (b.y > p.y) && p.x < (b.x - a.x) * (p.y - a.y) / (b.y - a.y) + a.x) hit = !hit
        j = i
    }
    return hit
}
private fun centre(shape: Poly) = Offset(shape.map { it.x }.average().toFloat(), shape.map { it.y }.average().toFloat())

// ---------------------------------------------------------------- Saved pictures

object ArtStore {
    var version by mutableIntStateOf(0)
        private set
    private fun dir(ctx: Context) = File(ctx.filesDir, "art").apply { mkdirs() }
    fun list(ctx: Context): List<File> = dir(ctx).listFiles()?.filter { it.name.endsWith(".png") }?.sortedByDescending { it.lastModified() } ?: emptyList()
    fun save(ctx: Context, bmp: ImageBitmap): Boolean = try {
        File(dir(ctx), "art-${System.currentTimeMillis()}.png").outputStream().use { bmp.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
        version++
        true
    } catch (e: Exception) { false }
    fun delete(f: File) { f.delete(); version++ }
}

private fun render(size: IntSize, draw: DrawScope.() -> Unit): ImageBitmap? {
    if (size.width <= 0 || size.height <= 0) return null
    val bmp = ImageBitmap(size.width, size.height)
    val canvas = androidx.compose.ui.graphics.Canvas(bmp)
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, canvas, Size(size.width.toFloat(), size.height.toFloat())) {
        drawRect(Color.White)
        draw()
    }
    return bmp
}

// ---------------------------------------------------------------- The drawing pad

private class Mark(val color: Color, val width: Float, val points: List<Offset>)

private class PadState {
    val marks = mutableStateListOf<Mark>()
    val undone = mutableStateListOf<Mark>()
    val current = mutableStateListOf<Offset>()
    var color by mutableStateOf(Color(0xFF1E88E5))
    var width by mutableFloatStateOf(14f)
    /** 0 = pen, 1 = marker (see-through), 2 = rubber */
    var tool by mutableIntStateOf(0)
    var size by mutableStateOf(IntSize.Zero)

    val ink: Color get() = when (tool) { 1 -> color.copy(alpha = 0.45f); 2 -> Color.White; else -> color }
    val thick: Float get() = when (tool) { 1 -> width * 2.2f; 2 -> width * 2.5f; else -> width }

    fun commit() {
        if (current.isNotEmpty()) { marks.add(Mark(ink, thick, current.toList())); undone.clear() }
        current.clear()
    }
    fun undo() { if (marks.isNotEmpty()) undone.add(marks.removeAt(marks.lastIndex)) }
    fun redo() { if (undone.isNotEmpty()) marks.add(undone.removeAt(undone.lastIndex)) }
    fun clear() { marks.clear(); undone.clear(); current.clear() }
}

private fun DrawScope.drawMark(points: List<Offset>, color: Color, width: Float) {
    if (points.isEmpty()) return
    if (points.size == 1) { drawCircle(color, width / 2, points[0]); return }
    val path = Path().apply {
        moveTo(points[0].x, points[0].y)
        for (i in 1 until points.size) {
            val a = points[i - 1]
            val b = points[i]
            quadraticBezierTo(a.x, a.y, (a.x + b.x) / 2, (a.y + b.y) / 2)
        }
        lineTo(points.last().x, points.last().y)
    }
    drawPath(path, color, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

private fun DrawScope.drawPad(pad: PadState) {
    pad.marks.forEach { drawMark(it.points, it.color, it.width) }
    drawMark(pad.current, pad.ink, pad.thick)
}

@Composable
private fun Pad(pad: PadState, modifier: Modifier, under: DrawScope.() -> Unit = {}) {
    Canvas(
        modifier.shadow(6.dp, RoundedCornerShape(22.dp)).clip(RoundedCornerShape(22.dp)).background(Color.White)
            .onSizeChanged { pad.size = it }
            .pointerInput(Unit) {
                detectTapGestures { o -> pad.current.add(o); pad.commit() }
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { o -> pad.current.clear(); pad.current.add(o) },
                    onDrag = { change, _ -> pad.current.add(change.position) },
                    onDragEnd = { pad.commit() },
                    onDragCancel = { pad.commit() },
                )
            },
    ) {
        under()
        drawPad(pad)
    }
}

@Composable
private fun PadTools(pad: PadState, onSave: (() -> Unit)?) {
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        PaintRow(pad.color) { pad.color = it.color; if (pad.tool == 2) pad.tool = 0 }
        Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            listOf("✏️", "🖍️", "🧽").forEachIndexed { i, e ->
                val sel = pad.tool == i
                Box(
                    Modifier.padding(end = 6.dp).size(44.dp).clip(CircleShape).background(if (sel) Palette.Sun else Color.White).clickable { pad.tool = i },
                    contentAlignment = Alignment.Center,
                ) { Text(e, fontSize = 22.sp) }
            }
            Slider(value = pad.width, onValueChange = { pad.width = it }, valueRange = 4f..46f, modifier = Modifier.weight(1f))
            Box(Modifier.padding(start = 6.dp).size(48.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.size((pad.width / 1.2f).coerceIn(4f, 44f).dp).clip(CircleShape).background(if (pad.tool == 2) Color.LightGray else pad.color))
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FunButton("↩", Palette.Sea, Modifier.weight(1f), enabled = pad.marks.isNotEmpty(), fontSize = 18) { pad.undo() }
            FunButton("↪", Palette.Sea, Modifier.weight(1f), enabled = pad.undone.isNotEmpty(), fontSize = 18) { pad.redo() }
            FunButton("🗑️", Palette.Berry, Modifier.weight(1f), enabled = pad.marks.isNotEmpty(), fontSize = 18) { pad.clear() }
            if (onSave != null) FunButton("💾", Palette.Grass, Modifier.weight(1f), fontSize = 18, onClick = onSave)
        }
    }
}

// ---------------------------------------------------------------- Learn to draw: trace one step at a time

private class DrawStep(val en: String, val sw: String, val shapes: List<Poly>)
private class DrawLesson(val emoji: String, val en: String, val sw: String, val steps: List<DrawStep>)

private fun rays(cx: Float, cy: Float, r1: Float, r2: Float, n: Int = 8): List<Poly> = (0 until n).map { i ->
    val a = i * Math.PI * 2 / n
    line(cx + r1 * cos(a).toFloat(), cy + r1 * sin(a).toFloat(), cx + r2 * cos(a).toFloat(), cy + r2 * sin(a).toFloat())
}

private val drawLessons = listOf(
    DrawLesson("☀️", "Sun", "Jua", listOf(
        DrawStep("Draw a big round circle.", "Chora duara kubwa.", listOf(circle(0.5f, 0.5f, 0.2f))),
        DrawStep("Add straight lines all around for the rays.", "Ongeza mistari kuzunguka iwe miale.", rays(0.5f, 0.5f, 0.26f, 0.42f)),
        DrawStep("Give your sun a happy smile.", "Lipe jua lako tabasamu.", listOf(circle(0.43f, 0.45f, 0.02f), circle(0.57f, 0.45f, 0.02f),
            (0..10).map { i -> val a = Math.PI * (0.15 + 0.7 * i / 10); Offset(0.5f + 0.1f * cos(a).toFloat(), 0.5f + 0.1f * sin(a).toFloat()) })),
    )),
    DrawLesson("🏠", "House", "Nyumba", listOf(
        DrawStep("Draw a big square for the walls.", "Chora mraba mkubwa uwe kuta.", listOf(rect(0.25f, 0.45f, 0.75f, 0.9f))),
        DrawStep("Put a triangle on top for the roof.", "Weka pembetatu juu iwe paa.", listOf(poly(0.18f, 0.45f, 0.5f, 0.15f, 0.82f, 0.45f))),
        DrawStep("Draw a tall rectangle for the door.", "Chora mstatili mrefu uwe mlango.", listOf(rect(0.44f, 0.65f, 0.56f, 0.9f))),
        DrawStep("Add two small square windows.", "Ongeza madirisha mawili madogo.", listOf(rect(0.3f, 0.55f, 0.4f, 0.65f), rect(0.6f, 0.55f, 0.7f, 0.65f))),
    )),
    DrawLesson("🌳", "Tree", "Mti", listOf(
        DrawStep("Draw a tall rectangle for the trunk.", "Chora mstatili mrefu uwe shina.", listOf(rect(0.44f, 0.55f, 0.56f, 0.92f))),
        DrawStep("Draw a big fluffy circle for the leaves.", "Chora duara kubwa liwe majani.", listOf(circle(0.5f, 0.36f, 0.26f))),
        DrawStep("Add little circles for fruit.", "Ongeza maduara madogo yawe matunda.", listOf(circle(0.4f, 0.3f, 0.03f), circle(0.58f, 0.4f, 0.03f), circle(0.52f, 0.24f, 0.03f))),
    )),
    DrawLesson("🐟", "Fish", "Samaki", listOf(
        DrawStep("Draw a long oval for the body.", "Chora umbo la yai refu uwe mwili.", listOf(circle(0.45f, 0.5f, 0.27f, 0.16f))),
        DrawStep("Add a triangle for the tail.", "Ongeza pembetatu iwe mkia.", listOf(poly(0.7f, 0.5f, 0.9f, 0.36f, 0.9f, 0.64f))),
        DrawStep("Draw a small eye and a smile.", "Chora jicho dogo na tabasamu.", listOf(circle(0.3f, 0.45f, 0.02f), line(0.2f, 0.55f, 0.28f, 0.58f))),
        DrawStep("Add a fin on top.", "Ongeza pezi juu.", listOf(poly(0.38f, 0.35f, 0.5f, 0.22f, 0.56f, 0.36f))),
    )),
    DrawLesson("🌸", "Flower", "Ua", listOf(
        DrawStep("Draw a small circle in the middle.", "Chora duara dogo katikati.", listOf(circle(0.5f, 0.35f, 0.07f))),
        DrawStep("Draw five petals around it.", "Chora petali tano kuizunguka.", (0 until 5).map { i ->
            val a = i * Math.PI * 2 / 5 - Math.PI / 2
            circle(0.5f + 0.15f * cos(a).toFloat(), 0.35f + 0.15f * sin(a).toFloat(), 0.08f)
        }),
        DrawStep("Draw a long line down for the stem.", "Chora mstari mrefu chini uwe shina.", listOf(line(0.5f, 0.58f, 0.5f, 0.92f))),
        DrawStep("Add two leaves on the stem.", "Ongeza majani mawili kwenye shina.", listOf(circle(0.4f, 0.75f, 0.09f, 0.04f), circle(0.6f, 0.8f, 0.09f, 0.04f))),
    )),
    DrawLesson("🐱", "Cat face", "Uso wa paka", listOf(
        DrawStep("Draw a big circle for the head.", "Chora duara kubwa liwe kichwa.", listOf(circle(0.5f, 0.55f, 0.28f))),
        DrawStep("Add two triangle ears.", "Ongeza masikio mawili ya pembetatu.", listOf(poly(0.27f, 0.4f, 0.3f, 0.16f, 0.45f, 0.3f), poly(0.73f, 0.4f, 0.7f, 0.16f, 0.55f, 0.3f))),
        DrawStep("Draw two eyes and a little nose.", "Chora macho mawili na pua ndogo.", listOf(circle(0.4f, 0.5f, 0.03f), circle(0.6f, 0.5f, 0.03f), poly(0.47f, 0.6f, 0.53f, 0.6f, 0.5f, 0.64f))),
        DrawStep("Add whiskers on each side.", "Ongeza sharubu kila upande.", listOf(line(0.42f, 0.64f, 0.22f, 0.6f), line(0.42f, 0.67f, 0.22f, 0.7f), line(0.58f, 0.64f, 0.78f, 0.6f), line(0.58f, 0.67f, 0.78f, 0.7f))),
    )),
    DrawLesson("🚗", "Car", "Gari", listOf(
        DrawStep("Draw a long rectangle for the body.", "Chora mstatili mrefu uwe mwili wa gari.", listOf(rect(0.12f, 0.5f, 0.88f, 0.7f))),
        DrawStep("Add the top where people sit.", "Ongeza sehemu ya juu wanapokaa watu.", listOf(poly(0.3f, 0.5f, 0.38f, 0.32f, 0.66f, 0.32f, 0.74f, 0.5f))),
        DrawStep("Draw two round wheels.", "Chora magurudumu mawili ya duara.", listOf(circle(0.3f, 0.72f, 0.09f), circle(0.7f, 0.72f, 0.09f))),
        DrawStep("Add windows and a door line.", "Ongeza madirisha na mstari wa mlango.", listOf(rect(0.4f, 0.36f, 0.5f, 0.48f), rect(0.54f, 0.36f, 0.64f, 0.48f), line(0.52f, 0.5f, 0.52f, 0.7f))),
    )),
    DrawLesson("⛵", "Boat", "Mashua", listOf(
        DrawStep("Draw the bottom of the boat.", "Chora sehemu ya chini ya mashua.", listOf(poly(0.15f, 0.62f, 0.85f, 0.62f, 0.7f, 0.8f, 0.3f, 0.8f))),
        DrawStep("Draw a tall line for the mast.", "Chora mstari mrefu uwe mlingoti.", listOf(line(0.5f, 0.62f, 0.5f, 0.15f))),
        DrawStep("Add a big triangle sail.", "Ongeza tanga kubwa la pembetatu.", listOf(poly(0.5f, 0.18f, 0.5f, 0.56f, 0.78f, 0.56f))),
        DrawStep("Draw wavy water underneath.", "Chora maji ya mawimbi chini.", listOf((0..20).map { i -> Offset(0.1f + 0.8f * i / 20, 0.88f + 0.02f * sin(i * 1.3).toFloat()) })),
    )),
)

// ---------------------------------------------------------------- Colouring pages

private class Part(val en: String, val sw: String, val natural: List<String>, val shape: Poly)
private class ColourPage(val emoji: String, val en: String, val sw: String, val parts: List<Part>)

private fun rainbowBand(i: Int) = circle(0.5f, 0.8f, 0.46f - i * 0.05f)

private val colourPages = listOf(
    ColourPage("🏠", "My house", "Nyumba yangu", listOf(
        Part("sky", "anga", listOf("lightblue", "blue"), rect(0f, 0f, 1f, 0.7f)),
        Part("grass", "nyasi", listOf("green", "lightgreen"), rect(0f, 0.7f, 1f, 1f)),
        Part("sun", "jua", listOf("yellow", "orange"), circle(0.84f, 0.15f, 0.09f)),
        Part("cloud", "wingu", listOf("white", "grey"), circle(0.25f, 0.16f, 0.14f, 0.06f)),
        Part("walls", "kuta", listOf("tan", "white", "yellow", "orange", "red"), rect(0.2f, 0.45f, 0.6f, 0.82f)),
        Part("roof", "paa", listOf("red", "brown", "grey"), poly(0.14f, 0.45f, 0.4f, 0.2f, 0.66f, 0.45f)),
        Part("door", "mlango", listOf("brown", "red", "blue", "green"), rect(0.35f, 0.6f, 0.45f, 0.82f)),
        Part("window", "dirisha", listOf("lightblue", "white", "yellow"), rect(0.24f, 0.52f, 0.33f, 0.61f)),
        Part("tree trunk", "shina la mti", listOf("brown", "tan"), rect(0.78f, 0.55f, 0.84f, 0.84f)),
        Part("leaves", "majani", listOf("green", "lightgreen"), circle(0.81f, 0.45f, 0.13f)),
    )),
    ColourPage("🌈", "Rainbow", "Upinde wa mvua", listOf(
        Part("sky", "anga", listOf("lightblue", "blue"), rect(0f, 0f, 1f, 1f)),
        Part("first band", "mstari wa kwanza", listOf("red"), rainbowBand(0)),
        Part("second band", "mstari wa pili", listOf("orange"), rainbowBand(1)),
        Part("third band", "mstari wa tatu", listOf("yellow"), rainbowBand(2)),
        Part("fourth band", "mstari wa nne", listOf("green", "lightgreen"), rainbowBand(3)),
        Part("fifth band", "mstari wa tano", listOf("blue", "lightblue"), rainbowBand(4)),
        Part("sixth band", "mstari wa sita", listOf("indigo"), rainbowBand(5)),
        Part("seventh band", "mstari wa saba", listOf("purple"), rainbowBand(6)),
        Part("sky under the rainbow", "anga chini ya upinde", listOf("lightblue", "blue"), rainbowBand(7)),
        Part("grass", "nyasi", listOf("green", "lightgreen"), rect(0f, 0.8f, 1f, 1f)),
        Part("sun", "jua", listOf("yellow", "orange"), circle(0.12f, 0.12f, 0.08f)),
    )),
    ColourPage("🐟", "Fish in the sea", "Samaki baharini", listOf(
        Part("water", "maji", listOf("blue", "lightblue"), rect(0f, 0f, 1f, 0.85f)),
        Part("sand", "mchanga", listOf("tan", "yellow", "brown"), rect(0f, 0.85f, 1f, 1f)),
        Part("fish tail", "mkia wa samaki", listOf("orange", "red", "yellow", "purple", "pink"), poly(0.66f, 0.45f, 0.86f, 0.3f, 0.86f, 0.6f)),
        Part("fish body", "mwili wa samaki", listOf("orange", "yellow", "red", "pink", "purple"), circle(0.45f, 0.45f, 0.26f, 0.15f)),
        Part("fin", "pezi", listOf("orange", "red", "yellow", "purple", "pink"), poly(0.38f, 0.32f, 0.5f, 0.18f, 0.56f, 0.32f)),
        Part("eye", "jicho", listOf("black", "white"), circle(0.3f, 0.41f, 0.03f)),
        Part("seaweed", "mwani", listOf("green", "lightgreen"), circle(0.12f, 0.75f, 0.04f, 0.14f)),
        Part("bubble", "povu", listOf("white", "lightblue"), circle(0.14f, 0.3f, 0.04f)),
        Part("starfish", "kiti cha pweza", listOf("orange", "red", "pink"), poly(0.8f, 0.86f, 0.83f, 0.92f, 0.9f, 0.92f, 0.85f, 0.96f, 0.87f, 1.0f, 0.8f, 0.97f, 0.73f, 1.0f, 0.75f, 0.96f, 0.7f, 0.92f, 0.77f, 0.92f)),
    )),
    ColourPage("🌸", "Flower garden", "Bustani ya maua", listOf(
        Part("sky", "anga", listOf("lightblue", "blue"), rect(0f, 0f, 1f, 0.75f)),
        Part("grass", "nyasi", listOf("green", "lightgreen"), rect(0f, 0.75f, 1f, 1f)),
        Part("sun", "jua", listOf("yellow", "orange"), circle(0.14f, 0.14f, 0.09f)),
        Part("stem", "shina", listOf("green", "lightgreen"), rect(0.48f, 0.5f, 0.52f, 0.9f)),
        Part("left leaf", "jani la kushoto", listOf("green", "lightgreen"), circle(0.39f, 0.72f, 0.09f, 0.04f)),
        Part("right leaf", "jani la kulia", listOf("green", "lightgreen"), circle(0.61f, 0.66f, 0.09f, 0.04f)),
        Part("top petal", "petali ya juu", listOf("red", "pink", "purple", "yellow", "orange"), circle(0.5f, 0.2f, 0.09f)),
        Part("right petal", "petali ya kulia", listOf("red", "pink", "purple", "yellow", "orange"), circle(0.64f, 0.34f, 0.09f)),
        Part("bottom petal", "petali ya chini", listOf("red", "pink", "purple", "yellow", "orange"), circle(0.5f, 0.48f, 0.09f)),
        Part("left petal", "petali ya kushoto", listOf("red", "pink", "purple", "yellow", "orange"), circle(0.36f, 0.34f, 0.09f)),
        Part("middle of the flower", "katikati ya ua", listOf("yellow", "orange", "brown"), circle(0.5f, 0.34f, 0.08f)),
    )),
    ColourPage("🚗", "Car on the road", "Gari barabarani", listOf(
        Part("sky", "anga", listOf("lightblue", "blue"), rect(0f, 0f, 1f, 0.65f)),
        Part("road", "barabara", listOf("grey", "black"), rect(0f, 0.65f, 1f, 1f)),
        Part("sun", "jua", listOf("yellow", "orange"), circle(0.85f, 0.14f, 0.09f)),
        Part("car top", "sehemu ya juu ya gari", listOf("red", "blue", "green", "yellow", "white", "black", "orange", "purple"), poly(0.3f, 0.5f, 0.38f, 0.32f, 0.66f, 0.32f, 0.74f, 0.5f)),
        Part("car body", "mwili wa gari", listOf("red", "blue", "green", "yellow", "white", "black", "orange", "purple"), rect(0.12f, 0.5f, 0.88f, 0.72f)),
        Part("front window", "dirisha la mbele", listOf("lightblue", "white"), rect(0.54f, 0.36f, 0.64f, 0.48f)),
        Part("back window", "dirisha la nyuma", listOf("lightblue", "white"), rect(0.4f, 0.36f, 0.5f, 0.48f)),
        Part("back wheel", "gurudumu la nyuma", listOf("black", "grey"), circle(0.3f, 0.74f, 0.09f)),
        Part("front wheel", "gurudumu la mbele", listOf("black", "grey"), circle(0.7f, 0.74f, 0.09f)),
    )),
    ColourPage("⛵", "Boat at sea", "Mashua baharini", listOf(
        Part("sky", "anga", listOf("lightblue", "blue"), rect(0f, 0f, 1f, 0.7f)),
        Part("sea", "bahari", listOf("blue", "lightblue"), rect(0f, 0.7f, 1f, 1f)),
        Part("sun", "jua", listOf("yellow", "orange"), circle(0.15f, 0.15f, 0.09f)),
        Part("sail", "tanga", listOf("white", "yellow", "red", "orange"), poly(0.5f, 0.16f, 0.5f, 0.58f, 0.8f, 0.58f)),
        Part("mast", "mlingoti", listOf("brown", "tan", "black"), rect(0.48f, 0.14f, 0.5f, 0.64f)),
        Part("boat", "mashua", listOf("brown", "red", "blue", "tan"), poly(0.15f, 0.64f, 0.85f, 0.64f, 0.7f, 0.82f, 0.3f, 0.82f)),
        Part("flag", "bendera", listOf("red", "green", "yellow", "blue"), poly(0.48f, 0.14f, 0.36f, 0.19f, 0.48f, 0.24f)),
    )),
)

// ================================================================ Screens

@Composable
fun ArtScreen(app: TalkTownState, back: () -> Unit) {
    // 0 menu, 1 free drawing, 2 lessons list, 3 colouring list, 4 mixing, 5 gallery
    var mode by remember { mutableIntStateOf(0) }
    var lesson by remember { mutableStateOf<DrawLesson?>(null) }
    var page by remember { mutableStateOf<ColourPage?>(null) }
    val l = lesson
    val p = page
    when {
        l != null -> DrawLessonScreen(app, l) { lesson = null }
        p != null -> ColourPageScreen(app, p) { page = null }
        mode == 1 -> FreeDrawScreen(app) { mode = 0 }
        mode == 4 -> MixScreen(app) { mode = 0 }
        mode == 5 -> GalleryScreen(app) { mode = 0 }
        else -> SkyBackground(top = Color(0xFFFFC7E3), bottom = Color(0xFFFFF5FA)) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                ScreenHeader(tr("Art Studio", "Studio ya Sanaa"), "🎨", if (mode == 0) back else ({ mode = 0 }), app.progress.stars)
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    when (mode) {
                        2 -> {
                            Kiko(tr("Pick something to draw. I'll show you one step at a time!", "Chagua cha kuchora. Nitakuonyesha hatua moja moja!"))
                            drawLessons.forEach { d -> MenuRow(d.emoji, tr(d.en, d.sw), tr("${d.steps.size} steps", "hatua ${d.steps.size}"), Palette.Orange) { lesson = d } }
                        }
                        3 -> {
                            Kiko(tr("Pick a picture to colour. I'll help you choose good colours!", "Chagua picha ya kupaka rangi. Nitakusaidia kuchagua rangi nzuri!"))
                            colourPages.forEach { c -> MenuRow(c.emoji, tr(c.en, c.sw), tr("${c.parts.size} parts to colour", "sehemu ${c.parts.size} za kupaka"), Palette.Grape) { page = c } }
                        }
                        else -> {
                            Kiko(tr("Welcome to the Art Studio! What shall we make?", "Karibu kwenye Studio ya Sanaa! Tutengeneze nini?"))
                            MenuRow("✏️", tr("Learn to draw", "Jifunze kuchora"), tr("Step-by-step drawing lessons", "Masomo ya kuchora hatua kwa hatua"), Palette.Orange) { mode = 2 }
                            MenuRow("🖌️", tr("Colouring pages", "Kurasa za kupaka rangi"), tr("Choose colours for each part", "Chagua rangi za kila sehemu"), Palette.Grape) { mode = 3 }
                            MenuRow("🖼️", tr("Free drawing", "Kuchora kwa uhuru"), tr("A blank page for your own ideas", "Ukurasa mtupu wa mawazo yako"), Palette.Sea) { mode = 1 }
                            MenuRow("🧪", tr("Mix colours", "Changanya rangi"), tr("See what two colours make", "Ona rangi mbili zinatengeneza nini"), Palette.Teal) { mode = 4 }
                            MenuRow("⭐", tr("My pictures", "Picha zangu"), tr("Everything you have saved", "Kila ulichohifadhi"), Palette.Berry) { mode = 5 }
                        }
                    }
                    Spacer(Modifier.height(30.dp))
                }
            }
        }
    }
}

@Composable
private fun MenuRow(emoji: String, title: String, sub: String, color: Color, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().shadow(5.dp, RoundedCornerShape(24.dp)).clip(RoundedCornerShape(24.dp)).background(color).clickable(onClick = onClick).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(emoji, fontSize = 40.sp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
            Text(sub, fontSize = 14.sp, color = Color.White)
        }
        Text("▶", fontSize = 24.sp, color = Color.White)
    }
}

@Composable
private fun SavedNote(text: String?) {
    if (text != null) Text(text, color = Palette.Grass, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
}

@Composable
private fun FreeDrawScreen(app: TalkTownState, back: () -> Unit) {
    val ctx = LocalContext.current
    val pad = remember { PadState() }
    var note by remember { mutableStateOf<String?>(null) }
    SkyBackground(top = Color(0xFFFFC7E3), bottom = Color(0xFFFFF5FA)) {
        Column(Modifier.fillMaxSize()) {
            ScreenHeader(tr("Free drawing", "Kuchora kwa uhuru"), "🖼️", back)
            Pad(pad, Modifier.weight(1f).fillMaxWidth().padding(horizontal = 10.dp))
            SavedNote(note)
            PadTools(pad) {
                val bmp = render(pad.size) { drawPad(pad) }
                note = if (bmp != null && ArtStore.save(ctx, bmp)) tr("Saved to My pictures! ⭐", "Imehifadhiwa kwenye Picha zangu! ⭐") else tr("Could not save.", "Imeshindwa kuhifadhi.")
                app.progress.addStars(1)
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun DrawLessonScreen(app: TalkTownState, lesson: DrawLesson, back: () -> Unit) {
    val ctx = LocalContext.current
    val lang = AppLang.lang
    val pad = remember(lesson) { PadState().apply { color = Color(0xFF212121); width = 10f } }
    var step by remember(lesson) { mutableIntStateOf(0) }
    var showGuide by remember(lesson) { mutableStateOf(true) }
    var note by remember(lesson) { mutableStateOf<String?>(null) }
    val finished = step >= lesson.steps.size
    val cel = rememberCelebration()
    val text = if (finished) tr("You drew a ${lesson.en.lowercase()}! Now colour it in any way you like.", "Umechora ${lesson.sw.lowercase()}! Sasa paka rangi upendavyo.")
    else tr(lesson.steps[step].en, lesson.steps[step].sw)
    LaunchedEffect(lesson, step) {
        app.say(text, lang)
        if (finished) { cel.fire(); app.progress.addStars(3); app.progress.recordGame() }
    }
    SkyBackground(top = Color(0xFFFFD9A8), bottom = Color(0xFFFFF7EC)) {
        Column(Modifier.fillMaxSize()) {
            ScreenHeader(tr(lesson.en, lesson.sw), lesson.emoji, back)
            Kiko((if (finished) "🎉 " else tr("Step ${step + 1} of ${lesson.steps.size}: ", "Hatua ${step + 1} kati ya ${lesson.steps.size}: ")) + text,
                Modifier.padding(horizontal = 12.dp), size = 44)
            Spacer(Modifier.height(6.dp))
            Pad(pad, Modifier.weight(1f).fillMaxWidth().padding(horizontal = 10.dp)) {
                if (showGuide) {
                    val w = min(size.width, size.height)
                    // Steps already done stay as faint lines; the step to trace now is dashed orange.
                    lesson.steps.take(step).forEach { s -> s.shapes.forEach { drawPath(pathOf(it), Color(0xFFD5DAE2), style = Stroke(w * 0.008f)) } }
                    if (!finished) lesson.steps[step].shapes.forEach {
                        drawPath(pathOf(it), Palette.Orange, style = Stroke(w * 0.014f, cap = StrokeCap.Round,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(w * 0.03f, w * 0.025f))))
                    }
                }
            }
            SavedNote(note)
            Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FunButton(if (showGuide) tr("🙈 Hide lines", "🙈 Ficha mistari") else tr("👀 Show lines", "👀 Onyesha mistari"), Palette.Teal, Modifier.weight(1f), fontSize = 15) { showGuide = !showGuide }
                if (!finished) FunButton(tr("Next step ▶", "Hatua inayofuata ▶"), Palette.Grass, Modifier.weight(1f), fontSize = 15) { step++ }
                else FunButton(tr("🔁 Draw again", "🔁 Chora tena"), Palette.Orange, Modifier.weight(1f), fontSize = 15) { pad.clear(); step = 0 }
            }
            PadTools(pad) {
                val bmp = render(pad.size) { drawPad(pad) }
                note = if (bmp != null && ArtStore.save(ctx, bmp)) tr("Saved to My pictures! ⭐", "Imehifadhiwa kwenye Picha zangu! ⭐") else tr("Could not save.", "Imeshindwa kuhifadhi.")
            }
            Spacer(Modifier.height(8.dp))
        }
        CelebrationLayer(cel)
    }
}

private fun DrawScope.drawColourPage(page: ColourPage, fills: Map<Int, Paint>, glow: Int) {
    val w = min(size.width, size.height)
    page.parts.forEachIndexed { i, part ->
        val path = pathOf(part.shape)
        drawPath(path, fills[i]?.color ?: Color.White)
        drawPath(path, Color(0xFF2B2B2B), style = Stroke(w * 0.007f, join = StrokeJoin.Round))
    }
    // The part Kiko is talking about gets a dashed orange edge.
    page.parts.getOrNull(glow)?.let {
        drawPath(pathOf(it.shape), Palette.Orange, style = Stroke(w * 0.016f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(w * 0.03f, w * 0.02f))))
    }
}

private val colourTips = listOf(
    "Tip: use different colours for parts that touch, so each part is easy to see." to "Dokezo: tumia rangi tofauti kwa sehemu zinazogusana, ili kila sehemu ionekane vizuri.",
    "Tip: look at real things. Leaves are green and tree trunks are brown." to "Dokezo: tazama vitu halisi. Majani ni ya kijani na mashina ni ya kahawia.",
    "Tip: light colours are good for big spaces like the sky. Strong colours make small things stand out." to "Dokezo: rangi hafifu zinafaa sehemu kubwa kama anga. Rangi kali hufanya vitu vidogo vionekane.",
)

@Composable
private fun ColourPageScreen(app: TalkTownState, page: ColourPage, back: () -> Unit) {
    val ctx = LocalContext.current
    val lang = AppLang.lang
    val fills = remember(page) { mutableStateMapOf<Int, Paint>() }
    var chosen by remember(page) { mutableStateOf(paint("blue")) }
    var coach by remember(page) { mutableStateOf(true) }
    var size by remember(page) { mutableStateOf(IntSize.Zero) }
    var note by remember(page) { mutableStateOf<String?>(null) }
    var said by remember(page) { mutableStateOf(tr(colourTips[0].first, colourTips[0].second)) }
    var rewarded by remember(page) { mutableStateOf(false) }
    val cel = rememberCelebration()
    val next = page.parts.indices.firstOrNull { it !in fills }
    val done = next == null

    fun names(keys: List<String>) = keys.take(3).joinToString(tr(" or ", " au ")) { paint(it).label() }
    fun ask(i: Int): String {
        val part = page.parts[i]
        return tr("Let's colour the ${part.en}. It is often ${names(part.natural)}. Which colour will you pick?",
            "Tupake rangi ${part.sw}. Mara nyingi huwa ${names(part.natural)}. Utachagua rangi gani?")
    }
    LaunchedEffect(page) {
        val first = tr(colourTips[0].first, colourTips[0].second) + " " + ask(0)
        said = first
        app.say(first, lang)
    }

    fun fill(i: Int) {
        val part = page.parts[i]
        fills[i] = chosen
        if (!coach) return
        // The part behind this one: if both are the same colour, this part disappears.
        val c = centre(part.shape)
        val behind = (0 until i).lastOrNull { inside(page.parts[it].shape, c) }
        val onTop = (i + 1 until page.parts.size).filter { inside(page.parts[i].shape, centre(page.parts[it].shape)) }
        val hidden = (behind != null && fills[behind]?.key == chosen.key) || onTop.any { fills[it]?.key == chosen.key }
        val line = when {
            hidden -> tr("Hmm, the ${part.en} is now the same colour as the part next to it, so it is hard to see. Try a different colour!",
                "Hmm, ${part.sw} sasa ina rangi sawa na sehemu iliyo karibu, kwa hiyo haionekani vizuri. Jaribu rangi nyingine!")
            chosen.key in part.natural -> Grader.praise(lang) + " " + tr("${chosen.en.replaceFirstChar { it.uppercase() }} is a great colour for the ${part.en}.",
                "${chosen.sw.replaceFirstChar { it.uppercase() }} inafaa sana kwa ${part.sw}.")
            else -> tr("A ${chosen.en} ${part.en}! What a creative idea. In real life it is often ${names(part.natural)}.",
                "Umechagua ${chosen.sw} kwa ${part.sw}! Ubunifu mzuri. Kwa kawaida huwa ${names(part.natural)}.")
        }
        val after = page.parts.indices.firstOrNull { it !in fills }
        val full = when {
            hidden -> line
            after == null -> line + " " + tr("You coloured the whole picture. Beautiful!", "Umepaka picha yote. Inapendeza!")
            else -> line + " " + ask(after)
        }
        said = full
        app.say(full, lang)
        if (after == null && !rewarded) { rewarded = true; cel.fire(); app.progress.addStars(4); app.progress.recordGame() }
    }

    SkyBackground(top = Color(0xFFE2D4FF), bottom = Color(0xFFF8F4FF)) {
        Column(Modifier.fillMaxSize()) {
            ScreenHeader(tr(page.en, page.sw), page.emoji, back)
            if (coach) Kiko(said, Modifier.padding(horizontal = 12.dp), size = 40)
            Spacer(Modifier.height(6.dp))
            Canvas(
                Modifier.weight(1f).fillMaxWidth().padding(horizontal = 10.dp).shadow(6.dp, RoundedCornerShape(22.dp)).clip(RoundedCornerShape(22.dp))
                    .background(Color.White).onSizeChanged { size = it }
                    .pointerInput(page) {
                        detectTapGestures { o ->
                            val side = min(this.size.width, this.size.height).toFloat()
                            val p = Offset((o.x - (this.size.width - side) / 2) / side, (o.y - (this.size.height - side) / 2) / side)
                            val hit = page.parts.indices.lastOrNull { inside(page.parts[it].shape, p) }
                            if (hit != null) fill(hit)
                        }
                    },
            ) { drawColourPage(page, fills, if (coach && !done) next ?: -1 else -1) }
            SavedNote(note)
            Text(tr("Pick a colour, then tap a part of the picture.", "Chagua rangi, kisha gusa sehemu ya picha.") + "  " + chosen.label(),
                fontSize = 14.sp, color = Palette.Ink, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp))
            PaintRow(chosen.color) { chosen = it; app.say(it.label(), lang) }
            Row(Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FunButton(if (coach) tr("🦜 Kiko: on", "🦜 Kiko: ndiyo") else tr("🦜 Kiko: off", "🦜 Kiko: hapana"), Palette.Teal, Modifier.weight(1f), fontSize = 14) {
                    coach = !coach; app.speaker.stop()
                }
                FunButton("🗑️", Palette.Berry, Modifier.weight(0.6f), fontSize = 16) { fills.clear(); rewarded = false }
                FunButton("💾", Palette.Grass, Modifier.weight(0.6f), fontSize = 16) {
                    val snapshot = fills.toMap()
                    val bmp = render(size) { drawColourPage(page, snapshot, -1) }
                    note = if (bmp != null && ArtStore.save(ctx, bmp)) tr("Saved to My pictures! ⭐", "Imehifadhiwa kwenye Picha zangu! ⭐") else tr("Could not save.", "Imeshindwa kuhifadhi.")
                }
            }
        }
        CelebrationLayer(cel)
    }
}

private val mixes = mapOf(
    setOf("red", "yellow") to "orange", setOf("yellow", "blue") to "green", setOf("red", "blue") to "purple",
    setOf("red", "white") to "pink", setOf("blue", "white") to "lightblue", setOf("black", "white") to "grey",
    setOf("red", "green") to "brown", setOf("green", "white") to "lightgreen", setOf("brown", "white") to "tan",
)

@Composable
private fun MixScreen(app: TalkTownState, back: () -> Unit) {
    val lang = AppLang.lang
    val basics = listOf("red", "yellow", "blue", "green", "brown", "black", "white").map { paint(it) }
    var a by remember { mutableStateOf<Paint?>(null) }
    var b by remember { mutableStateOf<Paint?>(null) }
    val pa = a
    val pb = b
    val result = if (pa != null && pb != null) (if (pa.key == pb.key) pa else mixes[setOf(pa.key, pb.key)]?.let { paint(it) }) else null
    LaunchedEffect(pa, pb) {
        if (pa != null && pb != null) app.say(
            if (result != null) tr("${pa.en} and ${pb.en} make ${result.en}!", "${pa.sw} na ${pb.sw} hutengeneza ${result.sw}!")
            else tr("${pa.en} and ${pb.en} make a muddy colour. Try another pair!", "${pa.sw} na ${pb.sw} hutengeneza rangi ya tope. Jaribu nyingine!"), lang)
    }
    SkyBackground(top = Color(0xFFB8F0E6), bottom = Color(0xFFF2FFFC)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            ScreenHeader(tr("Mix colours", "Changanya rangi"), "🧪", back)
            Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Kiko(tr("Pick two colours and see what they make!", "Chagua rangi mbili uone zinatengeneza nini!"))
                Spacer(Modifier.height(16.dp))
                listOf(tr("First colour", "Rangi ya kwanza") to true, tr("Second colour", "Rangi ya pili") to false).forEach { (label, first) ->
                    Text(label, fontWeight = FontWeight.ExtraBold, color = Palette.Ink, fontSize = 17.sp)
                    Row(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        basics.forEach { p ->
                            val sel = (if (first) pa else pb)?.key == p.key
                            Box(Modifier.size(42.dp).clip(CircleShape).background(p.color).border(if (sel) 4.dp else 1.dp, if (sel) Palette.Ink else Color(0x33000000), CircleShape)
                                .clickable { if (first) a = p else b = p })
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Blob(pa?.color)
                    Text("  +  ", fontSize = 34.sp, fontWeight = FontWeight.Black, color = Palette.Ink)
                    Blob(pb?.color)
                    Text("  =  ", fontSize = 34.sp, fontWeight = FontWeight.Black, color = Palette.Ink)
                    Blob(result?.color, big = true)
                }
                Spacer(Modifier.height(10.dp))
                if (pa != null && pb != null) Text(
                    result?.label()?.replaceFirstChar { it.uppercase() } ?: tr("A muddy colour! Try another pair.", "Rangi ya tope! Jaribu nyingine."),
                    fontSize = 24.sp, fontWeight = FontWeight.Black, color = Palette.Ink, textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(30.dp))
            }
        }
    }
}

@Composable
private fun Blob(color: Color?, big: Boolean = false) {
    Box(
        Modifier.size(if (big) 96.dp else 70.dp).shadow(5.dp, CircleShape).clip(CircleShape).background(color ?: Color(0xFFEDEFF3))
            .border(2.dp, Color(0x33000000), CircleShape),
        contentAlignment = Alignment.Center,
    ) { if (color == null) Text("?", fontSize = 30.sp, color = Color.Gray) }
}

@Composable
private fun GalleryScreen(app: TalkTownState, back: () -> Unit) {
    val ctx = LocalContext.current
    val files = remember(ArtStore.version) { ArtStore.list(ctx) }
    SkyBackground(top = Color(0xFFFFE08A), bottom = Color(0xFFFFFBEA)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            ScreenHeader(tr("My pictures", "Picha zangu"), "⭐", back)
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (files.isEmpty()) Kiko(tr("No pictures yet. Draw something and tap the save button!", "Bado hakuna picha. Chora kitu kisha gusa kitufe cha kuhifadhi!"))
                files.forEach { f ->
                    val bmp = remember(f.path) { BitmapFactory.decodeFile(f.path)?.asImageBitmap() }
                    WhiteCard(Modifier.fillMaxWidth()) {
                        if (bmp != null) Image(bmp, contentDescription = null, contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp).clip(RoundedCornerShape(14.dp)))
                        TextButton(onClick = { ArtStore.delete(f) }) { Text(tr("🗑️ Delete", "🗑️ Futa"), color = Palette.Berry) }
                    }
                }
                Spacer(Modifier.height(30.dp))
            }
        }
    }
}
