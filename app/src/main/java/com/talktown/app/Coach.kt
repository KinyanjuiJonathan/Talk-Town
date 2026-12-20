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
        val name = progress.fact("name") ?: progress.name.ifBlank { "Amani" }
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
