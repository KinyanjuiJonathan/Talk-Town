package com.talktown.app

/**
 * Asks a question out loud and, when the microphone is allowed, listens for the answer by itself.
 * The child can always tap an answer instead.
 */
class AnswerEar(private val app: TalkTownState) {
    val talker = Talker(app)
    val micOn: Boolean get() = app.listener.available && app.micGranted()

    /** Speaks [prompt]; if the child says one of [labels], [onPick] gets its position. */
    fun ask(prompt: String, lang: Lang, labels: List<List<String>>, onPick: (Int) -> Unit) {
        if (!micOn || labels.all { alts -> alts.all { it.isBlank() } }) {
            talker.say(prompt, lang, listen = false)
            return
        }
        talker.say(prompt, lang, listen = true, onHeard = { h -> heard(h, lang, labels, onPick) })
    }

    private fun heard(h: List<String>, lang: Lang, labels: List<List<String>>, onPick: (Int) -> Unit) {
        val i = Coach.matchChoice(h, labels)
        if (i != null) onPick(i) else talker.listen(lang, { heard(it, lang, labels, onPick) })
    }

    fun say(text: String, lang: Lang, after: () -> Unit = {}) = talker.say(text, lang, listen = false, onSpoken = after)
    fun stop() = talker.cancel()
}
