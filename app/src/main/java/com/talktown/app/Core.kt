package com.talktown.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.AutomaticGainControl
import android.os.ParcelFileDescriptor
import android.media.audiofx.NoiseSuppressor
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.content.ComponentName
import android.speech.RecognitionListener
import android.speech.RecognitionService
import android.speech.RecognitionSupport
import android.speech.RecognitionSupportCallback
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.media.AudioManager
import androidx.annotation.RequiresApi
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/** Which English the child hears and is expected to say: 0 = British, 1 = American. */
object AccentPref {
    var mode by mutableIntStateOf(0)
    val us: Boolean get() = mode == 1
}

/** How Talk Town sounds in each part of the app: its own voice, pitch and pace. */
enum class VoiceStyle(val pitch: Float, val rate: Float, val slot: Int) {
    Kiko(1.0f, 1.0f, 0),
    Friend(1.45f, 1.06f, 1),
    Teacher(1.0f, 0.97f, 2),
    Storyteller(0.94f, 0.9f, 3),
}

/** The voice in use right now (set by the screen that is open). */
object VoiceNow {
    var style = VoiceStyle.Kiko
    /** Each friend in Friend's Corner sounds a little different. */
    var friendPitch = 1.45f
}

/** The one language the whole app is using right now. */
object AppLang {
    var lang by mutableStateOf(Lang.EN)
}

/** Picks the text for the language the app is using. */
fun tr(en: String, sw: String): String = if (AppLang.lang == Lang.SW) sw else en

/** The languages Talk Town teaches. English follows the British/American choice. */
enum class Lang(val label: String) {
    EN("English"),
    SW("Kiswahili");

    val tag: String get() = if (this == SW) "sw-KE" else if (AccentPref.us) "en-US" else "en-GB"
    val flag: String get() = if (this == SW) "🇰🇪" else if (AccentPref.us) "🇺🇸" else "🇬🇧"
    fun other() = if (this == EN) SW else EN
}

/** Everything the app needs, shared by all screens. */
class TalkTownState(val context: Context) {
    val progress = Progress(context)
    val speaker = Speaker(context).also { it.rate = progress.speechRate }
    val listener = Listener(context)
    val interrupt = VoiceInterrupt(context)
    var update by mutableStateOf<UpdateInfo?>(null)

    init {
        Grader.childName = progress.name
        speaker.preferred = progress.loadVoices()
    }

    fun say(text: String, lang: Lang) = speaker.speak(text, lang)
    fun defaultLang(): Lang = AppLang.lang

    private var beepsMuted = false

    /** Silences the little "ding" some phones play every time listening starts. */
    fun quietBeeps(on: Boolean) {
        if (on == beepsMuted) return
        val am = context.getSystemService(AudioManager::class.java) ?: return
        for (stream in listOf(AudioManager.STREAM_NOTIFICATION, AudioManager.STREAM_SYSTEM)) {
            try { am.adjustStreamVolume(stream, if (on) AudioManager.ADJUST_MUTE else AudioManager.ADJUST_UNMUTE, 0) } catch (_: Exception) {}
        }
        beepsMuted = on
    }
    fun micGranted(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    /** Language tags this child needs for listening and speaking. */
    fun neededTags(): List<String> = listOf(if (AccentPref.us) "en-US" else "en-GB", "sw-KE")

    fun release() {
        quietBeeps(false)
        interrupt.stop()
        speaker.shutdown()
        listener.stop()
    }
}

// ---------------------------------------------------------------- Progress

class Progress(context: Context) {
    private val p = context.getSharedPreferences("talktown", Context.MODE_PRIVATE)

    var onboarded by mutableStateOf(p.getBoolean("onboarded", false))
    var setupDone by mutableStateOf(p.getBoolean("setupDone", false))
    var name by mutableStateOf(p.getString("name", "") ?: "")
    var avatar by mutableStateOf(p.getString("avatar", "🦁") ?: "🦁")
    /** 0 = ages 1–3, 1 = ages 4–6, 2 = ages 7–10 */
    var ageBand by mutableIntStateOf(p.getInt("age", 1))
    /** 0 = English, 1 = Kiswahili (one language at a time) */
    var focus: Int
        get() = if (AppLang.lang == Lang.SW) 1 else 0
        set(v) { AppLang.lang = if (v == 1) Lang.SW else Lang.EN }
    var speechRate by mutableFloatStateOf(p.getFloat("rate", 0.95f))
    /** Let the child talk over Kiko to answer. */
    var bargeIn by mutableStateOf(p.getBoolean("bargeIn2", false))
    /** Show tap-answer buttons. When off, the child answers with their voice. */
    var answerButtons by mutableStateOf(p.getBoolean("answerButtons", true))
    var accent: Int
        get() = AccentPref.mode
        set(v) { AccentPref.mode = v }

    init {
        AccentPref.mode = if (p.getInt("accent", 0) == 1) 1 else 0
        AppLang.lang = if (p.getInt("focus", 0) == 1) Lang.SW else Lang.EN
        AppTheme.id = p.getInt("theme", 0).coerceIn(AppTheme.looks.indices)
    }

    /** Paints the whole app in the child's colour (0 = every place keeps its own colours). */
    fun chooseTheme(i: Int) {
        AppTheme.id = i.coerceIn(AppTheme.looks.indices)
        p.edit().putInt("theme", AppTheme.id).apply()
    }

    fun loadVoices(): MutableMap<String, String> {
        val m = mutableMapOf<String, String>()
        for (tag in listOf("en-GB", "en-US", "sw-KE")) {
            p.getString("voice_$tag", null)?.let { m[tag] = it }
            for (st in VoiceStyle.values()) p.getString("voice_${st.name}|$tag", null)?.let { m["${st.name}|$tag"] = it }
        }
        return m
    }

    fun saveVoice(tag: String, name: String?) {
        p.edit().apply { if (name == null) remove("voice_$tag") else putString("voice_$tag", name) }.apply()
    }

    /** The child's age in years (1–10). */
    var age by mutableIntStateOf(p.getInt("ageYears", listOf(2, 5, 8)[p.getInt("age", 1).coerceIn(0, 2)]))
        private set

    fun chooseAge(years: Int) {
        age = years.coerceIn(1, 10)
        ageBand = when { age <= 3 -> 0; age <= 6 -> 1; else -> 2 }
        p.edit().putInt("ageYears", age).putInt("age", ageBand).apply()
    }

    /** Things the child has told Kiko (favourite colour, fruit, feeling…), used to personalise answers. */
    var facts by mutableStateOf(
        listOf("name", "colour", "fruit", "feeling", "loves", "animal").mapNotNull { k -> p.getString("fact_$k", null)?.let { k to it } }.toMap()
    )
        private set

    fun fact(key: String): String? = facts[key]
    fun setFact(key: String, value: String) {
        facts = facts + (key to value)
        p.edit().putString("fact_$key", value).apply()
    }
    fun clearFacts() {
        facts.keys.forEach { p.edit().remove("fact_$it").apply() }
        facts = emptyMap()
    }

    /** Highest maths level the child has opened (0 = only the first). */
    var mathUnlocked by mutableIntStateOf(p.getInt("mathUnlocked", 0))
        private set
    fun unlockMath(level: Int) {
        if (level > mathUnlocked) { mathUnlocked = level; p.edit().putInt("mathUnlocked", level).apply() }
    }

    var stars by mutableIntStateOf(p.getInt("stars", 0))
        private set
    var streak by mutableIntStateOf(p.getInt("streak", 0))
        private set
    var learned by mutableStateOf(p.getStringSet("learned", emptySet())?.toSet() ?: emptySet())
        private set
    var quizzes by mutableIntStateOf(p.getInt("quizzes", 0))
        private set
    var quizPercentTotal by mutableIntStateOf(p.getInt("quizPct", 0))
        private set
    var talks by mutableIntStateOf(p.getInt("talks", 0))
        private set
    var storiesRead by mutableIntStateOf(p.getInt("stories", 0))
        private set
    var gamesPlayed by mutableIntStateOf(p.getInt("games", 0))
        private set
    private var giftDay by mutableStateOf(p.getString("giftDay", "") ?: "")
    private var lastDay = p.getString("lastDay", "") ?: ""

    val giftAvailable: Boolean get() = giftDay != today()
    val stickers: Int get() = stars / 10

    fun saveProfile() {
        Grader.childName = name
        p.edit().putBoolean("onboarded", onboarded).putBoolean("setupDone", setupDone)
            .putString("name", name).putString("avatar", avatar)
            .putInt("age", ageBand).putInt("focus", focus).putFloat("rate", speechRate)
            .putBoolean("bargeIn2", bargeIn).putBoolean("answerButtons", answerButtons).putInt("accent", accent).apply()
    }

    fun addStars(n: Int) {
        if (n <= 0) return
        stars += n
        p.edit().putInt("stars", stars).apply()
    }

    fun learn(id: String) {
        if (id in learned) return
        learned = learned + id
        p.edit().putStringSet("learned", learned).apply()
    }

    fun recordQuiz(percent: Int) {
        quizzes += 1; quizPercentTotal += percent
        p.edit().putInt("quizzes", quizzes).putInt("quizPct", quizPercentTotal).apply()
    }

    fun recordTalk() { talks += 1; p.edit().putInt("talks", talks).apply() }
    fun recordStory() { storiesRead += 1; p.edit().putInt("stories", storiesRead).apply() }
    fun recordGame() { gamesPlayed += 1; p.edit().putInt("games", gamesPlayed).apply() }

    fun openGift(): Int {
        giftDay = today()
        p.edit().putString("giftDay", giftDay).apply()
        val bonus = 3 + (streak.coerceAtMost(7) / 2)
        addStars(bonus)
        return bonus
    }

    fun registerVisit() {
        val t = today()
        if (lastDay == t) return
        streak = if (lastDay == yesterday()) streak + 1 else 1
        lastDay = t
        p.edit().putInt("streak", streak).putString("lastDay", lastDay).apply()
    }

    fun resetAll() {
        p.edit().clear().apply()
        onboarded = false; setupDone = false; name = ""; avatar = "🦁"; ageBand = 1; focus = 0; speechRate = 0.95f
        bargeIn = false; answerButtons = true; accent = 0; age = 5; facts = emptyMap(); mathUnlocked = 0
        stars = 0; streak = 0; learned = emptySet(); quizzes = 0; quizPercentTotal = 0
        talks = 0; storiesRead = 0; gamesPlayed = 0; giftDay = ""; lastDay = ""
    }

    private fun fmt(d: Date) = SimpleDateFormat("yyyyMMdd", Locale.US).format(d)
    fun today(): String = fmt(Date())
    private fun yesterday(): String = fmt(Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }.time)
}

// ---------------------------------------------------------------- Speaking (text to speech, offline voices)

class Speaker(context: Context) : TextToSpeech.OnInitListener {
    private val appContext = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    /** Voice chosen by the grown-up for each language tag. */
    var preferred: MutableMap<String, String> = mutableMapOf()
    private var tts: TextToSpeech? = TextToSpeech(context.applicationContext, this)
    private val callbacks = ConcurrentHashMap<String, (Boolean) -> Unit>()
    private var counter = 0
    private val clips = Clips(appContext)
    /** Lines the phone's voice has been given and not finished. */
    private val ttsLive = mutableSetOf<String>()
    /** Lines waiting their turn while a clip plays, or a clip waiting for the phone's voice. */
    private val waiting = ArrayDeque<Waiting>()
    private class Waiting(val onDone: ((Boolean) -> Unit)?, val go: () -> Unit)
    /** Counts clip lines, so a line that was stopped cannot finish later. */
    private var clipLine = 0
    private var clipPlaying = false
    private var clipDone: ((Boolean) -> Unit)? = null
    private val british = Locale.UK
    private val american = Locale.US
    private val swahili = Locale("sw", "KE")
    private val swahiliPlain = Locale("sw")

    var ready by mutableStateOf(false)
        private set
    var speaking by mutableStateOf(false)
        private set
    var englishOk by mutableStateOf(false)
        private set
    var americanOk by mutableStateOf(false)
        private set
    var swahiliOk by mutableStateOf(false)
        private set
    var rate = 0.95f
    /** Where in the sentence the voice is right now (character position), or -1 if this voice does not report it. */
    var wordStart by mutableIntStateOf(-1)
        private set
    /** When the sentence being spoken began (uptime in milliseconds). */
    var startedAt by mutableLongStateOf(0L)
        private set

    override fun onInit(status: Int) {
        val t = tts ?: return
        if (status != TextToSpeech.SUCCESS) return
        t.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) { main.post { speaking = true; wordStart = -1; startedAt = SystemClock.uptimeMillis() } }
            override fun onRangeStart(utteranceId: String?, start: Int, end: Int, frame: Int) { main.post { wordStart = start } }
            override fun onDone(utteranceId: String?) { finish(utteranceId, false) }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) { finish(utteranceId, false) }
            override fun onError(utteranceId: String?, errorCode: Int) { finish(utteranceId, false) }
            override fun onStop(utteranceId: String?, interrupted: Boolean) { finish(utteranceId, true) }
        })
        refresh()
        ready = true
    }

    private fun finish(id: String?, interrupted: Boolean) {
        main.post {
            val cb = if (id != null) callbacks.remove(id) else null
            if (id != null) ttsLive.remove(id)
            if (callbacks.isEmpty() && !clipPlaying) speaking = false
            cb?.invoke(interrupted)
            nextWaiting()
        }
    }

    /** Re-checks which voices are installed (e.g. after the grown-up downloads one). */
    fun refresh() {
        val t = tts ?: return
        englishOk = hasVoice(t, british)
        americanOk = hasVoice(t, american)
        swahiliOk = hasVoice(t, swahili) || hasVoice(t, swahiliPlain)
    }

    private fun hasVoice(t: TextToSpeech, loc: Locale): Boolean {
        val voices = try { t.voices } catch (e: Exception) { null }
        if (voices.isNullOrEmpty()) return t.isLanguageAvailable(loc) >= TextToSpeech.LANG_AVAILABLE
        return voices.any { v ->
            v.locale.language == loc.language &&
                (loc.country.isEmpty() || v.locale.country == loc.country) &&
                !v.isNetworkConnectionRequired &&
                v.features?.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) != true
        } || (t.isLanguageAvailable(loc) >= TextToSpeech.LANG_COUNTRY_AVAILABLE && loc.country.isNotEmpty() &&
            voices.none { it.locale.language == loc.language })
    }

    /** Voices for a language, the most natural first (online voices included). */
    fun voicesFor(tag: String): List<Voice> {
        val t = tts ?: return emptyList()
        val lang = tag.substringBefore('-')
        val country = tag.substringAfter('-', "")
        val all = try { t.voices } catch (e: Exception) { null } ?: return emptyList()
        return all.filter { v ->
            v.locale.language == lang &&
                (lang == "sw" || v.locale.country.equals(country, ignoreCase = true)) &&
                v.features?.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) != true
        }.sortedWith(
            compareByDescending<Voice> { it.quality }
                .thenByDescending { it.isNetworkConnectionRequired }
                .thenBy { it.latency }
                .thenBy { it.name }
        )
    }

    /** Picks the most human-sounding voice: an online voice when connected, otherwise the best offline one. */
    private fun pickVoice(tag: String, style: VoiceStyle = VoiceStyle.Kiko): Voice? {
        val usable = usableVoices(tag)
        preferred["${style.name}|$tag"]?.let { name -> usable.firstOrNull { it.name == name }?.let { return it } }
        val kiko = preferred[tag]?.let { name -> usable.firstOrNull { it.name == name } }
            ?: usable.firstOrNull { it.isNetworkConnectionRequired } ?: usable.firstOrNull()
        if (style.slot == 0 || kiko == null) return kiko
        // Other parts of the app get a different voice of the same quality, when the phone has one.
        val others = usable.filter { it.name != kiko.name && it.quality >= kiko.quality && it.isNetworkConnectionRequired == kiko.isNetworkConnectionRequired }
        return if (others.isEmpty()) kiko else others[(style.slot - 1) % others.size]
    }

    /** Voices that can be used right now (online ones only when connected). */
    fun usableVoices(tag: String): List<Voice> {
        val online = Updater.isOnline(appContext)
        return voicesFor(tag).filter { online || !it.isNetworkConnectionRequired }
    }

    /** The name of the voice a part of the app is using, to show which one is picked. */
    fun voiceNameFor(tag: String, style: VoiceStyle): String? = pickVoice(tag, style)?.name

    /** Speaks with one particular voice (used to preview voices). */
    fun preview(text: String, voice: Voice) {
        val t = tts ?: return
        stopClips()
        t.voice = voice
        t.setSpeechRate(rate)
        t.setPitch(1.0f)
        t.speak(text, TextToSpeech.QUEUE_FLUSH, null, "preview" + (counter++))
    }

    /** True when Kiko has his own recorded voice for a language. */
    fun hasClips(tag: String): Boolean = clips.has(tag)

    /** Recorded clips for [text], unless the grown-up has chosen one of the phone's voices instead. */
    private fun clipsFor(text: String, tag: String, style: VoiceStyle): List<String>? =
        if (preferred[tag] != null || preferred["${style.name}|$tag"] != null) null else clips.find(text, tag)

    private fun nextWaiting() {
        if (!clipPlaying && ttsLive.isEmpty()) waiting.removeFirstOrNull()?.go?.invoke()
    }

    /** Stops the clips and everything waiting behind them. */
    private fun stopClips() {
        val cut = listOfNotNull(clipDone) + waiting.mapNotNull { it.onDone }
        clipLine++
        clipDone = null
        waiting.clear()
        if (clipPlaying) { clipPlaying = false; clips.stop(); speaking = false }
        cut.forEach { cb -> main.post { cb(true) } }
    }

    private fun playClips(files: List<String>, speed: Float, pitch: Float, onDone: ((Boolean) -> Unit)?, fallback: () -> Unit) {
        val line = ++clipLine
        clipDone = onDone
        clipPlaying = true
        wordStart = -1
        startedAt = SystemClock.uptimeMillis()
        speaking = true
        clips.play(files, speed, pitch) { ok ->
            // Posted, so the caller always gets its answer after speak() has returned.
            main.post {
                if (line == clipLine) {
                    clipDone = null
                    clipPlaying = false
                    speaking = false
                    if (ok) { onDone?.invoke(false); nextWaiting() } else fallback()
                }
            }
        }
    }

    /**
     * Speaks [text]. [us] forces the American (true) or British (false) voice for English.
     * [onDone] is called on the main thread when speech ends; its argument is true if it was cut off.
     */
    fun speak(text: String, lang: Lang, queue: Boolean = false, us: Boolean? = null, pitch: Float? = null, onDone: ((Boolean) -> Unit)? = null) {
        if (!queue) stopClips()
        val style = VoiceNow.style
        val tag = when { lang == Lang.SW -> "sw-KE"; us ?: AccentPref.us -> "en-US"; else -> "en-GB" }
        val tone = pitch ?: if (style == VoiceStyle.Friend) VoiceNow.friendPitch else style.pitch
        val files = clipsFor(text, tag, style)
        val phone = { speakWithPhone(text, lang, queue, us, tone, style, tag, onDone) }
        val clip = { if (files != null) playClips(files, rate * style.rate, tone, onDone, phone) }
        val clipBusy = clipPlaying || waiting.isNotEmpty()
        when {
            queue && (clipBusy || (files != null && ttsLive.isNotEmpty())) -> waiting.addLast(Waiting(onDone, if (files != null) clip else phone))
            files != null -> { ttsLive.clear(); tts?.stop(); clip() }
            else -> phone()
        }
    }

    /** Speaks with the phone's own voice, for lines that change (the child's name, sums) and languages without clips. */
    private fun speakWithPhone(
        text: String, lang: Lang, queue: Boolean, us: Boolean?, tone: Float, style: VoiceStyle, tag: String, onDone: ((Boolean) -> Unit)?,
    ) {
        val t = tts
        if (t == null || !ready) { if (onDone != null) main.postDelayed({ onDone(false) }, 600); return }
        val wantUs = us ?: AccentPref.us
        val voice = pickVoice(tag, style) ?: if (lang == Lang.SW) pickVoice(if (wantUs) "en-US" else "en-GB", style) else null
        if (voice != null) {
            t.voice = voice
        } else {
            t.language = when {
                lang == Lang.SW && t.isLanguageAvailable(swahili) >= TextToSpeech.LANG_AVAILABLE -> swahili
                lang == Lang.SW && t.isLanguageAvailable(swahiliPlain) >= TextToSpeech.LANG_AVAILABLE -> swahiliPlain
                wantUs -> american
                else -> british
            }
        }
        t.setSpeechRate(rate * style.rate)
        t.setPitch(tone)
        val clean = text.replace(Regex("[\\p{So}\\p{Cn}\\uFE0F\\u200D]"), " ").replace("_____", ", blank, ")
        val id = "tt" + (counter++)
        wordStart = -1
        if (onDone != null) callbacks[id] = onDone
        if (!queue) ttsLive.clear()
        ttsLive += id
        val result = t.speak(clean, if (queue) TextToSpeech.QUEUE_ADD else TextToSpeech.QUEUE_FLUSH, null, id)
        if (result == TextToSpeech.ERROR) {
            callbacks.remove(id)
            ttsLive.remove(id)
            if (onDone != null) main.post { onDone(false) }
        }
    }

    fun stop() {
        stopClips()
        ttsLive.clear()
        tts?.stop()
    }

    fun shutdown() {
        stopClips()
        tts?.shutdown()
        tts = null
    }
}

// ---------------------------------------------------------------- Listening (speech recognition)

enum class ListenFail { NoSpeech, NoLanguage, NoPermission, Other }

/** Offline listening status for one language. */
enum class OfflineState { Installed, Downloading, CanDownload, NotOffered, Unknown }

class Listener(private val context: Context) {
    private val main = Handler(Looper.getMainLooper())
    val available: Boolean = SpeechRecognizer.isRecognitionAvailable(context)

    var listening by mutableStateOf(false)
        private set
    var level by mutableFloatStateOf(0f)
        private set
    /** What the child is saying right now, word by word (live captions). */
    var partial by mutableStateOf("")
        private set
    /** True when the last tries heard sound but no words: the room is probably noisy. */
    var noisy by mutableStateOf(false)
        private set
    /** Offline status per language tag (only known on Android 13+). */
    var offline by mutableStateOf<Map<String, OfflineState>>(emptyMap())
        private set
    private var recognizer: SpeechRecognizer? = null
    private val prefs = context.getSharedPreferences("talktown", Context.MODE_PRIVATE)

    /** Quiet-voice boost: Talk Town records the microphone itself, makes soft voices louder, and hands that to the speech service (Android 13+). */
    var boost by mutableStateOf(prefs.getBoolean("voiceBoost", false))
        private set
    fun chooseBoost(on: Boolean) { boost = on; boostBroken = false; boostStrikes = 0; prefs.edit().putBoolean("voiceBoost", on).apply() }
    val boostSupported: Boolean get() = Build.VERSION.SDK_INT >= 33
    /** True if the phone's speech service would not take the boosted sound, so normal listening is being used. */
    var boostBroken by mutableStateOf(false)
        private set
    private var boostStrikes = 0
    private var boostMic: BoostedMic? = null

    /** Wait longer through pauses, for a child who is counting out loud before answering. */
    var patient = false
    /** Told each time more words are heard, while the child is still talking. */
    var onPartial: ((String) -> Unit)? = null

    /** True when the child was already talking as the mic opened (their first words were probably missed). */
    var startedEarly = false
        private set

    /** Step-by-step record of what the speech service did (shown in the Mic test). */
    var log by mutableStateOf<List<String>>(emptyList())
        private set
    private fun note(line: String) { log = (log + line).takeLast(40) }
    fun clearLog() { log = emptyList() }

    /** Speech services installed on this phone: component and display name. */
    fun services(): List<Pair<ComponentName, String>> = try {
        val pm = context.packageManager
        pm.queryIntentServices(Intent(RecognitionService.SERVICE_INTERFACE), 0).map {
            ComponentName(it.serviceInfo.packageName, it.serviceInfo.name) to
                "${it.loadLabel(pm)} (${it.serviceInfo.packageName})"
        }
    } catch (e: Exception) { emptyList() }

    /** Service chosen by the grown-up (flattened component), or null for automatic. */
    var chosenService by mutableStateOf(prefs.getString("recService", null))
        private set
    fun chooseService(c: ComponentName?) {
        chosenService = c?.flattenToString()
        prefs.edit().apply { if (c == null) remove("recService") else putString("recService", c.flattenToString()) }.apply()
    }

    /** The service that will be used: the chosen one, else Google's (the one other apps use), else the phone default. */
    fun activeService(): ComponentName? {
        val all = services().map { it.first }
        chosenService?.let { want -> all.firstOrNull { it.flattenToString() == want }?.let { return it } }
        for (pkg in listOf("com.google.android.googlequicksearchbox", "com.google.android.tts", "com.google.android.as"))
            all.firstOrNull { it.packageName == pkg }?.let { return it }
        return null
    }

    fun listen(lang: Lang, ok: (List<String>) -> Unit, fail: (ListenFail, String) -> Unit) {
        if (!available) {
            fail(ListenFail.NoLanguage, "Listening isn't available on this device, so let's tap the answers instead!")
            return
        }
        val state = offline[lang.tag]
        val online = Updater.isOnline(context)
        // Online listening is the most accurate (especially for children), so use it whenever there is internet.
        val preferOffline = !online
        note("Start ${lang.tag} • ${if (online) "online" else "offline"} • pack: ${state ?: "?"} • service: ${activeService()?.packageName ?: "phone default"}")
        start(lang, preferOffline, retried = false, ok = ok, fail = fail)
    }

    private fun start(lang: Lang, preferOffline: Boolean, retried: Boolean, ok: (List<String>) -> Unit, fail: (ListenFail, String) -> Unit) {
        stop()
        val r = try {
            val svc = activeService()
            if (svc != null) SpeechRecognizer.createSpeechRecognizer(context, svc) else SpeechRecognizer.createSpeechRecognizer(context)
        } catch (e: Exception) { note("Could not create recogniser: ${e.message}"); null }
        if (r == null) { fail(ListenFail.Other, "Oops! Let's try that again."); return }
        recognizer = r
        var lastPartial = ""
        var readyAt = 0L
        startedEarly = false
        var loudFrames = 0
        var frames = 0
        var boosted = false
        partial = ""
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { listening = true; readyAt = SystemClock.uptimeMillis(); note("Mic open") }
            override fun onBeginningOfSpeech() {
                // Voice the instant the mic opens means the child was already talking, so the start was missed.
                startedEarly = readyAt > 0 && SystemClock.uptimeMillis() - readyAt < 300
                note(if (startedEarly) "Voice detected (child started early)" else "Voice detected")
            }
            override fun onRmsChanged(rmsdB: Float) {
                if (!boosted) level = ((rmsdB + 2f) / 10f).coerceIn(0f, 1f)
                frames++
                if (rmsdB > 6f) loudFrames++
            }
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { level = 0f; note("Voice ended") }
            override fun onError(error: Int) {
                listening = false
                level = 0f
                note("Error $error (${errorName(error)}) • loud frames $loudFrames/$frames • partial \"$lastPartial\"")
                val languageProblem = error == SpeechRecognizer.ERROR_NETWORK || error == SpeechRecognizer.ERROR_NETWORK_TIMEOUT ||
                    error == SpeechRecognizer.ERROR_SERVER || error == 12 || error == 13
                val quietKind = error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT
                if (boosted) {
                    val voiced = boostMic?.voiced ?: 0
                    boostMic?.stop(); boostMic = null
                    if (!quietKind && !languageProblem && error != SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                        // The speech service would not take our louder sound: go back to normal listening straight away.
                        boostBroken = true
                        note("Quiet-voice boost is not supported by this speech service: using normal listening")
                        main.post { start(lang, preferOffline, retried, ok, fail) }
                        return
                    }
                    if (quietKind && voiced > 12 && lastPartial.isBlank() && ++boostStrikes >= 2) {
                        boostBroken = true
                        note("Quiet-voice boost heard a voice but the speech service did not: using normal listening")
                    }
                }
                if (languageProblem && !retried) {
                    val online = Updater.isOnline(context)
                    // Try the other way once: online if the offline pack is missing, offline if the network failed.
                    if (preferOffline && online || !preferOffline) {
                        main.post { start(lang, !preferOffline, retried = true, ok = ok, fail = fail) }
                        return
                    }
                }
                val silentKind = error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT
                if (silentKind) noisy = frames > 20 && loudFrames * 3 > frames && lastPartial.isBlank()
                // Soft voices often give a partial guess and then "no match": use the guess.
                if (silentKind && lastPartial.isNotBlank() && !Coach.isNoise(lastPartial)) {
                    val guess = lastPartial
                    main.post { ok(listOf(guess)) }
                    return
                }
                val kind = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> ListenFail.NoSpeech
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> ListenFail.NoPermission
                    else -> if (languageProblem) ListenFail.NoLanguage else ListenFail.Other
                }
                main.post { fail(kind, message(kind)) }
            }
            override fun onResults(results: Bundle?) {
                listening = false
                level = 0f
                if (boosted) { boostMic?.stop(); boostMic = null; boostStrikes = 0 }
                val raw = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION) ?: arrayListOf()
                val scores = results?.getFloatArray(SpeechRecognizer.CONFIDENCE_SCORES)
                note("Result: " + raw.mapIndexed { i, h -> "\"$h\"" + (scores?.getOrNull(i)?.let { " %.2f".format(it) } ?: "") }.joinToString(", ").ifEmpty { "(empty)" })
                // Drop background noise: results that are only filler sounds.
                val heard = raw.filter { h -> h.isNotBlank() && !Coach.isNoise(h) }.ifEmpty { if (lastPartial.isNotBlank() && !Coach.isNoise(lastPartial)) listOf(lastPartial) else emptyList() }
                if (heard.isNotEmpty()) { noisy = false; partial = heard.first() }
                main.post { if (heard.isEmpty()) fail(ListenFail.NoSpeech, message(ListenFail.NoSpeech)) else ok(heard) }
            }
            override fun onPartialResults(partialResults: Bundle?) {
                partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull { it.isNotBlank() }?.let {
                    lastPartial = it
                    if (!Coach.isNoise(it)) partial = it
                    onPartial?.invoke(it)
                }
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang.tag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, lang.tag)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, preferOffline)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            // Children pause and speak slowly: wait longer before deciding they have finished.
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, if (patient) 4000L else 1800L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, if (patient) 3500L else 1500L)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
            putExtra(RecognizerIntent.EXTRA_CONFIDENCE_SCORES, true)
        }
        if (boost && !boostBroken && Build.VERSION.SDK_INT >= 33) {
            val mic = BoostedMic { lv -> main.post { if (recognizer === r) level = lv } }
            val pipe = mic.start()
            if (pipe != null) {
                boostMic = mic
                boosted = true
                intent.putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE, pipe)
                intent.putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_CHANNEL_COUNT, 1)
                intent.putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_ENCODING, AudioFormat.ENCODING_PCM_16BIT)
                intent.putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_SAMPLING_RATE, BoostedMic.RATE)
                note("Quiet-voice boost on")
            } else note("Quiet-voice boost could not open the microphone: using normal listening")
        }
        listening = true
        try {
            r.startListening(intent)
        } catch (e: Exception) {
            listening = false
            fail(ListenFail.Other, message(ListenFail.Other))
        }
    }

    fun stop() {
        boostMic?.stop(); boostMic = null
        try { recognizer?.destroy() } catch (_: Exception) {}
        recognizer = null
        listening = false
        level = 0f
    }

    private fun errorName(e: Int) = when (e) {
        1 -> "network timeout"; 2 -> "network"; 3 -> "audio / mic busy"; 4 -> "server"; 5 -> "client"
        6 -> "no speech heard"; 7 -> "no match"; 8 -> "recogniser busy"; 9 -> "no mic permission"
        10 -> "too many requests"; 11 -> "server disconnected"; 12 -> "language not supported"
        13 -> "language pack not downloaded"; else -> "unknown"
    }

    fun message(kind: ListenFail): String = when (kind) {
        ListenFail.NoSpeech -> tr("I didn't hear you. Try again!", "Sikukusikia. Jaribu tena!")
        ListenFail.NoLanguage -> tr("Listening for this language isn't ready on this phone yet, so let's tap the answers. A grown-up can fix this in Grown-ups' Corner → Language setup.",
            "Kusikiliza kwa lugha hii bado hakujawa tayari kwenye simu hii, kwa hiyo tugusa majibu. Mtu mzima anaweza kurekebisha kwenye Kona ya Wazazi → Mpangilio wa lugha.")
        ListenFail.NoPermission -> tr("Ask a grown-up to allow the microphone so I can hear you!", "Mwombe mtu mzima aruhusu maikrofoni ili nikusikie!")
        ListenFail.Other -> tr("Oops! Let's try that again.", "Lo! Tujaribu tena.")
    }

    /** Checks which offline listening packs are installed (Android 13+). */
    fun refreshOffline(tags: List<String>) {
        if (Build.VERSION.SDK_INT >= 33) {
            Api33Speech.check(context, tags) { result -> offline = result }
        } else {
            offline = tags.associateWith { OfflineState.Unknown }
        }
    }

    /** Asks Android to download the offline listening pack for [tag] (Android 13+). */
    fun downloadOffline(tag: String): Boolean =
        if (Build.VERSION.SDK_INT >= 33) Api33Speech.download(context, tag) else false
}

/**
 * Records the microphone, turns soft voices up (and loud ones down), and writes the result into a pipe
 * that the speech service reads instead of the microphone.
 */
private class BoostedMic(private val onLevel: (Float) -> Unit) {
    companion object { const val RATE = 16000 }
    @Volatile private var running = false
    private var readSide: ParcelFileDescriptor? = null
    /** How many moments of clear voice were heard. */
    @Volatile var voiced = 0
        private set

    fun start(): ParcelFileDescriptor? {
        try {
            val min = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
            if (min <= 0) return null
            val rec = AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(min * 4, 6400))
            if (rec.state != AudioRecord.STATE_INITIALIZED) { rec.release(); return null }
            try { if (NoiseSuppressor.isAvailable()) NoiseSuppressor.create(rec.audioSessionId)?.enabled = true } catch (_: Exception) {}
            try { if (AutomaticGainControl.isAvailable()) AutomaticGainControl.create(rec.audioSessionId)?.enabled = true } catch (_: Exception) {}
            val pipe = ParcelFileDescriptor.createPipe()
            val out = ParcelFileDescriptor.AutoCloseOutputStream(pipe[1])
            rec.startRecording()
            if (rec.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                rec.release(); out.close(); pipe[0].close(); return null
            }
            running = true
            readSide = pipe[0]
            Thread {
                val buf = ShortArray(800)   // 50 ms
                val bytes = ByteArray(buf.size * 2)
                var gain = 3f
                try {
                    while (running) {
                        val n = rec.read(buf, 0, buf.size)
                        if (n <= 0) break
                        var peak = 1
                        for (i in 0 until n) { val a = if (buf[i] < 0) -buf[i] else buf[i].toInt(); if (a > peak) peak = a }
                        if (peak > 900) voiced++
                        // Aim for a strong, clear level. Leave the quiet background alone so hiss is not turned up.
                        val want = if (peak < 260) gain else (22000f / peak).coerceIn(1f, 8f)
                        gain += (want - gain) * (if (want < gain) 0.6f else 0.1f)
                        for (i in 0 until n) {
                            val v = (buf[i] * gain).toInt().coerceIn(-32767, 32767)
                            bytes[2 * i] = v.toByte()
                            bytes[2 * i + 1] = (v shr 8).toByte()
                        }
                        out.write(bytes, 0, n * 2)
                        onLevel((peak * gain / 26000f).coerceIn(0f, 1f))
                    }
                } catch (_: Exception) {
                } finally {
                    try { out.close() } catch (_: Exception) {}
                    try { rec.stop() } catch (_: Exception) {}
                    try { rec.release() } catch (_: Exception) {}
                }
            }.start()
            return pipe[0]
        } catch (e: Exception) {
            return null
        }
    }

    fun stop() {
        running = false
        try { readSide?.close() } catch (_: Exception) {}
        readSide = null
    }
}

@RequiresApi(33)
private object Api33Speech {
    private val main = Handler(Looper.getMainLooper())

    private fun matches(lang: String, tag: String): Boolean {
        val a = lang.replace('_', '-').lowercase(Locale.ROOT)
        val b = tag.lowercase(Locale.ROOT)
        return a == b || (b.startsWith("sw") && a.startsWith("sw"))
    }

    fun check(context: Context, tags: List<String>, done: (Map<String, OfflineState>) -> Unit) {
        if (!SpeechRecognizer.isOnDeviceRecognitionAvailable(context)) {
            done(tags.associateWith { OfflineState.NotOffered }); return
        }
        val r = try { SpeechRecognizer.createOnDeviceSpeechRecognizer(context) } catch (e: Exception) { null }
        if (r == null) { done(tags.associateWith { OfflineState.Unknown }); return }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        try {
            r.checkRecognitionSupport(intent, context.mainExecutor, object : RecognitionSupportCallback {
                override fun onSupportResult(s: RecognitionSupport) {
                    done(tags.associateWith { tag ->
                        when {
                            s.installedOnDeviceLanguages.any { matches(it, tag) } -> OfflineState.Installed
                            s.pendingOnDeviceLanguages.any { matches(it, tag) } -> OfflineState.Downloading
                            s.supportedOnDeviceLanguages.any { matches(it, tag) } -> OfflineState.CanDownload
                            else -> OfflineState.NotOffered
                        }
                    })
                    r.destroy()
                }
                override fun onError(error: Int) {
                    done(tags.associateWith { OfflineState.Unknown })
                    r.destroy()
                }
            })
        } catch (e: Exception) {
            done(tags.associateWith { OfflineState.Unknown })
            r.destroy()
        }
    }

    fun download(context: Context, tag: String): Boolean {
        if (!SpeechRecognizer.isOnDeviceRecognitionAvailable(context)) return false
        return try {
            val r = SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            r.triggerModelDownload(
                Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE, tag)
            )
            main.postDelayed({ try { r.destroy() } catch (_: Exception) {} }, 5000)
            true
        } catch (e: Exception) {
            false
        }
    }
}

// ---------------------------------------------------------------- Interruption: notice when the child starts talking over Kiko

class VoiceInterrupt(private val context: Context) {
    private val main = Handler(Looper.getMainLooper())
    @Volatile private var running = false
    private var thread: Thread? = null
    private var record: AudioRecord? = null
    val active: Boolean get() = record != null

    fun start(onVoice: () -> Unit) {
        stop()
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) return
        val rate = 16000
        val min = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        if (min <= 0) return
        val rec = try {
            AudioRecord(MediaRecorder.AudioSource.VOICE_COMMUNICATION, rate, AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT, maxOf(min, rate / 2))
        } catch (e: Exception) { return }
        if (rec.state != AudioRecord.STATE_INITIALIZED) { rec.release(); return }
        // Echo cancelling stops Kiko's own voice from counting as the child talking.
        try { if (AcousticEchoCanceler.isAvailable()) AcousticEchoCanceler.create(rec.audioSessionId)?.enabled = true } catch (_: Exception) {}
        try { if (NoiseSuppressor.isAvailable()) NoiseSuppressor.create(rec.audioSessionId)?.enabled = true } catch (_: Exception) {}
        try { rec.startRecording() } catch (e: Exception) { rec.release(); return }
        record = rec
        running = true
        thread = Thread {
            val frame = ShortArray(rate / 50) // 20 ms
            val history = ArrayDeque<Float>()
            var loud = 0
            var frames = 0
            while (running) {
                val n = try { rec.read(frame, 0, frame.size) } catch (e: Exception) { -1 }
                if (n <= 0) { if (!running) break; continue }
                var sum = 0.0
                for (i in 0 until n) { val v = frame[i].toDouble(); sum += v * v }
                val db = (20.0 * Math.log10(Math.sqrt(sum / n) / 32768.0 + 1e-9)).toFloat()
                frames++
                if (frames < 30) { history.addLast(db); continue } // learn how loud Kiko's echo is (~0.6 s)
                val sorted = history.sorted()
                val base = sorted[(sorted.size * 9) / 10]
                if (db > -50f && db > base + 7f) { // sensitive enough for soft children's voices
                    loud++
                } else {
                    loud = 0
                    history.addLast(db)
                    if (history.size > 80) history.removeFirst()
                }
                if (loud >= 5) { // ~100 ms of voice above Kiko's own level
                    running = false
                    main.post(onVoice)
                    break
                }
            }
        }.apply { isDaemon = true; start() }
    }

    fun stop() {
        running = false
        try { thread?.join(300) } catch (_: Exception) {}
        thread = null
        record?.let {
            try { it.stop() } catch (_: Exception) {}
            try { it.release() } catch (_: Exception) {}
        }
        record = null
    }
}

// ---------------------------------------------------------------- Hands-free turn-taking

enum class Phase { Idle, Talking, Listening, Thinking }

/**
 * Runs a real back-and-forth: Kiko talks, then the microphone opens by itself and stays open
 * until the child says something. If the child talks over Kiko, Kiko stops and listens.
 */
class Talker(private val app: TalkTownState) {
    private val main = Handler(Looper.getMainLooper())
    var phase by mutableStateOf(Phase.Idle)
        private set
    /** True if the child talked over Kiko's last line, so they did not hear all of it. */
    var lastInterrupted = false
        private set
    private var gen = 0

    fun cancel() {
        gen++
        main.removeCallbacksAndMessages(null)
        app.interrupt.stop()
        app.speaker.stop()
        app.listener.stop()
        app.quietBeeps(false)
        phase = Phase.Idle
    }

    /**
     * Kiko says [text]. If [listen] is true the child's turn starts straight away.
     * [onSilence] is called now and then if the child stays quiet (the mic keeps listening anyway).
     */
    fun say(
        text: String,
        lang: Lang,
        listen: Boolean,
        onHeard: (List<String>) -> Unit = {},
        onSilence: (Int) -> Unit = {},
        onFail: (ListenFail, String) -> Unit = { _, _ -> },
        onSpoken: () -> Unit = {},
    ) {
        gen++
        val g = gen
        main.removeCallbacksAndMessages(null)
        app.listener.stop()
        app.interrupt.stop()
        app.quietBeeps(false)
        phase = Phase.Talking
        lastInterrupted = false
        var handedOver = false
        val handOver = {
            if (!handedOver && g == gen) {
                handedOver = true
                val micWasOpen = app.interrupt.active
                app.interrupt.stop()
                if (listen) listenLoop(g, lang, onHeard, onSilence, onFail, if (micWasOpen) 500L else 80L, 0, 0)
                else { phase = Phase.Idle; onSpoken() }
            }
        }
        if (listen && app.progress.bargeIn && app.micGranted()) {
            app.interrupt.start {
                if (g == gen && !handedOver) {
                    lastInterrupted = true
                    app.speaker.stop()
                    handOver()
                }
            }
        }
        app.speaker.speak(text, lang) { handOver() }
    }

    /** Opens the microphone now (no talking first) and keeps it open until the child speaks. */
    fun listen(lang: Lang, onHeard: (List<String>) -> Unit, onSilence: (Int) -> Unit = {}, onFail: (ListenFail, String) -> Unit = { _, _ -> }) {
        gen++
        val g = gen
        main.removeCallbacksAndMessages(null)
        app.speaker.stop()
        app.interrupt.stop()
        listenLoop(g, lang, onHeard, onSilence, onFail, 150L, 0, 0)
    }

    private fun listenLoop(
        g: Int, lang: Lang,
        onHeard: (List<String>) -> Unit, onSilence: (Int) -> Unit, onFail: (ListenFail, String) -> Unit,
        delayMs: Long, silences: Int, errors: Int,
    ) {
        phase = Phase.Listening
        main.postDelayed({
            if (g == gen) {
                app.quietBeeps(true)
                app.listener.listen(lang,
                    ok = { heard ->
                        if (g == gen) {
                            phase = Phase.Thinking
                            app.quietBeeps(false)
                            onHeard(heard)
                        }
                    },
                    fail = { f, m ->
                        if (g == gen) {
                            when {
                                f == ListenFail.NoSpeech -> {
                                    val n = silences + 1
                                    if (n % 3 == 0) { app.quietBeeps(false); onSilence(n) }
                                    if (g == gen) listenLoop(g, lang, onHeard, onSilence, onFail, 100L, n, 0)
                                }
                                f == ListenFail.Other && errors < 6 ->
                                    listenLoop(g, lang, onHeard, onSilence, onFail, 600L, silences, errors + 1)
                                else -> {
                                    phase = Phase.Idle
                                    app.quietBeeps(false)
                                    onFail(f, m)
                                }
                            }
                        }
                    },
                )
            }
        }, delayMs)
    }
}

// ---------------------------------------------------------------- Grading

object Grader {
    fun normalize(s: String): String = s.lowercase(Locale.ROOT)
        .replace('’', '\'')
        .replace(Regex("[^a-z0-9' ]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()

    fun similarity(a: String, b: String): Float {
        if (a.isEmpty() && b.isEmpty()) return 1f
        if (a.isEmpty() || b.isEmpty()) return 0f
        val dp = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            var prev = dp[0]
            dp[0] = i
            for (j in 1..b.length) {
                val tmp = dp[j]
                dp[j] = minOf(dp[j] + 1, dp[j - 1] + 1, prev + if (a[i - 1] == b[j - 1]) 0 else 1)
                prev = tmp
            }
        }
        return 1f - dp[b.length].toFloat() / maxOf(a.length, b.length)
    }

    /** Best match between what was heard and the target word or sentence (0..1). */
    fun bestScore(heard: List<String>, target: String): Float = bestScore(heard, listOf(target))

    /** Same, accepting any of several right answers (e.g. British "biscuit" or American "cookie"). */
    fun bestScore(heard: List<String>, targets: List<String>): Float = targets.distinct().maxOf { target ->
        val t = normalize(target)
        heard.maxOfOrNull { raw ->
            val h = normalize(raw)
            when {
                h == t -> 1f
                " $h ".contains(" $t ") -> 0.97f
                else -> similarity(h, t)
            }
        } ?: 0f
    }

    /** Turns a score into 1–3 stars; little ones get extra-kind marking. */
    fun stars(score: Float, ageBand: Int): Int {
        val (hi, mid) = when (ageBand) {
            0 -> 0.5f to 0.3f
            1 -> 0.75f to 0.5f
            else -> 0.85f to 0.6f
        }
        return when {
            score >= hi -> 3
            score >= mid -> 2
            else -> 1
        }
    }

    fun containsKeyword(heard: List<String>, keywords: List<String>): Boolean = heard.any { raw ->
        val h = " " + normalize(raw) + " "
        keywords.any { k ->
            val key = normalize(k)
            key.isNotEmpty() && (h.contains(" $key ") || (key.length >= 5 && h.contains(key)))
        }
    }

    /** The child's name, so Kiko can use it now and then. */
    var childName = ""

    private val enPraise = listOf(
        "Brilliant!", "Super!", "Well done!", "Fantastic!", "Amazing!", "Spot on!", "Excellent!", "Great job!", "You got it!",
        "Wonderful!", "Perfect!", "That's right!", "Lovely!", "Top marks!", "Superb!", "Hooray!", "Clever you!", "Nicely done!",
        "You're a star!", "Terrific!", "Exactly right!", "Wow, well done!", "Good thinking!", "You did it!", "Marvellous!",
        "Smashing!", "High five!", "I'm so proud of you!", "Keep it up!", "That was great!", "Yes, that's it!", "What a clever answer!",
    )
    private val swPraise = listOf(
        "Hongera!", "Vizuri sana!", "Safi sana!", "Hodari!", "Umeweza!", "Kazi nzuri!", "Sawa kabisa!", "Barabara!", "Umepatia!",
        "Ajabu!", "Wewe ni hodari sana!", "Bora kabisa!", "Umefanya vizuri!", "Ndiyo hivyo!", "Sahihi kabisa!", "Endelea hivyo!",
        "Nimefurahi sana!", "Una akili sana!", "Vema sana!", "Kongole!", "Umenifurahisha!", "Hivyo ndivyo!", "Safi kabisa!",
        "Jibu zuri sana!", "Umejitahidi sana!", "Nakupongeza!",
    )
    private val enTry = listOf(
        "Good try!", "Nearly there!", "Nice effort!", "So close!", "Not quite. Have another go!", "Almost!", "Don't worry, try again!",
        "Let's try once more!", "You can do it!", "Keep trying!", "Good thinking, but not quite!", "Oops, let's look again!",
        "That was a brave try!", "Nearly! One more go!", "It's all right to make mistakes!", "Take your time and try again!",
        "Hmm, not this time!", "Let's work it out together!", "Close! Listen once more!", "No problem, we'll get it!",
    )
    private val swTry = listOf(
        "Jaribu tena!", "Karibu kabisa!", "Jitihada nzuri!", "Usijali, jaribu tena!", "Bado kidogo tu!", "Umekaribia!",
        "Hebu tujaribu tena!", "Si mbaya, jaribu tena!", "Polepole, utaweza!", "Usikate tamaa!", "Tujaribu pamoja!", "Karibu upate!",
        "Fikiri tena kidogo!", "Ni sawa kukosea, jaribu tena!", "Jaribio zuri!", "Hapana shida, tutaweza!", "Sikiliza tena kidogo!",
    )
    private val recent = ArrayDeque<String>()

    /** Picks a line that has not been used in the last few turns, so Kiko does not repeat himself. */
    private fun fresh(options: List<String>): String {
        val pick = options.filter { it !in recent }.ifEmpty { options }.random()
        recent.addLast(pick)
        while (recent.size > 12) recent.removeFirst()
        return pick
    }

    /** Adds the child's name to about one line in four. */
    private fun personal(line: String): String {
        if (childName.isBlank() || (0..3).random() != 0) return line
        val end = line.last()
        return if (end == '!' || end == '.') line.dropLast(1) + ", $childName$end" else "$line, $childName!"
    }

    fun praise(lang: Lang): String = personal(fresh(if (lang == Lang.EN) enPraise else swPraise))

    fun tryAgain(lang: Lang): String = personal(fresh(if (lang == Lang.EN) enTry else swTry))
}
