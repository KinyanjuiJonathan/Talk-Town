package com.talktown.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

// ================================================================ Spell It! with your voice

/** Turns what the phone heard into letters. Letter names sound like words ("see", "are", "why"), so each sound maps to the letters it could be. */
private object LetterEar {
    private val names = mapOf(
        'a' to "a ay hey eh", 'b' to "b be bee bi", 'c' to "c see sea si che", 'd' to "d dee the de di", 'e' to "e ee he",
        'f' to "f ef eff if fe", 'g' to "g gee jee ji ge", 'h' to "h aitch age each hatch he ach", 'i' to "i eye aye hi",
        'j' to "j jay jai je", 'k' to "k kay okay ok key cay ke", 'l' to "l el ell elle hell le", 'm' to "m em am me",
        'n' to "n en and an in end ne", 'o' to "o oh owe", 'p' to "p pee pea pe pi", 'q' to "q queue cue kyu",
        'r' to "r are our ar re", 's' to "s es ess yes as se", 't' to "t tee tea ti te", 'u' to "u you yu",
        'v' to "v vee vi ve", 'w' to "w we", 'x' to "x ex eggs axe", 'y' to "y why wye ye", 'z' to "z zed zee said ze",
    )
    private val bySound: Map<String, Set<Char>> = buildMap<String, MutableSet<Char>> {
        names.forEach { (letter, sounds) -> sounds.split(" ").forEach { getOrPut(it) { mutableSetOf() }.add(letter) } }
    }

    /**
     * Letters heard in [raw], in order. Each entry is the set of letters that sound could be.
     * [remaining] is the part of the word still to spell; it helps when the phone joins letters together ("CAT").
     * Returns null when the child said the whole word instead of spelling it.
     */
    fun letters(raw: String, remaining: String): List<Set<Char>>? {
        val text = raw.replace(Regex("(?i)double[ -]?(you|u)"), " w ")
        val tokens = Regex("[A-Za-z]+").findAll(text).map { it.value }.toList()
        val out = mutableListOf<Set<Char>>()
        for (tok in tokens) {
            val low = tok.lowercase()
            val known = bySound[low]
            when {
                tok.length == 1 -> out += setOf(low[0])
                // The phone writes spelled letters joined in capitals ("CAT"), or joins a few at a time.
                tok.length >= 2 && tok.all { it.isUpperCase() } -> low.forEach { out += setOf(it) }
                known != null -> out += known
                low == remaining && tokens.size == 1 -> return null // said the word, not the letters
                remaining.startsWith(low) && low.length <= 3 -> low.forEach { out += setOf(it) }
            }
        }
        return out
    }
}

private class VoiceSpeller(val app: TalkTownState) {
    val talker = Talker(app)
    val lang = AppLang.lang
    /** Easy (short) and hard (long) words, mixed. */
    val pool: List<Word> = run {
        val all = Words.spellable(lang, 2).shuffled()
        val easy = all.filter { it.text(lang).length <= 4 }
        val hard = all.filter { it.text(lang).length > 4 }
        val out = mutableListOf<Word>()
        var e = 0
        var h = 0
        while (e < easy.size || h < hard.size) {
            repeat(2) { if (e < easy.size) out += easy[e++] }
            if (h < hard.size) out += hard[h++]
        }
        out
    }
    var idx by mutableIntStateOf(0)
    var pos by mutableIntStateOf(0)
    var wrong by mutableStateOf<Char?>(null)
    var wrongTick by mutableIntStateOf(0)
    var tries by mutableIntStateOf(0)
    var reveal by mutableStateOf(false)
    var done by mutableStateOf(false)
    var solved by mutableIntStateOf(0)
    var heardText by mutableStateOf("")
    var hint by mutableStateOf<String?>(null)
    var onWin: () -> Unit = {}
    /** Letter keys on the screen: the word's letters mixed up, with two extra letters on hard words. */
    var keys by mutableStateOf(listOf<Char>())

    val w: Word get() = pool[idx % pool.size]
    val word: String get() = w.text(lang).lowercase()
    val hard: Boolean get() = word.length > 4

    fun begin() {
        pos = 0; tries = 0; reveal = false; done = false; wrong = null; heardText = ""; hint = null
        keys = (word.toList() + if (hard) ('a'..'z').filter { it !in word }.shuffled().take(2) else emptyList()).shuffled()
        talker.say(tr("Spell the word: ${w.text(lang)}", "Tamka herufi za neno: ${w.text(lang)}"), lang, true, onHeard = { heard(it) })
    }

    fun next() { idx++; begin() }
    fun repeatWord() = talker.say(w.text(lang), lang, true, onHeard = { heard(it) })
    /** Kiko reads the letters out, then listens again so the child can copy them. */
    fun sayLetters() = talker.say(word.uppercase().toList().joinToString(", "), lang, true, onHeard = { heard(it) })

    private fun win() {
        done = true
        solved++
        app.progress.addStars(if (hard) 3 else 2)
        app.progress.learn(w.id)
        onWin()
        talker.say("${Grader.praise(lang)} ${word.uppercase().toList().joinToString(", ")}. ${w.text(lang)}!", lang, false, onSpoken = { next() })
    }

    /** A letter key was tapped: it counts just like saying that letter. The mic keeps listening. */
    fun tap(c: Char) {
        if (done || pos >= word.length) return
        hint = null
        if (word[pos] == c) {
            pos++
            Sfx.play(Sfx.BOOP, 1f + pos * 0.06f)
            if (pos >= word.length) win()
        } else {
            wrong = c
            wrongTick++
            tries++
        }
    }

    private fun heard(h: List<String>) {
        if (done) return
        heardText = h.first()
        hint = null
        val remaining = word.substring(pos)
        // Try every guess the phone made and keep the one that gets the furthest.
        var bestGain = -1
        var bestWrong: Char? = null
        var saidWord = false
        for (alt in h) {
            val letters = LetterEar.letters(alt, remaining)
            if (letters == null) { saidWord = true; continue }
            var p = pos
            var bad: Char? = null
            for (set in letters) {
                if (p >= word.length) break
                if (word[p] in set) p++ else { bad = set.first(); break }
            }
            val gain = p - pos
            if (gain > bestGain || (gain == bestGain && bestWrong != null && bad == null)) { bestGain = gain; bestWrong = bad }
        }
        if (bestGain <= 0 && bestWrong == null && saidWord) {
            hint = tr("Say the letters one by one, like: ${word.take(2).uppercase().toList().joinToString(", ")}…", "Tamka herufi moja moja.")
            talker.say(tr("Say the letters one by one.", "Tamka herufi moja moja."), lang, true, onHeard = { heard(it) })
            return
        }
        if (bestGain > 0) pos += bestGain
        if (pos >= word.length) { win(); return }
        if (bestWrong != null) {
            // A wrong letter flashes red and then goes away, so the child can try that letter again.
            wrong = bestWrong
            wrongTick++
            tries++
        }
        talker.listen(lang, { heard(it) })
    }
}

@Composable
fun VoiceSpellGame(app: TalkTownState, back: () -> Unit, modes: @Composable () -> Unit) {
    val ctl = remember { VoiceSpeller(app) }
    val cel = rememberCelebration()
    val lang = ctl.lang
    LaunchedEffect(ctl) {
        ctl.onWin = { cel.fire() }
        delay(300)
        ctl.begin()
    }
    LaunchedEffect(ctl.wrongTick) {
        if (ctl.wrong != null) { delay(1100); ctl.wrong = null }
    }
    DisposableEffect(ctl) {
        Sfx.load()
        onDispose { ctl.talker.cancel(); Sfx.release() }
    }

    SkyBackground(top = Color(0xFFFFCB9A), bottom = Color(0xFFFFF4E8)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            ScreenHeader(tr("Spell It!", "Tamka Herufi!"), "🔤", back, app.progress.stars)
            Column(Modifier.padding(horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                modes()
                Text(
                    (if (ctl.hard) tr("⭐⭐⭐ Hard", "⭐⭐⭐ Ngumu") else tr("⭐ Easy", "⭐ Rahisi")) + "   •   " + tr("Solved: ${ctl.solved}", "Umeweza: ${ctl.solved}"),
                    fontWeight = FontWeight.Bold, color = if (ctl.hard) Palette.Berry else Palette.Grass,
                )
                Text(ctl.w.emoji, fontSize = 100.sp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("Say or tap the letters, one by one", "Tamka au gusa herufi, moja moja"), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Palette.Ink)
                    Spacer(Modifier.width(8.dp))
                    Box(Modifier.clip(RoundedCornerShape(50)).background(Palette.Sea.copy(alpha = 0.15f)).padding(2.dp)) {
                        TextButton(onClick = { ctl.repeatWord() }) { Text("🔊", fontSize = 20.sp) }
                    }
                }
                Spacer(Modifier.height(12.dp))
                // Green = correct letters so far. The next box flashes red for a wrong letter, then clears.
                val word = ctl.word
                word.indices.chunked(8).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 3.dp)) {
                        row.forEach { i ->
                            val isWrong = i == ctl.pos && ctl.wrong != null
                            val (bg, letter) = when {
                                i < ctl.pos -> Palette.Grass to word[i].toString()
                                isWrong -> Palette.Berry to ctl.wrong.toString()
                                ctl.reveal -> Color(0xFFE2E8F0) to word[i].toString()
                                else -> Color.White to ""
                            }
                            Box(
                                Modifier.size(width = 38.dp, height = 50.dp).shadow(3.dp, RoundedCornerShape(12.dp)).clip(RoundedCornerShape(12.dp)).background(bg),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(letter.uppercase(), fontSize = 26.sp, fontWeight = FontWeight.Black,
                                    color = if (i < ctl.pos || isWrong) Color.White else Color.Gray)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                // Letter keys: tapping one is the same as saying it. Keys already used turn grey.
                val usedKeys = remember(ctl.keys, ctl.pos) {
                    val used = mutableSetOf<Int>()
                    for (ch in word.take(ctl.pos)) ctl.keys.indices.firstOrNull { it !in used && ctl.keys[it] == ch }?.let { used += it }
                    used
                }
                ctl.keys.indices.chunked(6).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 4.dp)) {
                        row.forEach { k ->
                            val used = k in usedKeys
                            Box(
                                Modifier.size(50.dp).shadow(if (used) 0.dp else 5.dp, RoundedCornerShape(14.dp)).clip(RoundedCornerShape(14.dp))
                                    .background(if (used) Color(0xFFE2E8F0) else Palette.Orange)
                                    .clickable(enabled = !used && !ctl.done) { ctl.tap(ctl.keys[k]) },
                                contentAlignment = Alignment.Center,
                            ) { Text(ctl.keys[k].uppercase(), fontSize = 26.sp, fontWeight = FontWeight.Black, color = Color.White) }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                if (ctl.wrong != null) Text(tr("Not that one. Try that letter again!", "Si hiyo. Jaribu herufi hiyo tena!"), color = Palette.Berry, fontWeight = FontWeight.Bold)
                ctl.hint?.let { Text(it, color = Palette.Grape, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center) }
                if (ctl.heardText.isNotBlank()) Text(tr("I heard: ", "Nimesikia: ") + ctl.heardText, fontSize = 14.sp, color = Palette.Ink.copy(alpha = 0.7f))
                Spacer(Modifier.height(10.dp))
                if (!ctl.done) TurnIndicator(app, ctl.talker.phase, lang)
                Spacer(Modifier.height(10.dp))
                if (ctl.tries >= 3 && !ctl.reveal && !ctl.done) {
                    FunButton(tr("👀 Show me the answer", "👀 Nionyeshe jibu"), Palette.Grape, Modifier.fillMaxWidth(), fontSize = 17) {
                        ctl.reveal = true
                        ctl.sayLetters()
                    }
                    Spacer(Modifier.height(8.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    FunButton(tr("↺ Start again", "↺ Anza tena"), Palette.Sea, Modifier.weight(1f), fontSize = 17) { ctl.begin() }
                    FunButton(tr("Next word ▶", "Neno lingine ▶"), Palette.Grass, Modifier.weight(1f), fontSize = 17) { ctl.next() }
                }
                Spacer(Modifier.height(30.dp))
            }
        }
        CelebrationLayer(cel)
    }
}
