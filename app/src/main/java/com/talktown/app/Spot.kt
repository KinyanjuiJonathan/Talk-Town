package com.talktown.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

// ================================================================ Quick Spot — a timed "what is it?" game

class SpotItem(val key: String, val name: String, val emoji: String?, val file: File?, val fact: String)

/** The car collection: names and facts are built in; a grown-up adds the photos from the phone. */
object CarPack {
    class Car(val id: String, val name: String, val factEn: String, val factSw: String, val custom: Boolean = false)

    /** Changes whenever a photo or car is added or removed, so screens redraw. */
    var version by mutableIntStateOf(0)
        private set

    private val presets = listOf(
        Car("ferrari", "Ferrari", "A very fast sports car from Italy. Its badge is a horse.", "Gari la mbio lenye kasi sana kutoka Italia. Nembo yake ni farasi."),
        Car("maserati", "Maserati", "A sports car from Italy. Its badge is a trident, like a fork with three points.", "Gari la mbio kutoka Italia. Nembo yake ni kama uma wenye ncha tatu."),
        Car("bmw_x5", "BMW X5", "A big, strong family car from Germany.", "Gari kubwa na imara la familia kutoka Ujerumani."),
        Car("mazda_cx8", "Mazda CX-8", "A family car from Japan with three rows of seats.", "Gari la familia kutoka Japani lenye safu tatu za viti."),
        Car("land_cruiser", "Toyota Land Cruiser", "A tough car from Japan that can drive on rough roads.", "Gari imara kutoka Japani linaloweza kupita barabara mbaya."),
        Car("mercedes", "Mercedes-Benz", "A car from Germany. Its badge is a star with three points.", "Gari kutoka Ujerumani. Nembo yake ni nyota yenye ncha tatu."),
        Car("range_rover", "Range Rover", "A tall, comfortable car from Britain.", "Gari refu na la starehe kutoka Uingereza."),
        Car("lamborghini", "Lamborghini", "A very fast car from Italy. Its badge is a bull.", "Gari lenye kasi sana kutoka Italia. Nembo yake ni fahali."),
        Car("porsche_911", "Porsche 911", "A sports car from Germany with its engine at the back.", "Gari la mbio kutoka Ujerumani lenye injini nyuma."),
        Car("vw_beetle", "Volkswagen Beetle", "A small round car from Germany that looks like a beetle.", "Gari dogo la mviringo kutoka Ujerumani linalofanana na mdudu."),
        Car("tesla", "Tesla", "An electric car from America. It uses a battery, not petrol.", "Gari la umeme kutoka Marekani. Linatumia betri, si petroli."),
        Car("subaru_forester", "Subaru Forester", "A family car from Japan that is good on muddy roads.", "Gari la familia kutoka Japani linalofaa barabara za matope."),
    )

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("talktown", Context.MODE_PRIVATE)
    fun file(ctx: Context, id: String) = File(File(ctx.filesDir, "cars"), "$id.jpg")

    fun all(ctx: Context): List<Car> {
        val custom = (prefs(ctx).getStringSet("customCars", emptySet()) ?: emptySet()).mapNotNull {
            val parts = it.split("|", limit = 2)
            if (parts.size == 2) Car(parts[0], parts[1], "This is a ${parts[1]}.", "Hili ni ${parts[1]}.", custom = true) else null
        }.sortedBy { it.id }
        return presets + custom
    }

    fun addCustom(ctx: Context, name: String) {
        val clean = name.trim().replace("|", " ").take(40)
        if (clean.isEmpty()) return
        val set = (prefs(ctx).getStringSet("customCars", emptySet()) ?: emptySet()).toMutableSet()
        set += "c${System.currentTimeMillis()}|$clean"
        prefs(ctx).edit().putStringSet("customCars", set).apply()
        version++
    }

    fun remove(ctx: Context, car: Car) {
        file(ctx, car.id).delete()
        if (car.custom) {
            val set = (prefs(ctx).getStringSet("customCars", emptySet()) ?: emptySet()).filterNot { it.startsWith(car.id + "|") }.toSet()
            prefs(ctx).edit().putStringSet("customCars", set).apply()
        }
        version++
    }

    /** Copies a picked photo into the app, shrunk so the game stays fast. */
    fun save(ctx: Context, id: String, uri: Uri): Boolean {
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (bounds.outWidth / sample > 1600 || bounds.outHeight / sample > 1600) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            var bmp = ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) } ?: return false
            val turn = if (Build.VERSION.SDK_INT >= 24) ctx.contentResolver.openInputStream(uri)?.use {
                when (ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f else 0f
            val scale = minOf(1f, 800f / maxOf(bmp.width, bmp.height))
            if (turn != 0f || scale < 1f) {
                val m = Matrix().apply { postScale(scale, scale); postRotate(turn) }
                bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
            }
            val f = file(ctx, id)
            f.parentFile?.mkdirs()
            f.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 85, it) }
            return true
        } catch (e: Exception) {
            return false
        }
    }

    fun bump() { version++ }

    fun items(ctx: Context): List<SpotItem> = all(ctx).filter { file(ctx, it.id).exists() }
        .map { SpotItem(it.id, it.name, null, file(ctx, it.id), tr(it.factEn, it.factSw)) }
}

private fun emojiItems(cat: String): List<SpotItem> = Words.all.filter { it.cat == cat }.distinctBy { it.emoji }
    .map { SpotItem(it.id, it.text(AppLang.lang), it.emoji, null, it.example(AppLang.lang)) }

@Composable
fun SpotPicture(item: SpotItem, modifier: Modifier = Modifier) {
    val bmp = remember(item.key, CarPack.version) {
        item.file?.takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path)?.asImageBitmap() }
    }
    Box(modifier.clip(RoundedCornerShape(20.dp)).background(Color.White), contentAlignment = Alignment.Center) {
        if (bmp != null) Image(bmp, contentDescription = item.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        else Text(item.emoji ?: "📷", fontSize = 60.sp)
    }
}

@Composable
fun SpotScreen(app: TalkTownState, back: () -> Unit, go: (Screen) -> Unit) {
    val ctx = LocalContext.current
    var pack by remember { mutableIntStateOf(0) }
    var minutes by remember { mutableIntStateOf(2) }
    var playing by remember { mutableStateOf(false) }
    val cars = remember(CarPack.version, AppLang.lang) { CarPack.items(ctx) }
    val packs = listOf(
        Triple("🚗", tr("Cars", "Magari"), cars),
        Triple("🐾", tr("Animals", "Wanyama"), remember(AppLang.lang) { emojiItems("Animals") }),
        Triple("🍌", tr("Food", "Chakula"), remember(AppLang.lang) { emojiItems("Food") }),
        Triple("🚌", tr("Things that go", "Vyombo vya usafiri"), remember(AppLang.lang) { emojiItems("Transport") }),
    )
    val items = packs[pack].third
    if (playing && items.size >= 4) {
        SpotPlay(app, items, minutes * 60, isCars = pack == 0) { playing = false }
        return
    }
    SkyBackground(top = Color(0xFFFFC2A8), bottom = Color(0xFFFFF4EE)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            ScreenHeader(tr("Quick Spot", "Tambua Haraka"), "⏱️", back, app.progress.stars)
            Column(Modifier.padding(16.dp)) {
                Kiko(tr("How many can you name before the time runs out? Tap or say the answer!", "Unaweza kutaja vingapi kabla muda haujaisha? Gusa au sema jibu!"))
                Spacer(Modifier.height(12.dp))
                Text(tr("1. Pick what to spot", "1. Chagua cha kutambua"), fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = Palette.Ink)
                packs.forEachIndexed { i, (e, name, list) ->
                    val sel = pack == i
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 5.dp).shadow(4.dp, RoundedCornerShape(22.dp)).clip(RoundedCornerShape(22.dp))
                            .background(if (sel) Palette.Sun else Color.White).clickable { pack = i }.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(e, fontSize = 34.sp)
                        Spacer(Modifier.width(12.dp))
                        Text(name, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = Palette.Ink, modifier = Modifier.weight(1f))
                        Text(if (i == 0) tr("${list.size} photos", "picha ${list.size}") else "${list.size}", fontSize = 14.sp, color = Palette.Ink)
                    }
                }
                if (pack == 0) {
                    if (cars.size < 4) Text(
                        tr("The car game needs at least 4 car photos. A grown-up can add them from the phone's gallery.",
                            "Mchezo wa magari unahitaji angalau picha 4 za magari. Mtu mzima anaweza kuziongeza kutoka kwenye simu."),
                        color = Palette.Berry, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.padding(vertical = 6.dp),
                    )
                    TextButton(onClick = { go(Screen.CarPhotos) }) { Text(tr("📷 Add or change car photos (grown-ups)", "📷 Ongeza au badilisha picha za magari (wazazi)"), fontSize = 16.sp) }
                }
                Spacer(Modifier.height(10.dp))
                Text(tr("2. Pick the time", "2. Chagua muda"), fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = Palette.Ink)
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1, 2, 3, 5).forEach { m ->
                        val sel = minutes == m
                        Box(
                            Modifier.weight(1f).shadow(4.dp, RoundedCornerShape(18.dp)).clip(RoundedCornerShape(18.dp))
                                .background(if (sel) Palette.Sun else Color.White).clickable { minutes = m }.padding(vertical = 14.dp),
                            contentAlignment = Alignment.Center,
                        ) { Text(tr("$m min", "dak $m"), fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = Palette.Ink) }
                    }
                }
                Spacer(Modifier.height(14.dp))
                FunButton(tr("▶ Start the clock!", "▶ Anza saa!"), Palette.Grass, Modifier.fillMaxWidth(), enabled = items.size >= 4) { playing = true }
                Spacer(Modifier.height(30.dp))
            }
        }
    }
}

private class SpotQ(val options: List<SpotItem>, val target: SpotItem, val findMode: Boolean)

@Composable
private fun SpotPlay(app: TalkTownState, items: List<SpotItem>, seconds: Int, isCars: Boolean, onExit: () -> Unit) {
    val lang = AppLang.lang
    var left by remember { mutableIntStateOf(seconds) }
    var qn by remember { mutableIntStateOf(0) }
    var correct by remember { mutableIntStateOf(0) }
    var total by remember { mutableIntStateOf(0) }
    var picked by remember { mutableIntStateOf(-1) }
    var paused by remember { mutableStateOf(false) }
    var finished by remember { mutableStateOf(false) }
    val missed = remember { mutableStateListOf<SpotItem>() }
    val ear = remember { AnswerEar(app) }
    val cel = rememberCelebration()
    DisposableEffect(Unit) { onDispose { ear.stop() } }
    var reveal by remember(qn) { mutableStateOf(false) }
    val showKeys = app.progress.answerButtons || !ear.micOn || reveal || picked >= 0

    val q = remember(qn) {
        val opts = items.shuffled().take(4)
        SpotQ(opts, opts.random(), findMode = qn % 2 == 1)
    }
    val choose: (Int) -> Unit = { i ->
        if (picked < 0 && !finished) {
            picked = i
            total++
            val right = q.options[i].key == q.target.key
            if (right) correct++ else if (missed.none { it.key == q.target.key }) missed.add(q.target)
            paused = true // the clock waits while Kiko teaches
            val line = if (right) Grader.praise(lang) + " " + q.target.name + "!"
            else tr("This one is the ${q.target.name}. ", "Hii ni ${q.target.name}. ") + q.target.fact
            ear.say(line, lang) {
                picked = -1
                paused = false
                if (!finished) qn++
            }
        }
    }

    // The countdown clock.
    LaunchedEffect(Unit) {
        while (left > 0) {
            delay(1000)
            if (!paused) left--
        }
        finished = true
    }
    LaunchedEffect(qn, finished) {
        if (finished) {
            ear.stop()
            val stars = when { total == 0 -> 0; correct * 100 / total >= 90 && correct >= 5 -> 3; correct * 100 / total >= 60 -> 2; else -> 1 }
            app.progress.addStars(correct / 2 + stars)
            app.progress.recordGame()
            if (stars >= 2) cel.fire()
            app.say(tr("Time's up! You got $correct right out of $total.", "Muda umeisha! Umepata $correct sahihi kati ya $total."), lang)
        } else {
            delay(250)
            if (q.findMode) ear.say(tr("Find the ${q.target.name}!", "Tafuta ${q.target.name}!"), lang)
            else ear.ask(
                if (isCars) tr("Which car is this?", "Hili ni gari gani?") else tr("What is this?", "Hii ni nini?"), lang,
                q.options.map { o -> listOf(o.name, o.name.replace(Regex("[^A-Za-z0-9 ]"), "")) },
            ) { choose(it) }
        }
    }

    SkyBackground(top = Color(0xFFFFC2A8), bottom = Color(0xFFFFF4EE)) {
        Column(Modifier.fillMaxSize()) {
            ScreenHeader(tr("Quick Spot", "Tambua Haraka"), "⏱️", onExit, app.progress.stars)
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                if (finished) {
                    val pct = if (total == 0) 0 else correct * 100 / total
                    Text(if (pct >= 60) "🏆" else "💪", fontSize = 90.sp)
                    Text("$correct / $total", fontSize = 46.sp, fontWeight = FontWeight.Black, color = Palette.Ink)
                    Text(tr("Grade: $pct%", "Alama: $pct%"), fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Palette.Grape)
                    StarsEarned(when { total == 0 -> 0; pct >= 90 && correct >= 5 -> 3; pct >= 60 -> 2; else -> 1 }, size = 44)
                    if (missed.isNotEmpty()) {
                        Spacer(Modifier.height(14.dp))
                        Text(tr("Let's learn these ones:", "Tujifunze hizi:"), fontSize = 19.sp, fontWeight = FontWeight.ExtraBold, color = Palette.Ink)
                        missed.forEach { m ->
                            Row(
                                Modifier.fillMaxWidth().padding(vertical = 5.dp).shadow(4.dp, RoundedCornerShape(20.dp)).clip(RoundedCornerShape(20.dp))
                                    .background(Color.White).clickable { app.say("${m.name}. ${m.fact}", lang) }.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                SpotPicture(m, Modifier.size(84.dp))
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(m.name, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold, color = Palette.Ink)
                                    Text(m.fact, fontSize = 14.sp, color = Palette.Ink)
                                }
                                Text("🔊", fontSize = 22.sp)
                            }
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                    FunButton(tr("⏱️ Back to Quick Spot", "⏱️ Rudi Tambua Haraka"), Palette.Grass, Modifier.fillMaxWidth(), onClick = onExit)
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text("⏱️ %d:%02d".format(left / 60, left % 60), fontSize = 26.sp, fontWeight = FontWeight.Black,
                            color = if (left <= 10) Palette.Berry else Palette.Ink)
                        Spacer(Modifier.weight(1f))
                        Text("✅ $correct", fontSize = 24.sp, fontWeight = FontWeight.Black, color = Palette.Grass)
                    }
                    LinearProgressIndicator(progress = { left.toFloat() / seconds }, modifier = Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(50)),
                        color = if (left <= 10) Palette.Berry else Palette.Orange, trackColor = Color.White)
                    Spacer(Modifier.height(12.dp))
                    if (q.findMode) {
                        Text(tr("Find the ${q.target.name}!", "Tafuta ${q.target.name}!"), fontSize = 24.sp, fontWeight = FontWeight.Black,
                            color = Palette.Ink, textAlign = TextAlign.Center)
                        Spacer(Modifier.height(8.dp))
                        q.options.chunked(2).forEachIndexed { r, pair ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                pair.forEachIndexed { c, o ->
                                    val i = r * 2 + c
                                    val edge = when {
                                        picked < 0 -> Color.Transparent
                                        o.key == q.target.key -> Palette.Grass
                                        i == picked -> Palette.Berry
                                        else -> Color.Transparent
                                    }
                                    SpotPicture(o, Modifier.weight(1f).padding(vertical = 5.dp).aspectRatio(1.15f)
                                        .border(6.dp, edge, RoundedCornerShape(20.dp)).clickable { choose(i) })
                                }
                            }
                        }
                    } else {
                        SpotPicture(q.target, Modifier.fillMaxWidth().aspectRatio(1.5f).shadow(6.dp, RoundedCornerShape(20.dp)))
                        Spacer(Modifier.height(8.dp))
                        (if (showKeys) q.options else emptyList()).chunked(2).forEachIndexed { r, pair ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                pair.forEachIndexed { c, o ->
                                    val i = r * 2 + c
                                    val state = when { picked < 0 -> 0; o.key == q.target.key -> 1; i == picked -> 2; else -> 0 }
                                    OptionTile(o.name, state, false, Modifier.weight(1f).padding(vertical = 5.dp)) { choose(i) }
                                }
                            }
                        }
                        if (!showKeys) TextButton(onClick = { reveal = true }) { Text(tr("👀 Show the answers", "👀 Onyesha majibu"), fontSize = 16.sp) }
                        if (ear.micOn && picked < 0) {
                            Spacer(Modifier.height(6.dp))
                            TurnIndicator(app, ear.talker.phase, lang)
                        }
                    }
                    if (picked >= 0 && q.options[picked].key != q.target.key)
                        Text(q.target.fact, fontSize = 16.sp, color = Palette.Grape, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 6.dp))
                }
                Spacer(Modifier.height(30.dp))
            }
        }
        CelebrationLayer(cel)
    }
}

// ================================================================ Car photos (grown-ups)

@Composable
fun CarPhotosScreen(app: TalkTownState, back: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var pendingId by remember { mutableStateOf<String?>(null) }
    var newName by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    val cars = remember(CarPack.version) { CarPack.all(ctx) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val id = pendingId
        if (uri != null && id != null) scope.launch {
            val ok = withContext(Dispatchers.IO) { CarPack.save(ctx, id, uri) }
            message = if (ok) null else "That picture couldn't be opened. Try another one."
            CarPack.bump()
        }
    }
    SkyBackground(top = Color(0xFFCBD5E1), bottom = Color(0xFFF1F5F9)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            ScreenHeader("Car photos", "📷", back)
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Add a photo for each car from this phone's gallery. Photos stay on this phone. " +
                        "Quick Spot needs at least 4 cars with photos. You can add your own cars at the bottom.",
                    fontSize = 15.sp, color = Palette.Ink,
                )
                message?.let { Text(it, color = Palette.Berry, fontWeight = FontWeight.Bold) }
                cars.forEach { car ->
                    val has = remember(car.id, CarPack.version) { CarPack.file(ctx, car.id).exists() }
                    Row(
                        Modifier.fillMaxWidth().shadow(3.dp, RoundedCornerShape(20.dp)).clip(RoundedCornerShape(20.dp)).background(Color.White).padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SpotPicture(SpotItem(car.id, car.name, "📷", CarPack.file(ctx, car.id), ""), Modifier.size(76.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(car.name, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = Palette.Ink)
                            Text(if (has) "✅ Photo added" else "No photo yet", fontSize = 13.sp, color = if (has) Palette.Grass else Color.Gray)
                        }
                        TextButton(onClick = {
                            pendingId = car.id
                            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }) { Text(if (has) "Change" else "Add photo") }
                        if (has || car.custom) TextButton(onClick = { CarPack.remove(ctx, car) }) { Text("✖", color = Palette.Berry) }
                    }
                }
                WhiteCard(Modifier.fillMaxWidth()) {
                    Text("Add another car", fontWeight = FontWeight.ExtraBold, color = Palette.Grape, fontSize = 18.sp)
                    OutlinedTextField(value = newName, onValueChange = { newName = it.take(40) }, singleLine = true,
                        placeholder = { Text("Car name, e.g. Toyota Probox") }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    FunButton("➕ Add car", Palette.Teal, Modifier.fillMaxWidth(), enabled = newName.isNotBlank(), fontSize = 17) {
                        CarPack.addCustom(ctx, newName); newName = ""
                    }
                }
                Spacer(Modifier.height(30.dp))
            }
        }
    }
}
