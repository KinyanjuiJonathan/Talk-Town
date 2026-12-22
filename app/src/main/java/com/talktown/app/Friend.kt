package com.talktown.app

import android.content.Context
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

// ================================================================ Friend's Corner: a friend who talks, plays, jokes and listens

/** The friends a child can choose. They are Talk Town's own characters, drawn by the app. */
class FriendLook(
    val name: String, val en: String, val sw: String, val pitch: Float,
    val main: Color, val dark: Color, val light: Color, val accent: Color,
)

val friendLooks = listOf(
    FriendLook("Lulu", "bunny", "sungura", 1.5f, Color(0xFFB79CFF), Color(0xFF8A6BE6), Color(0xFFF4EEFF), Color(0xFFFF9EC4)),
    FriendLook("Leo", "lion cub", "mwana simba", 1.38f, Color(0xFFFFC04D), Color(0xFFE07B1A), Color(0xFFFFEBC2), Color(0xFFFF8C42)),
    FriendLook("Tumi", "monkey", "tumbili", 1.45f, Color(0xFFB07A52), Color(0xFF7C5033), Color(0xFFF7DCC0), Color(0xFFFF8FA3)),
    FriendLook("Bolt", "robot", "roboti", 1.3f, Color(0xFF4FC3D9), Color(0xFF2A8CA3), Color(0xFFE4F9FD), Color(0xFFFF6B6B)),
)

enum class Pose { Idle, Talk, Listen, Think, Wave, HighFive, LowFive, Happy, Giggle, Dance, Wow, Hug }
enum class Touch { Hand, Nose, Ear, Tummy, Foot, Head }

class FriendStore(context: Context) {
    private val p = context.getSharedPreferences("talktown", Context.MODE_PRIVATE)
    var kind by mutableIntStateOf(p.getInt("friendKind", -1))
        private set
    var gems by mutableIntStateOf(p.getInt("friendGems", 0))
        private set
    var visits by mutableIntStateOf(p.getInt("friendVisits", 0))
        private set
    fun choose(k: Int) { kind = k; p.edit().putInt("friendKind", k).apply() }
    fun addGem() { gems += 1; p.edit().putInt("friendGems", gems).apply() }
    fun visit() { visits += 1; p.edit().putInt("friendVisits", visits).apply() }
}

// ---------------------------------------------------------------- Drawing the friend

private val Ink = Color(0xFF2B2440)
private val Visor = Color(0xFF1E3A4A)
private val Glow = Color(0xFF7DF9FF)

/** Where every moving part is right now. Positions are in the friend's own 100-wide drawing space. */
private class Rig {
    var dy = 0f; var tilt = 0f; var shake = 0f
    var hlx = 26f; var hly = 96f; var hrx = 74f; var hry = 96f
    var eyes = 0; var lookX = 0f; var lookY = 0f
    var mouth = 0f; var smile = 1; var handR = 6f; var glow = 0f
}

/** Works out where the friend should be for a pose at time [t]; [since] is how long the pose has lasted. */
private fun aim(r: Rig, pose: Pose, t: Float, since: Float, speaking: Boolean, level: Float) {
    r.dy = sin(t * 2f) * 0.8f; r.tilt = 0f; r.shake = 0f
    r.hlx = 26f; r.hly = 96f + sin(t * 2f) * 0.6f; r.hrx = 74f; r.hry = 96f + sin(t * 2f) * 0.6f
    r.eyes = if (t % 3.4f < 0.13f) 1 else 0
    r.lookX = 0f; r.lookY = 0f; r.smile = 1; r.handR = 6f; r.glow = 0f
    r.mouth = if (speaking) 0.2f + 0.8f * abs(sin(t * 11f)) * (0.55f + 0.45f * abs(sin(t * 4.3f))) else 0f
    if (speaking) r.glow = abs(sin(t * 8f))
    when (pose) {
        Pose.Idle -> { r.lookX = sin(t * 0.7f) * 0.5f }
        Pose.Talk -> {
            r.tilt = sin(t * 1.5f) * 2.5f
            r.hlx = 24f; r.hly = 92f + sin(t * 3f) * 2f; r.hrx = 78f; r.hry = 88f + sin(t * 3f + 1f) * 3f
        }
        Pose.Listen -> {
            // Leans in with a hand to the ear, and nods a little as the voice gets louder.
            r.tilt = -9f + level * 3f; r.hrx = 80f; r.hry = 46f; r.lookX = 0.6f; r.lookY = -0.2f
            r.dy += level * -1.5f
        }
        Pose.Think -> { r.tilt = 5f; r.hrx = 60f; r.hry = 62f; r.lookX = 0.5f; r.lookY = -0.9f }
        Pose.Wave -> { r.tilt = 4f; r.hrx = 88f + sin(t * 9f) * 5f; r.hry = 50f - cos(t * 9f) * 2f; r.handR = 7f }
        Pose.HighFive -> { r.hrx = 90f; r.hry = 56f; r.handR = 10.5f + sin(t * 6f) * 0.9f; if (r.eyes == 0) r.eyes = 3 }
        Pose.LowFive -> { r.hrx = 91f; r.hry = 98f; r.handR = 10.5f + sin(t * 6f) * 0.9f; r.lookX = 0.7f; r.lookY = 0.6f }
        Pose.Happy -> {
            r.dy = if (since < 1.8f) -abs(sin(since * 7f)) * 13f else -abs(sin(t * 3f)) * 3f
            r.hlx = 14f; r.hly = 52f; r.hrx = 86f; r.hry = 52f; r.eyes = 2
            if (!speaking) r.mouth = 0.85f
        }
        Pose.Giggle -> {
            r.shake = sin(t * 34f) * 1.3f; r.dy += -abs(sin(t * 12f)) * 2.5f
            r.hlx = 40f; r.hly = 82f; r.hrx = 60f; r.hry = 82f; r.eyes = 2
            if (!speaking) r.mouth = 0.4f + abs(sin(t * 16f)) * 0.4f
        }
        Pose.Dance -> {
            val s = sin(t * 6.5f)
            r.tilt = s * 10f; r.dy = -abs(s) * 6f; r.shake = s * 3f
            r.hlx = 15f; r.hly = 70f + s * 16f; r.hrx = 85f; r.hry = 70f - s * 16f; r.eyes = 2
            if (!speaking) r.mouth = 0.6f
        }
        Pose.Wow -> { r.eyes = 3; r.smile = 2; r.hlx = 22f; r.hly = 80f; r.hrx = 78f; r.hry = 80f; r.lookY = -0.6f }
        Pose.Hug -> { r.hlx = 9f; r.hly = 76f; r.hrx = 91f; r.hry = 76f; r.eyes = 2; r.tilt = sin(t * 2f) * 3f }
    }
}

/** Draws in the friend's own 100-wide space so every size below is a share of the friend, whatever the screen. */
private class Pen(val d: DrawScope, val u: Float, val ox: Float, val oy: Float) {
    fun x(v: Float) = ox + v * u
    fun y(v: Float) = oy + v * u
    fun oval(cx: Float, cy: Float, rx: Float, ry: Float, c: Color, a: Float = 1f) =
        d.drawOval(c, Offset(x(cx - rx), y(cy - ry)), Size(rx * 2 * u, ry * 2 * u), alpha = a)
    fun limb(x1: Float, y1: Float, x2: Float, y2: Float, w: Float, c: Color) =
        d.drawLine(c, Offset(x(x1), y(y1)), Offset(x(x2), y(y2)), strokeWidth = w * u, cap = StrokeCap.Round)
    fun arc(cx: Float, cy: Float, r: Float, from: Float, sweep: Float, w: Float, c: Color) =
        d.drawArc(c, from, sweep, false, Offset(x(cx - r), y(cy - r)), Size(2 * r * u, 2 * r * u), style = Stroke(w * u, cap = StrokeCap.Round))
    fun box(xx: Float, yy: Float, w: Float, h: Float, r: Float, c: Color, a: Float = 1f) =
        d.drawRoundRect(c, Offset(x(xx), y(yy)), Size(w * u, h * u), CornerRadius(r * u), alpha = a)
    fun ring(cx: Float, cy: Float, r: Float, w: Float, c: Color) =
        d.drawCircle(c, r * u, Offset(x(cx), y(cy)), style = Stroke(w * u))
}

private fun earSpot(kind: Int): Triple<Float, Float, Float> = when (kind) {
    0 -> Triple(62f, 10f, 13f)
    1 -> Triple(69f, 22f, 10f)
    2 -> Triple(78f, 44f, 13f)
    else -> Triple(78.5f, 44f, 10f)
}

private fun drawFriend(d: DrawScope, kind: Int, r: Rig, u: Float, ox: Float, oy: Float, hint: Touch?, t: Float) {
    val look = friendLooks[kind]
    val main = look.main; val dark = look.dark; val light = look.light; val acc = look.accent
    val robot = kind == 3
    val ground = Pen(d, u, ox, oy)
    ground.oval(50f, 113f, 24f - abs(r.dy) * 0.4f, 3.6f, Color.Black, 0.13f)
    val g = Pen(d, u, ox + r.shake * u, oy + r.dy * u)
    // tail
    when (kind) {
        0 -> g.oval(70f, 100f, 6f, 6f, light)
        1 -> { g.arc(78f, 92f, 12f, 200f, -150f, 3.4f, dark); g.oval(88f, 82f, 4.5f, 4.5f, dark) }
        2 -> g.arc(80f, 90f, 11f, 160f, -250f, 3.6f, dark)
    }
    g.oval(40f, 108f, 9.5f, 5.2f, dark); g.oval(60f, 108f, 9.5f, 5.2f, dark)
    val armC = if (robot) dark else main
    g.limb(32f, 77f, r.hlx, r.hly, 8.5f, armC)
    if (robot) {
        g.box(29f, 62f, 42f, 44f, 13f, main); g.box(36f, 72f, 28f, 24f, 8f, light)
        listOf(Color(0xFFFF6B6B), Color(0xFFFFD23F), Color(0xFF3CC46A)).forEachIndexed { i, c -> g.oval(43f + i * 7f, 84f, 2.6f, 2.6f, c) }
    } else {
        g.oval(50f, 86f, 21f, 23f, main); g.oval(50f, 90f, 13.5f, 15.5f, light)
    }
    g.limb(68f, 77f, r.hrx, r.hry, 8.5f, armC)
    // head (tilts around the neck)
    d.rotate(r.tilt, Offset(g.x(50f), g.y(66f))) {
        when (kind) {
            0 -> for ((ex, sgn) in listOf(38f to -1f, 62f to 1f)) {
                d.rotate(sgn * 8f + r.tilt * sgn * 0.3f, Offset(g.x(ex), g.y(24f))) {
                    g.oval(ex, 9f, 7.5f, 19f, main); g.oval(ex, 10f, 3.6f, 13f, acc)
                }
            }
            1 -> {
                for (i in 0 until 14) {
                    val a = 2f * PI.toFloat() * i / 14f
                    g.oval(50f + 27f * cos(a), 44f + 27f * sin(a), 9.5f, 9.5f, dark)
                }
                for (ex in listOf(31f, 69f)) { g.oval(ex, 22f, 7.5f, 7.5f, main); g.oval(ex, 22f, 4f, 4f, acc) }
            }
            2 -> for (ex in listOf(22f, 78f)) { g.oval(ex, 44f, 11f, 11f, main); g.oval(ex, 44f, 6.5f, 6.5f, light) }
            else -> {
                g.limb(50f, 20f, 50f, 9f, 2.6f, dark); g.oval(50f, 7f, 4.2f + r.glow * 1.5f, 4.2f + r.glow * 1.5f, acc)
                g.box(18f, 36f, 7f, 16f, 3f, dark); g.box(75f, 36f, 7f, 16f, 3f, dark)
            }
        }
        if (robot) { g.box(24f, 20f, 52f, 48f, 14f, main); g.box(30f, 30f, 40f, 22f, 10f, Visor) }
        else g.oval(50f, 44f, 25f, 24f, main)
        if (kind == 2) { g.oval(41f, 41f, 10.5f, 10.5f, light); g.oval(59f, 41f, 10.5f, 10.5f, light); g.oval(50f, 53f, 14f, 11f, light) }
        if (kind == 1) g.oval(50f, 53f, 11f, 8.5f, light)
        val ey = 41f
        val eyeInk = if (robot) Glow else Ink
        for (ex in listOf(40.5f, 59.5f)) {
            when (r.eyes) {
                1 -> g.limb(ex - 4.5f, ey + 1f, ex + 4.5f, ey + 1f, 2.2f, eyeInk)
                2 -> g.arc(ex, ey + 3f, 5f, 200f, 140f, 2.4f, eyeInk)
                else -> {
                    val rr = if (r.eyes == 0) 6.6f else 7.6f
                    if (robot) {
                        g.oval(ex, ey, rr - 1f, rr - 1f, Glow); g.oval(ex + r.lookX * 1.5f, ey + r.lookY * 1.5f, 2.6f, 2.6f, Color.White)
                    } else {
                        g.oval(ex, ey, rr, rr, Color.White)
                        g.oval(ex + r.lookX * 2.2f, ey + r.lookY * 2.2f, 3.9f, 3.9f, Ink)
                        g.oval(ex + r.lookX * 2.2f + 1.3f, ey + r.lookY * 2.2f - 1.5f, 1.3f, 1.3f, Color.White)
                    }
                }
            }
        }
        if (!robot) { g.oval(31.5f, 51f, 4.6f, 3.4f, acc, 0.55f); g.oval(68.5f, 51f, 4.6f, 3.4f, acc, 0.55f) }
        when (kind) {
            0 -> g.oval(50f, 48.5f, 2.2f, 1.6f, acc)
            1 -> g.oval(50f, 48.5f, 3.2f, 2.3f, dark)
            2 -> { g.oval(48.6f, 49f, 0.9f, 0.9f, dark); g.oval(51.4f, 49f, 0.9f, 0.9f, dark) }
        }
        val my = if (robot) 59f else 55f
        val inside = if (robot) Visor else Color(0xFF7A1F2B)
        when {
            r.mouth > 0.08f -> {
                g.oval(50f, my + 1f, 5.2f, 1.6f + r.mouth * 5.2f, inside)
                if (r.mouth > 0.35f) g.oval(50f, my + 2.2f + r.mouth * 3.2f, 3.2f, 1.6f, if (robot) Glow else Color(0xFFFF7A8A))
            }
            r.smile == 2 -> g.oval(50f, my + 1f, 2.8f, 3.2f, inside)
            else -> {
                g.arc(50f, my - 3f, 6.5f, 25f, 130f, 2.2f, if (robot) Visor else Ink)
                if (kind == 0) g.box(48.2f, my + 3f, 3.6f, 3.2f, 0.8f, Color.White)
            }
        }
    }
    // hands sit on top of everything
    val handC = if (robot) light else main
    g.oval(r.hlx, r.hly, 6f, 6f, handC)
    g.oval(r.hrx, r.hry, r.handR, r.handR, handC)
    if (r.handR > 7.5f) g.oval(r.hrx, r.hry, r.handR * 0.45f, r.handR * 0.45f, acc, 0.6f)
    // a pulsing ring shows where to touch
    if (hint != null) {
        val (hx, hy, hr) = when (hint) {
            Touch.Hand -> Triple(r.hrx, r.hry, r.handR + 5f)
            Touch.Nose -> Triple(50f, 50f, 9f)
            Touch.Ear -> earSpot(kind)
            Touch.Tummy -> Triple(50f, 89f, 16f)
            Touch.Foot -> Triple(60f, 108f, 10f)
            Touch.Head -> Triple(50f, 30f, 14f)
        }
        val pulse = abs(sin(t * 5f))
        g.ring(hx, hy, hr + pulse * 3f, 1.6f, Color.White.copy(alpha = 0.95f))
        g.ring(hx, hy, hr + 2f + pulse * 3f, 1.2f, acc.copy(alpha = 0.9f))
    }
}

/** Which part of the friend a touch landed on. */
private fun partAt(kind: Int, r: Rig, x: Float, yIn: Float): Touch? {
    val y = yIn - r.dy
    if (hypot(x - r.hrx, y - r.hry) < r.handR + 8f) return Touch.Hand
    if (hypot(x - 50f, y - 50f) < 8.5f) return Touch.Nose
    val ear = when (kind) {
        0 -> y < 22f && abs(x - 50f) < 26f
        1 -> hypot(x - 31f, y - 22f) < 12f || hypot(x - 69f, y - 22f) < 12f
        2 -> hypot(x - 22f, y - 44f) < 13f || hypot(x - 78f, y - 44f) < 13f
        else -> (x < 26f || x > 74f) && y in 30f..58f
    }
    if (ear) return Touch.Ear
    if (hypot(x - 50f, y - 44f) < 28f) return Touch.Head
    if (y > 101f && abs(x - 50f) < 24f) return Touch.Foot
    val bx = (x - 50f) / 24f; val by = (y - 86f) / 25f
    if (bx * bx + by * by < 1f) return Touch.Tummy
    return null
}

/**
 * The friend, alive: breathing, blinking, talking and moving into [pose].
 * [bump] makes a little hop each time it changes. [onTouch] says which part was touched.
 */
@Composable
fun FriendFigure(
    kind: Int, pose: Pose, speaking: Boolean, modifier: Modifier = Modifier,
    level: Float = 0f, bump: Int = 0, hint: Touch? = null, onTouch: ((Touch) -> Unit)? = null,
) {
    val rig = remember { Rig() }
    val target = remember { Rig() }
    var clock by remember { mutableFloatStateOf(0f) }
    val poseNow by rememberUpdatedState(pose)
    val speakNow by rememberUpdatedState(speaking)
    val levelNow by rememberUpdatedState(level)
    val bumpNow by rememberUpdatedState(bump)
    val touch by rememberUpdatedState(onTouch)
    LaunchedEffect(Unit) {
        var start = 0L; var last = 0L
        var shown = poseNow; var poseStart = 0f
        var lastBump = bumpNow; var bumpStart = -9f
        while (true) withFrameNanos { now ->
            if (start == 0L) { start = now; last = now }
            val t = (now - start) / 1e9f
            val dt = ((now - last) / 1e9f).coerceIn(0f, 0.05f)
            last = now
            if (poseNow != shown) { shown = poseNow; poseStart = t }
            if (bumpNow != lastBump) { lastBump = bumpNow; bumpStart = t }
            aim(target, shown, t, t - poseStart, speakNow, levelNow)
            val b = t - bumpStart
            if (b < 0.45f) target.dy -= 9f * sin(b / 0.45f * PI.toFloat())
            // Glide towards the new pose rather than jumping to it.
            val k = (dt * 13f).coerceAtMost(1f)
            rig.dy += (target.dy - rig.dy) * (dt * 30f).coerceAtMost(1f)
            rig.tilt += (target.tilt - rig.tilt) * k
            rig.hlx += (target.hlx - rig.hlx) * k; rig.hly += (target.hly - rig.hly) * k
            rig.hrx += (target.hrx - rig.hrx) * k; rig.hry += (target.hry - rig.hry) * k
            rig.lookX += (target.lookX - rig.lookX) * k; rig.lookY += (target.lookY - rig.lookY) * k
            rig.handR += (target.handR - rig.handR) * k
            rig.mouth += (target.mouth - rig.mouth) * (dt * 40f).coerceAtMost(1f)
            rig.shake = target.shake; rig.eyes = target.eyes; rig.smile = target.smile; rig.glow = target.glow
            clock = t
        }
    }
    Canvas(
        modifier.pointerInput(kind) {
            detectTapGestures { off ->
                val u = minOf(size.width / 100f, size.height / 132f)
                val ox = (size.width - 100f * u) / 2f
                val oy = (size.height - 132f * u) / 2f + 14f * u
                partAt(kind, rig, (off.x - ox) / u, (off.y - oy) / u)?.let { touch?.invoke(it) }
            }
        }
    ) {
        val t = clock   // reading the clock redraws the friend every frame
        val u = minOf(size.width / 100f, size.height / 132f)
        val ox = (size.width - 100f * u) / 2f
        val oy = (size.height - 132f * u) / 2f + 14f * u
        drawFriend(this, kind.coerceIn(friendLooks.indices), rig, u, ox, oy, hint, t)
    }
}

// ---------------------------------------------------------------- Understanding what a small child most likely meant

object Tidy {
    private val fillEn = ("um uh er erm hmm mm ah oh like well so please ok okay the a an my your favourite favorite is are was it's its it i i'm im am " +
        "love loves like likes liked think want wanted have had got really very because and but colour color food animal thing things one that this " +
        "these those to of with for you know just kind sort maybe best most play playing eat ate eating feel feeling today me we do did does too").split(" ").toSet()
    private val fillSw = ("mimi ni na ya wa za la cha kwa sana napenda ninapenda nilikula nimekula ninakula nakula kupenda rangi chakula mnyama " +
        "yangu wangu changu zangu hii hiyo ile pia tu kucheza ninacheza nacheza leo ninajisikia najisikia nina niko eh aa mm zaidi kabisa").split(" ").toSet()

    fun words(text: String): List<String> = Grader.normalize(text).split(" ").filter { it.isNotBlank() }

    /** The answer with the little extra words taken away: "um, I think I like the red one" becomes "red". */
    fun core(heard: List<String>, lang: Lang): String {
        val w = words(heard.firstOrNull() ?: return "")
        val fill = if (lang == Lang.SW) fillSw else fillEn
        val keep = w.filter { it !in fill }
        return (if (keep.isEmpty()) w.takeLast(1) else keep.take(3)).joinToString(" ")
    }

    /**
     * Finds one of the known answers anywhere in what was heard. It looks through every guess the phone made,
     * and forgives a word said a little differently ("bloo" for "blue").
     */
    fun <T> pick(heard: List<String>, options: List<Pair<T, List<String>>>): T? {
        for (h in heard) {
            val n = " " + Grader.normalize(h) + " "
            for ((v, keys) in options) if (keys.any { n.contains(" $it ") }) return v
        }
        var best: T? = null
        var top = 0.74f
        for (h in heard) for (w in words(h)) if (w.length >= 3) {
            for ((v, keys) in options) for (k in keys) if (!k.contains(' ') && k.length >= 3) {
                val s = Grader.similarity(w, k)
                if (s > top) { top = s; best = v }
            }
        }
        return best
    }

    fun yes(heard: List<String>): Boolean? = pick(heard, listOf(
        true to listOf("yes", "yeah", "yep", "yup", "ok", "okay", "sure", "please", "more", "again", "ndiyo", "ndio", "sawa", "eeh", "tena"),
        false to listOf("no", "nope", "not", "stop", "hapana", "sitaki", "basi"),
    ))

    fun number(heard: List<String>, lang: Lang): Int? {
        for (h in heard) {
            Regex("\\d+").find(h)?.value?.toIntOrNull()?.let { return it }
            val w = words(h)
            for (n in 12 downTo 1) if (Grader.normalize(Coach.numWord(n, lang)) in w) return n
        }
        return null
    }

    fun bye(heard: List<String>): Boolean = heard.any { h ->
        val n = " " + Grader.normalize(h) + " "
        listOf(" bye ", " goodbye ", " kwaheri ", " kwa heri ").any { n.contains(it) }
    }
}

// ---------------------------------------------------------------- The friend's mind: what they say and do

class Treasure(val id: Int, val emoji: String, val x: Float, val y: Float, val born: Float, val life: Float)
class Spark(val x: Float, val y: Float, val born: Float, val color: Color)
private class ByeNow : Exception()

private class Pet(val en: String, val sw: String, val keys: List<String>, val soundEn: String, val soundSw: String, val kind: Int = -1)

private val pets = listOf(
    Pet("lion", "simba", listOf("lion", "lions", "simba"), "Roar!", "Grrr!", 1),
    Pet("rabbit", "sungura", listOf("rabbit", "bunny", "rabbits", "sungura"), "Hop, hop, hop!", "Ruka, ruka, ruka!", 0),
    Pet("monkey", "tumbili", listOf("monkey", "monkeys", "tumbili", "nyani"), "Ooh ooh, aah aah!", "Uu uu, aa aa!", 2),
    Pet("dog", "mbwa", listOf("dog", "dogs", "puppy", "mbwa"), "Woof, woof!", "Wau, wau!"),
    Pet("cat", "paka", listOf("cat", "cats", "kitten", "paka"), "Meow!", "Nyau!"),
    Pet("cow", "ng'ombe", listOf("cow", "cows", "ng'ombe", "ngombe"), "Moo!", "Mooo!"),
    Pet("elephant", "tembo", listOf("elephant", "elephants", "tembo", "ndovu"), "Stomp, stomp, stomp!", "Kanyaga, kanyaga!"),
    Pet("giraffe", "twiga", listOf("giraffe", "giraffes", "twiga"), "So tall, up to the trees!", "Mrefu hadi kwenye miti!"),
    Pet("zebra", "punda milia", listOf("zebra", "zebras", "punda milia", "pundamilia"), "Stripes, stripes, stripes!", "Mistari, mistari!"),
    Pet("horse", "farasi", listOf("horse", "horses", "pony", "farasi"), "Neigh!", "Hii hii!"),
    Pet("bird", "ndege", listOf("bird", "birds", "ndege"), "Tweet, tweet!", "Chwi, chwi!"),
    Pet("fish", "samaki", listOf("fish", "fishes", "samaki"), "Blub, blub, blub!", "Blu, blu, blu!"),
    Pet("chicken", "kuku", listOf("chicken", "hen", "chick", "kuku"), "Cluck, cluck!", "Ko ko ko!"),
    Pet("goat", "mbuzi", listOf("goat", "goats", "mbuzi"), "Meh, meh!", "Mee, mee!"),
    Pet("sheep", "kondoo", listOf("sheep", "lamb", "kondoo"), "Baa, baa!", "Mbee, mbee!"),
    Pet("duck", "bata", listOf("duck", "ducks", "bata"), "Quack, quack!", "Kwak, kwak!"),
)

private val jokesEn = listOf(
    "Why did the banana go to the doctor?" to "Because it wasn't peeling well!",
    "What do you call a sleeping dinosaur?" to "A dino-snore!",
    "Why did the teddy bear say no to cake?" to "Because he was already stuffed!",
    "What does a cat say when it gets hurt?" to "Me-ouch!",
    "Why do bees have sticky hair?" to "Because they use honeycombs!",
    "What did the big flower say to the little flower?" to "Hello, bud!",
)

/** Kiswahili riddles: the riddle, the answer, and words that count as the right answer. */
private val vitendawili = listOf(
    Triple("Nyumba yangu haina mlango.", "yai", listOf("yai", "mayai")),
    Triple("Kuku wangu ametagia mibani.", "nanasi", listOf("nanasi", "mananasi")),
    Triple("Popoo mbili zavuka mto.", "macho", listOf("macho", "jicho")),
    Triple("Ajenga ingawa hana mikono.", "ndege", listOf("ndege")),
    Triple("Kamba yangu ni ndefu, lakini haifungi kuni.", "njia", listOf("njia", "barabara")),
)

private val treasureKinds = listOf("💎", "⭐", "🪙", "🎈", "🍭", "🌟", "🧁", "🎀")
private val stickerKinds = listOf("🦄", "🚗", "🚀", "🌈", "🦖", "🏆", "🎸", "🐬", "🦋", "🍦", "⚽", "👑")

private class Buddy(val app: TalkTownState, val store: FriendStore) {
    val talker = Talker(app)
    val context: Context get() = app.context
    var pose by mutableStateOf(Pose.Idle)
    var line by mutableStateOf("")
    /** The part to show with a ring, when the child needs a little help finding it. */
    var hint by mutableStateOf<Touch?>(null)
    var bump by mutableIntStateOf(0)
    var askColour by mutableStateOf(false)
    var done by mutableStateOf(false)
    var sticker by mutableStateOf<String?>(null)
    /** Seconds since the corner was opened; treasures and sparkles move by this. */
    var clock by mutableFloatStateOf(0f)
    val treasures = mutableStateListOf<Treasure>()
    val bursts = mutableStateListOf<Spark>()
    private var nextId = 0
    private var caught = 0
    private var waiting: ((Any) -> Unit)? = null

    private val lang: Lang get() = AppLang.lang
    private val sw: Boolean get() = lang == Lang.SW
    private val look: FriendLook get() = friendLooks[store.kind.coerceIn(friendLooks.indices)]
    private val child: String get() = app.progress.name.ifBlank { tr("my friend", "rafiki yangu") }
    val micOk: Boolean get() = app.listener.available && app.micGranted()

    // ---- touching and collecting

    /** The child touched the friend, or tapped a colour (an Int). */
    fun tap(what: Any) {
        val w = waiting
        if (w != null) { waiting = null; w(what) }
        else if (what is Touch) { bump++; Sfx.play(Sfx.BOOP, 0.9f + Random.nextFloat() * 0.5f); Haptic.buzz(context, 20) }
    }

    private suspend fun waitTap(ms: Long): Any? {
        val got = withTimeoutOrNull(ms) {
            suspendCancellableCoroutine<Any> { c ->
                waiting = { v -> if (c.isActive) c.resume(v) }
                c.invokeOnCancellation { waiting = null }
            }
        }
        waiting = null
        return got
    }

    fun collect(gem: Treasure, x: Float, y: Float) {
        if (!treasures.remove(gem)) return
        caught++
        Sfx.play(if (gem.emoji == "🎈") Sfx.POP else Sfx.COIN, 0.9f + Random.nextFloat() * 0.4f)
        Haptic.buzz(context, 18)
        sparkle(x, y, Color(0xFFFFD23F))
        store.addGem()
        if (store.gems % 12 == 0) {
            // A dozen treasures make a sticker for the album.
            sticker = stickerKinds.random()
            app.progress.addStars(10)
            Sfx.play(Sfx.SPARKLE)
            Haptic.ripple(context, 3)
        }
    }

    fun sparkle(x: Float, y: Float, color: Color) {
        bursts.add(Spark(x, y, clock, color))
        if (bursts.size > 12) bursts.removeAt(0)
    }

    /** Clears away treasures that floated off. */
    fun sweep() {
        treasures.removeAll { clock - it.born > it.life }
        bursts.removeAll { clock - it.born > 0.8f }
    }

    private fun drop(n: Int, life: Float = 9f) {
        repeat(n) {
            treasures.add(Treasure(nextId++, treasureKinds.random(), 0.06f + Random.nextFloat() * 0.8f, 0.2f + Random.nextFloat() * 0.5f, clock + it * 0.18f, life))
        }
        Sfx.play(Sfx.WHOOSH)
    }

    // ---- talking and listening

    private suspend fun say(text: String, p: Pose = Pose.Talk) {
        line = text; pose = p
        suspendCancellableCoroutine<Unit> { c ->
            talker.say(text, lang, listen = false, onSpoken = { if (c.isActive) c.resume(Unit) })
            c.invokeOnCancellation { talker.cancel() }
        }
    }

    /** Says [text], then listens. Gives back every guess the phone made, or nothing if the child stayed quiet. */
    private suspend fun ask(text: String, p: Pose = Pose.Talk): List<String> {
        if (!micOk) { say(text, p); delay(600); return emptyList() }
        line = text; pose = p
        val heard = suspendCancellableCoroutine<List<String>> { c ->
            talker.say(text, lang, listen = true,
                onHeard = { h -> if (c.isActive) c.resume(h) },
                onSilence = { if (c.isActive) { talker.cancel(); c.resume(emptyList()) } },
                onFail = { _, _ -> if (c.isActive) c.resume(emptyList()) })
            c.invokeOnCancellation { talker.cancel() }
        }
        if (Tidy.bye(heard)) throw ByeNow()
        return heard
    }

    private fun cheer(): String = if (sw) listOf("Safi!", "Vizuri sana!", "Hongera!", "Wewe ni hodari!", "Yee!").random()
        else listOf("Yay!", "Woohoo!", "Brilliant!", "You're amazing!", "Hooray!").random()

    private fun thanks(): String = if (sw) listOf("Asante kwa kuniambia.", "Asante, rafiki.", "Nimefurahi kujua hilo.").random()
        else listOf("Thank you for telling me.", "Thanks for sharing that with me.", "I'm so glad you told me.").random()

    /** "my nose" / "pua yangu": Kiswahili needs a different "my" for each part. */
    private fun mine(p: Touch): String = when (p) {
        Touch.Hand -> tr("my hand", "mkono wangu"); Touch.Nose -> tr("my nose", "pua yangu"); Touch.Ear -> tr("my ear", "sikio langu")
        Touch.Tummy -> tr("my tummy", "tumbo langu"); Touch.Foot -> tr("my foot", "mguu wangu"); Touch.Head -> tr("my head", "kichwa changu")
    }

    // ---- the things friends do together

    private suspend fun hello() {
        Sfx.play(Sfx.HELLO)
        if (store.visits == 0) say(tr("Hi $child! I'm ${look.name}, the ${look.en}. I'm so happy to meet you! Let's be friends.",
            "Jambo $child! Mimi ni ${look.name}, ${look.sw}. Nimefurahi sana kukutana nawe! Tuwe marafiki."), Pose.Wave)
        else say(tr("$child! You came back! I'm so happy to see you. Let's play!", "$child! Umerudi! Nimefurahi sana kukuona. Tucheze!"), Pose.Wave)
        store.visit()
    }

    private suspend fun favColour() {
        val options = AppTheme.looks.mapIndexed { i, l -> i to l.keys }.filter { it.first > 0 }
        var pick = Tidy.pick(ask(tr("May I ask you something? What is your favourite colour?", "Naomba nikuulize kitu. Unapenda rangi gani zaidi?")), options)
        var said = pick != null
        if (pick == null) {
            // Too quiet, or a colour I can't paint with: let them point to one.
            askColour = true
            say(tr("You can show me! Tap the colour you like best.", "Unaweza kunionyesha! Gusa rangi unayoipenda zaidi."), Pose.Wow)
            pick = waitTap(12000) as? Int
            askColour = false
            said = false
        }
        if (pick != null && pick > 0) {
            val l = AppTheme.looks[pick]
            app.progress.chooseTheme(pick)
            app.progress.setFact("colour", if (sw) l.sw else l.en)
            Sfx.play(Sfx.SPARKLE); Haptic.ripple(context, 3)
            say(tr("${l.en.replaceFirstChar { it.uppercase() }}! I love ${l.en} too. Watch this. Ta-da! I painted Talk Town ${l.en}, just for you!",
                "${l.sw.replaceFirstChar { it.uppercase() }}! Mimi pia napenda ${l.swPhrase}. Tazama. Ta-da! Nimepaka Talk Town ${l.swPhrase}, kwa ajili yako!"), Pose.Happy)
            if (said) drop(2)
        } else say(tr("That's okay. You can tell me another day.", "Ni sawa. Unaweza kuniambia siku nyingine."))
    }

    private suspend fun clapHands() {
        Sfx.play(Sfx.CLAP); Haptic.buzz(context, 70, strong = true)
        bump++
    }

    /** Waits for a touch on [part]. Helps once with a ring if another part is touched. */
    private suspend fun touchOn(part: Touch, ms: Long = 9000): Boolean {
        repeat(2) { round ->
            val got = waitTap(ms)
            if (got == part) { hint = null; return true }
            if (got == null) { hint = null; return false }
            if (round == 0 && got is Touch) {
                hint = part
                val p = pose
                say(tr("Hee hee, that's ${mine(got)}! Look for the ring to find ${mine(part)}.",
                    "Hi hi, umegusa ${mine(got)}! Tafuta duara uone ${mine(part)}."), p)
            }
        }
        hint = null
        return false
    }

    private suspend fun highFive() {
        say(tr("You are so much fun! High five! Tap my hand!", "Wewe ni mcheshi sana! Nipe tano! Gusa mkono wangu!"), Pose.HighFive)
        if (!touchOn(Touch.Hand)) { say(tr("No worries. We can high five later.", "Usijali. Tutapeana tano baadaye.")); return }
        clapHands()
        say(tr("Yes! What a great high five!", "Ndiyo! Tano nzuri sana!"), Pose.Happy)
        // The old "too slow" joke, then a real one so nobody feels tricked.
        say(tr("One more! Down low!", "Tena! Chini hapa!"), Pose.LowFive)
        if (waitTap(7000) != null) {
            Sfx.play(Sfx.WHOOSH); Sfx.play(Sfx.GIGGLE); Haptic.ripple(context, 4)
            say(tr("Too slow! Hee hee hee! I'm only joking. Here you go, a real one!", "Umechelewa! Hi hi hi! Natania tu. Haya, hii ni ya kweli!"), Pose.Giggle)
            pose = Pose.HighFive
            if (touchOn(Touch.Hand, 7000)) { clapHands(); say(tr("Boom! You're the best, $child.", "Safi! Wewe ni bora kabisa, $child."), Pose.Happy) }
        }
    }

    private suspend fun tickle() {
        say(tr("Can I tell you a secret? I am very, very ticklish. Please don't tickle my tummy!",
            "Naweza kukuambia siri? Mimi ninatekenyeka sana. Tafadhali usinitekenye tumbo!"))
        if (!touchOn(Touch.Tummy, 8000)) { say(tr("Phew! You were kind to me.", "Afadhali! Umenihurumia.")); return }
        val giggles = if (sw) listOf("Hi hi hi! Inatekenya!", "Ha ha ha! Basi, basi! Hi hi!", "Ho ho! Acha, acha!")
            else listOf("Hee hee hee! That tickles!", "Ha ha ha! Stop, stop! Hee hee!", "Ho ho! No more, no more!")
        for (i in 0 until 3) {
            Sfx.play(Sfx.GIGGLE, 1f + i * 0.08f); Haptic.ripple(context, 5)
            say(giggles[i], Pose.Giggle)
            if (i < 2 && waitTap(3500) != Touch.Tummy) break
        }
        say(tr("Phew! You got me. You are a super tickler!", "Lo! Umeniweza. Wewe ni bingwa wa kutekenya!"), Pose.Happy)
    }

    private suspend fun bodyParts() {
        say(tr("Let's play a touching game!", "Tucheze mchezo wa kugusa!"))
        for (part in listOf(Touch.Nose, Touch.Ear, Touch.Tummy, Touch.Foot, Touch.Head).shuffled().take(3)) {
            say(tr("Can you touch ${mine(part)}, please?", "Tafadhali, unaweza kugusa ${mine(part)}?"))
            if (touchOn(part)) {
                Sfx.play(Sfx.BOOP); Haptic.buzz(context, 35); bump++
                say(tr("Boop! Yes, that's ${mine(part)}. Thank you!", "Bup! Ndiyo, umegusa ${mine(part)}. Asante!"), Pose.Happy)
            } else say(tr("That's okay. Let's try another one.", "Ni sawa. Tujaribu nyingine."))
        }
    }

    private suspend fun joke() {
        if (sw) {
            val (riddle, answer, keys) = vitendawili.random()
            val tega = ask("Nina kitendawili! Nikisema kitendawili, wewe sema: tega. Kitendawili!")
            if (tega.isNotEmpty() && Tidy.pick(tega, listOf(true to listOf("tega"))) == null) say("Sema: tega!")
            val guess = ask(riddle, Pose.Think)
            if (Tidy.pick(guess, listOf(true to keys)) != null) { Sfx.play(Sfx.SPARKLE); say("Umepata! Jibu ni $answer. Wewe ni mwerevu sana!", Pose.Happy); drop(2) }
            else say((if (guess.isNotEmpty()) "Umejaribu vizuri! " else "") + "Jibu ni: $answer!", Pose.Happy)
        } else {
            val (q, punch) = jokesEn.random()
            val guess = ask("I know a funny joke! $q", Pose.Think)
            Sfx.play(Sfx.GIGGLE); Haptic.ripple(context, 4)
            say((if (guess.isNotEmpty()) "Good guess! " else "") + "$punch Hee hee hee!", Pose.Giggle)
            if (guess.isNotEmpty()) drop(1)
        }
    }

    private suspend fun loves() {
        val heard = ask(tr("I love playing! What do you love to play with?", "Mimi napenda kucheza! Wewe unapenda kucheza na nini?"))
        if (heard.isEmpty()) { say(tr("That's okay. I love playing with you!", "Ni sawa. Mimi napenda kucheza na wewe!"), Pose.Hug); return }
        val reply = Tidy.pick(heard, listOf(
            tr("Cars! Vroom vroom! Beep beep! I love cars too.", "Magari! Vruum vruum! Pi pi! Mimi pia napenda magari.") to listOf("car", "cars", "truck", "trucks", "lorry", "bus", "gari", "magari", "lori", "basi"),
            tr("Football! Kick it high! Goal!", "Mpira! Piga juu! Goli!") to listOf("ball", "football", "soccer", "mpira"),
            tr("Aww. I'm sure you take very good care of them.", "Lo. Najua unawatunza vizuri sana.") to listOf("doll", "dolls", "teddy", "bear", "mwanasesere"),
            tr("Wow, you are a builder! I'd love to see what you build.", "Lo, wewe ni mjenzi! Ningependa kuona unachojenga.") to listOf("blocks", "lego", "bricks", "matofali"),
            tr("Ring ring! Riding fast is so much fun.", "Kring kring! Kuendesha kwa kasi ni raha sana.") to listOf("bike", "bicycle", "scooter", "baiskeli"),
            tr("You're an artist! You can draw me in the Art Studio.", "Wewe ni msanii! Unaweza kunichora kwenye Sanaa.") to listOf("draw", "drawing", "colouring", "coloring", "paint", "painting", "kuchora", "kupaka"),
            tr("Animals make the best friends.", "Wanyama ni marafiki wazuri sana.") to listOf("dog", "puppy", "cat", "kitten", "mbwa", "paka"),
        ))
        val core = Tidy.core(heard, lang)
        if (core.isNotBlank()) app.progress.setFact("loves", core)
        pose = Pose.Happy
        say(reply ?: tr("${core.replaceFirstChar { it.uppercase() }}! That sounds like so much fun. ${thanks()}", "${core.replaceFirstChar { it.uppercase() }}! Hiyo inaonekana ni raha sana. ${thanks()}"), Pose.Happy)
        drop(2)
    }

    private suspend fun feeling() {
        val heard = ask(tr("How are you feeling today?", "Unajisikiaje leo?"))
        if (heard.isEmpty()) { say(tr("I hope you're having a lovely day.", "Natumaini una siku njema.")); return }
        when (Tidy.pick(heard, listOf(
            0 to listOf("happy", "good", "great", "fine", "well", "excited", "furaha", "vizuri", "poa", "salama", "njema", "nzuri", "mzuri"),
            1 to listOf("sad", "bad", "cry", "crying", "huzuni", "vibaya", "nalia"),
            2 to listOf("tired", "sleepy", "nimechoka", "usingizi"),
            3 to listOf("hungry", "njaa"),
            4 to listOf("sick", "ill", "unwell", "mgonjwa", "naumwa"),
            5 to listOf("angry", "cross", "mad", "hasira"),
        ))) {
            0 -> say(tr("That makes me happy too! ${cheer()}", "Hiyo inanifurahisha pia! ${cheer()}"), Pose.Happy)
            1 -> say(tr("Oh, I'm sorry you feel sad. Here is a big hug. I'm your friend.", "Pole sana kwa kuhuzunika. Njoo nikukumbatie. Mimi ni rafiki yako."), Pose.Hug)
            2 -> say(tr("A little rest helps. We can play gently.", "Kupumzika kidogo husaidia. Tutacheza polepole."), Pose.Hug)
            3 -> say(tr("Me too! My tummy is rumbling. You could ask a grown-up for a snack.", "Mimi pia! Tumbo langu linaunguruma. Unaweza kumwomba mtu mzima chakula kidogo."))
            4 -> say(tr("Oh no. I hope you feel better very soon. Here's a gentle hug.", "Pole sana. Natumaini utapona haraka. Njoo nikukumbatie polepole."), Pose.Hug)
            5 -> say(tr("It's okay to feel cross. Let's take a big breath together. In, and out.", "Ni sawa kukasirika. Tuvute pumzi ndefu pamoja. Ndani, na nje."), Pose.Hug)
            else -> say(thanks())
        }
        drop(1)
    }

    private suspend fun animal() {
        val heard = ask(tr("What animal do you like the most?", "Unapenda mnyama gani zaidi?"))
        if (heard.isEmpty()) { say(tr("I like all the animals!", "Mimi napenda wanyama wote!")); return }
        val pet = Tidy.pick(heard, pets.map { it to it.keys })
        if (pet == null) { say(tr("${Tidy.core(heard, lang).replaceFirstChar { it.uppercase() }}! What a lovely animal. ${thanks()}", "${Tidy.core(heard, lang).replaceFirstChar { it.uppercase() }}! Mnyama mzuri sana. ${thanks()}")); drop(1); return }
        app.progress.setFact("animal", if (sw) pet.sw else pet.en)
        if (pet.kind == store.kind) say(tr("A ${pet.en}! That's me! ${pet.soundEn} Thank you, $child!", "${pet.sw.replaceFirstChar { it.uppercase() }}! Huyo ni mimi! ${pet.soundSw} Asante, $child!"), Pose.Happy)
        else say(tr("A ${pet.en}! ${pet.soundEn} I like them too.", "${pet.sw.replaceFirstChar { it.uppercase() }}! ${pet.soundSw} Mimi pia nawapenda."), Pose.Happy)
        drop(2)
    }

    private suspend fun age() {
        val n = Tidy.number(ask(tr("How old are you?", "Una miaka mingapi?")), lang)
        if (n != null && n in 1..12) { say(tr("${Coach.numWord(n, lang).replaceFirstChar { it.uppercase() }}! Wow, you are getting so big!", "${Coach.numWord(n, lang).replaceFirstChar { it.uppercase() }}! Lo, unakua haraka sana!"), Pose.Wow); drop(1) }
        else say(tr("You are growing every day!", "Unakua kila siku!"))
    }

    private suspend fun manners() {
        val (q, keys, word) = if (sw) listOf(
            Triple("Tujizoeze maneno ya adabu. Mtu akikupa kitu, unasema nini?", listOf("asante", "ahsante"), "asante"),
            Triple("Tujizoeze maneno ya adabu. Ukitaka kitu, unasema neno gani zuri?", listOf("tafadhali", "naomba"), "tafadhali"),
            Triple("Tujizoeze maneno ya adabu. Ukimkosea mtu, unasema nini?", listOf("samahani", "pole"), "samahani"),
        ).random() else listOf(
            Triple("Let's practise magic words. When someone gives you something, what do you say?", listOf("thank you", "thanks", "thank"), "thank you"),
            Triple("Let's practise magic words. When you would like something, what is the magic word?", listOf("please"), "please"),
            Triple("Let's practise magic words. When you bump into someone, what do you say?", listOf("sorry", "excuse me"), "sorry"),
        ).random()
        var heard = ask(q)
        if (Tidy.pick(heard, listOf(true to keys)) == null) {
            heard = ask(tr("We say: $word. Can you say it with me? $word.", "Tunasema: $word. Unaweza kusema pamoja nami? $word."))
            if (heard.isEmpty()) { say(tr("That's okay. $word is a magic word.", "Ni sawa. $word ni neno la adabu.")); return }
        }
        Sfx.play(Sfx.SPARKLE)
        say(tr("Yes! ${word.replaceFirstChar { it.uppercase() }}! What lovely manners you have.", "Ndiyo! ${word.replaceFirstChar { it.uppercase() }}! Una adabu nzuri sana."), Pose.Happy)
        drop(2)
    }

    private suspend fun roar() {
        val heard = ask(tr("Can you roar like a big lion? Ready, steady, roar!", "Unaweza kunguruma kama simba mkubwa? Tayari, nguruma!"), Pose.Wow)
        if (heard.isNotEmpty()) { Haptic.ripple(context, 4); say(tr("Oh! What a big roar! You scared me! Hee hee.", "Lo! Mngurumo mkubwa! Umenitisha! Hi hi."), Pose.Giggle); drop(1) }
        else say(tr("Roar! I'll roar for both of us.", "Grrr! Nitanguruma kwa ajili yetu sote."), Pose.Happy)
    }

    private suspend fun treasureHunt() {
        caught = 0
        say(tr("Look up! Treasures are falling from the sky! Catch them, quick!", "Tazama juu! Hazina zinaanguka kutoka angani! Zidake, haraka!"), Pose.Wow)
        drop(5, 7f)
        delay(2500)
        drop(4, 6.5f)
        pose = Pose.Dance
        delay(6500)
        if (caught > 0) say(tr("You caught ${Coach.numWord(caught.coerceAtMost(20), lang)}! ${cheer()}", "Umedaka ${Coach.numWord(caught.coerceAtMost(20), lang)}! ${cheer()}"), Pose.Happy)
        else say(tr("They were fast! We'll catch them next time.", "Zilikuwa za haraka! Tutazidaka wakati mwingine."))
    }

    private suspend fun dance() {
        say(tr("I feel like dancing! Dance with me!", "Ninataka kucheza ngoma! Cheza nami!"), Pose.Dance)
        pose = Pose.Dance
        line = tr("Wiggle, wiggle, wiggle!", "Tikisa, tikisa, tikisa!")
        // A happy little tune, with a soft buzz on every beat.
        for (step in listOf(1f, 1.26f, 1.5f, 1.26f, 1f, 1.5f, 2f, 1.5f, 1.68f, 1.5f, 1.26f, 1f)) {
            Sfx.play(Sfx.NOTE, step); Haptic.buzz(context, 14)
            delay(330)
        }
        say(tr("Woo! Great dancing!", "Yee! Umecheza vizuri sana!"), Pose.Happy)
    }

    // ---- one whole playtime

    suspend fun run() {
        done = false
        treasures.clear()
        hint = null; askColour = false
        try {
            hello()
            var coloursAsked = false
            if (!AppTheme.on) { favColour(); coloursAsked = true }
            val talk = mutableListOf<suspend () -> Unit>()
            val move = mutableListOf<suspend () -> Unit>()
            while (true) {
                if (talk.size < 2) {
                    talk.addAll(listOf<suspend () -> Unit>({ loves() }, { feeling() }, { animal() }, { age() }, { manners() }, { joke() }, { joke() }, { roar() }).shuffled())
                    if (!coloursAsked) { talk.add(1, { favColour() }); coloursAsked = true }
                }
                if (move.size < 2) move.addAll(listOf<suspend () -> Unit>({ highFive() }, { tickle() }, { bodyParts() }, { treasureHunt() }, { dance() }).shuffled())
                // Mix moving about with talking so little bodies don't get bored.
                for (step in listOf(move.removeAt(0), talk.removeAt(0), talk.removeAt(0), move.removeAt(0))) {
                    step()
                    delay(450)
                }
                val more = Tidy.yes(ask(tr("That was so much fun! Shall we play some more?", "Hiyo ilikuwa raha sana! Tuendelee kucheza?"), Pose.Happy))
                if (more == false || (more == null && !micOk)) break
                if (more == null) {
                    say(tr("I'll take that as a yes! Hee hee.", "Nitachukulia hiyo ni ndiyo! Hi hi."), Pose.Giggle)
                }
            }
        } catch (e: ByeNow) {
        }
        app.progress.addStars(3)
        app.progress.recordGame()
        Sfx.play(Sfx.HELLO)
        say(tr("Thank you for playing with me, $child. You are a wonderful friend. See you soon! Bye bye!",
            "Asante kwa kucheza nami, $child. Wewe ni rafiki mzuri sana. Tutaonana! Kwaheri!"), Pose.Wave)
        pose = Pose.Idle
        done = true
    }
}

// ---------------------------------------------------------------- The screens

@Composable
fun FriendScreen(app: TalkTownState, back: () -> Unit) {
    val ctx = LocalContext.current
    val store = remember { FriendStore(ctx.applicationContext) }
    val buddy = remember { Buddy(app, store) }
    var playing by remember { mutableStateOf(store.kind >= 0 && (app.micGranted() || !app.listener.available)) }
    var session by remember { mutableIntStateOf(0) }
    val askMic = rememberMicRequest { playing = true }

    DisposableEffect(Unit) {
        Sfx.load()
        onDispose { buddy.talker.cancel(); Sfx.release() }
    }
    LaunchedEffect(store.kind) { if (store.kind >= 0) VoiceNow.friendPitch = friendLooks[store.kind.coerceIn(friendLooks.indices)].pitch }
    LaunchedEffect(playing, session) { if (playing) buddy.run() else buddy.talker.cancel() }
    LaunchedEffect(Unit) {
        var start = 0L
        var swept = 0f
        while (true) withFrameNanos { now ->
            if (start == 0L) start = now
            buddy.clock = (now - start) / 1e9f
            if (buddy.clock - swept > 0.5f) { swept = buddy.clock; buddy.sweep() }
        }
    }

    SkyBackground(top = Color(0xFFBFF3E4), bottom = Color(0xFFFFFFFF)) {
        if (!playing) FriendChooser(app, store, back) { if (app.listener.available && !app.micGranted()) askMic() else playing = true }
        else FriendPlay(app, store, buddy, back, change = { playing = false }, again = { session++ })
    }
}

@Composable
private fun FriendChooser(app: TalkTownState, store: FriendStore, back: () -> Unit, start: () -> Unit) {
    val lang = AppLang.lang
    val tag = lang.tag
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        ScreenHeader(tr("Friend's Corner", "Kona ya Rafiki"), "🤗", back)
        Column(Modifier.padding(horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(tr("Choose your friend", "Chagua rafiki yako"), fontSize = 26.sp, fontWeight = FontWeight.Black, color = Palette.Ink)
            Spacer(Modifier.height(10.dp))
            friendLooks.indices.chunked(2).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { k ->
                        val sel = store.kind == k
                        val look = friendLooks[k]
                        Column(
                            Modifier.weight(1f).padding(vertical = 6.dp).shadow(if (sel) 10.dp else 4.dp, RoundedCornerShape(28.dp)).clip(RoundedCornerShape(28.dp))
                                .background(look.light).border(if (sel) 5.dp else 0.dp, if (sel) look.dark else Color.Transparent, RoundedCornerShape(28.dp))
                                .clickable {
                                    store.choose(k)
                                    VoiceNow.friendPitch = look.pitch
                                    Sfx.play(Sfx.HELLO); Haptic.buzz(app.context, 25)
                                    app.say(tr("Hi! I'm ${look.name}! Pick me!", "Jambo! Mimi ni ${look.name}! Nichague!"), lang)
                                }.padding(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            FriendFigure(k, if (sel) Pose.Wave else Pose.Idle, speaking = sel && app.speaker.speaking, modifier = Modifier.fillMaxWidth().height(170.dp))
                            Text(look.name, fontSize = 22.sp, fontWeight = FontWeight.Black, color = Palette.Ink)
                            Text(tr("the ${look.en}", look.sw), fontSize = 14.sp, color = Palette.Ink.copy(alpha = 0.7f))
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(tr("Pick your colour", "Chagua rangi yako"), fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = Palette.Ink)
            Spacer(Modifier.height(6.dp))
            ThemeDots(app, size = 32)
            Spacer(Modifier.height(8.dp))
            if (store.kind >= 0) TextButton(onClick = {
                // Step to the next voice the phone has, so a grown-up can find the one that sounds best.
                val voices = app.speaker.usableVoices(tag)
                if (voices.isNotEmpty()) {
                    val now = app.speaker.voiceNameFor(tag, VoiceStyle.Friend)
                    val next = voices[(voices.indexOfFirst { it.name == now } + 1) % voices.size]
                    app.speaker.preferred["Friend|$tag"] = next.name
                    app.progress.saveVoice("Friend|$tag", next.name)
                }
                app.say(tr("Hello! Do you like my voice?", "Jambo! Unaipenda sauti yangu?"), lang)
            }) { Text(tr("🔊 Try another voice for my friend", "🔊 Jaribu sauti nyingine ya rafiki"), fontSize = 16.sp) }
            Spacer(Modifier.height(6.dp))
            FunButton(tr("Let's play ▶", "Tucheze ▶"), AppTheme.accent, Modifier.fillMaxWidth(), enabled = store.kind >= 0, fontSize = 22) { app.speaker.stop(); start() }
            Spacer(Modifier.height(30.dp))
        }
    }
}

@Composable
private fun FriendPlay(app: TalkTownState, store: FriendStore, buddy: Buddy, back: () -> Unit, change: () -> Unit, again: () -> Unit) {
    val look = friendLooks[store.kind.coerceIn(friendLooks.indices)]
    val phase = buddy.talker.phase
    val shown = when (phase) {
        Phase.Listening -> Pose.Listen
        Phase.Thinking -> Pose.Think
        else -> buddy.pose
    }
    val density = LocalDensity.current
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            RoundIconButton("⬅️", Color.White, back)
            Spacer(Modifier.width(10.dp))
            Text(look.name, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = Palette.Ink, modifier = Modifier.weight(1f))
            Text("💎 ${store.gems}", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = Palette.Ink,
                modifier = Modifier.shadow(3.dp, RoundedCornerShape(50)).clip(RoundedCornerShape(50)).background(Color.White).padding(horizontal = 14.dp, vertical = 8.dp))
            Spacer(Modifier.width(8.dp))
            RoundIconButton("🔁", Color.White, change)
        }
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
            val w = constraints.maxWidth.toFloat()
            val h = constraints.maxHeight.toFloat()
            val item = with(density) { 54.dp.toPx() }
            // Soft bubbles drifting up behind the friend, and a bright spot to stand on.
            Canvas(Modifier.fillMaxSize()) {
                val t = buddy.clock
                for (i in 0 until 9) {
                    val x = size.width * ((i * 0.137f + 0.07f) % 1f) + sin(t * 0.6f + i) * 14f
                    val y = size.height * (1f - ((t * (0.035f + i * 0.004f) + i * 0.21f) % 1f))
                    drawCircle(AppTheme.accent.copy(alpha = 0.10f), radius = size.minDimension * (0.03f + (i % 3) * 0.018f), center = Offset(x, y))
                }
                drawOval(Color.White.copy(alpha = 0.55f), Offset(size.width * 0.12f, size.height * 0.80f), Size(size.width * 0.76f, size.height * 0.16f))
            }
            FriendFigure(
                store.kind, shown, speaking = phase == Phase.Talking,
                modifier = Modifier.fillMaxWidth().fillMaxHeight(0.74f).align(Alignment.BottomCenter).padding(bottom = 6.dp),
                level = app.listener.level, bump = buddy.bump, hint = buddy.hint,
            ) { part ->
                buddy.tap(part)
                if (part == Touch.Hand) buddy.sparkle(w * 0.8f, h * 0.5f, look.accent)
            }
            // What the friend is saying, for grown-ups and early readers.
            if (buddy.line.isNotBlank()) Text(
                buddy.line, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = Palette.Ink, textAlign = TextAlign.Center, maxLines = 4,
                modifier = Modifier.align(Alignment.TopCenter).padding(horizontal = 18.dp).shadow(4.dp, RoundedCornerShape(22.dp))
                    .clip(RoundedCornerShape(22.dp)).background(Color.White).padding(horizontal = 16.dp, vertical = 10.dp),
            )
            if (buddy.askColour) ThemeDots(app, Modifier.align(Alignment.Center).shadow(6.dp, RoundedCornerShape(50)).clip(RoundedCornerShape(50))
                .background(Color.White).padding(10.dp), size = 30) { buddy.tap(it) }
            // Treasures to catch
            buddy.treasures.forEach { gem ->
                key(gem.id) {
                    fun spot(): Offset {
                        val age = (buddy.clock - gem.born).coerceAtLeast(0f)
                        val fall = (age / 0.8f).coerceAtMost(1f)
                        val ease = 1f - (1f - fall) * (1f - fall) * (1f - fall)
                        return Offset((w - item) * gem.x + sin(buddy.clock * 1.7f + gem.id) * item * 0.12f,
                            -item + (h * gem.y + item) * ease + sin(buddy.clock * 3f + gem.id * 1.3f) * item * 0.14f)
                    }
                    Text(
                        gem.emoji, fontSize = 40.sp,
                        modifier = Modifier.offset { val s = spot(); IntOffset(s.x.toInt(), s.y.toInt()) }
                            .graphicsLayer {
                                val age = buddy.clock - gem.born
                                alpha = if (age < 0f) 0f else ((gem.life - age) / 1.2f).coerceIn(0f, 1f)
                                val s = 1f + sin(buddy.clock * 5f + gem.id) * 0.08f
                                scaleX = s; scaleY = s
                            }
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                val s = spot()
                                buddy.collect(gem, s.x + item / 2f, s.y + item / 2f)
                            },
                    )
                }
            }
            // Sparkles where something was caught or clapped
            Canvas(Modifier.fillMaxSize()) {
                val t = buddy.clock
                buddy.bursts.forEach { b ->
                    val age = (t - b.born) / 0.7f
                    if (age in 0f..1f) {
                        drawCircle(b.color.copy(alpha = (1f - age) * 0.7f), radius = item * (0.3f + age * 0.9f), center = Offset(b.x, b.y), style = Stroke(item * 0.08f * (1f - age)))
                        for (i in 0 until 10) {
                            val a = i * 0.628f
                            val dist = item * (0.3f + age * 1.4f)
                            drawCircle(if (i % 2 == 0) b.color else Color.White, radius = item * 0.09f * (1f - age), center = Offset(b.x + cos(a) * dist, b.y + sin(a) * dist))
                        }
                    }
                }
            }
            buddy.sticker?.let { s -> StickerPop(s) { buddy.sticker = null } }
        }
        // The voice wave: it rises with the child's voice, so they can see they are being heard.
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(when (phase) { Phase.Listening -> "👂"; Phase.Talking -> "💬"; Phase.Thinking -> "💭"; else -> "✨" }, fontSize = 30.sp)
            Spacer(Modifier.width(10.dp))
            VoiceWave(
                app.listener.level, when (phase) { Phase.Listening -> 1; Phase.Talking -> 2; else -> 0 },
                if (phase == Phase.Listening) AppTheme.accent else look.dark, Modifier.weight(1f).height(72.dp),
            )
        }
        if (buddy.done) Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FunButton(tr("🔁 Play again", "🔁 Cheza tena"), AppTheme.accent, Modifier.weight(1f), onClick = again)
            FunButton(tr("🏠 Home", "🏠 Nyumbani"), Palette.Grass, Modifier.weight(1f), onClick = back)
        } else if (!buddy.micOk) Text(
            tr("🎤 The microphone is off, so your friend can't hear. A grown-up can allow it in Grown-ups' Corner.", "🎤 Maikrofoni imezimwa, kwa hiyo rafiki hawezi kukusikia. Mtu mzima anaweza kuiruhusu kwenye Kona ya Wazazi."),
            fontSize = 13.sp, color = Palette.Ink.copy(alpha = 0.7f), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        ) else Spacer(Modifier.height(14.dp))
    }
}

/** A new sticker bouncing in. */
@Composable
private fun BoxScope.StickerPop(emoji: String, gone: () -> Unit) {
    var up by remember(emoji) { mutableStateOf(false) }
    val s by animateFloatAsState(if (up) 1f else 0f, spring(dampingRatio = 0.35f, stiffness = Spring.StiffnessLow), label = "sticker")
    LaunchedEffect(emoji) { up = true; delay(2600); gone() }
    Column(
        Modifier.align(Alignment.Center).graphicsLayer { scaleX = s; scaleY = s; rotationZ = (1f - s) * -30f }
            .shadow(12.dp, RoundedCornerShape(32.dp)).clip(RoundedCornerShape(32.dp)).background(Color.White).padding(horizontal = 26.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(emoji, fontSize = 84.sp)
        Text(tr("New sticker!", "Stika mpya!"), fontSize = 22.sp, fontWeight = FontWeight.Black, color = Palette.Grape)
    }
}
