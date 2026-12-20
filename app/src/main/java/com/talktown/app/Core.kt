package com.talktown.app

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** The two languages Talk Town teaches. */
enum class Lang(val tag: String, val label: String, val flag: String) {
    EN("en-GB", "English", "🇬🇧"),
    SW("sw-KE", "Kiswahili", "🇰🇪");

    fun other() = if (this == EN) SW else EN
}

/** Everything the app needs, shared by all screens. */
class TalkTownState(val context: Context) {
    val progress = Progress(context)
    val speaker = Speaker(context).also { it.rate = progress.speechRate }
    val listener = Listener(context)
    var update by mutableStateOf<UpdateInfo?>(null)

    fun say(text: String, lang: Lang) = speaker.speak(text, lang)
    fun defaultLang(): Lang = if (progress.focus == 1) Lang.SW else Lang.EN

    fun release() {
        speaker.shutdown()
        listener.stop()
    }
}

// ---------------------------------------------------------------- Progress

class Progress(context: Context) {
    private val p = context.getSharedPreferences("talktown", Context.MODE_PRIVATE)

    var onboarded by mutableStateOf(p.getBoolean("onboarded", false))
    var name by mutableStateOf(p.getString("name", "") ?: "")
    var avatar by mutableStateOf(p.getString("avatar", "🦁") ?: "🦁")
    /** 0 = ages 1–3, 1 = ages 4–6, 2 = ages 7–10 */
    var ageBand by mutableIntStateOf(p.getInt("age", 1))
    /** 0 = English, 1 = Kiswahili, 2 = both */
    var focus by mutableIntStateOf(p.getInt("focus", 2))
    var speechRate by mutableFloatStateOf(p.getFloat("rate", 0.9f))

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
        p.edit().putBoolean("onboarded", onboarded).putString("name", name).putString("avatar", avatar)
            .putInt("age", ageBand).putInt("focus", focus).putFloat("rate", speechRate).apply()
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
        onboarded = false; name = ""; avatar = "🦁"; ageBand = 1; focus = 2; speechRate = 0.9f
        stars = 0; streak = 0; learned = emptySet(); quizzes = 0; quizPercentTotal = 0
        talks = 0; storiesRead = 0; gamesPlayed = 0; giftDay = ""; lastDay = ""
    }

    private fun fmt(d: Date) = SimpleDateFormat("yyyyMMdd", Locale.US).format(d)
    fun today(): String = fmt(Date())
    private fun yesterday(): String = fmt(Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }.time)
}

// ---------------------------------------------------------------- Speaking (text to speech, offline voices)

class Speaker(context: Context) : TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = TextToSpeech(context.applicationContext, this)
    private val british = Locale.UK
    private val swahili = Locale("sw", "KE")
    private val swahiliPlain = Locale("sw")

    var ready by mutableStateOf(false)
        private set
    var englishOk by mutableStateOf(false)
        private set
    var swahiliOk by mutableStateOf(false)
        private set
    var rate = 0.9f

    override fun onInit(status: Int) {
        val t = tts ?: return
        if (status == TextToSpeech.SUCCESS) {
            englishOk = t.isLanguageAvailable(british) >= TextToSpeech.LANG_AVAILABLE
            swahiliOk = t.isLanguageAvailable(swahili) >= TextToSpeech.LANG_AVAILABLE ||
                t.isLanguageAvailable(swahiliPlain) >= TextToSpeech.LANG_AVAILABLE
            ready = true
        }
    }

    fun speak(text: String, lang: Lang, queue: Boolean = false) {
        val t = tts ?: return
        if (!ready) return
        val locale = when {
            lang == Lang.SW && t.isLanguageAvailable(swahili) >= TextToSpeech.LANG_AVAILABLE -> swahili
            lang == Lang.SW && swahiliOk -> swahiliPlain
            else -> british // Kiswahili is phonetic, so a British voice is a reasonable fallback
        }
        t.language = locale
        t.setSpeechRate(rate)
        t.setPitch(1.12f)
        val clean = text.replace(Regex("[\\p{So}\\p{Cn}\\uFE0F\\u200D]"), " ")
        t.speak(clean, if (queue) TextToSpeech.QUEUE_ADD else TextToSpeech.QUEUE_FLUSH, null, "tt" + System.nanoTime())
    }

    fun stop() { tts?.stop() }

    fun shutdown() {
        tts?.shutdown()
        tts = null
    }
}

// ---------------------------------------------------------------- Listening (speech recognition, prefers offline)

class Listener(private val context: Context) {
    val available: Boolean = SpeechRecognizer.isRecognitionAvailable(context)

    var listening by mutableStateOf(false)
        private set
    var level by mutableFloatStateOf(0f)
        private set
    private var recognizer: SpeechRecognizer? = null

    fun listen(lang: Lang, ok: (List<String>) -> Unit, fail: (String) -> Unit) {
        if (!available) {
            fail("Listening isn't available on this device, so let's tap the answers instead!")
            return
        }
        stop()
        val r = SpeechRecognizer.createSpeechRecognizer(context)
        recognizer = r
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { listening = true }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) { level = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f) }
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { listening = false }
            override fun onError(error: Int) {
                listening = false
                level = 0f
                fail(errorMessage(error))
            }
            override fun onResults(results: Bundle?) {
                listening = false
                level = 0f
                val heard = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION) ?: arrayListOf()
                if (heard.isEmpty()) fail(errorMessage(SpeechRecognizer.ERROR_NO_MATCH)) else ok(heard)
            }
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang.tag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, lang.tag)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
        }
        listening = true
        try {
            r.startListening(intent)
        } catch (e: Exception) {
            listening = false
            fail("Oops! Let's try that again.")
        }
    }

    fun stop() {
        try { recognizer?.destroy() } catch (_: Exception) {}
        recognizer = null
        listening = false
        level = 0f
    }

    private fun errorMessage(e: Int): String = when (e) {
        SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
            "I didn't hear you. Try again, nice and loud!"
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, 12, 13 ->
            "This language isn't downloaded for offline listening yet. Ask a grown-up to look in Grown-ups' Corner."
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
            "Ask a grown-up to allow the microphone."
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Just a moment… try again!"
        else -> "Oops! Let's try that again."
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
    fun bestScore(heard: List<String>, target: String): Float {
        val t = normalize(target)
        return heard.maxOfOrNull { raw ->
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

    fun praise(lang: Lang): String = if (lang == Lang.EN)
        listOf("Brilliant!", "Super!", "Well done!", "Fantastic!", "Amazing!", "Spot on!").random()
    else listOf("Hongera!", "Vizuri sana!", "Safi sana!", "Hodari!", "Umeweza!").random()

    fun tryAgain(lang: Lang): String = if (lang == Lang.EN)
        listOf("Good try!", "Nearly there!", "Nice effort!").random()
    else listOf("Jaribu tena!", "Karibu kabisa!", "Jitihada nzuri!").random()
}
