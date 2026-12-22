package com.talktown.app

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.random.Random

// ================================================================ Brain Games — a timed corner for thinking games

/** Keeps count of how long the child has played in Brain Games today, against the limit a grown-up set. */
object PlayClock {
    var limitMin by mutableIntStateOf(20)
        private set
    var usedSec by mutableIntStateOf(0)
        private set
    private var day = ""
    private var loaded = false
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("talktown", Context.MODE_PRIVATE)
    private fun today() = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())

    fun load(ctx: Context) {
        if (!loaded) {
            loaded = true
            limitMin = prefs(ctx).getInt("brainLimit", 20)
            day = prefs(ctx).getString("brainDay", "") ?: ""
            usedSec = prefs(ctx).getInt("brainUsed", 0)
        }
        if (day != today()) { day = today(); usedSec = 0; save(ctx) }
    }
    private fun save(ctx: Context) = prefs(ctx).edit().putInt("brainLimit", limitMin).putString("brainDay", day).putInt("brainUsed", usedSec).apply()
    fun chooseLimit(ctx: Context, minutes: Int) { limitMin = minutes; save(ctx) }
    fun tick(ctx: Context) { load(ctx); usedSec++; if (usedSec % 5 == 0) save(ctx) }
    fun addMinutes(ctx: Context, minutes: Int) { usedSec = (usedSec - minutes * 60).coerceAtLeast(0); save(ctx) }
    /** Seconds of play left today, or a very big number when there is no limit. */
    val left: Int get() = if (limitMin <= 0) Int.MAX_VALUE else limitMin * 60 - usedSec
}

@Composable
fun BrainScreen(app: TalkTownState, back: () -> Unit) {
    val ctx = LocalContext.current
    var game by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        PlayClock.load(ctx)
        while (true) { delay(1000); if (PlayClock.left > 0) PlayClock.tick(ctx) }
    }
    val left = PlayClock.left
    if (left <= 0) { TimeUp(app, back); return }
    val exit = { game = 0 }
    when (game) {
        1 -> TicTacToe(app, exit)
        2 -> PicturePuzzle(app, exit)
        3 -> PatternGame(app, exit)
        4 -> DraughtsGame(app, exit)
        5 -> ChessSchool(app, exit)
        else -> SkyBackground(top = Color(0xFFBFD7FF), bottom = Color(0xFFF3F7FF)) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                ScreenHeader(tr("Brain Games", "Michezo ya Akili"), "🧩", back, app.progress.stars)
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (PlayClock.limitMin > 0) Text(
                        tr("⏳ Play time left today: ${left / 60} min ${left % 60} s", "⏳ Muda wa kucheza uliobaki leo: dak ${left / 60} sek ${left % 60}"),
                        fontWeight = FontWeight.ExtraBold, color = if (left < 120) Palette.Berry else Palette.Ink, fontSize = 16.sp,
                    )
                    Kiko(tr("These games make your brain strong. Think before you move!", "Michezo hii huimarisha akili. Fikiri kabla ya kusogeza!"))
                    BrainRow("♟️", tr("Chess school", "Shule ya sataranji"), tr("Learn how each chess piece moves", "Jifunze jinsi kila kete inavyosogea"), Color(0xFF475569)) { game = 5 }
                    BrainRow("⚫", tr("Draughts", "Drafti"), tr("Jump over Kiko's pieces", "Ruka kete za Kiko"), Color(0xFFB45309)) { game = 4 }
                    BrainRow("🧩", tr("Picture puzzle", "Fumbo la picha"), tr("Put the mixed-up picture back together", "Panga picha iliyochanganywa"), Color(0xFF0F766E)) { game = 2 }
                    BrainRow("🔔", tr("Remember the pattern", "Kumbuka mfuatano"), tr("Watch, remember, repeat", "Tazama, kumbuka, rudia"), Color(0xFF7C3AED)) { game = 3 }
                    BrainRow("❌", tr("Noughts and crosses", "Mchezo wa X na O"), tr("Get three in a row", "Panga tatu kwa mstari"), Color(0xFFDB2777)) { game = 1 }
                    Spacer(Modifier.height(30.dp))
                }
            }
        }
    }
}

@Composable
private fun BrainRow(emoji: String, title: String, sub: String, color: Color, onClick: () -> Unit) {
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
private fun TimeUp(app: TalkTownState, back: () -> Unit) {
    val ctx = LocalContext.current
    val a = remember { Random.nextInt(3, 10) }
    val b = remember { Random.nextInt(3, 10) }
    var answer by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { app.say(tr("Play time is over for today. Well done! Let's do something else.", "Muda wa kucheza umeisha kwa leo. Hongera! Tufanye jambo lingine."), AppLang.lang) }
    SkyBackground(top = Color(0xFFBFD7FF), bottom = Color(0xFFF3F7FF)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            ScreenHeader(tr("Brain Games", "Michezo ya Akili"), "🧩", back)
            Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("⏰", fontSize = 100.sp)
                Text(tr("Play time is over for today!", "Muda wa kucheza umeisha kwa leo!"), fontSize = 26.sp, fontWeight = FontWeight.Black, color = Palette.Ink, textAlign = TextAlign.Center)
                Text(tr("Come back tomorrow. Now try reading, drawing or talking with Kiko.", "Rudi kesho. Sasa jaribu kusoma, kuchora au kuongea na Kiko."),
                    fontSize = 17.sp, color = Palette.Ink, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 10.dp))
                FunButton(tr("🏘️ Back to town", "🏘️ Rudi mjini"), Palette.Grass, Modifier.fillMaxWidth(), onClick = back)
                Spacer(Modifier.height(30.dp))
                Text("Grown-ups: answer to add 10 more minutes", fontSize = 14.sp, color = Palette.Ink)
                Text("$a × $b = ?", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Palette.Ink)
                OutlinedTextField(value = answer, onValueChange = { answer = it.filter(Char::isDigit).take(3) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.width(140.dp))
                TextButton(onClick = { if (answer.toIntOrNull() == a * b) PlayClock.addMinutes(ctx, 10) }) { Text("Add 10 minutes") }
            }
        }
    }
}

@Composable
private fun GameFrame(app: TalkTownState, title: String, emoji: String, back: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val left = PlayClock.left
    SkyBackground(top = Color(0xFFBFD7FF), bottom = Color(0xFFF3F7FF)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            ScreenHeader(title, emoji, back, app.progress.stars)
            Column(Modifier.padding(horizontal = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                if (PlayClock.limitMin > 0) Text("⏳ ${left / 60}:${"%02d".format(left % 60)}", fontWeight = FontWeight.Bold,
                    color = if (left < 120) Palette.Berry else Palette.Ink)
                content()
                Spacer(Modifier.height(30.dp))
            }
        }
    }
}

// ---------------------------------------------------------------- Noughts and crosses

private val lines3 = listOf(listOf(0, 1, 2), listOf(3, 4, 5), listOf(6, 7, 8), listOf(0, 3, 6), listOf(1, 4, 7), listOf(2, 5, 8), listOf(0, 4, 8), listOf(2, 4, 6))
private fun winner3(c: List<Int>): Int = lines3.firstOrNull { l -> c[l[0]] != 0 && c[l[0]] == c[l[1]] && c[l[1]] == c[l[2]] }?.let { c[it[0]] } ?: 0

@Composable
private fun TicTacToe(app: TalkTownState, back: () -> Unit) {
    val lang = AppLang.lang
    val cells = remember { mutableStateListOf(0, 0, 0, 0, 0, 0, 0, 0, 0) }
    var busy by remember { mutableStateOf(false) }
    var wins by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val win = winner3(cells)
    val full = cells.none { it == 0 }
    val over = win != 0 || full

    fun kikoMove() {
        val free = cells.indices.filter { cells[it] == 0 }
        if (free.isEmpty()) return
        fun completes(who: Int) = free.firstOrNull { i -> lines3.any { l -> i in l && l.count { cells[it] == who } == 2 } }
        // Kiko plays well but not perfectly, so the child can win.
        val pick = completes(2) ?: (if (Random.nextInt(10) < 7) completes(1) else null) ?: (if (4 in free && Random.nextBoolean()) 4 else free.random())
        cells[pick] = 2
    }
    LaunchedEffect(win, full) {
        if (win == 1) { wins++; app.progress.addStars(2); app.say(tr("You got three in a row! You win!", "Umepanga tatu kwa mstari! Umeshinda!"), lang) }
        else if (win == 2) app.say(tr("I got three in a row this time. Try again!", "Nimepanga tatu safari hii. Jaribu tena!"), lang)
        else if (full) app.say(tr("It's a draw. Good game!", "Tumetoka sare. Mchezo mzuri!"), lang)
    }
    GameFrame(app, tr("Noughts and crosses", "Mchezo wa X na O"), "❌", back) {
        Kiko(when {
            win == 1 -> tr("You win! 🎉", "Umeshinda! 🎉")
            win == 2 -> tr("Kiko wins this one.", "Kiko ameshinda safari hii.")
            full -> tr("A draw!", "Sare!")
            else -> tr("You are ⭐. Get three in a row before I do!", "Wewe ni ⭐. Panga tatu kwa mstari kabla yangu!")
        })
        Spacer(Modifier.height(10.dp))
        for (r in 0..2) Row {
            for (c in 0..2) {
                val i = r * 3 + c
                Box(
                    Modifier.padding(5.dp).size(96.dp).shadow(4.dp, RoundedCornerShape(20.dp)).clip(RoundedCornerShape(20.dp)).background(Color.White)
                        .clickable(enabled = cells[i] == 0 && !over && !busy) {
                            cells[i] = 1
                            if (winner3(cells) == 0 && cells.any { it == 0 }) {
                                busy = true
                                scope.launch { delay(600); kikoMove(); busy = false }
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) { Text(when (cells[i]) { 1 -> "⭐"; 2 -> "🦜"; else -> "" }, fontSize = 50.sp) }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(tr("Wins: $wins", "Ushindi: $wins"), fontWeight = FontWeight.Bold, color = Palette.Ink)
        if (over) FunButton(tr("🔁 Play again", "🔁 Cheza tena"), Palette.Grass, Modifier.fillMaxWidth()) { for (i in 0..8) cells[i] = 0 }
    }
}

// ---------------------------------------------------------------- Picture puzzle: swap the pieces back into place

@Composable
private fun PicturePuzzle(app: TalkTownState, back: () -> Unit) {
    val ctx = LocalContext.current
    val lang = AppLang.lang
    var round by remember { mutableIntStateOf(0) }
    var n by remember { mutableIntStateOf(3) }
    val car = remember(round) { builtInCars.random() }
    val image: ImageBitmap? = remember(car) {
        try { ctx.assets.open("cars/${car.id}.jpg").use { BitmapFactory.decodeStream(it)?.asImageBitmap() } } catch (e: Exception) { null }
    }
    val order = remember(round, n) {
        var o = (0 until n * n).shuffled()
        while (o == (0 until n * n).toList()) o = o.shuffled()
        mutableStateListOf<Int>().apply { addAll(o) }
    }
    var first by remember(round, n) { mutableIntStateOf(-1) }
    var moves by remember(round, n) { mutableIntStateOf(0) }
    var peek by remember(round, n) { mutableStateOf(false) }
    val solved = order.indices.all { order[it] == it }
    val cel = rememberCelebration()
    LaunchedEffect(solved, round, n) {
        if (solved) { cel.fire(); app.progress.addStars(n); app.progress.recordGame(); app.say(tr("You did it! This is a ${car.name}.", "Umeweza! Hili ni ${car.name}."), lang) }
    }
    Box {
        GameFrame(app, tr("Picture puzzle", "Fumbo la picha"), "🧩", back) {
            Kiko(if (solved) tr("Well done! It is a ${car.name}.", "Hongera! Ni ${car.name}.") else tr("Tap two pieces to swap them. Put the picture back together!", "Gusa vipande viwili kuvibadilisha. Panga picha!"))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                listOf(2 to tr("Easy", "Rahisi"), 3 to tr("Medium", "Wastani"), 4 to tr("Hard", "Ngumu")).forEach { (size, label) ->
                    Box(Modifier.clip(RoundedCornerShape(50)).background(if (n == size) Palette.Grape else Color.White).clickable { n = size }.padding(horizontal = 14.dp, vertical = 8.dp)) {
                        Text(label, color = if (n == size) Color.White else Palette.Ink, fontWeight = FontWeight.Bold)
                    }
                }
            }
            if (image == null) Text(tr("The picture could not be loaded.", "Picha haikuweza kufunguliwa."), color = Palette.Berry)
            else {
                val ratio = image.width.toFloat() / image.height
                val tw = image.width / n
                val th = image.height / n
                Column(Modifier.fillMaxWidth().shadow(6.dp, RoundedCornerShape(14.dp)).clip(RoundedCornerShape(14.dp)).background(Color.White)) {
                    for (r in 0 until n) Row(Modifier.fillMaxWidth()) {
                        for (c in 0 until n) {
                            val pos = r * n + c
                            val piece = if (peek || solved) pos else order[pos]
                            Canvas(
                                Modifier.weight(1f).aspectRatio(ratio)
                                    .border(if (first == pos) 4.dp else 1.dp, if (first == pos) Palette.Orange else Color.White)
                                    .clickable(enabled = !solved && !peek) {
                                        if (first < 0) first = pos
                                        else {
                                            if (first != pos) { val t = order[first]; order[first] = order[pos]; order[pos] = t; moves++ }
                                            first = -1
                                        }
                                    },
                            ) {
                                drawImage(image, srcOffset = IntOffset((piece % n) * tw, (piece / n) * th), srcSize = IntSize(tw, th),
                                    dstSize = IntSize(size.width.toInt(), size.height.toInt()))
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(tr("Swaps: $moves", "Mabadilisho: $moves"), fontWeight = FontWeight.Bold, color = Palette.Ink)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                FunButton(if (peek) tr("🙈 Hide", "🙈 Ficha") else tr("👀 Peek", "👀 Chungulia"), Palette.Sea, Modifier.weight(1f), enabled = !solved) { peek = !peek }
                FunButton(tr("New picture ▶", "Picha mpya ▶"), Palette.Grass, Modifier.weight(1f)) { round++ }
            }
        }
        CelebrationLayer(cel)
    }
}

// ---------------------------------------------------------------- Remember the pattern

@Composable
private fun PatternGame(app: TalkTownState, back: () -> Unit) {
    val lang = AppLang.lang
    val pads = listOf(Color(0xFFE53935), Color(0xFF1E88E5), Color(0xFFFDD835), Color(0xFF2E9E4F))
    val seq = remember { mutableStateListOf<Int>() }
    var lit by remember { mutableIntStateOf(-1) }
    var showing by remember { mutableStateOf(true) }
    var at by remember { mutableIntStateOf(0) }
    var playKey by remember { mutableIntStateOf(0) }
    var best by remember { mutableIntStateOf(0) }
    var message by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    LaunchedEffect(playKey) {
        if (seq.isEmpty()) seq.add(Random.nextInt(4))
        showing = true
        at = 0
        message = tr("Watch carefully…", "Tazama kwa makini…")
        delay(700)
        for (p in seq.toList()) { lit = p; delay(550); lit = -1; delay(220) }
        showing = false
        message = tr("Your turn! Tap the same pattern.", "Zamu yako! Gusa mfuatano uleule.")
    }
    GameFrame(app, tr("Remember the pattern", "Kumbuka mfuatano"), "🔔", back) {
        Kiko(message)
        Spacer(Modifier.height(8.dp))
        Text(tr("Level ${seq.size}   •   Best: $best", "Kiwango ${seq.size}   •   Bora: $best"), fontWeight = FontWeight.ExtraBold, color = Palette.Ink, fontSize = 18.sp)
        Spacer(Modifier.height(10.dp))
        for (r in 0..1) Row {
            for (c in 0..1) {
                val i = r * 2 + c
                Box(
                    Modifier.padding(8.dp).size(140.dp).shadow(6.dp, RoundedCornerShape(30.dp)).clip(RoundedCornerShape(30.dp))
                        .background(if (lit == i) Color.White else pads[i]).border(8.dp, pads[i], RoundedCornerShape(30.dp))
                        .clickable(enabled = !showing) {
                            scope.launch { lit = i; delay(180); lit = -1 }
                            if (seq.getOrNull(at) == i) {
                                at++
                                if (at >= seq.size) {
                                    best = maxOf(best, seq.size)
                                    app.progress.addStars(1)
                                    message = Grader.praise(lang)
                                    seq.add(Random.nextInt(4))
                                    showing = true
                                    playKey++
                                }
                            } else {
                                message = tr("Oops! Let's start a new pattern.", "Lo! Tuanze mfuatano mpya.")
                                app.say(Grader.tryAgain(lang), lang)
                                seq.clear()
                                showing = true
                                playKey++
                            }
                        },
                )
            }
        }
    }
}

// ---------------------------------------------------------------- Draughts against Kiko

private class DMove(val from: Int, val to: Int, val taken: List<Int>)

/** English draughts on an 8×8 board. 1 = the child's piece, 2 = the child's king, −1 / −2 = Kiko's. The child moves up the board. */
private object Draughts {
    fun start(): IntArray {
        val b = IntArray(64)
        for (r in 0..7) for (c in 0..7) if ((r + c) % 2 == 1) { if (r < 3) b[r * 8 + c] = -1 else if (r > 4) b[r * 8 + c] = 1 }
        return b
    }
    private fun dirs(piece: Int): List<Pair<Int, Int>> = when (piece) {
        1 -> listOf(-1 to -1, -1 to 1)
        -1 -> listOf(1 to -1, 1 to 1)
        else -> listOf(-1 to -1, -1 to 1, 1 to -1, 1 to 1)
    }
    private fun ok(r: Int, c: Int) = r in 0..7 && c in 0..7

    private fun jumps(b: IntArray, pos: Int, piece: Int, start: Int, taken: List<Int>): List<DMove> {
        val r = pos / 8
        val c = pos % 8
        val out = mutableListOf<DMove>()
        for ((dr, dc) in dirs(piece)) {
            val lr = r + 2 * dr
            val lc = c + 2 * dc
            if (!ok(lr, lc)) continue
            val mid = (r + dr) * 8 + (c + dc)
            val land = lr * 8 + lc
            if (b[mid] != 0 && (b[mid] > 0) != (piece > 0) && mid !in taken && (b[land] == 0 || land == start)) {
                val more = jumps(b, land, piece, start, taken + mid)
                if (more.isEmpty()) out += DMove(start, land, taken + mid) else out += more
            }
        }
        return out
    }

    /** All legal moves for a side (1 = child, −1 = Kiko). If a jump is possible, a jump must be made. */
    fun moves(b: IntArray, side: Int): List<DMove> {
        val caps = mutableListOf<DMove>()
        val plain = mutableListOf<DMove>()
        for (pos in 0 until 64) {
            val p = b[pos]
            if (p == 0 || (p > 0) != (side > 0)) continue
            caps += jumps(b, pos, p, pos, emptyList())
            val r = pos / 8
            val c = pos % 8
            for ((dr, dc) in dirs(p)) if (ok(r + dr, c + dc) && b[(r + dr) * 8 + c + dc] == 0) plain += DMove(pos, (r + dr) * 8 + c + dc, emptyList())
        }
        return if (caps.isNotEmpty()) caps else plain
    }

    fun play(b: IntArray, m: DMove): IntArray {
        val n = b.copyOf()
        var p = n[m.from]
        n[m.from] = 0
        m.taken.forEach { n[it] = 0 }
        if (p == 1 && m.to / 8 == 0) p = 2
        if (p == -1 && m.to / 8 == 7) p = -2
        n[m.to] = p
        return n
    }
}

@Composable
private fun DraughtsGame(app: TalkTownState, back: () -> Unit) {
    val lang = AppLang.lang
    var board by remember { mutableStateOf(Draughts.start()) }
    var selected by remember { mutableIntStateOf(-1) }
    var turn by remember { mutableIntStateOf(1) }
    var result by remember { mutableIntStateOf(0) } // 1 child won, -1 Kiko won
    var message by remember { mutableStateOf(tr("You are the yellow pieces. Tap one, then tap where it should go.", "Wewe ni kete za njano. Gusa moja, kisha gusa inakoenda.")) }
    var showRules by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val legal = remember(board, turn) { if (turn == 1 && result == 0) Draughts.moves(board, 1) else emptyList() }
    val mustJump = legal.isNotEmpty() && legal.all { it.taken.isNotEmpty() }
    val targets = legal.filter { it.from == selected }.map { it.to }.toSet()

    fun kikoTurn() {
        val options = Draughts.moves(board, -1)
        if (options.isEmpty()) { result = 1; app.progress.addStars(5); app.progress.recordGame(); message = tr("You win! Brilliant thinking!", "Umeshinda! Umefikiri vizuri sana!"); app.say(message, lang); return }
        val pick = options.maxByOrNull { m ->
            val after = Draughts.play(board, m)
            val danger = Draughts.moves(after, 1).any { it.taken.isNotEmpty() }
            m.taken.size * 10 + (if (after[m.to] == -2 && board[m.from] == -1) 3 else 0) - (if (danger) 4 else 0) + Random.nextInt(3)
        } ?: return
        board = Draughts.play(board, pick)
        turn = 1
        if (Draughts.moves(board, 1).isEmpty()) { result = -1; message = tr("Kiko wins this time. Play again!", "Kiko ameshinda safari hii. Cheza tena!"); app.say(message, lang) }
        else message = if (pick.taken.isNotEmpty()) tr("I jumped over your piece! Your turn.", "Nimeruka kete yako! Zamu yako.") else tr("Your turn.", "Zamu yako.")
    }

    fun tap(sq: Int) {
        if (turn != 1 || result != 0) return
        if (board[sq] > 0) {
            if (legal.any { it.from == sq }) { selected = sq; message = tr("Now tap a green square.", "Sasa gusa mraba wa kijani.") }
            else message = if (mustJump) tr("You must jump when you can. Look for the piece with the orange ring.", "Lazima uruke unapoweza. Tafuta kete yenye duara la chungwa.")
            else tr("That piece cannot move. Try another one.", "Kete hiyo haiwezi kusogea. Jaribu nyingine.")
            return
        }
        val move = legal.filter { it.from == selected && it.to == sq }.maxByOrNull { it.taken.size } ?: return
        board = Draughts.play(board, move)
        selected = -1
        turn = -1
        message = if (move.taken.isNotEmpty()) Grader.praise(lang) + " " + tr("You jumped!", "Umeruka!") else tr("Kiko is thinking…", "Kiko anafikiri…")
        scope.launch { delay(900); kikoTurn() }
    }

    GameFrame(app, tr("Draughts", "Drafti"), "⚫", back) {
        Kiko(message)
        Spacer(Modifier.height(8.dp))
        Column(Modifier.fillMaxWidth().shadow(6.dp, RoundedCornerShape(10.dp)).clip(RoundedCornerShape(10.dp))) {
            for (r in 0..7) Row(Modifier.fillMaxWidth()) {
                for (c in 0..7) {
                    val sq = r * 8 + c
                    val dark = (r + c) % 2 == 1
                    val p = board[sq]
                    Box(
                        Modifier.weight(1f).aspectRatio(1f)
                            .background(when { sq in targets -> Color(0xFF7BD88F); dark -> Color(0xFF8D6E63); else -> Color(0xFFF3E5D0) })
                            .clickable(enabled = dark) { tap(sq) },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (p != 0) Box(
                            Modifier.fillMaxSize(0.78f).shadow(3.dp, CircleShape).clip(CircleShape).background(if (p > 0) Color(0xFFFFC93C) else Color(0xFF263238))
                                .border(if (sq == selected) 4.dp else if (p > 0 && mustJump && legal.any { it.from == sq }) 3.dp else 0.dp,
                                    if (sq == selected) Color.White else Palette.Orange, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) { if (p == 2 || p == -2) Text("👑", fontSize = 16.sp) }
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            FunButton(tr("📖 How to play", "📖 Jinsi ya kucheza"), Palette.Sea, Modifier.weight(1f), fontSize = 16) { showRules = !showRules }
            FunButton(tr("🔁 New game", "🔁 Mchezo mpya"), Palette.Grass, Modifier.weight(1f), fontSize = 16) {
                board = Draughts.start(); selected = -1; turn = 1; result = 0; message = tr("A new game! You go first.", "Mchezo mpya! Anza wewe.")
            }
        }
        if (showRules) WhiteCard(Modifier.fillMaxWidth().padding(top = 10.dp)) {
            Text(
                tr(
                    "1. Pieces move one step forward on the dark squares, on a slant.\n2. If Kiko's piece is next to yours and the square behind it is empty, jump over it to take it.\n3. If you can jump, you must jump.\n4. Reach the far side to get a crown 👑. A king can move forwards and backwards.\n5. Take all of Kiko's pieces, or block them, to win.",
                    "1. Kete husogea hatua moja mbele kwenye miraba myeusi, kwa mshazari.\n2. Kete ya Kiko ikiwa karibu na yako na mraba wa nyuma yake ni mtupu, iruke ili uichukue.\n3. Ukiweza kuruka, lazima uruke.\n4. Fika upande wa mbali upate taji 👑. Mfalme husogea mbele na nyuma.\n5. Chukua kete zote za Kiko, au zizuie, ili ushinde.",
                ),
                fontSize = 15.sp, color = Palette.Ink,
            )
        }
    }
}

// ---------------------------------------------------------------- Chess school: learn how each piece moves

private class ChessPiece(val glyph: String, val en: String, val sw: String, val ruleEn: String, val ruleSw: String, val reach: (Int, Int) -> List<Int>)

private fun slide(r: Int, c: Int, dirs: List<Pair<Int, Int>>, far: Boolean): List<Int> {
    val out = mutableListOf<Int>()
    for ((dr, dc) in dirs) {
        var rr = r + dr
        var cc = c + dc
        while (rr in 0..7 && cc in 0..7) {
            out += rr * 8 + cc
            if (!far) break
            rr += dr
            cc += dc
        }
    }
    return out
}
private val straight = listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1)
private val slant = listOf(-1 to -1, -1 to 1, 1 to -1, 1 to 1)
private val jumpsL = listOf(-2 to -1, -2 to 1, 2 to -1, 2 to 1, -1 to -2, -1 to 2, 1 to -2, 1 to 2)

private val chessPieces = listOf(
    ChessPiece("♖", "Rook", "Ngome", "The rook moves in straight lines: forwards, backwards and sideways, as far as it likes.",
        "Ngome husogea kwa mistari iliyonyooka: mbele, nyuma na pembeni, umbali wowote.") { r, c -> slide(r, c, straight, true) },
    ChessPiece("♗", "Bishop", "Askofu", "The bishop moves on a slant, as far as it likes. It always stays on the same colour.",
        "Askofu husogea kwa mshazari, umbali wowote. Hubaki kwenye rangi ileile daima.") { r, c -> slide(r, c, slant, true) },
    ChessPiece("♕", "Queen", "Malkia", "The queen is the strongest piece. She moves straight or on a slant, as far as she likes.",
        "Malkia ndiye kete yenye nguvu zaidi. Husogea kwa kunyooka au kwa mshazari, umbali wowote.") { r, c -> slide(r, c, straight + slant, true) },
    ChessPiece("♔", "King", "Mfalme", "The king moves just one step in any direction. Keep him safe!",
        "Mfalme husogea hatua moja tu upande wowote. Mlinde!") { r, c -> slide(r, c, straight + slant, false) },
    ChessPiece("♘", "Knight", "Farasi", "The knight jumps in an L shape: two steps one way, then one step to the side. It can jump over other pieces.",
        "Farasi huruka kwa umbo la L: hatua mbili upande mmoja, kisha moja pembeni. Anaweza kuruka kete nyingine.") { r, c -> slide(r, c, jumpsL, false) },
    ChessPiece("♙", "Pawn", "Kitunda", "The pawn moves one step forward. On its very first move it may go two steps. It takes other pieces on a slant.",
        "Kitunda husogea hatua moja mbele. Kwenye hatua yake ya kwanza kinaweza kwenda mbili. Huchukua kete nyingine kwa mshazari.") { r, c ->
        listOfNotNull(if (r > 0) (r - 1) * 8 + c else null, if (r == 6) (r - 2) * 8 + c else null)
    },
)

@Composable
private fun ChessSchool(app: TalkTownState, back: () -> Unit) {
    val lang = AppLang.lang
    var which by remember { mutableIntStateOf(0) }
    var round by remember { mutableIntStateOf(0) }
    val piece = chessPieces[which]
    // A fresh board: the piece, and three stars it can reach one after another.
    val setup = remember(which, round) {
        var pos = if (piece.en == "Pawn") 6 * 8 + Random.nextInt(8) else Random.nextInt(64)
        val start = pos
        val stars = mutableListOf<Int>()
        repeat(3) {
            val options = piece.reach(pos / 8, pos % 8).filter { it != start && it !in stars }
            if (options.isNotEmpty()) { pos = options.random(); stars += pos }
        }
        start to stars.toList()
    }
    var at by remember(which, round) { mutableIntStateOf(setup.first) }
    val stars = remember(which, round) { mutableStateListOf<Int>().apply { addAll(setup.second) } }
    var moves by remember(which, round) { mutableIntStateOf(0) }
    var hints by remember { mutableStateOf(true) }
    var message by remember(which, round) { mutableStateOf(tr(piece.ruleEn, piece.ruleSw)) }
    val reach = piece.reach(at / 8, at % 8).toSet()
    val done = stars.isEmpty()
    val cel = rememberCelebration()
    LaunchedEffect(which, round) { app.say(tr("This is the ${piece.en}. ", "Hii ni ${piece.sw}. ") + tr(piece.ruleEn, piece.ruleSw) + " " + tr("Collect the stars!", "Kusanya nyota!"), lang) }
    LaunchedEffect(done) {
        if (done) { cel.fire(); app.progress.addStars(2); app.progress.recordGame(); app.say(Grader.praise(lang) + " " + tr("You moved the ${piece.en} like a chess player!", "Umesogeza ${piece.sw} kama mchezaji wa sataranji!"), lang) }
    }
    Box {
        GameFrame(app, tr("Chess school", "Shule ya sataranji"), "♟️", back) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                chessPieces.forEachIndexed { i, p ->
                    Box(Modifier.size(46.dp).clip(CircleShape).background(if (i == which) Palette.Sun else Color.White).clickable { which = i }, contentAlignment = Alignment.Center) {
                        Text(p.glyph, fontSize = 28.sp, color = Palette.Ink)
                    }
                }
            }
            Text(tr(piece.en, piece.sw), fontSize = 24.sp, fontWeight = FontWeight.Black, color = Palette.Ink)
            Kiko(message, size = 40)
            Spacer(Modifier.height(8.dp))
            Column(Modifier.fillMaxWidth().shadow(6.dp, RoundedCornerShape(10.dp)).clip(RoundedCornerShape(10.dp))) {
                for (r in 0..7) Row(Modifier.fillMaxWidth()) {
                    for (c in 0..7) {
                        val sq = r * 8 + c
                        val dark = (r + c) % 2 == 1
                        Box(
                            Modifier.weight(1f).aspectRatio(1f).background(if (dark) Color(0xFF8FA9C9) else Color(0xFFEFF4FA))
                                .clickable(enabled = !done && sq != at) {
                                    if (sq in reach) {
                                        at = sq
                                        moves++
                                        if (stars.remove(sq)) message = Grader.praise(lang) + " ⭐" else message = tr("Good move! Now go for a star.", "Hatua nzuri! Sasa fuata nyota.")
                                    } else {
                                        message = tr("The ${piece.en.lowercase()} cannot go there. ", "${piece.sw} haiwezi kwenda hapo. ") + tr(piece.ruleEn, piece.ruleSw)
                                        app.say(Grader.tryAgain(lang), lang)
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            when {
                                sq == at -> Text(piece.glyph, fontSize = 30.sp, color = Color(0xFF111827), fontWeight = FontWeight.Black)
                                sq in stars -> Text("⭐", fontSize = 22.sp)
                                hints && sq in reach && !done -> Box(Modifier.size(12.dp).clip(CircleShape).background(Palette.Grass.copy(alpha = 0.75f)))
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(tr("Moves: $moves   •   Stars left: ${stars.size}", "Hatua: $moves   •   Nyota zilizobaki: ${stars.size}"), fontWeight = FontWeight.Bold, color = Palette.Ink)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                FunButton(if (hints) tr("🙈 Hide the dots", "🙈 Ficha vitone") else tr("👀 Show the dots", "👀 Onyesha vitone"), Palette.Sea, Modifier.weight(1f), fontSize = 15) { hints = !hints }
                FunButton(tr("New board ▶", "Ubao mpya ▶"), Palette.Grass, Modifier.weight(1f), fontSize = 15) { round++ }
            }
        }
        CelebrationLayer(cel)
    }
}
