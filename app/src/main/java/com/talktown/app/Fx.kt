package com.talktown.app

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

// ================================================================ The child's colour for the whole app

class ThemeLook(
    val en: String, val sw: String,
    /** How the colour is said inside a Kiswahili sentence. */
    val swPhrase: String,
    /** Words the child might say for this colour. */
    val keys: List<String>,
    val top: Color, val bottom: Color, val accent: Color,
)

object AppTheme {
    /** 0 = every place keeps its own colours. */
    var id by mutableIntStateOf(0)

    val looks = listOf(
        ThemeLook("Rainbow", "Upinde", "", emptyList(), Color(0xFF8ED8FF), Color(0xFFFFF3C4), Color(0xFF8E5CF7)),
        ThemeLook("blue", "bluu", "rangi ya bluu", listOf("blue", "bluu", "buluu", "samawati"), Color(0xFF58B8FF), Color(0xFFE3F4FF), Color(0xFF1E88E5)),
        ThemeLook("green", "kijani", "rangi ya kijani", listOf("green", "kijani"), Color(0xFF6FD98A), Color(0xFFEAFBEF), Color(0xFF2E9E57)),
        ThemeLook("pink", "waridi", "rangi ya waridi", listOf("pink", "waridi", "pinki"), Color(0xFFFF9CC2), Color(0xFFFFEEF5), Color(0xFFE0457F)),
        ThemeLook("purple", "zambarau", "rangi ya zambarau", listOf("purple", "violet", "zambarau"), Color(0xFFB79CFF), Color(0xFFF3EDFF), Color(0xFF7B4FE0)),
        ThemeLook("orange", "machungwa", "rangi ya machungwa", listOf("orange", "machungwa", "chungwa"), Color(0xFFFFB066), Color(0xFFFFF1E0), Color(0xFFF27A1A)),
        ThemeLook("red", "nyekundu", "rangi nyekundu", listOf("red", "nyekundu", "ekundu"), Color(0xFFFF8A80), Color(0xFFFFECEA), Color(0xFFE53935)),
        ThemeLook("yellow", "njano", "rangi ya njano", listOf("yellow", "njano", "manjano"), Color(0xFFFFE066), Color(0xFFFFFBE0), Color(0xFFE0A800)),
    )

    val on: Boolean get() = id != 0
    val look: ThemeLook get() = looks[id.coerceIn(looks.indices)]
    val accent: Color get() = look.accent
}

/** A row of colour dots to choose the app's colour. */
@Composable
fun ThemeDots(app: TalkTownState, modifier: Modifier = Modifier, size: Int = 40, onPick: (Int) -> Unit = {}) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        AppTheme.looks.forEachIndexed { i, look ->
            val sel = AppTheme.id == i
            Box(
                Modifier.size(size.dp).shadow(if (sel) 6.dp else 2.dp, CircleShape).clip(CircleShape)
                    .background(if (i == 0) Brush.sweepGradient(listOf(Color(0xFFFF5C8A), Color(0xFFFFC93C), Color(0xFF3CC46A), Color(0xFF00A6F4), Color(0xFF8E5CF7), Color(0xFFFF5C8A)))
                        else Brush.verticalGradient(listOf(look.top, look.accent)))
                    .border(if (sel) 4.dp else 2.dp, Color.White, CircleShape)
                    .clickable { app.progress.chooseTheme(i); Sfx.play(Sfx.SPARKLE); onPick(i) },
                contentAlignment = Alignment.Center,
            ) { if (sel) Text("✓", color = Color.White, fontSize = (size / 2).sp) }
        }
    }
}

// ================================================================ Little sounds, made by the app itself (no sound files)

object Sfx {
    const val POP = 0
    const val COIN = 1
    const val SPARKLE = 2
    const val CLAP = 3
    const val BOOP = 4
    const val GIGGLE = 5
    const val HELLO = 6
    const val NOTE = 7
    const val WHOOSH = 8
    private const val COUNT = 9
    private const val RATE = 22050
    private var tracks: Array<AudioTrack?> = arrayOfNulls(COUNT)
    private var users = 0

    private fun tone(seconds: Double, f: (Double, Int) -> Double): ShortArray {
        val n = (RATE * seconds).toInt()
        return ShortArray(n) { i ->
            val t = i / RATE.toDouble()
            // A tiny fade at both ends stops clicks.
            val edge = minOf(1.0, i / 40.0, (n - i) / 200.0)
            (f(t, i).coerceIn(-1.0, 1.0) * edge * 30000).toInt().toShort()
        }
    }

    /** One clear bell-like note at [hz] starting at [at] seconds. */
    private fun bell(t: Double, at: Double, hz: Double, fade: Double = 9.0): Double {
        val x = t - at
        if (x < 0) return 0.0
        return (sin(2 * PI * hz * x) * 0.7 + sin(2 * PI * hz * 2 * x) * 0.2) * exp(-x * fade)
    }

    private fun pcm(kind: Int): ShortArray = when (kind) {
        POP -> {
            var phase = 0.0
            tone(0.11) { t, _ ->
                phase += 2 * PI * (150 + 750 * exp(-t * 38)) / RATE
                (sin(phase) * 0.8 + (Math.random() * 2 - 1) * exp(-t * 220) * 0.6) * exp(-t * 34)
            }
        }
        COIN -> tone(0.32) { t, _ -> bell(t, 0.0, 988.0, 14.0) * 0.8 + bell(t, 0.07, 1319.0, 9.0) * 0.8 }
        SPARKLE -> tone(0.7) { t, _ ->
            listOf(784.0, 988.0, 1175.0, 1568.0, 1976.0).mapIndexed { i, hz -> bell(t, i * 0.07, hz, 7.0) }.sum() * 0.45
        }
        CLAP -> tone(0.16) { t, _ ->
            (Math.random() * 2 - 1) * (exp(-t * 45) * 0.9 + exp(-abs(t - 0.012) * 600) * 0.5) + sin(2 * PI * 190 * t) * exp(-t * 30) * 0.4
        }
        BOOP -> {
            var phase = 0.0
            tone(0.16) { t, _ ->
                phase += 2 * PI * (300 + 420 * exp(-t * 18)) / RATE
                sin(phase) * exp(-t * 16) * 0.9
            }
        }
        GIGGLE -> {
            var phase = 0.0
            tone(0.62) { t, _ ->
                // Five quick little "hee" chirps, each a bit lower than the last.
                val k = (t / 0.12).toInt().coerceAtMost(4)
                val x = t - k * 0.12
                phase += 2 * PI * (900 - k * 55 + 500 * x) / RATE
                sin(phase) * exp(-x * 26) * 0.75
            }
        }
        HELLO -> tone(0.55) { t, _ -> bell(t, 0.0, 659.0, 7.0) * 0.7 + bell(t, 0.14, 880.0, 6.0) * 0.7 }
        NOTE -> tone(0.3) { t, _ -> bell(t, 0.0, 523.0, 10.0) * 0.9 }
        else -> {
            var last = 0.0
            tone(0.4) { t, _ ->
                // Soft rushing air: smoothed noise that swells and fades.
                last += ((Math.random() * 2 - 1) - last) * (0.08 + t * 0.9)
                last * sin(PI * t / 0.4) * 1.6
            }
        }
    }

    /** Gets the sounds ready. Call [release] the same number of times when finished. */
    fun load() {
        users++
        if (tracks.any { it != null }) return
        tracks = Array(COUNT) { kind ->
            try {
                val data = pcm(kind)
                AudioTrack.Builder()
                    .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                    .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(RATE).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                    .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(data.size * 2).build().also { it.write(data, 0, data.size) }
            } catch (e: Exception) { null }
        }
    }

    /** Plays a sound. [rate] above 1 makes it higher, below 1 lower. Does nothing if sounds are not loaded. */
    fun play(kind: Int, rate: Float = 1f) {
        val t = tracks.getOrNull(kind) ?: return
        try {
            if (t.playState != AudioTrack.PLAYSTATE_STOPPED) t.stop()
            t.reloadStaticData()
            t.playbackRate = (RATE * rate).toInt().coerceIn(8000, 48000)
            t.play()
        } catch (e: Exception) { }
    }

    fun release() {
        users = (users - 1).coerceAtLeast(0)
        if (users > 0) return
        tracks.forEach { try { it?.release() } catch (e: Exception) { } }
        tracks = arrayOfNulls(COUNT)
    }
}

// ================================================================ Little buzzes

object Haptic {
    private fun vibrator(context: Context): Vibrator? = try {
        if (Build.VERSION.SDK_INT >= 31) (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        else @Suppress("DEPRECATION") (context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator)
    } catch (e: Exception) { null }

    /** One short buzz. */
    fun buzz(context: Context, ms: Long = 30, strong: Boolean = false) {
        try {
            val v = vibrator(context) ?: return
            if (!v.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= 26) v.vibrate(VibrationEffect.createOneShot(ms, if (strong) 255 else VibrationEffect.DEFAULT_AMPLITUDE))
            else @Suppress("DEPRECATION") v.vibrate(ms)
        } catch (e: Exception) { }
    }

    /** Several quick buzzes in a row, like a giggle. */
    fun ripple(context: Context, times: Int = 5) {
        try {
            val v = vibrator(context) ?: return
            if (!v.hasVibrator()) return
            val pattern = LongArray(times * 2) { if (it % 2 == 0) 45L else 28L }.also { it[0] = 0 }
            if (Build.VERSION.SDK_INT >= 26) v.vibrate(VibrationEffect.createWaveform(pattern, -1))
            else @Suppress("DEPRECATION") v.vibrate(pattern, -1)
        } catch (e: Exception) { }
    }
}

// ================================================================ The voice wave

/**
 * A wave that rises with the voice. [mode] 1 = the child is talking (follows the microphone [level]),
 * 2 = the friend is talking, 0 = resting.
 */
@Composable
fun VoiceWave(level: Float, mode: Int, color: Color, modifier: Modifier = Modifier) {
    val bars = 17
    val lv by rememberUpdatedState(level)
    val md by rememberUpdatedState(mode)
    var history by remember { mutableStateOf(List(bars) { 0.04f }) }
    LaunchedEffect(Unit) {
        var tick = 0
        while (true) {
            delay(45)
            tick++
            val next = when (md) {
                // A small wiggle even in silence shows the child that the app is awake and listening.
                1 -> (0.07f + lv * 0.93f + Random.nextFloat() * 0.05f).coerceIn(0f, 1f)
                2 -> 0.18f + 0.6f * abs(sin(tick * 0.9f)) * (0.5f + Random.nextFloat() * 0.5f)
                else -> 0.04f
            }
            history = listOf(next) + history.dropLast(1)
        }
    }
    Canvas(modifier) {
        val gap = size.width / (bars * 2 - 1)
        val mid = size.height / 2
        // The newest sound is in the middle and ripples out to both sides.
        for (i in 0 until bars) {
            val v = history[i]
            val h = size.height * (0.06f + 0.94f * v) * (1f - i * 0.028f)
            val fade = color.copy(alpha = 1f - i * 0.035f)
            for (side in if (i == 0) listOf(0) else listOf(-1, 1)) {
                val x = size.width / 2 + side * i * gap
                drawLine(fade, Offset(x, mid - h / 2), Offset(x, mid + h / 2), strokeWidth = gap * 0.62f, cap = StrokeCap.Round)
            }
        }
    }
}
