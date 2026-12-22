package com.talktown.app

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import kotlin.random.Random

object Palette {
    val Sun = Color(0xFFFFC93C)
    val Sky = Color(0xFF8ED8FF)
    val Grass = Color(0xFF3CC46A)
    val Berry = Color(0xFFFF5C8A)
    val Grape = Color(0xFF8E5CF7)
    val Orange = Color(0xFFFF8C42)
    val Sea = Color(0xFF00A6F4)
    val Teal = Color(0xFF14B8A6)
    val Ink = Color(0xFF26304A)
    val Cream = Color(0xFFFFF6D8)
}

@Composable
fun TalkTownTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Palette.Grape,
            secondary = Palette.Berry,
            tertiary = Palette.Grass,
            background = Palette.Cream,
            surface = Color.White,
            onSurface = Palette.Ink,
        ),
        content = content,
    )
}

@Composable
fun SkyBackground(
    top: Color = Color(0xFF8ED8FF),
    bottom: Color = Color(0xFFFFF3C4),
    content: @Composable BoxScope.() -> Unit,
) {
    // When the child has picked a colour, the whole app wears it.
    val colours = if (AppTheme.on) listOf(AppTheme.look.top, AppTheme.look.bottom) else listOf(top, bottom)
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(colours))) {
        DriftingClouds()
        content()
    }
}

@Composable
private fun DriftingClouds() {
    val t = rememberInfiniteTransition(label = "clouds")
    val x by t.animateFloat(
        -0.25f, 1.1f,
        infiniteRepeatable(tween(32000, easing = LinearEasing)), label = "cloudX",
    )
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = maxWidth
        Text("☁️", fontSize = 56.sp, modifier = Modifier.offset(x = w * x, y = 70.dp).alpha(0.55f))
        Text("☁️", fontSize = 36.sp, modifier = Modifier.offset(x = w * (1.05f - x), y = 190.dp).alpha(0.4f))
    }
}

@Composable
fun ScreenHeader(title: String, emoji: String, onBack: () -> Unit, stars: Int? = null) {
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RoundIconButton("⬅️", Color.White, onBack)
        Spacer(Modifier.width(10.dp))
        Text(
            "$emoji $title", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = Palette.Ink,
            modifier = Modifier.weight(1f), maxLines = 1,
        )
        if (stars != null) StarPill(stars)
    }
}

@Composable
fun RoundIconButton(emoji: String, bg: Color, onClick: () -> Unit, size: Dp = 52.dp) {
    Box(
        Modifier.size(size).shadow(4.dp, CircleShape).clip(CircleShape).background(bg).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(emoji, fontSize = (size.value * 0.45f).sp) }
}

@Composable
fun StarPill(stars: Int) {
    Row(
        Modifier.shadow(3.dp, RoundedCornerShape(50)).clip(RoundedCornerShape(50)).background(Color.White)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("⭐", fontSize = 20.sp)
        Spacer(Modifier.width(4.dp))
        Text("$stars", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = Palette.Ink)
    }
}

@Composable
fun FunButton(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    fontSize: Int = 20,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(24.dp)
    Box(
        modifier.shadow(if (enabled) 6.dp else 0.dp, shape).clip(shape)
            .background(if (enabled) color else Color(0xFFCBD2DC))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = Color.White, fontSize = fontSize.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
    }
}

@Composable
fun WhiteCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.shadow(6.dp, RoundedCornerShape(28.dp)).clip(RoundedCornerShape(28.dp)).background(Color.White).padding(18.dp),
        content = content,
    )
}

/** Kiko the parrot, Talk Town's guide. */
@Composable
fun Kiko(message: String?, modifier: Modifier = Modifier, size: Int = 64) {
    val t = rememberInfiniteTransition(label = "kiko")
    val bounce by t.animateFloat(0f, -12f, infiniteRepeatable(tween(650, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "bounce")
    val tilt by t.animateFloat(-7f, 7f, infiniteRepeatable(tween(1300), RepeatMode.Reverse), label = "tilt")
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Text("🦜", fontSize = size.sp, modifier = Modifier.graphicsLayer {
            translationY = bounce * density
            rotationZ = tilt
        })
        if (!message.isNullOrBlank()) {
            Spacer(Modifier.width(8.dp))
            Text(
                message, fontSize = 18.sp, color = Palette.Ink, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f).shadow(3.dp, RoundedCornerShape(20.dp)).clip(RoundedCornerShape(20.dp))
                    .background(Color.White).padding(14.dp),
            )
        }
    }
}

@Composable
fun LangToggle(lang: Lang, onChange: (Lang) -> Unit) {
    Row(Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.9f)).padding(4.dp)) {
        Lang.entries.forEach { l ->
            val sel = l == lang
            Box(
                Modifier.clip(RoundedCornerShape(50)).background(if (sel) Palette.Grape else Color.Transparent)
                    .clickable { onChange(l) }.padding(horizontal = 14.dp, vertical = 8.dp),
            ) {
                Text("${l.flag} ${l.label}", color = if (sel) Color.White else Palette.Ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        }
    }
}

@Composable
fun StarsEarned(n: Int, max: Int = 3, size: Int = 36) {
    val scale = remember(n) { Animatable(0.3f) }
    LaunchedEffect(n) { scale.animateTo(1f, spring(dampingRatio = 0.4f)) }
    Text(
        "⭐".repeat(n.coerceIn(0, max)) + "☆".repeat((max - n).coerceIn(0, max)),
        fontSize = size.sp, color = Palette.Sun,
        modifier = Modifier.graphicsLayer { scaleX = scale.value; scaleY = scale.value },
    )
}

@Composable
fun SpeakChip(app: TalkTownState, text: String, lang: Lang, label: String = "🔊", us: Boolean? = null) {
    Box(
        Modifier.size(46.dp).clip(CircleShape).background(Palette.Sea.copy(alpha = 0.15f))
            .clickable { app.speaker.speak(text, lang, us = us) },
        contentAlignment = Alignment.Center,
    ) { Text(label, fontSize = 22.sp) }
}

/** A big microphone button that asks for permission once, then listens. */
@Composable
fun MicButton(
    app: TalkTownState,
    lang: Lang,
    onHeard: (List<String>) -> Unit,
    onFail: (String) -> Unit,
    size: Dp = 88.dp,
) {
    val ctx = LocalContext.current
    val heardCb by rememberUpdatedState(onHeard)
    val failCb by rememberUpdatedState(onFail)
    val start = {
        app.speaker.stop()
        app.interrupt.stop()
        app.listener.listen(lang, { heardCb(it) }, { _, m -> failCb(m) })
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) start() else failCb("Ask a grown-up to allow the microphone so I can hear you!")
    }
    val listening = app.listener.listening
    val pulse = rememberInfiniteTransition(label = "mic")
    val s by pulse.animateFloat(1f, 1.15f, infiniteRepeatable(tween(500), RepeatMode.Reverse), label = "micScale")
    val scale = if (listening) s + app.listener.level * 0.15f else 1f
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(size).graphicsLayer { scaleX = scale; scaleY = scale }
                .shadow(8.dp, CircleShape).clip(CircleShape)
                .background(if (listening) Palette.Grass else Palette.Berry)
                .border(4.dp, Color.White, CircleShape)
                .clickable {
                    if (listening) app.listener.stop()
                    else if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) start()
                    else launcher.launch(Manifest.permission.RECORD_AUDIO)
                },
            contentAlignment = Alignment.Center,
        ) { Text(if (listening) "👂" else "🎤", fontSize = (size.value * 0.42f).sp) }
        Spacer(Modifier.height(6.dp))
        Text(
            if (listening) (if (lang == Lang.EN) "Listening…" else "Ninasikiliza…")
            else (if (lang == Lang.EN) "Tap and talk" else "Gusa uzungumze"),
            fontWeight = FontWeight.Bold, color = Palette.Ink, fontSize = 16.sp,
        )
    }
}

/** Say a word or sentence out loud and get stars for it. */
@Composable
fun SayPractice(app: TalkTownState, target: String, lang: Lang, alternatives: List<String> = emptyList(), onScored: (Int) -> Unit) {
    var feedback by remember(target, lang) { mutableStateOf<String?>(null) }
    var stars by remember(target, lang) { mutableIntStateOf(0) }
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        if (app.listener.available) {
            MicButton(app, lang, onHeard = { heard ->
                val score = Grader.bestScore(heard, listOf(target) + alternatives)
                val st = Grader.stars(score, app.progress.ageBand)
                stars = st
                val p = if (st == 3) Grader.praise(lang) else Grader.tryAgain(lang)
                val heardLabel = if (lang == Lang.EN) "I heard" else "Nimesikia"
                feedback = "$p\n$heardLabel: \"${heard.first()}\""
                app.say(p, lang)
                onScored(st)
            }, onFail = { feedback = it })
        } else {
            Text(
                "🎧 Listen, then say it out loud to a grown-up!",
                textAlign = TextAlign.Center, color = Palette.Ink, fontSize = 16.sp,
            )
        }
        if (stars > 0) StarsEarned(stars)
        feedback?.let {
            Text(it, textAlign = TextAlign.Center, color = Palette.Ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 6.dp))
        }
    }
}

// ---------------------------------------------------------------- Celebrations

class CelebrationState {
    var visible by mutableStateOf(false)
    var key by mutableIntStateOf(0)
    fun fire() { key++; visible = true }
}

@Composable
fun rememberCelebration() = remember { CelebrationState() }

@Composable
fun CelebrationLayer(state: CelebrationState) {
    LaunchedEffect(state.key) {
        if (state.visible) { delay(2600); state.visible = false }
    }
    if (state.visible) key(state.key) { ConfettiBurst() }
}

@Composable
private fun ConfettiBurst() {
    val bits = remember {
        List(28) {
            Triple(Random.nextFloat(), Random.nextFloat() * 0.6f + 0.6f, listOf("🎉", "⭐", "🎈", "✨", "🌟", "🍭", "💫").random())
        }
    }
    val anim = remember { Animatable(0f) }
    LaunchedEffect(Unit) { anim.animateTo(1f, tween(2400, easing = LinearEasing)) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val h = maxHeight
        val w = maxWidth
        bits.forEachIndexed { i, (x, speed, e) ->
            val wobble = if (i % 2 == 0) 1f else -1f
            Text(
                e, fontSize = 30.sp,
                modifier = Modifier
                    .offset(x = w * x - 15.dp + (anim.value * 30f * wobble).dp, y = h * (anim.value * speed) - 50.dp)
                    .alpha(1f - anim.value * 0.6f),
            )
        }
    }
}

@Composable
fun OptionTile(text: String, state: Int, big: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    // state: 0 = normal, 1 = correct, 2 = wrong
    val bg = when (state) { 1 -> Palette.Grass; 2 -> Palette.Berry; else -> Color.White }
    val fg = if (state == 0) Palette.Ink else Color.White
    Box(
        modifier.shadow(5.dp, RoundedCornerShape(22.dp)).clip(RoundedCornerShape(22.dp)).background(bg)
            .clickable(onClick = onClick).padding(vertical = if (big) 18.dp else 14.dp, horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, fontSize = if (big) 44.sp else 21.sp, fontWeight = FontWeight.Bold, color = fg, textAlign = TextAlign.Center)
    }
}

/** Shows whose turn it is in a hands-free conversation. */
@Composable
fun TurnIndicator(app: TalkTownState, phase: Phase, lang: Lang) {
    val en = lang == Lang.EN
    val pulse = rememberInfiniteTransition(label = "turn")
    val s by pulse.animateFloat(1f, 1.18f, infiniteRepeatable(tween(520), RepeatMode.Reverse), label = "turnScale")
    when (phase) {
        Phase.Talking -> Row(verticalAlignment = Alignment.CenterVertically) {
            Text("🦜", fontSize = 40.sp, modifier = Modifier.graphicsLayer { scaleX = s; scaleY = s })
            Spacer(Modifier.width(10.dp))
            Text(
                if (app.progress.bargeIn) (if (en) "Kiko is talking…\nYou can answer any time!" else "Kiko anaongea…\nUnaweza kujibu wakati wowote!")
                else (if (en) "🤫 Listen to Kiko first…\nthen it's your turn!" else "🤫 Msikilize Kiko kwanza…\nkisha ni zamu yako!"),
                fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Palette.Ink,
            )
        }
        Phase.Listening -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
            val scale = s + app.listener.level * 0.25f
            Box(
                Modifier.size(84.dp).graphicsLayer { scaleX = scale; scaleY = scale }
                    .shadow(8.dp, CircleShape).clip(CircleShape).background(Palette.Grass).border(4.dp, Color.White, CircleShape),
                contentAlignment = Alignment.Center,
            ) { Text("👂", fontSize = 38.sp) }
            Spacer(Modifier.height(6.dp))
            Text(if (en) "Your turn! I'm listening…" else "Zamu yako! Ninakusikiliza…",
                fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = Palette.Grass)
            LiveCaption(app.listener.partial)
            if (app.listener.noisy && app.listener.partial.isBlank()) {
                Text(
                    if (en) "🔇 It's a bit noisy. Move somewhere quieter or hold the phone closer."
                    else "🔇 Kuna kelele kidogo. Nenda mahali patulivu au shika simu karibu zaidi.",
                    fontSize = 14.sp, color = Palette.Orange, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
        Phase.Thinking -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("🤔", fontSize = 34.sp)
            LiveCaption(app.listener.partial)
        }
        Phase.Idle -> {}
    }
}

/** Shows the child's words as they speak, like typing. */
@Composable
fun LiveCaption(text: String) {
    val blink = rememberInfiniteTransition(label = "caret")
    val a by blink.animateFloat(1f, 0f, infiniteRepeatable(tween(500), RepeatMode.Reverse), label = "caretAlpha")
    Row(
        Modifier.padding(top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp))
            .background(Palette.Grape.copy(alpha = 0.10f)).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("💬 ", fontSize = 18.sp)
        Text(
            text.ifBlank { "…" }, fontSize = 20.sp, fontWeight = FontWeight.Bold,
            color = if (text.isBlank()) Palette.Ink.copy(alpha = 0.4f) else Palette.Ink, modifier = Modifier.weight(1f, fill = false),
        )
        Text("▌", fontSize = 20.sp, color = Palette.Grape, modifier = Modifier.alpha(a))
    }
}
