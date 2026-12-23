package com.talktown.app

import android.os.SystemClock
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

// ================================================================ Story pages that move: a living picture, words that light up, and a treasure to turn the page

/** How the picture on a page moves. */
private enum class Act { Float, Shine, Rain, Walk, Run, Slow, Swim, Sway, Bounce, Sleep, Think, Love }

private fun actFor(e: String): Act = when (e) {
    "🌇", "🌅", "🌙" -> Act.Shine
    "☁️" -> Act.Rain
    "🌈" -> Act.Float
    "🐔", "🐄", "🦒", "🦜", "👧", "👩", "👵", "👫" -> Act.Walk
    "🐇", "🏃" -> Act.Run
    "🐢" -> Act.Slow
    "🐊" -> Act.Swim
    "😴" -> Act.Sleep
    "🤔", "👀" -> Act.Think
    "😊", "💛", "🙏" -> Act.Love
    "🌳", "🥭", "🧺", "🥗", "🍍", "🍅", "🐚", "📜", "💧" -> Act.Sway
    else -> Act.Bounce
}

/** The picture for a page, alive: the character walks, hops, swims, sleeps or sways, with weather and sparkles around it. */
@Composable
fun StoryScene(emoji: String, lively: Boolean, modifier: Modifier = Modifier) {
    val act = remember(emoji) { actFor(emoji) }
    var clock by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var start = 0L
        while (true) withFrameNanos { now -> if (start == 0L) start = now; clock = (now - start) / 1e9f }
    }
    val night = emoji == "🌙" || emoji == "😴"
    val sky = when {
        night -> listOf(Color(0xFF23265E), Color(0xFF6C63B5))
        emoji == "☁️" -> listOf(Color(0xFF8FA3B8), Color(0xFFDCE6EE))
        emoji == "🌇" || emoji == "🌅" -> listOf(Color(0xFFFF9F6B), Color(0xFFFFE6B5))
        else -> listOf(Color(0xFF8EDBFF), Color(0xFFEAFBFF))
    }
    val ground = if (night) Color(0xFF2F6B4F) else if (act == Act.Swim) Color(0xFFE8D9A8) else Color(0xFF8FD97A)
    BoxWithConstraints(modifier.shadow(6.dp, RoundedCornerShape(26.dp)).clip(RoundedCornerShape(26.dp)).background(Brush.verticalGradient(sky))) {
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        Canvas(Modifier.fillMaxSize()) {
            val t = clock
            if (night) for (i in 0 until 16) {
                // Twinkling stars
                drawCircle(Color.White.copy(alpha = 0.35f + 0.65f * abs(sin(t * 1.8f + i * 1.7f))), radius = size.minDimension * (0.008f + (i % 3) * 0.004f),
                    center = Offset(size.width * ((i * 0.173f + 0.06f) % 1f), size.height * ((i * 0.37f) % 1f) * 0.55f))
            }
            if (act == Act.Shine) {
                // Soft rays turning slowly behind the sun or moon
                val c = Offset(size.width / 2f, size.height * 0.36f)
                rotate(t * 14f, c) {
                    for (i in 0 until 12) {
                        val a = i * PI.toFloat() / 6f
                        drawLine(Color.White.copy(alpha = if (night) 0.16f else 0.4f), Offset(c.x + cos(a) * size.minDimension * 0.24f, c.y + sin(a) * size.minDimension * 0.24f),
                            Offset(c.x + cos(a) * size.minDimension * 0.42f, c.y + sin(a) * size.minDimension * 0.42f), strokeWidth = size.minDimension * 0.022f, cap = StrokeCap.Round)
                    }
                }
            }
            // Rolling ground
            drawOval(ground, Offset(-size.width * 0.2f, size.height * 0.74f), Size(size.width * 1.4f, size.height * 0.7f))
            if (act == Act.Swim) {
                // Water with moving waves
                val y0 = size.height * 0.62f
                val water = Path().apply {
                    moveTo(0f, y0)
                    var x = 0f
                    while (x <= size.width + 12f) { lineTo(x, y0 + sin(x / 34f + t * 3f) * size.height * 0.02f); x += 12f }
                    lineTo(size.width, size.height); lineTo(0f, size.height); close()
                }
                drawPath(water, Color(0xFF3FA9F5).copy(alpha = 0.78f))
            }
            if (act == Act.Rain) for (i in 0 until 18) {
                val x = size.width * ((i * 0.0577f + 0.03f) % 1f)
                val y = size.height * ((t * 0.9f + i * 0.37f) % 1f)
                drawLine(Color(0xFF4F8FD6).copy(alpha = 0.8f), Offset(x, y), Offset(x - size.width * 0.012f, y + size.height * 0.07f), strokeWidth = size.minDimension * 0.012f, cap = StrokeCap.Round)
            }
        }
        // The character moves more while the page is being read, and settles when it is done.
        val amp = if (lively) 1f else 0.5f
        Text(emoji, fontSize = 92.sp, modifier = Modifier.align(Alignment.Center).graphicsLayer {
            val t = clock
            when (act) {
                Act.Walk, Act.Run, Act.Slow -> {
                    val sp = when (act) { Act.Run -> 2.4f; Act.Slow -> 0.45f; else -> 1f }
                    translationX = sin(t * sp) * w * 0.27f
                    // Turn round at each end so the character faces the way it is going.
                    scaleX = if (cos(t * sp) > 0f) -1f else 1f
                    translationY = h * 0.1f - abs(sin(t * sp * 5f)) * h * 0.05f * amp
                    rotationZ = sin(t * sp * 5f) * 4f * amp
                }
                Act.Swim -> { translationX = sin(t * 0.8f) * w * 0.2f; translationY = h * 0.16f + sin(t * 2.4f) * h * 0.03f; rotationZ = sin(t * 2.4f) * 5f }
                Act.Sway -> { rotationZ = sin(t * 1.8f) * 8f * amp; val s = 1f + sin(t * 2.2f) * 0.05f; scaleX = s; scaleY = s; translationY = h * 0.06f }
                Act.Float, Act.Shine, Act.Rain -> {
                    translationY = -h * 0.12f + sin(t * 1.2f) * h * 0.04f
                    translationX = sin(t * 0.5f) * w * (if (act == Act.Rain) 0.16f else 0.05f)
                }
                Act.Sleep -> { val s = 1f + sin(t * 1.4f) * 0.06f; scaleX = s; scaleY = s; rotationZ = -8f; translationY = h * 0.05f }
                Act.Think -> { rotationZ = sin(t * 1.5f) * 9f; translationY = sin(t * 3f) * h * 0.012f }
                Act.Love, Act.Bounce -> {
                    val up = abs(sin(t * 3f))
                    translationY = h * 0.05f - up * h * 0.09f * amp
                    val s = 1f + up * 0.07f; scaleX = s; scaleY = s
                }
            }
        })
        // Little things drifting up: sleepy Zs, question marks, hearts or sparkles
        val bits = when (act) {
            Act.Sleep -> "💤"; Act.Think -> "❓"; Act.Love -> "💛"
            else -> if (emoji == "🌈" || emoji == "🌙") "✨" else ""
        }
        if (bits.isNotEmpty()) for (i in 0 until 5) {
            Text(bits, fontSize = 22.sp, modifier = Modifier
                .offset {
                    val life = (clock * 0.3f + i * 0.2f) % 1f
                    IntOffset((w * (0.3f + i * 0.11f) + sin(clock * 2f + i) * w * 0.03f).toInt(), (h * (0.62f - life * 0.6f)).toInt())
                }
                .graphicsLayer {
                    val life = (clock * 0.3f + i * 0.2f) % 1f
                    alpha = (if (life < 0.15f) life / 0.15f else 1f - life).coerceIn(0f, 1f)
                    val s = 0.6f + life * 0.7f; scaleX = s; scaleY = s
                })
        }
    }
}

/** A treasure that bounces, glows and beckons. Tapping it bursts into sparkles and then calls [onOpen]. */
@Composable
fun PageTreasure(emoji: String, modifier: Modifier = Modifier, onOpen: () -> Unit) {
    val ctx = LocalContext.current
    val loop = rememberInfiniteTransition(label = "treasure")
    val bob by loop.animateFloat(0f, 1f, infiniteRepeatable(tween(520, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "bob")
    val spin by loop.animateFloat(0f, 360f, infiniteRepeatable(tween(7000, easing = LinearEasing)), label = "spin")
    var here by remember { mutableStateOf(false) }
    var opened by remember { mutableStateOf(false) }
    val arrive by animateFloatAsState(if (here) 1f else 0f, spring(dampingRatio = 0.4f, stiffness = Spring.StiffnessLow), label = "arrive")
    val pop by animateFloatAsState(if (opened) 1f else 0f, tween(420), label = "pop")
    LaunchedEffect(Unit) { here = true }
    LaunchedEffect(opened) { if (opened) { delay(460); onOpen() } }
    val gold = Color(0xFFFFC93C)
    Box(modifier.size(150.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val r = size.minDimension / 2f
            rotate(spin) {
                for (i in 0 until 10) {
                    val a = i * PI.toFloat() / 5f
                    drawLine(gold.copy(alpha = 0.55f * arrive * (1f - pop)), Offset(center.x + cos(a) * r * 0.5f, center.y + sin(a) * r * 0.5f),
                        Offset(center.x + cos(a) * r * 0.92f, center.y + sin(a) * r * 0.92f), strokeWidth = r * 0.09f, cap = StrokeCap.Round)
                }
            }
            // A ring that keeps pulsing outwards
            drawCircle(gold.copy(alpha = 0.7f * (1f - bob) * (1f - pop)), radius = r * (0.45f + 0.45f * bob), style = Stroke(r * 0.06f))
            if (pop > 0f) for (i in 0 until 12) {
                val a = i * PI.toFloat() / 6f
                drawCircle(if (i % 2 == 0) gold else Color.White, radius = r * 0.09f * (1f - pop), center = Offset(center.x + cos(a) * r * pop * 1.1f, center.y + sin(a) * r * pop * 1.1f))
            }
        }
        Text(emoji, fontSize = 70.sp, modifier = Modifier
            .graphicsLayer {
                val s = arrive * (1f + bob * 0.14f) * (1f + pop * 0.9f)
                scaleX = s; scaleY = s
                translationY = -bob * 20f
                rotationZ = (bob - 0.5f) * 16f
                alpha = 1f - pop
            }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, enabled = !opened) {
                opened = true
                Sfx.play(Sfx.SPARKLE)
                Haptic.buzz(ctx, 60, strong = true)
            })
        Text("👆", fontSize = 34.sp, modifier = Modifier.align(Alignment.BottomEnd).graphicsLayer { translationY = bob * 16f; alpha = arrive * (1f - pop) })
    }
}

private val pageTreasures = listOf("🎁", "💎", "🗝️", "🪙", "⭐", "🧁", "🎈", "👑")

/**
 * One page of a story: the moving picture, the words lighting up as they are read, the storyteller friend,
 * and at the end a chime and a treasure to tap for the next page.
 */
@Composable
fun StoryPageView(app: TalkTownState, story: Story, page: Int, gems: Int, onPrev: () -> Unit, onNext: (collected: Boolean) -> Unit) {
    val lang = AppLang.lang
    val p = story.pages[page]
    val text = if (lang == Lang.SW) p.sw else p.en
    val ctx = LocalContext.current
    val friend = remember { FriendStore(ctx.applicationContext).kind.coerceIn(0, friendLooks.lastIndex) }
    // Each word and where it starts in the sentence, to follow the voice.
    val words = remember(text) { text.split(" ").filter { it.isNotEmpty() } }
    val starts = remember(text) {
        var at = 0
        words.map { w -> val i = text.indexOf(w, at).coerceAtLeast(at); at = i + w.length; i }
    }
    var done by remember(page) { mutableStateOf(false) }
    var reads by remember(page) { mutableIntStateOf(0) }
    var cur by remember(page) { mutableIntStateOf(-1) }

    DisposableEffect(Unit) {
        Sfx.load()
        onDispose { Sfx.release() }
    }
    LaunchedEffect(page, reads) {
        done = false; cur = -1
        delay(350)
        val sp = app.speaker
        var finished = false
        sp.speak(text, lang) { cutOff -> if (!cutOff) finished = true }
        // Roughly how fast this voice reads, for voices that do not say where they are.
        val perSecond = 14f * sp.rate * VoiceNow.style.rate
        while (!finished) {
            delay(60)
            if (sp.wordStart >= 0) cur = starts.indexOfLast { it <= sp.wordStart }
            else if (sp.speaking) {
                val at = (SystemClock.uptimeMillis() - sp.startedAt) / 1000f * perSecond
                cur = starts.indexOfLast { it <= at }.coerceAtLeast(0)
            }
        }
        cur = words.size
        done = true
        // The page is finished: a chime, then a soft beep now and then until the treasure is tapped.
        Sfx.play(Sfx.COIN)
        Haptic.buzz(ctx, 25)
        if (page == 0) app.say(tr("Tap the treasure to turn the page!", "Gusa hazina kufungua ukurasa unaofuata!"), lang)
        while (true) { delay(4500); Sfx.play(Sfx.NOTE, 1.5f) }
    }

    // Where we are in the story
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            story.pages.indices.forEach { i ->
                Box(Modifier.size(if (i == page) 16.dp else 10.dp).clip(CircleShape).background(if (i <= page) AppTheme.accent else Color.White))
            }
        }
        Text("💎 $gems", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = Palette.Ink,
            modifier = Modifier.shadow(3.dp, RoundedCornerShape(50)).clip(RoundedCornerShape(50)).background(Color.White).padding(horizontal = 12.dp, vertical = 6.dp))
    }
    Spacer(Modifier.height(8.dp))
    StoryScene(p.emoji, lively = !done, modifier = Modifier.fillMaxWidth().height(210.dp))
    Spacer(Modifier.height(10.dp))
    WhiteCard(Modifier.fillMaxWidth()) {
        // Words already read are dark, the word being read is lit up, and the words still to come are pale.
        Text(
            buildAnnotatedString {
                words.forEachIndexed { i, w ->
                    val style = when {
                        i == cur && !done -> SpanStyle(color = Palette.Ink, background = AppTheme.accent.copy(alpha = 0.28f), fontWeight = FontWeight.Black)
                        done || i < cur -> SpanStyle(color = Palette.Ink)
                        else -> SpanStyle(color = Palette.Ink.copy(alpha = 0.35f))
                    }
                    withStyle(style) { append(w) }
                    if (i < words.lastIndex) append(" ")
                }
            },
            fontSize = 25.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))
        val share by animateFloatAsState(if (done) 1f else ((cur + 1).coerceAtLeast(0) / words.size.toFloat()).coerceIn(0f, 1f), tween(200), label = "read")
        Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)).background(Color(0xFFE2E8F0))) {
            Box(Modifier.fillMaxWidth(share).fillMaxHeight().clip(RoundedCornerShape(50)).background(AppTheme.accent))
        }
    }
    Spacer(Modifier.height(6.dp))
    Row(Modifier.fillMaxWidth().height(160.dp), verticalAlignment = Alignment.CenterVertically) {
        // The child's friend reads the story, and cheers when the treasure appears.
        FriendFigure(friend, if (done) Pose.Happy else Pose.Talk, speaking = app.speaker.speaking, modifier = Modifier.width(120.dp).fillMaxHeight())
        Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
            if (done) PageTreasure(pageTreasures[page % pageTreasures.size]) { onNext(true) }
            else Text(tr("Listen… a treasure is coming!", "Sikiliza… hazina inakuja!"), fontSize = 16.sp, fontWeight = FontWeight.Bold,
                color = Palette.Ink.copy(alpha = 0.6f), textAlign = TextAlign.Center)
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
        if (page > 0) RoundIconButton("◀", Color.White, onPrev, size = 46.dp)
        RoundIconButton("🔊", Color.White, { reads++ }, size = 46.dp)
        // For a grown-up in a hurry: move on without waiting for the treasure.
        RoundIconButton("⏩", Color.White.copy(alpha = 0.7f), { onNext(false) }, size = 46.dp)
    }
}
