package com.talktown.app

/**
 * Asks a question out loud and, when the microphone is allowed, listens for the answer by itself.
 * The child can always tap an answer instead.
 */
class AnswerEar(private val app: TalkTownState) {
    val talker = Talker(app)
    val micOn: Boolean get() = app.listener.available && app.micGranted()

    /** Speaks [prompt]; if the child says one of [labels], [onPick] gets its position. */
    /**
     * With [countAloud] the child may count out loud first ("one, two, three…"): Kiko waits longer and only takes
     * the answer when they say it as a sentence, like "They are three". A number that is not one of the choices gives 99.
     */
    fun ask(prompt: String, lang: Lang, labels: List<List<String>>, countAloud: Boolean = false, onPick: (Int) -> Unit) {
        counting = countAloud
        app.listener.patient = countAloud
        if (!micOn || labels.all { alts -> alts.all { it.isBlank() } }) {
            talker.say(prompt, lang, listen = false)
            return
        }
        talker.say(prompt, lang, listen = true, onHeard = { h -> heard(h, lang, labels, onPick) })
    }

    private var counting = false

    private fun heard(h: List<String>, lang: Lang, labels: List<List<String>>, onPick: (Int) -> Unit) {
        if (counting) {
            val n = Coach.spokenTotal(h)
            if (n == null) talker.listen(lang, { heard(it, lang, labels, onPick) }) // still counting: keep listening
            else {
                app.listener.patient = false
                onPick(labels.indexOfFirst { "$n" in it }.takeIf { it >= 0 } ?: 99)
            }
            return
        }
        val i = Coach.matchChoice(h, labels)
        if (i != null) onPick(i) else talker.listen(lang, { heard(it, lang, labels, onPick) })
    }

    fun say(text: String, lang: Lang, after: () -> Unit = {}) = talker.say(text, lang, listen = false, onSpoken = after)
    fun stop() { app.listener.patient = false; talker.cancel() }
}
