package com.talktown.app

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val categorySw = mapOf(
    "Greetings" to "Salamu", "Animals" to "Wanyama", "Food" to "Chakula", "Family" to "Familia", "Body" to "Mwili",
    "Colours" to "Rangi", "Numbers" to "Namba", "Home" to "Nyumbani", "School" to "Shule", "Nature" to "Mazingira",
    "Clothes" to "Nguo", "Actions" to "Vitendo", "Feelings" to "Hisia", "Transport" to "Usafiri", "Time" to "Wakati",
)

fun catLabel(c: String) = tr(c, categorySw[c] ?: c)

/** Asks for the microphone once; [onResult] tells whether it was allowed. */
@Composable
fun rememberMicRequest(onResult: (Boolean) -> Unit): () -> Unit {
    val cb by rememberUpdatedState(onResult)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { cb(it) }
    return { launcher.launch(Manifest.permission.RECORD_AUDIO) }
}

// ================================================================ Word House — Dictionary / Kamusi

@Composable
fun WordHouseScreen(app: TalkTownState, back: () -> Unit) {
    val lang = AppLang.lang
    var query by remember { mutableStateOf("") }
    var cat by remember { mutableStateOf<String?>(null) }
    var open by remember { mutableStateOf<Word?>(null) }
    val list = remember(query, cat) { Words.search(query, cat) }

    SkyBackground(top = Color(0xFF9BE0FF), bottom = Color(0xFFE8F7FF)) {
        Column(Modifier.fillMaxSize()) {
            ScreenHeader(tr("Word House", "Nyumba ya Maneno"), "📖", back, app.progress.stars)
            Text(
                tr("Dictionary — ${Words.all.size} words", "Kamusi — maneno ${Words.all.size}"), fontSize = 15.sp, fontWeight = FontWeight.Bold,
                color = Palette.Ink, modifier = Modifier.padding(horizontal = 18.dp),
            )
            OutlinedTextField(
                value = query, onValueChange = { query = it }, singleLine = true,
                placeholder = { Text(tr("🔍 Type a word…", "🔍 Andika neno…")) },
                shape = RoundedCornerShape(22.dp),
                textStyle = LocalTextStyle.current.copy(fontSize = 20.sp),
                colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = Color.White, unfocusedContainerColor = Color.White),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
            )
            LazyRow(contentPadding = PaddingValues(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { CategoryChip(tr("🌍 All", "🌍 Yote"), cat == null) { cat = null } }
                items(Words.categoryEmoji.entries.toList()) { (c, e) -> CategoryChip("$e ${catLabel(c)}", cat == c) { cat = c } }
            }
            Spacer(Modifier.height(8.dp))
            LazyColumn(
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 30.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f),
            ) {
                if (list.isEmpty()) item { Kiko(tr("Hmm, I don't know that word yet. Try another one!", "Hmm, bado sijui neno hilo. Jaribu jingine!")) }
                items(list) { w ->
                    val learned = w.id in app.progress.learned
                    Row(
                        Modifier.fillMaxWidth().shadow(4.dp, RoundedCornerShape(22.dp)).clip(RoundedCornerShape(22.dp))
                            .background(Color.White).clickable { open = w }.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(w.emoji, fontSize = 40.sp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(w.text(lang), fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = Palette.Ink)
                            Text(w.text(lang.other()), fontSize = 15.sp, color = Palette.Ink.copy(alpha = 0.55f))
                        }
                        if (learned) Text("✅", fontSize = 22.sp)
                    }
                }
            }
        }
        open?.let { WordDetail(app, it) { open = null } }
    }
}

@Composable
private fun CategoryChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(50)).background(if (selected) Palette.Grape else Color.White)
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 9.dp),
    ) { Text(label, color = if (selected) Color.White else Palette.Ink, fontWeight = FontWeight.Bold, fontSize = 15.sp) }
}

/** Repeat-after-Kiko loop for one dictionary word. */
private class WordPractice(val app: TalkTownState, val w: Word) {
    val talker = Talker(app)
    val lang = AppLang.lang
    var stars by mutableIntStateOf(0)
    var heardText by mutableStateOf<String?>(null)
    private var awarded = 0

    fun start() = talker.say(w.text(lang), lang, listen = true, onHeard = { heard(it) })
    fun listen() = talker.listen(lang, { heard(it) })

    private fun heard(h: List<String>) {
        val st = Grader.stars(Grader.bestScore(h, w.answers(lang)), app.progress.ageBand)
        stars = st
        heardText = tr("I heard: ", "Nimesikia: ") + "\"${h.first()}\""
        if (st > awarded) { app.progress.addStars(st - awarded); awarded = st }
        if (st >= 2) app.progress.learn(w.id)
        if (st == 3) talker.say(Grader.praise(lang), lang, listen = false)
        else talker.say("${Grader.tryAgain(lang)} ${w.text(lang)}", lang, listen = true, onHeard = { heard(it) })
    }
}

/** One dictionary entry. Kiko says the word, then listens straight away for the child to repeat it. */
@Composable
fun WordDetail(app: TalkTownState, w: Word, onClose: () -> Unit) {
    val lang = AppLang.lang
    val practice = remember(w) { WordPractice(app, w) }
    var micAllowed by remember { mutableStateOf(app.micGranted()) }
    val target = w.text(lang)
    val ask = rememberMicRequest { ok -> micAllowed = ok; if (ok) practice.listen() }

    LaunchedEffect(w) {
        delay(300)
        if (app.listener.available && micAllowed) practice.start()
        else { app.say(target, lang); if (app.listener.available) ask() }
    }
    DisposableEffect(w) { onDispose { practice.talker.cancel() } }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.fillMaxWidth(0.94f).fillMaxHeight(0.9f).clip(RoundedCornerShape(30.dp)).background(Palette.Cream)
                .verticalScroll(rememberScrollState()).padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { RoundIconButton("✖️", Color.White, onClose, 44.dp) }
            Text(w.emoji, fontSize = 96.sp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(target, fontSize = 34.sp, fontWeight = FontWeight.ExtraBold, color = Palette.Ink)
                Spacer(Modifier.width(10.dp))
                SpeakChip(app, target, lang)
            }
            // Dictionary work needs the other language too: show the translation quietly.
            Text(tr("In Kiswahili: ", "Kwa Kiingereza: ") + w.text(lang.other()), fontSize = 17.sp, color = Palette.Ink.copy(alpha = 0.6f))
            Spacer(Modifier.height(10.dp))
            WhiteCard(Modifier.fillMaxWidth()) {
                if (lang == Lang.EN) {
                    Text("💡 What it means", fontWeight = FontWeight.ExtraBold, color = Palette.Grape)
                    Text(w.meaning, fontSize = 18.sp, color = Palette.Ink)
                    Spacer(Modifier.height(10.dp))
                }
                Text(tr("📝 Example", "📝 Mfano"), fontWeight = FontWeight.ExtraBold, color = Palette.Grape)
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
                    Text(w.example(lang), fontSize = 18.sp, color = Palette.Ink, modifier = Modifier.weight(1f))
                    SpeakChip(app, w.example(lang), lang)
                }
                if (lang == Lang.EN && w.note.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text("${Lang.EN.flag} English tip", fontWeight = FontWeight.ExtraBold, color = Palette.Orange)
                    Text(w.note, fontSize = 16.sp, color = Palette.Ink)
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(tr("Now you say it!", "Sasa sema wewe!"), fontWeight = FontWeight.ExtraBold, color = Palette.Ink, fontSize = 20.sp)
            Spacer(Modifier.height(8.dp))
            if (app.listener.available && micAllowed) TurnIndicator(app, practice.talker.phase, lang)
            else if (app.listener.available) FunButton(tr("🎤 Allow the microphone", "🎤 Ruhusu maikrofoni"), Palette.Berry) { ask() }
            if (practice.stars > 0) StarsEarned(practice.stars)
            practice.heardText?.let { Text(it, fontSize = 16.sp, color = Palette.Ink, textAlign = TextAlign.Center) }
            Spacer(Modifier.height(20.dp))
        }
    }
}

// ================================================================ Talk Café — conversations with Kiko

@Composable
fun TalkCafeScreen(app: TalkTownState, back: () -> Unit) {
    val lang = AppLang.lang
    var chat by remember { mutableStateOf<Chat?>(null) }
    val current = chat
    if (current != null) {
        ChatRoom(app, current) { chat = null }
        return
    }
    SkyBackground(top = Color(0xFFFFD29B), bottom = Color(0xFFFFF5E6)) {
        Column(Modifier.fillMaxSize()) {
            ScreenHeader(tr("Talk Café", "Mgahawa wa Maongezi"), "☕", back, app.progress.stars)
            Column(Modifier.padding(horizontal = 16.dp)) {
                Kiko(tr("Pick a chat and talk with me! I'll listen — just talk.", "Chagua mazungumzo! Nitakusikiliza — ongea tu."))
            }
            LazyColumn(
                contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f),
            ) {
                item {
                    val fc = remember(lang) { Talks.freeChat(lang) }
                    Row(
                        Modifier.fillMaxWidth().shadow(6.dp, RoundedCornerShape(24.dp)).clip(RoundedCornerShape(24.dp))
                            .background(Palette.Grape).clickable { chat = fc }.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(fc.emoji, fontSize = 42.sp)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(fc.title, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                            Text(tr("A new chat every time. Ask Kiko anything!", "Mazungumzo mapya kila mara. Muulize Kiko chochote!"),
                                fontSize = 14.sp, color = Color.White)
                        }
                        Text("▶", fontSize = 26.sp, color = Color.White)
                    }
                }
                items(Talks.forLang(lang).sortedBy { it.hard }) { c ->
                    Row(
                        Modifier.fillMaxWidth().shadow(5.dp, RoundedCornerShape(24.dp)).clip(RoundedCornerShape(24.dp))
                            .background(Color.White).clickable { chat = c }.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(c.emoji, fontSize = 42.sp)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(c.title, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold, color = Palette.Ink)
                            Text(
                                (if (c.hard) tr("⭐⭐⭐ Hard", "⭐⭐⭐ Ngumu") else tr("⭐ Easy", "⭐ Rahisi")) + " • " +
                                    tr("${c.turns.size}+ questions", "maswali ${c.turns.size}+"),
                                fontSize = 14.sp, color = if (c.hard) Palette.Berry else Palette.Grass, fontWeight = FontWeight.Bold,
                            )
                        }
                        Text("▶", fontSize = 26.sp, color = Palette.Orange)
                    }
                }
            }
        }
    }
}

private data class Bubble(
    val fromKiko: Boolean,
    val text: String,
    val stars: Int = 0,
    /** Words to highlight because the child left them out. */
    val missing: Set<String> = emptySet(),
)

/**
 * Runs one Talk Café chat as a real conversation lesson. The microphone opens by itself after every question.
 * Wrong or half answers get a gentle correction with the missing words highlighted, then another try.
 */
private class ChatController(val app: TalkTownState, val chat: Chat) {
    val lang = chat.lang
    val free = chat.free
    val talker = Talker(app)
    val bubbles = mutableStateListOf<Bubble>()
    var turnIdx by mutableIntStateOf(0)
    var total by mutableIntStateOf(0)
    var answered by mutableIntStateOf(0)
    /** Every chat grows: set questions first, then a few surprise questions. The open chat never runs out. */
    private val turns: MutableList<Turn> =
        (chat.turns + if (free) emptyList() else FreeTalk.groups(lang).take(3).flatten()).toMutableList()
    var tapMode by mutableStateOf(false)
    var finished by mutableStateOf(false)
    var offerChoice by mutableStateOf(false)
    var note by mutableStateOf<String?>(null)
    var onFinish: () -> Unit = {}
    private var started = false
    private var best = 0
    private var attempts = 0
    private var missedOnce = false
    private var lastLine = ""

    val turn: Turn?
        get() {
            if (free && !finished && turnIdx >= turns.size) turns += FreeTalk.groups(lang).flatten()
            return if (finished) null else turns.getOrNull(turnIdx)
        }
    /** The model answer, filled in with what Kiko knows about this child. */
    val model: String get() = turn?.let { Coach.render(it.model, lang, app.progress) } ?: ""
    private fun t(en: String, sw: String) = if (lang == Lang.SW) sw else en

    fun start() {
        if (started) return
        started = true
        if (free) kiko(t("Let's have a chat! You can ask me questions too. Say \"bye\" when you want to stop.",
            "Tuongee! Unaweza kuniuliza maswali pia. Sema \"kwaheri\" ukitaka kumaliza."), false) { askCurrent() }
        else askCurrent()
    }

    private fun kiko(text: String, listen: Boolean, after: () -> Unit = {}) {
        bubbles.add(Bubble(true, text))
        speak(text, listen, after)
    }

    private fun speak(text: String, listen: Boolean, after: () -> Unit = {}) {
        talker.say(text, lang, listen && !tapMode,
            onHeard = { heard(it) }, onSilence = { silent(it) }, onFail = { f, m -> failed(f, m) }, onSpoken = after)
    }

    /** Kiko corrects: says what to say, and shows the sentence with the missing words highlighted. */
    private fun correct(intro: String, said: String?) {
        val m = model
        val missing = if (said == null) emptySet() else Coach.missingWords(m, said).toSet()
        lastLine = t("Say: ", "Sema: ") + m
        bubbles.add(Bubble(true, intro))
        bubbles.add(Bubble(true, m, missing = missing))
        speak("$intro $m", listen = true)
    }

    private fun askCurrent() {
        if (turn == null) return finish()
        best = 0; attempts = 0; note = null; offerChoice = false; missedOnce = false
        lastLine = turn!!.ask
        kiko(turn!!.ask, listen = true)
    }

    private fun heard(h: List<String>) {
        val tn = turn ?: return
        val said = h.first()
        // Spoken commands work once Kiko has offered a choice.
        if (offerChoice || attempts > 0) when (Coach.command(h)) {
            "next" -> { bubbles.add(Bubble(false, said)); advance(); return }
            "again" -> { bubbles.add(Bubble(false, said)); tryAgain(); return }
        }
        if (free && FreeTalk.isBye(h)) { bubbles.add(Bubble(false, said)); finish(); return }
        Coach.learn(tn.slot, h, app.progress)
        val m = model
        val open = tn.keywords.isEmpty() // an open question: any real answer is a good answer
        val onTopic = open || Grader.containsKeyword(h, tn.keywords) || Grader.bestScore(h, m) >= 0.55f ||
            Coach.saysOwnName(tn.slot, h, app.progress)
        // The child asked Kiko something: answer it, then come back to the question.
        if (open || !onTopic) {
            val reply = FreeTalk.answerFor(h, lang, free)
            if (reply != null) {
                bubbles.add(Bubble(false, said))
                val back = lastLine
                kiko(reply, false) { kiko(back, listen = true) }
                return
            }
        }
        // The child answered before Kiko finished, so they missed part of it: say it again without marking them down.
        if (!onTopic && !missedOnce && (talker.lastInterrupted || app.listener.startedEarly)) {
            missedOnce = true
            bubbles.add(Bubble(false, said))
            kiko(t("Oops, I hadn't finished! Listen first, then answer. ", "Lo, sikuwa nimemaliza! Sikiliza kwanza, kisha jibu. ") + lastLine, listen = true)
            return
        }
        attempts++
        if (onTopic) {
            // A short answer is still a good answer. Kiko shows a longer way to say it and carries on.
            val whole = h.any { Coach.isWholeAnswer(m, it) }
            val st = if (whole) 3 else 2
            bubbles.add(Bubble(false, said, st))
            best = maxOf(best, st)
            val warm = if (open && FreeTalk.isChoice(tn.ask)) t("Good choice! ", "Chaguo zuri! ") + FreeTalk.reaction(h, lang)
            else if (open) FreeTalk.reaction(h, lang)
            else (Grader.praise(lang) + " " + Coach.reaction(tn.slot, lang, app.progress)).trim()
            val line = if (!whole && !open) warm + " " + t("You can also say: ", "Unaweza pia kusema: ") + m else warm
            kiko(line, false) { advance() }
            return
        }
        bubbles.add(Bubble(false, said, 1))
        best = maxOf(best, 1)
        if (attempts >= 3 || offerChoice) {
            offerChoice = true
            kiko(t("Well tried! Shall we try again, or move on? Say \"again\" or \"next\".",
                "Umejaribu vizuri! Tujaribu tena, au tuendelee? Sema \"tena\" au \"endelea\"."), listen = true)
        } else correct(t("Not quite. Let's try again! You can say:", "Si sawa kabisa. Tujaribu tena! Unaweza kusema:"), said)
    }

    /** The child is quiet: Kiko gently encourages now and then, but the mic stays open. */
    private fun silent(n: Int) {
        val tn = turn ?: return
        if (n == 3) kiko(t("Take your time! ", "Usijali, chukua muda wako! ") + tn.ask, listen = true)
        else if (n == 9) kiko(t("I'm still listening. Just talk to me!", "Bado ninakusikiliza. Ongea nami tu!"), listen = true)
    }

    fun tapped(choice: String) {
        if (turn == null) return
        talker.cancel()
        if (choice == model) {
            bubbles.add(Bubble(false, choice, 3))
            best = maxOf(best, 3)
            kiko(Grader.praise(lang) + " " + t("Now can you say it out loud?", "Sasa unaweza kusema kwa sauti?"), listen = true) {}
            // Saying it out loud is a bonus; move on after Kiko's praise if they stay quiet.
            offerChoice = true
        } else {
            bubbles.add(Bubble(false, choice, 0))
            correct(t("Hmm, that doesn't quite fit. The answer is:", "Hmm, hilo halifai. Jibu ni:"), null)
        }
    }

    fun tryAgain() {
        if (turn == null) return
        offerChoice = false
        attempts = 0
        correct(t("Let's try it together. Say:", "Tujaribu pamoja. Sema:"), null)
    }

    fun next() { talker.cancel(); advance() }
    fun endChat() { finish() }

    private fun failed(f: ListenFail, msg: String) {
        tapMode = true
        note = msg
        kiko(t("Let's tap the answers instead!", "Tugusa majibu badala yake!"), false)
    }

    fun useMic() {
        tapMode = false
        note = null
        if (turn != null) talker.listen(lang, { heard(it) }, { silent(it) }, { f, m -> failed(f, m) })
    }

    fun help() {
        if (turn == null) return
        note = t("💡 Try: ", "💡 Jaribu: ") + model
        speak(model, listen = true)
    }

    fun repeatQuestion() {
        val tn = turn ?: return
        note = null
        kiko(tn.ask, listen = true)
    }

    private fun advance() {
        total += best
        answered += 1
        app.progress.addStars(best)
        turnIdx += 1
        if (turn == null) finish() else askCurrent()
    }

    private fun finish() {
        if (finished) return
        finished = true
        offerChoice = false
        talker.cancel()
        kiko(t("What a brilliant chat! You answered $answered questions and earned $total stars. 🎉",
            "Mazungumzo mazuri sana! Umejibu maswali $answered na kupata nyota $total. 🎉"), false)
        app.progress.recordTalk()
        onFinish()
    }
}

@Composable
private fun ChatRoom(app: TalkTownState, chat: Chat, onExit: () -> Unit) {
    val ctl = remember(chat) { ChatController(app, chat) }
    val listState = rememberLazyListState()
    val cel = rememberCelebration()
    val little = app.progress.ageBand == 0
    val ask = rememberMicRequest { granted ->
        if (!granted) { ctl.tapMode = true; ctl.note = app.listener.message(ListenFail.NoPermission) }
        if (!ctl.finished && ctl.bubbles.isEmpty()) ctl.start() else if (granted) ctl.useMic()
    }
    LaunchedEffect(ctl) {
        ctl.onFinish = { cel.fire() }
        delay(350)
        when {
            !app.listener.available -> { ctl.tapMode = true; ctl.start() }
            !app.micGranted() -> ask()
            else -> ctl.start()
        }
    }
    DisposableEffect(ctl) { onDispose { ctl.talker.cancel() } }
    LaunchedEffect(ctl.bubbles.size) { if (ctl.bubbles.isNotEmpty()) listState.animateScrollToItem(ctl.bubbles.size - 1) }

    val turn = ctl.turn
    // Tap answers use what Kiko knows about this child (their name, age, favourite colour…).
    val choices = remember(ctl, ctl.turnIdx, app.progress.facts, app.progress.age) {
        turn?.let { (it.wrong + ctl.model).shuffled() } ?: emptyList()
    }

    SkyBackground(top = Color(0xFFFFD29B), bottom = Color(0xFFFFF5E6)) {
        Column(Modifier.fillMaxSize()) {
            ScreenHeader(chat.title, chat.emoji, onExit, app.progress.stars)
            LazyColumn(
                state = listState, modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(ctl.bubbles) { b -> ChatBubble(app, b, ctl.lang) }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)).background(Color.White).padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (ctl.finished || turn == null) {
                    StarsEarned(minOf(3, (ctl.total + 2) / maxOf(1, ctl.answered)))
                    Spacer(Modifier.height(8.dp))
                    FunButton(tr("Back to the café ☕", "Rudi mgahawani ☕"), Palette.Orange, Modifier.fillMaxWidth(), onClick = onExit)
                } else {
                    if (!ctl.tapMode) TurnIndicator(app, ctl.talker.phase, ctl.lang)
                    // Little ones (and anyone without a working mic) also get answer buttons.
                    if (ctl.tapMode || (little && app.progress.answerButtons)) {
                        if (!ctl.tapMode) Spacer(Modifier.height(6.dp))
                        Text(tr("Say it or tap it:", "Sema au gusa:"), fontWeight = FontWeight.Bold, color = Palette.Ink)
                        choices.forEach { c ->
                            OptionTile(c, 0, false, Modifier.fillMaxWidth().padding(vertical = 4.dp)) { ctl.tapped(c) }
                        }
                    }
                    ctl.note?.let { Text(it, color = Palette.Grape, textAlign = TextAlign.Center, fontSize = 15.sp, modifier = Modifier.padding(top = 6.dp)) }
                    if (ctl.offerChoice) {
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            FunButton(tr("🔁 Try again", "🔁 Jaribu tena"), Palette.Sea, Modifier.weight(1f), fontSize = 17) { ctl.tryAgain() }
                            FunButton(tr("Next ▶", "Endelea ▶"), Palette.Grass, Modifier.weight(1f), fontSize = 17) { ctl.next() }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.Center, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                        if (ctl.free) TextButton(onClick = { ctl.endChat() }) { Text(tr("👋 Finish", "👋 Maliza"), fontSize = 15.sp) }
                        TextButton(onClick = { ctl.help() }) { Text(tr("💡 Help", "💡 Msaada"), fontSize = 15.sp) }
                        TextButton(onClick = { ctl.repeatQuestion() }) { Text(tr("🔁 Ask again", "🔁 Uliza tena"), fontSize = 15.sp) }
                        if (ctl.tapMode && app.listener.available) TextButton(onClick = {
                            if (app.micGranted()) ctl.useMic() else ask()
                        }) { Text(tr("🎤 Use my voice", "🎤 Tumia sauti"), fontSize = 15.sp) }
                    }
                }
            }
        }
        CelebrationLayer(cel)
    }
}

@Composable
private fun ChatBubble(app: TalkTownState, b: Bubble, lang: Lang) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (b.fromKiko) Arrangement.Start else Arrangement.End,
        verticalAlignment = Alignment.Bottom) {
        if (b.fromKiko) Text("🦜", fontSize = 32.sp)
        Column(
            Modifier.widthIn(max = 290.dp).padding(horizontal = 6.dp)
                .shadow(3.dp, RoundedCornerShape(20.dp)).clip(RoundedCornerShape(20.dp))
                .background(if (b.fromKiko) Color.White else Palette.Grape)
                .clickable { app.say(b.text, lang) }.padding(12.dp),
        ) {
            if (b.missing.isNotEmpty()) {
                Text(highlighted(b.text, b.missing), fontSize = 19.sp, color = Palette.Ink, fontWeight = FontWeight.SemiBold)
                Text(tr("✏️ Orange words were missing", "✏️ Maneno ya rangi ya chungwa yalikosekana"), fontSize = 12.sp, color = Palette.Orange)
            } else {
                Text(b.text, fontSize = 18.sp, color = if (b.fromKiko) Palette.Ink else Color.White, fontWeight = FontWeight.SemiBold)
            }
            if (!b.fromKiko && b.stars > 0) Text("⭐".repeat(b.stars), fontSize = 16.sp)
        }
        if (!b.fromKiko) Text(app.progress.avatar, fontSize = 32.sp)
    }
}

/** The correct sentence, with the words the child missed in bold orange. */
private fun highlighted(text: String, missing: Set<String>): AnnotatedString = buildAnnotatedString {
    text.split(" ").forEachIndexed { i, token ->
        if (i > 0) append(" ")
        val key = Grader.normalize(token)
        if (key.isNotEmpty() && key in missing) {
            withStyle(SpanStyle(color = Palette.Orange, fontWeight = FontWeight.Black, textDecoration = TextDecoration.Underline)) { append(token) }
        } else append(token)
    }
}

// ================================================================ Say It! — pronunciation practice (always listening)

private class SayItController(val app: TalkTownState) {
    val talker = Talker(app)
    val lang = AppLang.lang
    var sentence by mutableStateOf(false)
    val pool = Words.forAge(app.progress.ageBand).shuffled()
    var idx by mutableIntStateOf(0)
    var stars by mutableIntStateOf(0)
    var feedback by mutableStateOf<String?>(null)
    var micOn by mutableStateOf(false)
    var onWin: () -> Unit = {}
    private var awarded = 0
    private var attempts = 0

    /** Easy and hard sentences, mixed. */
    val sentences = FreeTalk.sentences(lang, app.progress)
    val hard: Boolean get() = sentence && sentences[idx % sentences.size].second

    val word: Word get() = pool[idx % pool.size]
    val target: String get() = if (sentence) sentences[idx % sentences.size].first else word.text(lang)
    private val answers: List<String> get() = if (sentence) listOf(target) else word.answers(lang)

    fun begin() {
        awarded = 0; attempts = 0; stars = 0; feedback = null
        talker.say(target, lang, micOn, onHeard = { heard(it) }, onSilence = { silent(it) }, onFail = { f, m -> failed(f, m) })
    }

    fun next() { idx += 1; begin() }

    private fun heard(h: List<String>) {
        attempts++
        val st = Grader.stars(Grader.bestScore(h, answers), app.progress.ageBand)
        stars = st
        feedback = tr("I heard: ", "Nimesikia: ") + "\"${h.first()}\""
        if (st > awarded) { app.progress.addStars(st - awarded); awarded = st }
        if (st >= 2 && !sentence) app.progress.learn(word.id)
        when {
            st == 3 -> { onWin(); talker.say(Grader.praise(lang), lang, false, onSpoken = { next() }) }
            attempts >= 3 || (st == 2 && attempts >= 2) -> talker.say(Grader.praise(lang), lang, false, onSpoken = { next() })
            else -> talker.say("${Grader.tryAgain(lang)} $target", lang, true,
                onHeard = { heard(it) }, onSilence = { silent(it) }, onFail = { f, m -> failed(f, m) })
        }
    }

    private fun silent(n: Int) {
        if (n == 3) talker.say(tr("Your turn! Say: ", "Zamu yako! Sema: ") + target, lang, true,
            onHeard = { heard(it) }, onSilence = { silent(it) }, onFail = { f, m -> failed(f, m) })
    }

    private fun failed(f: ListenFail, msg: String) {
        micOn = false
        feedback = msg
    }
}

@Composable
fun SayItScreen(app: TalkTownState, back: () -> Unit) {
    val ctl = remember { SayItController(app) }
    val cel = rememberCelebration()
    val lang = ctl.lang
    val w = ctl.word
    val target = ctl.target
    val ask = rememberMicRequest { granted -> ctl.micOn = granted && app.listener.available; ctl.begin() }
    LaunchedEffect(ctl) {
        ctl.onWin = { cel.fire() }
        delay(300)
        if (app.listener.available && !app.micGranted()) ask()
        else { ctl.micOn = app.listener.available; ctl.begin() }
    }
    DisposableEffect(ctl) { onDispose { ctl.talker.cancel() } }

    SkyBackground(top = Color(0xFFFFB3C9), bottom = Color(0xFFFFF0F5)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            ScreenHeader(tr("Say It!", "Sema!"), "🎤", back, app.progress.stars)
            Column(Modifier.padding(horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                if (app.progress.ageBand >= 1) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CategoryChip(tr("🔤 Word", "🔤 Neno"), !ctl.sentence) { ctl.sentence = false; ctl.begin() }
                        CategoryChip(tr("💬 Sentence", "💬 Sentensi"), ctl.sentence) { ctl.sentence = true; ctl.begin() }
                    }
                }
                Spacer(Modifier.height(14.dp))
                WhiteCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        if (ctl.sentence) {
                            Text("💬", fontSize = 70.sp)
                            Text(if (ctl.hard) tr("⭐⭐⭐ Hard", "⭐⭐⭐ Ngumu") else tr("⭐ Easy", "⭐ Rahisi"), fontSize = 15.sp,
                                fontWeight = FontWeight.Bold, color = if (ctl.hard) Palette.Berry else Palette.Grass)
                        } else Text(w.emoji, fontSize = 110.sp)
                        Text(target, fontSize = if (ctl.sentence) 24.sp else 40.sp, fontWeight = FontWeight.ExtraBold,
                            color = Palette.Ink, textAlign = TextAlign.Center)
                        if (ctl.stars > 0) StarsEarned(ctl.stars)
                        ctl.feedback?.let { Text(it, fontSize = 16.sp, color = Palette.Ink, textAlign = TextAlign.Center) }
                    }
                }
                Spacer(Modifier.height(16.dp))
                if (ctl.micOn) TurnIndicator(app, ctl.talker.phase, lang)
                else if (app.listener.available) FunButton(tr("🎤 Use my voice", "🎤 Tumia sauti yangu"), Palette.Berry) {
                    if (app.micGranted()) { ctl.micOn = true; ctl.begin() } else ask()
                }
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    FunButton(tr("🔊 Again", "🔊 Tena"), Palette.Sea, Modifier.weight(1f)) { ctl.begin() }
                    FunButton(tr("Next ▶", "Ijayo ▶"), Palette.Grass, Modifier.weight(1f)) { ctl.next() }
                }
                Spacer(Modifier.height(30.dp))
            }
        }
        CelebrationLayer(cel)
    }
}

// ================================================================ Quiz School

@Composable
fun QuizScreen(app: TalkTownState, back: () -> Unit) {
    var questions by remember { mutableStateOf<List<QuizQ>?>(null) }
    val qs = questions
    SkyBackground(top = Color(0xFFC9B3FF), bottom = Color(0xFFF3EEFF)) {
        Column(Modifier.fillMaxSize()) {
            ScreenHeader(tr("Quiz School", "Shule ya Maswali"), "🏫", back, app.progress.stars)
            if (qs == null) {
                Column(Modifier.padding(18.dp).verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                    Kiko(tr("Ready for a quiz? Let's go!", "Uko tayari kwa maswali? Twende!"))
                    Spacer(Modifier.height(20.dp))
                    FunButton(tr("▶ Start the quiz", "▶ Anza maswali"), Palette.Grape, Modifier.fillMaxWidth()) {
                        questions = QuizMaker.make(app.progress.ageBand, listOf(AppLang.lang))
                    }
                }
            } else {
                QuizRun(app, qs, onAgain = { questions = null }, onBack = back)
            }
        }
    }
}

@Composable
private fun QuizRun(app: TalkTownState, qs: List<QuizQ>, onAgain: () -> Unit, onBack: () -> Unit) {
    val lang = AppLang.lang
    var idx by remember(qs) { mutableIntStateOf(0) }
    var score by remember(qs) { mutableIntStateOf(0) }
    var picked by remember(qs) { mutableIntStateOf(-1) }
    var recorded by remember(qs) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val cel = rememberCelebration()

    if (idx >= qs.size) {
        val pct = if (qs.isEmpty()) 0 else score * 100 / qs.size
        val stars = when { pct >= 90 -> 3; pct >= 60 -> 2; else -> 1 }
        LaunchedEffect(qs) {
            if (!recorded) {
                recorded = true
                app.progress.recordQuiz(pct)
                app.progress.addStars(score)
                if (stars >= 2) cel.fire()
                app.say(
                    if (pct >= 60) tr("Fantastic! You got $score out of ${qs.size}!", "Hongera! Umepata $score kati ya ${qs.size}!")
                    else tr("Good try! You got $score out of ${qs.size}. Let's practise more!", "Jitihada nzuri! Umepata $score kati ya ${qs.size}. Tujizoeze zaidi!"),
                    lang,
                )
            }
        }
        Box(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Text(if (pct >= 60) "🏆" else "💪", fontSize = 100.sp)
                Text("$score / ${qs.size}", fontSize = 48.sp, fontWeight = FontWeight.Black, color = Palette.Ink)
                Text("$pct%", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Palette.Grape)
                StarsEarned(stars, size = 48)
                Text("+$score ⭐", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Palette.Ink)
                Spacer(Modifier.height(24.dp))
                FunButton(tr("🔁 Play again", "🔁 Cheza tena"), Palette.Grape, Modifier.fillMaxWidth(), onClick = onAgain)
                Spacer(Modifier.height(10.dp))
                FunButton(tr("🏘️ Back to town", "🏘️ Rudi mjini"), Palette.Sea, Modifier.fillMaxWidth(), onClick = onBack)
            }
            CelebrationLayer(cel)
        }
        return
    }

    val q = qs[idx]
    val emojiOptions = q.speak != null
    LaunchedEffect(qs, idx) {
        delay(250)
        app.say(q.prompt, q.promptLang)
        q.speak?.let { app.speaker.speak(it, q.optLang, queue = true) }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        LinearProgressIndicator(progress = { idx.toFloat() / qs.size }, modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(50)),
            color = Palette.Grass, trackColor = Color.White)
        Text(tr("Question ${idx + 1} of ${qs.size}", "Swali ${idx + 1} kati ya ${qs.size}"), fontWeight = FontWeight.Bold, color = Palette.Ink, modifier = Modifier.padding(top = 6.dp))
        Spacer(Modifier.height(10.dp))
        WhiteCard(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(q.big, fontSize = 90.sp)
                Text(q.prompt, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = Palette.Ink, textAlign = TextAlign.Center)
                if (q.speak != null) {
                    Spacer(Modifier.height(6.dp))
                    FunButton(tr("🔊 Hear it again", "🔊 Sikiliza tena"), Palette.Sea) { app.say(q.speak, q.optLang) }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        q.options.chunked(2).forEachIndexed { row, pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEachIndexed { col, opt ->
                    val i = row * 2 + col
                    val state = when {
                        picked < 0 -> 0
                        i == q.answer -> 1
                        i == picked -> 2
                        else -> 0
                    }
                    OptionTile(opt, state, emojiOptions, Modifier.weight(1f).padding(vertical = 6.dp)) {
                        if (picked >= 0) return@OptionTile
                        picked = i
                        val right = i == q.answer
                        if (right) { score += 1; app.say(Grader.praise(lang), lang) }
                        else if (!emojiOptions) app.say(q.options[q.answer], q.optLang)
                        scope.launch {
                            delay(if (right) 1100 else 1900)
                            picked = -1
                            idx += 1
                        }
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

// ================================================================ Story Corner

@Composable
fun StoriesScreen(app: TalkTownState, back: () -> Unit) {
    var story by remember { mutableStateOf<Story?>(null) }
    val s = story
    if (s != null) { StoryReader(app, s) { story = null }; return }
    val sw = AppLang.lang == Lang.SW
    SkyBackground(top = Color(0xFF8EE6D9), bottom = Color(0xFFEFFFFB)) {
        Column(Modifier.fillMaxSize()) {
            ScreenHeader(tr("Story Corner", "Kona ya Hadithi"), "📚", back, app.progress.stars)
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item { Kiko(tr("Pick a story! I'll read it to you.", "Chagua hadithi, nitakusomea!")) }
                items(Stories.all) { st ->
                    Row(
                        Modifier.fillMaxWidth().shadow(5.dp, RoundedCornerShape(24.dp)).clip(RoundedCornerShape(24.dp))
                            .background(Color.White).clickable { story = st }.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(st.emoji, fontSize = 46.sp)
                        Spacer(Modifier.width(14.dp))
                        Text(if (sw) st.titleSw else st.titleEn, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold,
                            color = Palette.Ink, modifier = Modifier.weight(1f))
                        Text("📖", fontSize = 26.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun StoryReader(app: TalkTownState, story: Story, onExit: () -> Unit) {
    val lang = AppLang.lang
    val sw = lang == Lang.SW
    var page by remember(story) { mutableIntStateOf(0) }
    var qIdx by remember(story) { mutableIntStateOf(0) }
    var picked by remember(story) { mutableIntStateOf(-1) }
    var correct by remember(story) { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val cel = rememberCelebration()
    val reading = page < story.pages.size

    fun text(p: Page) = if (sw) p.sw else p.en
    LaunchedEffect(story, page, qIdx) {
        delay(300)
        if (reading) app.say(text(story.pages[page]), lang)
        else if (qIdx < story.questions.size) {
            val q = story.questions[qIdx]
            app.say(if (sw) q.sw else q.en, lang)
        } else {
            app.progress.recordStory()
            app.progress.addStars(correct + 1)
            cel.fire()
            app.say(tr("The end! Well done!", "Mwisho! Hongera!"), lang)
        }
    }

    SkyBackground(top = Color(0xFF8EE6D9), bottom = Color(0xFFEFFFFB)) {
        Column(Modifier.fillMaxSize()) {
            ScreenHeader(if (sw) story.titleSw else story.titleEn, story.emoji, onExit, app.progress.stars)
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (reading) {
                    val p = story.pages[page]
                    WhiteCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(p.emoji, fontSize = 120.sp)
                            Text(text(p), fontSize = 25.sp, fontWeight = FontWeight.Bold, color = Palette.Ink, textAlign = TextAlign.Center)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(tr("Page ${page + 1} / ${story.pages.size}", "Ukurasa ${page + 1} / ${story.pages.size}"), color = Palette.Ink, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        FunButton("◀", Palette.Sea, Modifier.weight(1f), enabled = page > 0) { page -= 1 }
                        FunButton("🔊", Palette.Orange, Modifier.weight(1f)) { app.say(text(p), lang) }
                        FunButton("▶", Palette.Grass, Modifier.weight(1f)) { page += 1 }
                    }
                } else if (qIdx < story.questions.size) {
                    val q = story.questions[qIdx]
                    Kiko(tr("Question time!", "Wakati wa maswali!"))
                    Spacer(Modifier.height(10.dp))
                    WhiteCard(Modifier.fillMaxWidth()) {
                        Text(if (sw) q.sw else q.en, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = Palette.Ink)
                    }
                    Spacer(Modifier.height(10.dp))
                    q.options.forEachIndexed { i, (oEn, oSw) ->
                        val state = when { picked < 0 -> 0; i == q.answer -> 1; i == picked -> 2; else -> 0 }
                        OptionTile(if (sw) oSw else oEn, state, false, Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                            if (picked >= 0) return@OptionTile
                            picked = i
                            if (i == q.answer) { correct += 1; app.say(Grader.praise(lang), lang) }
                            else app.say(tr("Not quite!", "Si sahihi!"), lang)
                            scope.launch { delay(1500); picked = -1; qIdx += 1 }
                        }
                    }
                } else {
                    Text("🎉", fontSize = 100.sp)
                    Text(tr("The End!", "Mwisho!"), fontSize = 40.sp, fontWeight = FontWeight.Black, color = Palette.Ink)
                    Text("$correct / ${story.questions.size} ✔️   +${correct + 1} ⭐", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Palette.Ink)
                    Spacer(Modifier.height(20.dp))
                    FunButton(tr("📖 Read it again", "📖 Soma tena"), Palette.Teal, Modifier.fillMaxWidth()) { page = 0; qIdx = 0; correct = 0 }
                    Spacer(Modifier.height(10.dp))
                    FunButton(tr("📚 More stories", "📚 Hadithi zaidi"), Palette.Grass, Modifier.fillMaxWidth(), onClick = onExit)
                }
            }
        }
        CelebrationLayer(cel)
    }
}
