package com.talktown.app

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.border
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private fun gamePool(band: Int): List<Word> {
    val all = Words.forAge(band)
    val shared = all.groupBy { it.emoji }.filter { it.value.size > 1 }.keys
    return all.filter { it.emoji !in shared && it.cat != "Greetings" && it.cat != "Time" }
}

// ================================================================ Games hub

@Composable
fun GamesHubScreen(app: TalkTownState, back: () -> Unit, go: (Screen) -> Unit) {
    val games = listOf(
        Triple(Screen.Memory, "🃏", tr("Memory Match", "Kumbuka Picha")) to Palette.Grape,
        Triple(Screen.Bubbles, "🫧", tr("Bubble Pop", "Pasua Mapovu")) to Palette.Sea,
        Triple(Screen.Spell, "🔤", tr("Spell It!", "Tamka Herufi!")) to Palette.Orange,
        Triple(Screen.KikoSays, "🦜", tr("Kiko Says", "Kiko Anasema")) to Palette.Berry,
    )
    val subs = mapOf(
        Screen.Memory to tr("Match pictures and words", "Linganisha picha na maneno"),
        Screen.Bubbles to tr("Pop the word you hear", "Pasua neno unalosikia"),
        Screen.Spell to tr("Build words letter by letter", "Jenga maneno herufi kwa herufi"),
        Screen.KikoSays to tr("Listen and move your body!", "Sikiliza na usogeze mwili!"),
    )
    SkyBackground(top = Color(0xFFA7F0B8), bottom = Color(0xFFF0FFF3)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            ScreenHeader(tr("Games Park", "Bustani ya Michezo"), "🎡", back, app.progress.stars)
            Column(Modifier.padding(16.dp)) {
                Kiko(tr("Let's play!", "Tucheze!"))
                Spacer(Modifier.height(12.dp))
                games.forEach { (g, color) ->
                    val (screen, emoji, title) = g
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 7.dp).shadow(6.dp, RoundedCornerShape(26.dp))
                            .clip(RoundedCornerShape(26.dp)).background(color).clickable { go(screen) }.padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(emoji, fontSize = 48.sp)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(title, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                            Text(subs[screen] ?: "", fontSize = 15.sp, color = Color.White)
                        }
                        Text("▶", fontSize = 28.sp, color = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
private fun GameDone(app: TalkTownState, emoji: String, title: String, stars: Int, onAgain: () -> Unit, onBack: () -> Unit) {
    val cel = rememberCelebration()
    LaunchedEffect(Unit) {
        app.progress.addStars(stars)
        app.progress.recordGame()
        cel.fire()
        app.say(tr("Hooray! You won $stars stars!", "Hongera! Umeshinda nyota $stars!"), AppLang.lang)
    }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text(emoji, fontSize = 110.sp)
            Text(title, fontSize = 36.sp, fontWeight = FontWeight.Black, color = Palette.Ink, textAlign = TextAlign.Center)
            Text("+$stars ⭐", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = Palette.Ink)
            Spacer(Modifier.height(24.dp))
            FunButton(tr("🔁 Play again", "🔁 Cheza tena"), Palette.Grape, Modifier.fillMaxWidth(), onClick = onAgain)
            Spacer(Modifier.height(10.dp))
            FunButton(tr("🎡 Games Park", "🎡 Bustani ya Michezo"), Palette.Grass, Modifier.fillMaxWidth(), onClick = onBack)
        }
        CelebrationLayer(cel)
    }
}

// ================================================================ Memory Match

private data class MemCard(val pair: Int, val face: String, val isPicture: Boolean, val word: Word)

@Composable
fun MemoryGame(app: TalkTownState, back: () -> Unit) {
    val lang = AppLang.lang
    var round by remember { mutableIntStateOf(0) }
    val pairs = when (app.progress.ageBand) { 0 -> 3; 1 -> 4; else -> 6 }
    val cards = remember(round, lang) {
        gamePool(app.progress.ageBand).shuffled().take(pairs).flatMapIndexed { i, w ->
            listOf(MemCard(i, w.emoji, true, w), MemCard(i, w.text(lang), false, w))
        }.shuffled()
    }
    val open = remember(round, lang) { mutableStateListOf<Int>() }
    val matched = remember(round, lang) { mutableStateListOf<Int>() }
    var busy by remember(round, lang) { mutableStateOf(false) }
    var moves by remember(round, lang) { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()

    SkyBackground(top = Color(0xFFD7C4FF), bottom = Color(0xFFF6F1FF)) {
        Column(Modifier.fillMaxSize()) {
            ScreenHeader(tr("Memory Match", "Kumbuka Picha"), "🃏", back, app.progress.stars)
            if (matched.size == pairs) {
                GameDone(app, "🧠", if (lang == Lang.EN) "Super memory!" else "Kumbukumbu nzuri!", pairs, { round++ }, back)
            } else Column(Modifier.padding(horizontal = 14.dp).verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(tr("Find the picture and its word! Moves: $moves", "Tafuta picha na neno lake! Hatua: $moves"), color = Palette.Ink, fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(vertical = 8.dp))
                val cols = if (cards.size == 8) 4 else 3
                cards.indices.chunked(cols).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { i ->
                            val c = cards[i]
                            val faceUp = i in open || c.pair in matched
                            val flip by animateFloatAsState(if (faceUp) 0f else 180f, tween(300), label = "flip")
                            Box(
                                Modifier.weight(1f).padding(vertical = 5.dp).aspectRatio(0.82f)
                                    .graphicsLayer { rotationY = flip; cameraDistance = 12f * density }
                                    .shadow(5.dp, RoundedCornerShape(18.dp)).clip(RoundedCornerShape(18.dp))
                                    .background(
                                        if (flip > 90f) Brush.linearGradient(listOf(Palette.Grape, Palette.Berry))
                                        else Brush.linearGradient(listOf(if (c.pair in matched) Color(0xFFDFF7E6) else Color.White, Color.White))
                                    )
                                    .clickable(enabled = !busy && !faceUp) {
                                        open.add(i)
                                        app.say(c.word.text(lang), lang)
                                        if (open.size == 2) {
                                            moves++
                                            val a = cards[open[0]]
                                            val b = cards[open[1]]
                                            if (a.pair == b.pair) {
                                                matched.add(a.pair)
                                                open.clear()
                                            } else {
                                                busy = true
                                                scope.launch { delay(1000); open.clear(); busy = false }
                                            }
                                        }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (flip > 90f) Text("❓", fontSize = 34.sp)
                                else Text(c.face, fontSize = if (c.isPicture) 44.sp else 18.sp, fontWeight = FontWeight.ExtraBold,
                                    color = Palette.Ink, textAlign = TextAlign.Center, modifier = Modifier.padding(4.dp))
                            }
                        }
                        repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
                Spacer(Modifier.height(30.dp))
            }
        }
    }
}

// ================================================================ Bubble Pop

@Composable
fun BubblePopGame(app: TalkTownState, back: () -> Unit) {
    val lang = AppLang.lang
    var game by remember { mutableIntStateOf(0) }
    var round by remember(game) { mutableIntStateOf(0) }
    var score by remember(game) { mutableIntStateOf(0) }
    var bonus by remember(game) { mutableIntStateOf(0) }
    var party by remember(game) { mutableStateOf(false) }
    val rounds = 10
    val partyEvery = 4
    val count = when (app.progress.ageBand) { 0 -> 4; 1 -> 6; else -> 9 }
    DisposableEffect(Unit) { PopSound.load(); onDispose { PopSound.release() } }
    val options = remember(game, round, lang) { gamePool(app.progress.ageBand).shuffled().take(count) }
    val target = remember(options) { options.random() }
    var popped by remember(game, round) { mutableIntStateOf(-1) }
    var wrong by remember(game, round) { mutableIntStateOf(-1) }
    var firstTry by remember(game, round) { mutableStateOf(true) }
    val scope = rememberCoroutineScope()
    val prompt = if (lang == Lang.EN) "Pop the ${target.en}!" else "Pasua ${target.sw}!"

    LaunchedEffect(game, round, lang, party) { delay(350); if (round < rounds && !party) app.say(prompt, lang) }

    SkyBackground(top = Color(0xFF7FD6FF), bottom = Color(0xFFE5F8FF)) {
        Column(Modifier.fillMaxSize()) {
            ScreenHeader(tr("Bubble Pop", "Pasua Mapovu"), "🫧", back, app.progress.stars)
            if (round >= rounds) {
                GameDone(app, "🫧", if (lang == Lang.EN) "Pop-tastic!" else "Hodari sana!", score + bonus, { game++ }, back)
            } else if (party) {
                BalloonParty(app, 20) { n -> bonus += (n / 10).coerceIn(1, 3); party = false; round++ }
            } else Column(Modifier.padding(horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.height(10.dp))
                Text(prompt, fontSize = 30.sp, fontWeight = FontWeight.Black, color = Palette.Ink, textAlign = TextAlign.Center)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("Round ${round + 1}/$rounds", "Raundi ${round + 1}/$rounds") + "  •  ⭐ $score", fontWeight = FontWeight.Bold, color = Palette.Ink)
                    Spacer(Modifier.width(10.dp))
                    SpeakChip(app, prompt, lang)
                }
                // Balloons fill up as he gets bubbles right first time; a full row starts the balloon party.
                Text("🎈".repeat(score % partyEvery) + "⚪".repeat(partyEvery - score % partyEvery) + "  " + tr("→ balloon party!", "→ sherehe ya maputo!"),
                    fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Palette.Ink.copy(alpha = 0.75f))
                Spacer(Modifier.height(10.dp))
                options.chunked(if (count <= 4) 2 else 3).forEachIndexed { r, row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        row.forEachIndexed { c, w ->
                            val i = r * 3 + c
                            FloatingBubble(w.emoji, i, popped == i, wrong == i, small = count > 4) {
                                if (popped >= 0) return@FloatingBubble
                                if (w == target) {
                                    popped = i
                                    PopSound.play()
                                    if (firstTry) score++
                                    val reward = firstTry && score % partyEvery == 0
                                    app.say(Grader.praise(lang), lang)
                                    scope.launch { delay(if (reward) 1300 else 800); if (reward) party = true else round++ }
                                } else {
                                    wrong = i
                                    firstTry = false
                                    app.say(w.text(lang), lang)
                                    scope.launch { delay(600); wrong = -1 }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FloatingBubble(emoji: String, index: Int, popped: Boolean, wrong: Boolean, small: Boolean = false, onTap: () -> Unit) {
    val t = rememberInfiniteTransition(label = "bubble$index")
    val bob by t.animateFloat(-10f, 10f, infiniteRepeatable(tween(1100 + index * 170, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "bob")
    val popScale by animateFloatAsState(if (popped) 1.6f else 1f, tween(300), label = "pop")
    val popAlpha by animateFloatAsState(if (popped) 0f else 1f, tween(350), label = "popA")
    val shake by animateFloatAsState(if (wrong) 12f else 0f, spring(dampingRatio = 0.2f), label = "shake")
    val burst by animateFloatAsState(if (popped) 1f else 0f, tween(450), label = "burst")
    Box(contentAlignment = Alignment.Center) {
    // Sparks fly out when the bubble pops.
    if (popped) Canvas(Modifier.size(if (small) 92.dp else 104.dp)) {
        val colors = listOf(Palette.Sun, Palette.Berry, Palette.Sea, Palette.Grass, Palette.Grape, Palette.Orange)
        repeat(12) { k ->
            val a = k * (Math.PI * 2 / 12)
            val d = size.minDimension * (0.35f + burst * 0.55f)
            drawCircle(colors[k % colors.size].copy(alpha = 1f - burst), 7.dp.toPx() * (1f - burst * 0.5f), center + Offset((Math.cos(a) * d).toFloat(), (Math.sin(a) * d).toFloat()))
        }
        drawCircle(Color.White.copy(alpha = 1f - burst), size.minDimension * (0.3f + burst * 0.5f), style = Stroke(4.dp.toPx()))
    }
    Box(
        Modifier.padding(if (small) 6.dp else 10.dp).size(if (small) 92.dp else 104.dp)
            .graphicsLayer { translationY = bob * density; translationX = shake * density; scaleX = popScale; scaleY = popScale }
            .alpha(popAlpha)
            .clip(CircleShape)
            .background(Brush.radialGradient(listOf(Color.White, Color(0xFFBDEBFF), Color(0xFF7CC8FF))))
            .clickable(onClick = onTap),
        contentAlignment = Alignment.Center,
    ) {
        Text(emoji, fontSize = if (small) 42.sp else 48.sp)
        Text("✨", fontSize = 16.sp, modifier = Modifier.align(Alignment.TopStart).padding(16.dp))
    }
    }
}

/** A short "pop!" made in code, so no sound file is needed. Several can play at once. */
object PopSound {
    private const val RATE = 22050
    private var tracks: List<AudioTrack> = emptyList()
    private var next = 0

    private fun wave(): ShortArray {
        val n = (RATE * 0.11).toInt()
        var phase = 0.0
        return ShortArray(n) { i ->
            val t = i / RATE.toDouble()
            phase += 2 * Math.PI * (150 + 750 * Math.exp(-t * 38)) / RATE
            val click = (Math.random() * 2 - 1) * Math.exp(-t * 220) * 0.6
            val v = (Math.sin(phase) * 0.8 + click) * Math.exp(-t * 34) * minOf(1.0, i / 20.0)
            (v.coerceIn(-1.0, 1.0) * 32000).toInt().toShort()
        }
    }

    fun load() {
        if (tracks.isNotEmpty()) return
        tracks = try {
            val pcm = wave()
            List(4) {
                AudioTrack.Builder()
                    .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                    .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(RATE).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                    .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(pcm.size * 2).build().also { it.write(pcm, 0, pcm.size) }
            }
        } catch (e: Exception) { emptyList() }
    }

    fun play() {
        if (tracks.isEmpty()) return
        try {
            val t = tracks[next++ % tracks.size]
            if (t.playState != AudioTrack.PLAYSTATE_STOPPED) t.stop()
            t.reloadStaticData()
            t.playbackRate = (RATE * (0.85 + Math.random() * 0.5)).toInt()   // each pop sounds a little different
            t.play()
        } catch (e: Exception) { }
    }

    fun release() {
        tracks.forEach { try { it.release() } catch (e: Exception) { } }
        tracks = emptyList()
    }
}

private class Balloon(val x: Float, val born: Long, val speed: Float, val r: Float, val color: Color, val phase: Float)
private class Burst(val at: Offset, val born: Long, val color: Color)

/** The reward: balloons float up for a short time and he pops as many as he can. Many fingers work at once. */
@Composable
private fun BalloonParty(app: TalkTownState, seconds: Int, onDone: (Int) -> Unit) {
    val lang = AppLang.lang
    var now by remember { mutableLongStateOf(0L) }
    var pops by remember { mutableIntStateOf(0) }
    var left by remember { mutableIntStateOf(seconds) }
    var over by remember { mutableStateOf(false) }
    val balloons = remember { ArrayList<Balloon>() }
    val bursts = remember { ArrayList<Burst>() }
    val colors = listOf(Palette.Berry, Palette.Sun, Palette.Grass, Palette.Grape, Palette.Orange, Palette.Sea)
    val density = androidx.compose.ui.platform.LocalDensity.current.density

    fun centre(b: Balloon, w: Float, h: Float): Offset {
        val t = (now - b.born) / 1e9f
        return Offset(b.x * w + kotlin.math.sin(t * 2f + b.phase) * 12f * density, h + b.r * 1.5f - t * b.speed * h)
    }

    LaunchedEffect(Unit) {
        app.say(tr("Balloon party! Pop as many as you can!", "Sherehe ya maputo! Pasua mengi uwezavyo!"), lang)
        val start = withFrameNanos { it }
        var lastSpawn = 0L
        fun spawn(at: Long) = balloons.add(Balloon(0.1f + Math.random().toFloat() * 0.8f, at, 0.22f + Math.random().toFloat() * 0.2f,
            (34 + Math.random().toFloat() * 12) * density, colors.random(), Math.random().toFloat() * 6f))
        repeat(7) { spawn(start - (it * 450_000_000L)) }   // some are already on their way up
        while (true) {
            val t = withFrameNanos { it }
            if (t - lastSpawn > 240_000_000L && balloons.size < 18) { spawn(t); lastSpawn = t }
            balloons.removeAll { (t - it.born) / 1e9f * it.speed > 1.25f }
            bursts.removeAll { t - it.born > 500_000_000L }
            now = t
            left = seconds - ((t - start) / 1_000_000_000L).toInt()
            if (left <= 0) break
        }
        over = true
        balloons.clear()
        app.say(tr("Wow! You popped $pops balloons!", "Lo! Umepasua maputo $pops!"), lang)
        delay(2600)
        onDone(pops)
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(tr("🎉 Balloon party!", "🎉 Sherehe ya maputo!"), fontSize = 28.sp, fontWeight = FontWeight.Black, color = Palette.Ink)
        Text("🎈 $pops     ⏱️ ${left.coerceAtLeast(0)}", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = Palette.Ink)
        LinearProgressIndicator(progress = { left.coerceAtLeast(0) / seconds.toFloat() }, modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(50)),
            color = Palette.Berry, trackColor = Color.White)
        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            Canvas(
                Modifier.fillMaxSize().pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            awaitPointerEvent().changes.forEach { c ->
                                if (c.changedToDown()) {
                                    val w = size.width.toFloat()
                                    val h = size.height.toFloat()
                                    // The balloon on top is the one that pops; a near miss still counts for small fingers.
                                    val hit = balloons.lastOrNull { (centre(it, w, h) - c.position).getDistance() < it.r * 1.35f }
                                    if (hit != null) {
                                        balloons.remove(hit)
                                        bursts.add(Burst(centre(hit, w, h), now, hit.color))
                                        pops++
                                        PopSound.play()
                                    }
                                }
                            }
                        }
                    }
                },
            ) {
                val t = now
                balloons.forEach { b ->
                    val c = centre(b, size.width, size.height)
                    drawLine(Color(0x88555555), c + Offset(0f, b.r * 1.25f), c + Offset(b.r * 0.15f, b.r * 2.6f), 2.dp.toPx())
                    drawOval(b.color, Offset(c.x - b.r, c.y - b.r * 1.2f), Size(b.r * 2, b.r * 2.4f))
                    drawPath(Path().apply {
                        moveTo(c.x, c.y + b.r * 1.15f); lineTo(c.x - b.r * 0.18f, c.y + b.r * 1.4f); lineTo(c.x + b.r * 0.18f, c.y + b.r * 1.4f); close()
                    }, b.color)
                    drawOval(Color.White.copy(alpha = 0.45f), Offset(c.x - b.r * 0.6f, c.y - b.r * 0.85f), Size(b.r * 0.45f, b.r * 0.7f))
                }
                bursts.forEach { u ->
                    val p = ((t - u.born) / 5e8f).coerceIn(0f, 1f)
                    repeat(12) { k ->
                        val a = k * (Math.PI * 2 / 12)
                        val d = (20 + p * 70) * density
                        drawCircle((if (k % 2 == 0) u.color else Palette.Sun).copy(alpha = 1f - p), 7.dp.toPx() * (1f - p * 0.5f),
                            u.at + Offset((Math.cos(a) * d).toFloat(), (Math.sin(a) * d).toFloat()))
                    }
                    drawCircle(Color.White.copy(alpha = 1f - p), (14 + p * 50) * density, u.at, style = Stroke(4.dp.toPx()))
                }
            }
            if (over) Text(tr("🎈 $pops popped!", "🎈 Umepasua $pops!"), fontSize = 40.sp, fontWeight = FontWeight.Black, color = Palette.Ink, textAlign = TextAlign.Center)
        }
    }
}

// ================================================================ Spell It

/** The ways to spell: by voice, by putting mixed-up letters in order, by filling the gaps, or on the keyboard. */
@Composable
private fun SpellModes(mode: Int, voice: Boolean, onPick: (Int) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(
            0 to tr("🎤 Voice", "🎤 Sauti"), 1 to tr("🔤 Mix-up", "🔤 Changanya"),
            2 to tr("🧩 Fill the gaps", "🧩 Jaza mapengo"), 3 to tr("⌨️ Keyboard", "⌨️ Kibodi"),
        ).forEach { (m, label) -> if (m != 0 || voice) FilterChip(mode == m, { onPick(m) }, { Text(label) }) }
    }
}

@Composable
fun SpellGame(app: TalkTownState, back: () -> Unit) {
    var mode by remember { mutableIntStateOf(if (app.listener.available && app.micGranted()) 0 else 1) }
    val askMic = rememberMicRequest { ok -> if (ok) mode = 0 }
    val modes: @Composable () -> Unit = {
        SpellModes(mode, app.listener.available) { m -> if (m == 0 && !app.micGranted()) askMic() else mode = m }
    }
    if (mode == 0) { VoiceSpellGame(app, back, modes); return }
    val lang = AppLang.lang
    val band = app.progress.ageBand
    val pool = remember(lang) { Words.spellable(lang, band).shuffled() }
    var idx by remember(lang) { mutableIntStateOf(0) }
    var solved by remember(lang) { mutableIntStateOf(0) }
    val w = pool[idx % pool.size]
    val word = w.text(lang).lowercase()
    // Easy shows exactly the letters needed; hard hides them among extra letters on most words.
    var hard by remember { mutableStateOf(band >= 2) }
    val typing = mode == 3
    val gaps = mode == 2
    // Talk Town's own keyboard: it opens when keyboard mode is chosen, tucks away after a right answer,
    // and comes back when the typing box is tapped.
    var kbOpen by remember { mutableStateOf(false) }
    var abc by remember { mutableStateOf(band < 2) }
    LaunchedEffect(mode) { kbOpen = mode == 3 }
    DisposableEffect(Unit) {
        Sfx.load()
        onDispose { Sfx.release() }
    }
    // The places the child has to fill. In "Fill the gaps" the other letters are already in place.
    val holes = remember(idx, lang, hard, gaps) {
        if (!gaps) word.indices.toList()
        else {
            val n = (if (!hard) (if (word.length <= 4) 1 else 2) else maxOf(2, (word.length + 1) / 2)).coerceIn(1, maxOf(1, word.length - 1))
            word.indices.shuffled().take(n).sorted()
        }
    }
    val need = holes.map { word[it] }.joinToString("")
    val tiles = remember(idx, lang, hard, gaps) {
        val extra = when {
            // A gap needs wrong letters beside the right one, or there would be nothing to choose.
            gaps -> ('a'..'z').filter { it !in need }.shuffled().take(if (hard) 4 else 2)
            hard && idx % 3 != 2 -> List(if (word.length <= 4) 2 else 3) { ('a'..'z').random() }
            else -> emptyList()
        }
        var t = (need.toList() + extra).withIndex().shuffled()
        if (!gaps && t.take(need.length).map { it.value } == need.toList()) t = t.reversed()
        t
    }
    val chosen = remember(idx, lang, hard, mode) { mutableStateListOf<Int>() }
    var typed by remember(idx, lang, hard, mode) { mutableStateOf("") }
    var status by remember(idx, lang, hard, mode) { mutableIntStateOf(0) } // 0 playing, 1 right, 2 wrong
    val scope = rememberCoroutineScope()
    val cel = rememberCelebration()
    val built = if (typing) typed else chosen.joinToString("") { k -> tiles[k].value.toString() }

    LaunchedEffect(idx, lang) { delay(300); app.say(w.text(lang), lang) }
    LaunchedEffect(built) {
        if (built.length == need.length && status == 0) {
            if (built == need) {
                status = 1; solved++
                app.progress.addStars(2); app.progress.learn(w.id)
                cel.fire()
                kbOpen = false
                app.say("${Grader.praise(lang)} ${w.text(lang)}", lang)
                // Move on by itself once the praise has been heard.
                delay(2600)
                idx++
            } else {
                status = 2
                app.say(Grader.tryAgain(lang), lang)
                delay(1000)
                chosen.clear(); typed = ""; status = 0
            }
        }
    }

    // Keys count as used once their letter is in the answer, whether it was tapped or typed.
    val usedTiles = if (!typing) chosen.toSet() else {
        val used = mutableSetOf<Int>()
        for (ch in typed) tiles.indices.firstOrNull { it !in used && tiles[it].value == ch }?.let { used += it }
        used
    }
    val tileKeys: @Composable () -> Unit = {
        tiles.indices.chunked(5).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(vertical = 5.dp)) {
                row.forEach { k ->
                    val used = k in usedTiles
                    Box(
                        Modifier.size(56.dp).shadow(if (used) 0.dp else 5.dp, RoundedCornerShape(16.dp)).clip(RoundedCornerShape(16.dp))
                            .background(if (used) Color(0xFFE2E8F0) else Palette.Orange)
                            .clickable(enabled = !used && status == 0 && built.length < need.length) {
                                if (typing) typed += tiles[k].value else chosen.add(k)
                                app.say(tiles[k].value.toString(), lang)
                            },
                        contentAlignment = Alignment.Center,
                    ) { Text(tiles[k].value.uppercase(), fontSize = 28.sp, fontWeight = FontWeight.Black, color = Color.White) }
                }
            }
        }
    }

    SkyBackground(top = Color(0xFFFFCB9A), bottom = Color(0xFFFFF4E8)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            ScreenHeader(tr("Spell It!", "Tamka Herufi!"), "🔤", back, app.progress.stars)
            Column(Modifier.padding(horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                modes()
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(!hard, { hard = false }, { Text(tr("🙂 Easy", "🙂 Rahisi")) })
                    FilterChip(hard, { hard = true }, { Text(tr("💪 Hard", "💪 Ngumu")) })
                }
                Text(tr("Solved: $solved", "Umeweza: $solved"), fontWeight = FontWeight.Bold, color = Palette.Ink, modifier = Modifier.padding(top = 8.dp))
                Text(w.emoji, fontSize = 110.sp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (gaps) tr("Fill in the missing letters", "Jaza herufi zinazokosekana") else tr("Listen and spell", "Sikiliza na uandike"), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Palette.Ink)
                    Spacer(Modifier.width(8.dp))
                    SpeakChip(app, w.text(lang), lang)
                }
                Spacer(Modifier.height(14.dp))
                // answer slots
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    word.indices.forEach { i ->
                        val h = holes.indexOf(i)
                        // A letter that is already given (h < 0) sits in a tinted box; a gap is white until it is filled.
                        val ch = if (h < 0) word[i].toString() else built.getOrNull(h)?.toString() ?: ""
                        val bg = when { h < 0 -> Color(0xFFFFE3C2); status == 1 -> Palette.Grass; status == 2 -> Palette.Berry; else -> Color.White }
                        Box(Modifier.size(width = 40.dp, height = 50.dp).shadow(3.dp, RoundedCornerShape(12.dp))
                            .clip(RoundedCornerShape(12.dp)).background(bg), contentAlignment = Alignment.Center) {
                            Text(ch.uppercase(), fontSize = 26.sp, fontWeight = FontWeight.Black, color = if (status == 0 || h < 0) Palette.Ink else Color.White)
                        }
                    }
                }
                if (typing) {
                    Spacer(Modifier.height(14.dp))
                    // The mixed-up letter keys work here too, beside the big keyboard.
                    tileKeys()
                    Spacer(Modifier.height(10.dp))
                    Box(
                        Modifier.fillMaxWidth().shadow(3.dp, RoundedCornerShape(18.dp)).clip(RoundedCornerShape(18.dp)).background(Color.White)
                            .border(3.dp, if (kbOpen) AppTheme.accent else Color(0xFFE2E8F0), RoundedCornerShape(18.dp))
                            .clickable { kbOpen = true }.padding(vertical = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            when {
                                typed.isNotEmpty() -> typed.uppercase().toList().joinToString(" ")
                                kbOpen -> tr("Type the word…", "Andika neno…")
                                else -> tr("⌨️ Tap here to type", "⌨️ Gusa hapa kuandika")
                            },
                            fontSize = if (typed.isEmpty()) 18.sp else 28.sp, fontWeight = FontWeight.Bold,
                            color = if (typed.isEmpty()) Palette.Ink.copy(alpha = 0.55f) else Palette.Ink,
                        )
                    }
                }
                if (!typing) { Spacer(Modifier.height(22.dp)); tileKeys() }
                Spacer(Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    FunButton(tr("⌫ Undo", "⌫ Futa"), Palette.Sea, Modifier.weight(1f), enabled = built.isNotEmpty() && status == 0) { if (typing) typed = typed.dropLast(1) else chosen.removeAt(chosen.lastIndex) }
                    FunButton(if (status == 1) tr("Next ▶", "Ijayo ▶") else tr("Skip ▶", "Ruka ▶"), Palette.Grass, Modifier.weight(1f)) { idx++ }
                }
                // Room to scroll everything above the keyboard while it is open.
                Spacer(Modifier.height(if (typing && kbOpen) (if (abc) 320.dp else 260.dp) else 30.dp))
            }
        }
        AnimatedVisibility(
            visible = typing && kbOpen, modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically { it }, exit = slideOutVertically { it },
        ) {
            KidKeyboard(
                abc, onLayout = { abc = !abc }, onClose = { kbOpen = false },
                onDelete = { if (status == 0) typed = typed.dropLast(1); Haptic.buzz(app.context, 12) },
                onKey = { ch ->
                    if (status == 0 && typed.length < word.length) {
                        typed += ch
                        Sfx.play(Sfx.BOOP, 1.1f + typed.length * 0.05f)
                        Haptic.buzz(app.context, 12)
                        app.say(ch.toString(), lang)
                    }
                },
            )
        }
        CelebrationLayer(cel)
    }
}

private val keyColours = listOf(
    Color(0xFFFF5C8A), Color(0xFFFF8C42), Color(0xFFF2A900), Color(0xFF3CC46A), Color(0xFF14B8A6), Color(0xFF00A6F4), Color(0xFF8E5CF7),
)

/** A big, colourful keyboard of capital letters for small fingers, in ABC order or laid out like a real keyboard. */
@Composable
private fun KidKeyboard(abc: Boolean, onLayout: () -> Unit, onClose: () -> Unit, onDelete: () -> Unit, onKey: (Char) -> Unit) {
    val rows = if (abc) listOf("ABCDEFG", "HIJKLMN", "OPQRSTU", "VWXYZ") else listOf("QWERTYUIOP", "ASDFGHJKL", "ZXCVBNM")
    val widest = rows.first().length.toFloat()
    val top = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
    Column(
        Modifier.fillMaxWidth().shadow(18.dp, top).clip(top).background(Color(0xFFFFFBF2))
            // Swallow taps between the keys so they don't reach the page underneath.
            .clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) { }
            .padding(start = 6.dp, end = 6.dp, bottom = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onLayout) { Text(if (abc) "⌨️ QWERTY" else "🔤 ABC", fontWeight = FontWeight.Bold, fontSize = 15.sp) }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onClose) { Text(tr("Hide ⌄", "Ficha ⌄"), fontWeight = FontWeight.Bold, fontSize = 15.sp) }
        }
        rows.forEachIndexed { r, row ->
            val last = r == rows.lastIndex
            val deleteWide = if (abc) 2f else 1.5f
            // Shorter rows are padded at the sides so every key is the same width.
            val side = (widest - row.length - (if (last) deleteWide else 0f)) / 2f
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (side > 0f) Spacer(Modifier.weight(side))
                row.forEachIndexed { c, ch ->
                    KeyCap(ch.toString(), keyColours[(c + r * 2) % keyColours.size], Modifier.weight(1f), tall = abc) { onKey(ch.lowercaseChar()) }
                }
                if (last) KeyCap("⌫", Color(0xFF64748B), Modifier.weight(deleteWide), tall = abc, onClick = onDelete)
                if (side > 0f) Spacer(Modifier.weight(side))
            }
        }
    }
}

@Composable
private fun KeyCap(label: String, color: Color, modifier: Modifier, tall: Boolean, onClick: () -> Unit) {
    Box(
        modifier.height(if (tall) 54.dp else 50.dp).shadow(3.dp, RoundedCornerShape(12.dp)).clip(RoundedCornerShape(12.dp))
            .background(Brush.verticalGradient(listOf(color, color.copy(alpha = 0.82f)))).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(label, fontSize = if (tall) 24.sp else 20.sp, fontWeight = FontWeight.Black, color = Color.White) }
}

// ================================================================ Kiko Says — a moving and listening game

private data class Move(val emoji: String, val en: String, val sw: String)

private val moves = listOf(
    Move("🦘", "Jump up high!", "Ruka juu!"),
    Move("💃", "Dance!", "Cheza ngoma!"),
    Move("👏", "Clap your hands!", "Piga makofi!"),
    Move("🙆", "Touch your head!", "Gusa kichwa chako!"),
    Move("🦩", "Stand on one leg!", "Simama kwa mguu mmoja!"),
    Move("🐸", "Hop like a frog!", "Ruka kama chura!"),
    Move("👋", "Wave your hands!", "Punga mikono yako!"),
    Move("🪑", "Sit down!", "Kaa chini!"),
    Move("🧍", "Stand up!", "Simama!"),
    Move("👃", "Touch your nose!", "Gusa pua yako!"),
    Move("🦁", "Roar like a lion!", "Nguruma kama simba!"),
    Move("🐘", "Stomp like an elephant!", "Kanyaga kama tembo!"),
    Move("🤫", "Be very, very quiet!", "Nyamaza kabisa!"),
    Move("🌀", "Turn around!", "Zunguka!"),
    Move("👂", "Touch your ears!", "Gusa masikio yako!"),
    Move("😁", "Give a big smile!", "Tabasamu sana!"),
    Move("🐒", "Jump like a monkey!", "Ruka kama tumbili!"),
    Move("🦋", "Fly like a butterfly!", "Ruka kama kipepeo!"),
)

@Composable
fun KikoSaysGame(app: TalkTownState, back: () -> Unit) {
    val sw = AppLang.lang == Lang.SW
    val lang = AppLang.lang
    var game by remember { mutableIntStateOf(0) }
    val list = remember(game) { moves.shuffled().take(8) }
    var idx by remember(game) { mutableIntStateOf(0) }
    var done by remember(game) { mutableIntStateOf(0) }
    val timer = remember(game, idx) { Animatable(1f) }

    LaunchedEffect(game, idx) {
        if (idx >= list.size) return@LaunchedEffect
        val m = list[idx]
        delay(300)
        app.say(if (sw) "Kiko anasema: ${m.sw}" else "Kiko says: ${m.en}", lang)
        timer.animateTo(0f, tween(9000, easing = LinearEasing))
    }

    SkyBackground(top = Color(0xFFFFB3C9), bottom = Color(0xFFFFF0F5)) {
        Column(Modifier.fillMaxSize()) {
            ScreenHeader(tr("Kiko Says", "Kiko Anasema"), "🦜", back, app.progress.stars)
            if (idx >= list.size) {
                GameDone(app, "🤸", tr("Great moves!", "Hodari sana!"), done, { game++ }, back)
            } else Column(Modifier.padding(18.dp).verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                val m = list[idx]
                Text(tr("Move ${idx + 1} of ${list.size}", "Zoezi ${idx + 1} kati ya ${list.size}"), fontWeight = FontWeight.Bold, color = Palette.Ink)
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(progress = { timer.value }, modifier = Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(50)),
                    color = Palette.Berry, trackColor = Color.White)
                Spacer(Modifier.height(16.dp))
                Kiko(null, size = 80)
                Text(m.emoji, fontSize = 120.sp)
                Text(if (sw) "Kiko anasema: ${m.sw}" else "Kiko says: ${m.en}", fontSize = 28.sp, fontWeight = FontWeight.Black,
                    color = Palette.Ink, textAlign = TextAlign.Center)
                Spacer(Modifier.height(24.dp))
                FunButton(tr("✅ I did it!", "✅ Nimeweza!"), Palette.Grass, Modifier.fillMaxWidth(), fontSize = 22) {
                    done++
                    app.say(Grader.praise(lang), lang)
                    idx++
                }
                Spacer(Modifier.height(10.dp))
                FunButton(tr("🔊 Say it again", "🔊 Sema tena"), Palette.Sea, Modifier.fillMaxWidth()) {
                    app.say(if (sw) m.sw else m.en, lang)
                }
                Spacer(Modifier.height(10.dp))
                TextButton(onClick = { idx++ }) { Text(tr("Skip ▶", "Ruka ▶"), fontSize = 18.sp) }
            }
        }
    }
}
