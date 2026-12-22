package com.talktown.app

import java.util.Locale

/**
 * Kiko's conversation coach:
 *  - remembers what the child tells him (name, age, favourite colour, fruit, feeling),
 *  - fills those facts into model answers so tap-answers and corrections are about *this* child,
 *  - works out which words were missing from an answer so Kiko can correct gently.
 */
object Coach {
    private val enNumbers = listOf("one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten")
    private val swNumbers = listOf("moja", "mbili", "tatu", "nne", "tano", "sita", "saba", "nane", "tisa", "kumi")
    private val swAge = listOf(
        "mwaka mmoja", "miaka miwili", "miaka mitatu", "miaka minne", "miaka mitano",
        "miaka sita", "miaka saba", "miaka minane", "miaka tisa", "miaka kumi",
    )

    // English key -> (English word, Kiswahili phrase after "Ninapenda")
    private val colours = linkedMapOf(
        "red" to ("red" to "rangi nyekundu"), "blue" to ("blue" to "rangi ya bluu"), "green" to ("green" to "rangi ya kijani"),
        "yellow" to ("yellow" to "rangi ya manjano"), "black" to ("black" to "rangi nyeusi"), "white" to ("white" to "rangi nyeupe"),
        "orange" to ("orange" to "rangi ya chungwa"), "pink" to ("pink" to "rangi ya waridi"), "purple" to ("purple" to "rangi ya zambarau"),
        "brown" to ("brown" to "rangi ya kahawia"), "grey" to ("grey" to "rangi ya kijivu"),
    )
    private val colourWords = mapOf(
        "red" to "red", "blue" to "blue", "green" to "green", "yellow" to "yellow", "black" to "black", "white" to "white",
        "orange" to "orange", "pink" to "pink", "purple" to "purple", "brown" to "brown", "grey" to "grey", "gray" to "grey",
        "nyekundu" to "red", "bluu" to "blue", "samawati" to "blue", "kijani" to "green", "manjano" to "yellow", "nyeusi" to "black",
        "nyeupe" to "white", "chungwa" to "orange", "waridi" to "pink", "zambarau" to "purple", "kahawia" to "brown", "kijivu" to "grey",
    )
    private val fruits = linkedMapOf(
        "bananas" to ("bananas" to "ndizi"), "mangoes" to ("mangoes" to "maembe"), "oranges" to ("oranges" to "machungwa"),
        "apples" to ("apples" to "matufaha"), "pineapple" to ("a pineapple" to "nanasi"),
    )
    private val fruitWords = mapOf(
        "banana" to "bananas", "bananas" to "bananas", "ndizi" to "bananas",
        "mango" to "mangoes", "mangoes" to "mangoes", "embe" to "mangoes", "maembe" to "mangoes",
        "orange" to "oranges", "oranges" to "oranges", "chungwa" to "oranges", "machungwa" to "oranges",
        "apple" to "apples", "apples" to "apples", "tufaha" to "apples", "matufaha" to "apples",
        "pineapple" to "pineapple", "nanasi" to "pineapple",
    )
    private val feelings = linkedMapOf(
        "happy" to ("happy" to "furaha"), "sad" to ("sad" to "huzuni"), "tired" to ("tired" to "uchovu"),
        "angry" to ("cross" to "hasira"), "excited" to ("excited" to "furaha nyingi"),
    )
    private val feelingWords = mapOf(
        "happy" to "happy", "good" to "happy", "great" to "happy", "fine" to "happy", "furaha" to "happy", "vizuri" to "happy",
        "sad" to "sad", "huzuni" to "sad", "tired" to "tired", "sleepy" to "tired", "nimechoka" to "tired", "uchovu" to "tired",
        "angry" to "angry", "cross" to "angry", "hasira" to "angry", "excited" to "excited",
    )
    private val notNames = setOf(
        "a", "an", "the", "fine", "good", "happy", "sad", "ok", "okay", "here", "years", "year", "six", "five", "seven", "not",
        "very", "so", "sorry", "hungry", "tired", "nzuri", "salama", "mimi", "ni", "is", "am", "kiko",
    )

    /** Looks at what the child said and remembers any useful fact for [slot]. */
    fun learn(slot: String?, heard: List<String>, progress: Progress) {
        if (slot == null) return
        val text = heard.firstOrNull()?.let { Grader.normalize(it) } ?: return
        val words = text.split(" ")
        when (slot) {
            "name" -> {
                val m = Regex("(?:my name is|my name's|my name|i am|i m|call me|jina langu ni|jina langu|naitwa|mimi ni|mimi naitwa)\\s+([a-z']+)").find(text)
                val name = m?.groupValues?.get(1) ?: words.singleOrNull()
                if (name != null && name.length >= 2 && name !in notNames && name.none { it.isDigit() }) {
                    val pretty = name.replaceFirstChar { it.titlecase(Locale.ROOT) }
                    progress.setFact("name", pretty)
                    if (progress.name.isBlank()) { progress.name = pretty; progress.saveProfile() }
                }
            }
            "age" -> {
                val n = words.firstNotNullOfOrNull { w ->
                    w.toIntOrNull()?.takeIf { it in 1..10 }
                        ?: enNumbers.indexOf(w).takeIf { it >= 0 }?.plus(1)
                        ?: swNumbers.indexOf(w).takeIf { it >= 0 }?.plus(1)
                        ?: when (w) { "miwili" -> 2; "mitatu" -> 3; "minne" -> 4; "mitano" -> 5; "minane" -> 8; "mmoja" -> 1; else -> null }
                }
                if (n != null) progress.chooseAge(n)
            }
            "colour" -> words.firstNotNullOfOrNull { colourWords[it] }?.let { progress.setFact("colour", it) }
            "fruit" -> words.firstNotNullOfOrNull { fruitWords[it] }?.let { progress.setFact("fruit", it) }
            "feeling" -> words.firstNotNullOfOrNull { feelingWords[it] }?.let { progress.setFact("feeling", it) }
        }
    }

    /** Fills {slots} in a model answer with what Kiko knows about the child (or friendly defaults). */
    fun render(model: String, lang: Lang, progress: Progress): String {
        if (!model.contains('{')) return model
        val sw = lang == Lang.SW
        // Always the name typed in when the app was set up; a heard name is only a fallback.
        val name = progress.name.ifBlank { progress.fact("name") ?: "Amani" }
        val age = progress.age.coerceIn(1, 10)
        val colour = colours[progress.fact("colour") ?: "blue"] ?: colours.getValue("blue")
        val fruit = fruits[progress.fact("fruit") ?: "bananas"] ?: fruits.getValue("bananas")
        val feeling = feelings[progress.fact("feeling") ?: "happy"] ?: feelings.getValue("happy")
        return model
            .replace("{name}", name)
            .replace("{age}", if (sw) swAge[age - 1] else "${enNumbers[age - 1]} year${if (age == 1) "" else "s"} old")
            .replace("{colour}", if (sw) colour.second else colour.first)
            .replace("{fruit}", if (sw) fruit.second else fruit.first)
            .replace("{feeling}", if (sw) feeling.second else feeling.first)
    }

    private fun expand(s: String) = (" " + Grader.normalize(s) + " ")
        .replace(" i'm ", " i am ").replace(" im ", " i am ").replace(" it's ", " it is ").replace(" what's ", " what is ")
        .replace(" i've ", " i have ").replace(" don't ", " do not ").replace(" can't ", " cannot ").replace(" let's ", " let us ")
        .trim()

    /** Words from the model answer that the child left out (in the model's order). */
    fun missingWords(model: String, heard: String): List<String> {
        val have = expand(heard).split(" ").toSet()
        return expand(model).split(" ").filter { it.isNotEmpty() && it !in have }.distinct()
    }

    /** True if the answer has (nearly) the whole sentence. */
    fun isFullSentence(model: String, heard: String): Boolean {
        val total = expand(model).split(" ").count { it.isNotEmpty() }
        val miss = missingWords(model, heard).size
        return miss == 0 || (total >= 5 && miss <= 1)
    }

    /** A proper answer for conversation: long enough for the question, whatever the exact words. */
    fun isWholeAnswer(model: String, heard: String): Boolean {
        val modelWords = expand(model).split(" ").count { it.isNotEmpty() }
        val words = expand(heard).split(" ").count { it.isNotEmpty() }
        val need = when { modelWords <= 3 -> 1; modelWords <= 4 -> 2; else -> 3 }
        return words >= need
    }

    /** True when the child answers the name question with their own name. */
    fun saysOwnName(slot: String?, heard: List<String>, progress: Progress): Boolean {
        if (slot != "name" || progress.name.isBlank()) return false
        return Grader.containsKeyword(heard, listOf(progress.name))
    }

    /** Kiko's friendly reply to what the child just told him. */
    fun reaction(slot: String?, lang: Lang, progress: Progress): String {
        val sw = lang == Lang.SW
        val name = progress.name.ifBlank { progress.fact("name") ?: "" }
        return when (slot) {
            "name" -> if (name.isBlank()) "" else if (sw) "Nafurahi kukujua, $name!" else "Nice to meet you, $name!"
            "age" -> if (sw) "Lo! Unakua haraka!" else "Wow! You are growing fast!"
            "colour" -> if (sw) "Ninaipenda rangi hiyo pia!" else "I love that colour too!"
            "fruit" -> if (sw) "Chaguo tamu sana!" else "Yummy choice!"
            "feeling" -> when (progress.fact("feeling")) {
                "sad", "angry", "tired" -> if (sw) "Natumaini mazungumzo yetu yatakufurahisha." else "I hope our chat makes you feel better."
                else -> if (sw) "Hiyo inanifurahisha pia!" else "That makes me happy too!"
            }
            else -> if (name.isNotBlank() && (0..2).random() == 0) (if (sw) "Unaongea vizuri, $name!" else "Great talking, $name!") else ""
        }
    }

    private val enTens = listOf("", "ten", "twenty", "thirty", "forty", "fifty", "sixty", "seventy", "eighty", "ninety")
    private val enTeens = listOf("ten", "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen", "seventeen", "eighteen", "nineteen")
    private val swTens = listOf("", "kumi", "ishirini", "thelathini", "arobaini", "hamsini", "sitini", "sabini", "themanini", "tisini")

    /** A number in words, 0–100. */
    fun numWord(n: Int, lang: Lang): String {
        if (n <= 0) return if (lang == Lang.SW) "sifuri" else "zero"
        if (n >= 100) return if (lang == Lang.SW) "mia moja" else "one hundred"
        val t = n / 10
        val u = n % 10
        return if (lang == Lang.SW) when {
            t == 0 -> swNumbers[u - 1]
            u == 0 -> swTens[t]
            else -> "${swTens[t]} na ${swNumbers[u - 1]}"
        } else when {
            t == 0 -> enNumbers[u - 1]
            t == 1 -> enTeens[u]
            u == 0 -> enTens[t]
            else -> "${enTens[t]} ${enNumbers[u - 1]}"
        }
    }

    /** Ways a child might say a number out loud. */
    fun numLabels(n: Int): List<String> = listOf("$n", numWord(n, AppLang.lang))

    private val totalPhrase = Regex("(?:they are|they're|there are|there is|there's|it is|it's|the answer is|i count|i counted|i see|i have|i got|ziko|zipo|kuna|jibu ni|nimepata|nimehesabu|ni) (.+)")

    /**
     * The total a child gives after counting, said as a sentence: "They are three", "There are 5", "Ziko nne".
     * Counting out loud ("one, two, three") does not count as an answer, so this returns null for it.
     */
    fun spokenTotal(heard: List<String>): Int? {
        for (raw in heard) {
            val text = Grader.normalize(raw)
            val rest = totalPhrase.findAll(text).lastOrNull()?.groupValues?.get(1) ?: continue
            val first = rest.substringBefore(' ')
            first.toIntOrNull()?.let { return it }
            for (n in 100 downTo 0) for (lang in Lang.entries) {
                val w = numWord(n, lang)
                if (rest == w || rest.startsWith("$w ")) return n
            }
        }
        return null
    }

    /** Which of the choices the child said, if any. Each choice can have several accepted wordings. */
    fun matchChoice(heard: List<String>, labels: List<List<String>>): Int? {
        var best = -1
        var bestScore = 0f
        var bestLen = 0
        labels.forEachIndexed { i, alts ->
            for (a in alts) {
                if (a.isBlank()) continue
                val s = Grader.bestScore(heard, a)
                if (s > bestScore + 0.001f || (s >= bestScore - 0.001f && s > 0f && a.length > bestLen)) {
                    best = i; bestScore = s; bestLen = a.length
                }
            }
        }
        return if (bestScore >= 0.8f) best else null
    }

    private val fillers = setOf("uh", "um", "umm", "hmm", "hm", "mm", "mmm", "ah", "oh", "er", "erm", "huh", "eh", "aa", "ee")

    /** Background noise often comes back as tiny filler words: ignore those. */
    fun isNoise(heard: String): Boolean {
        val w = Grader.normalize(heard).split(" ").filter { it.isNotEmpty() }
        return w.isEmpty() || w.all { it in fillers }
    }

    /** Spoken commands the child can use instead of buttons. */
    fun command(heard: List<String>): String? {
        val h = " " + Grader.normalize(heard.firstOrNull() ?: "") + " "
        return when {
            listOf(" next ", " move on ", " skip ", " endelea ", " ijayo ", " ruka ").any { h.contains(it) } -> "next"
            listOf(" try again ", " again ", " repeat ", " tena ", " rudia ").any { h.contains(it) } && h.trim().split(" ").size <= 3 -> "again"
            else -> null
        }
    }
}
