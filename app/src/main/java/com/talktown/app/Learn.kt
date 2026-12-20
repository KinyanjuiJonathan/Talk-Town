package com.talktown.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// ================================================================ Word House — Dictionary / Kamusi

@Composable
fun WordHouseScreen(app: TalkTownState, back: () -> Unit) {
    var query by remember { mutableStateOf("") }
    var cat by remember { mutableStateOf<String?>(null) }
    var open by remember { mutableStateOf<Word?>(null) }
    val list = remember(query, cat) { Words.search(query, cat) }

    SkyBackground(top = Color(0xFF9BE0FF), bottom = Color(0xFFE8F7FF)) {
        Column(Modifier.fillMaxSize()) {
            ScreenHeader("Word House", "📖", back, app.progress.stars)
            Text(
                "Dictionary • Kamusi — ${Words.all.size} words", fontSize = 15.sp, fontWeight = FontWeight.Bold,
                color = Palette.Ink, modifier = Modifier.padding(horizontal = 18.dp),
            )
            OutlinedTextField(
                value = query, onValueChange = { query = it }, singleLine = true,
                placeholder = { Text("🔍 Type a word… / Andika neno…") },
                shape = RoundedCornerShape(22.dp),
                textStyle = LocalTextStyle.current.copy(fontSize = 20.sp),
                colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = Color.White, unfocusedContainerColor = Color.White),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
            )
            LazyRow(contentPadding = PaddingValues(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { CategoryChip("🌍 All", cat == null) { cat = null } }
                items(Words.categoryEmoji.entries.toList()) { (c, e) -> CategoryChip("$e $c", cat == c) { cat = c } }
            }
            Spacer(Modifier.height(8.dp))
            LazyColumn(
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 30.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f),
            ) {
                if (list.isEmpty()) item { Kiko("Hmm, I don't know that word yet. Try another one!") }
                items(list) { w ->
                    val learned = w.id in app.progress.learned
                    Row(
                        Modifier.fillMaxWidth().shadow(4.dp, RoundedCornerShape(22.dp)).clip(RoundedCornerShape(22.dp))
                            .background(Color.White).clickable { open = w; app.say(w.en, Lang.EN) }.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(w.emoji, fontSize = 40.sp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(w.en, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold, color = Palette.Ink)
                            Text(w.sw, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = Palette.Grape)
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

@Composable
fun WordDetail(app: TalkTownState, w: Word, onClose: () -> Unit) {
    var practiseLang by remember(w) { mutableStateOf(app.defaultLang()) }
    var awarded by remember(w, practiseLang) { mutableIntStateOf(0) }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.fillMaxWidth(0.94f).fillMaxHeight(0.9f).clip(RoundedCornerShape(30.dp)).background(Palette.Cream)
                .verticalScroll(rememberScrollState()).padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { RoundIconButton("✖️", Color.White, onClose, 44.dp) }
            Text(w.emoji, fontSize = 96.sp)
            WordLine(app, "🇬🇧", w.en, Lang.EN)
            WordLine(app, "🇰🇪", w.sw, Lang.SW)
            Spacer(Modifier.height(10.dp))
            WhiteCard(Modifier.fillMaxWidth()) {
                Text("💡 What it means", fontWeight = FontWeight.ExtraBold, color = Palette.Grape)
                Text(w.meaning, fontSize = 18.sp, color = Palette.Ink)
                Spacer(Modifier.height(10.dp))
                Text("📝 Examples • Mifano", fontWeight = FontWeight.ExtraBold, color = Palette.Grape)
                ExampleLine(app, w.exEn, Lang.EN)
                ExampleLine(app, w.exSw, Lang.SW)
                if (w.note.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text("🇬🇧 British English tip", fontWeight = FontWeight.ExtraBold, color = Palette.Orange)
                    Text(w.note, fontSize = 16.sp, color = Palette.Ink)
                }
            }
            Spacer(Modifier.height(14.dp))
            Text("Now you say it! • Sasa sema wewe!", fontWeight = FontWeight.ExtraBold, color = Palette.Ink, fontSize = 18.sp)
            Spacer(Modifier.height(6.dp))
            LangToggle(practiseLang) { practiseLang = it }
            Spacer(Modifier.height(10.dp))
            SayPractice(app, w.text(practiseLang), practiseLang) { st ->
                if (st > awarded) { app.progress.addStars(st - awarded); awarded = st }
                if (st >= 2) app.progress.learn(w.id)
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun WordLine(app: TalkTownState, flag: String, text: String, lang: Lang) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 3.dp)) {
        Text("$flag  $text", fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, color = Palette.Ink)
        Spacer(Modifier.width(10.dp))
        SpeakChip(app, text, lang)
    }
}

@Composable
private fun ExampleLine(app: TalkTownState, text: String, lang: Lang) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
        Text("${lang.flag} $text", fontSize = 17.sp, color = Palette.Ink, modifier = Modifier.weight(1f))
        SpeakChip(app, text, lang)
    }
}

// ================================================================ Talk Café — conversations with Kiko

@Composable
fun TalkCafeScreen(app: TalkTownState, back: () -> Unit) {
    var lang by remember { mutableStateOf(app.defaultLang()) }
    var chat by remember { mutableStateOf<Chat?>(null) }
    val current = chat
    if (current != null) {
        ChatRoom(app, current) { chat = null }
        return
    }
    SkyBackground(top = Color(0xFFFFD29B), bottom = Color(0xFFFFF5E6)) {
        Column(Modifier.fillMaxSize()) {
            ScreenHeader("Talk Café", "☕", back, app.progress.stars)
            Column(Modifier.padding(horizontal = 16.dp)) {
                Kiko(if (lang == Lang.EN) "Pick a chat and talk with me!" else "Chagua mazungumzo tuzungumze!")
                Spacer(Modifier.height(10.dp))
                LangToggle(lang) { lang = it }
            }
            LazyColumn(
                contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f),
            ) {
                items(Talks.forLang(lang)) { c ->
                    Row(
                        Modifier.fillMaxWidth().shadow(5.dp, RoundedCornerShape(24.dp)).clip(RoundedCornerShape(24.dp))
                            .background(Color.White).clickable { chat = c }.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(c.emoji, fontSize = 42.sp)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(c.title, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold, color = Palette.Ink)
                            Text("${c.turns.size} questions", fontSize = 14.sp, color = Palette.Ink.copy(alpha = 0.7f))
                        }
                        Text("▶", fontSize = 26.sp, color = Palette.Orange)
                    }
                }
            }
        }
    }
}

private data class Bubble(val fromKiko: Boolean, val text: String, val stars: Int = 0)

@Composable
private fun ChatRoom(app: TalkTownState, chat: Chat, onExit: () -> Unit) {
    val lang = chat.lang
    val bubbles = remember(chat) { mutableStateListOf<Bubble>() }
    var turnIdx by remember(chat) { mutableIntStateOf(0) }
    var best by remember(chat) { mutableIntStateOf(0) }
    var showResult by remember(chat) { mutableStateOf(false) }
    var total by remember(chat) { mutableIntStateOf(0) }
    var tapMode by remember(chat) { mutableStateOf(!app.listener.available || app.progress.ageBand == 0) }
    var note by remember(chat) { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()
    val cel = rememberCelebration()
    val done = turnIdx >= chat.turns.size
    val turn = if (done) null else chat.turns[turnIdx]
    val choices = remember(chat, turnIdx) { turn?.let { (it.wrong + it.model).shuffled() } ?: emptyList() }
    val en = lang == Lang.EN

    LaunchedEffect(chat, turnIdx) {
        delay(350)
        if (turn != null) {
            bubbles.add(Bubble(true, turn.ask))
            app.say(turn.ask, lang)
        } else {
            val msg = if (en) "What a brilliant chat! You earned $total stars. 🎉" else "Mazungumzo mazuri sana! Umepata nyota $total. 🎉"
            bubbles.add(Bubble(true, msg))
            app.say(msg, lang)
            app.progress.recordTalk()
            cel.fire()
        }
    }
    LaunchedEffect(bubbles.size) { if (bubbles.isNotEmpty()) listState.animateScrollToItem(bubbles.size - 1) }

    fun answered(said: String, st: Int) {
        val t = turn ?: return
        bubbles.add(Bubble(false, said, st))
        best = maxOf(best, st)
        if (st > 0) showResult = true
        val reply = when {
            st == 3 -> Grader.praise(lang)
            st == 0 -> if (en) "Hmm, that doesn't quite fit. Try again!" else "Hmm, hilo halifai. Jaribu tena!"
            else -> (if (en) "${Grader.tryAgain(lang)} You can say: " else "${Grader.tryAgain(lang)} Unaweza kusema: ") + "\"${t.model}\""
        }
        bubbles.add(Bubble(true, reply))
        app.say(reply, lang)
    }

    fun next() {
        total += best
        app.progress.addStars(best)
        best = 0
        showResult = false
        note = null
        turnIdx += 1
    }

    SkyBackground(top = Color(0xFFFFD29B), bottom = Color(0xFFFFF5E6)) {
        Column(Modifier.fillMaxSize()) {
            ScreenHeader(chat.title, chat.emoji, onExit, app.progress.stars)
            LazyColumn(
                state = listState, modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(bubbles) { b -> ChatBubble(app, b, lang) }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)).background(Color.White).padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (turn == null) {
                    StarsEarned(minOf(3, (total + 2) / maxOf(1, chat.turns.size)))
                    Spacer(Modifier.height(8.dp))
                    FunButton(if (en) "Back to the café ☕" else "Rudi kwenye mgahawa ☕", Palette.Orange, Modifier.fillMaxWidth(), onClick = onExit)
                } else {
                    if (!showResult) {
                        if (tapMode) {
                            Text(if (en) "Tap your answer:" else "Gusa jibu lako:", fontWeight = FontWeight.Bold, color = Palette.Ink)
                            choices.forEach { c ->
                                OptionTile(c, 0, false, Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                                    answered(c, if (c == turn.model) 3 else 0)
                                }
                            }
                        } else {
                            MicButton(app, lang, onHeard = { heard ->
                                val st = when {
                                    Grader.containsKeyword(heard, turn.keywords) -> 3
                                    Grader.bestScore(heard, turn.model) >= 0.6f -> 2
                                    else -> 1
                                }
                                answered(heard.first(), st)
                            }, onFail = { note = it })
                        }
                        note?.let { Text(it, color = Palette.Berry, textAlign = TextAlign.Center, fontSize = 15.sp) }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 8.dp)) {
                            TextButton(onClick = {
                                note = (if (en) "💡 Try: " else "💡 Jaribu: ") + turn.model
                                app.say(turn.model, lang)
                            }) { Text(if (en) "💡 Help me" else "💡 Nisaidie", fontSize = 16.sp) }
                            if (app.listener.available) TextButton(onClick = { tapMode = !tapMode }) {
                                Text(if (tapMode) "🎤 Speak instead" else "👆 Tap instead", fontSize = 16.sp)
                            }
                        }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            if (best < 3) FunButton(if (en) "🔁 Try again" else "🔁 Jaribu tena", Palette.Sea, Modifier.weight(1f)) {
                                bubbles.add(Bubble(true, turn.ask)); app.say(turn.ask, lang)
                                showResult = false
                            }
                            FunButton(if (en) "Next ▶" else "Endelea ▶", Palette.Grass, Modifier.weight(1f)) { next() }
                        }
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
            Text(b.text, fontSize = 18.sp, color = if (b.fromKiko) Palette.Ink else Color.White, fontWeight = FontWeight.SemiBold)
            if (!b.fromKiko && b.stars > 0) Text("⭐".repeat(b.stars), fontSize = 16.sp)
        }
        if (!b.fromKiko) Text(app.progress.avatar, fontSize = 32.sp)
    }
}

// ================================================================ Say It! — pronunciation practice

@Composable
fun SayItScreen(app: TalkTownState, back: () -> Unit) {
    var lang by remember { mutableStateOf(app.defaultLang()) }
    val pool = remember { Words.forAge(app.progress.ageBand).shuffled() }
    var idx by remember { mutableIntStateOf(0) }
    var sentence by remember { mutableStateOf(false) }
    val w = pool[idx % pool.size]
    val target = if (sentence) w.example(lang) else w.text(lang)
    var awarded by remember(idx, lang, sentence) { mutableIntStateOf(0) }
    val cel = rememberCelebration()
    LaunchedEffect(idx, lang, sentence) { delay(300); app.say(target, lang) }

    SkyBackground(top = Color(0xFFFFB3C9), bottom = Color(0xFFFFF0F5)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            ScreenHeader("Say It!", "🎤", back, app.progress.stars)
            Column(Modifier.padding(horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                LangToggle(lang) { lang = it }
                if (app.progress.ageBand >= 1) {
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CategoryChip("🔤 Word", !sentence) { sentence = false }
                        CategoryChip("💬 Sentence", sentence) { sentence = true }
                    }
                }
                Spacer(Modifier.height(14.dp))
                WhiteCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(w.emoji, fontSize = 110.sp)
                        Text(target, fontSize = if (sentence) 24.sp else 40.sp, fontWeight = FontWeight.ExtraBold,
                            color = Palette.Ink, textAlign = TextAlign.Center)
                        Text(if (lang == Lang.EN) "🇰🇪 ${if (sentence) w.exSw else w.sw}" else "🇬🇧 ${if (sentence) w.exEn else w.en}",
                            fontSize = 17.sp, color = Palette.Grape, textAlign = TextAlign.Center)
                        Spacer(Modifier.height(8.dp))
                        FunButton(if (lang == Lang.EN) "🔊 Listen" else "🔊 Sikiliza", Palette.Sea) { app.say(target, lang) }
                    }
                }
                Spacer(Modifier.height(16.dp))
                SayPractice(app, target, lang) { st ->
                    if (st > awarded) { app.progress.addStars(st - awarded); awarded = st }
                    if (st == 3) { cel.fire(); app.progress.learn(w.id) }
                }
                Spacer(Modifier.height(16.dp))
                FunButton(if (lang == Lang.EN) "Next word ▶" else "Neno lingine ▶", Palette.Grass, Modifier.fillMaxWidth()) { idx += 1 }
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
            ScreenHeader("Quiz School", "🏫", back, app.progress.stars)
            if (qs == null) {
                Column(Modifier.padding(18.dp).verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                    Kiko("Ready for a quiz? Pick a language!\nUko tayari? Chagua lugha!")
                    Spacer(Modifier.height(20.dp))
                    val band = app.progress.ageBand
                    FunButton("🇬🇧 English quiz", Palette.Sea, Modifier.fillMaxWidth()) { questions = QuizMaker.make(band, listOf(Lang.EN)) }
                    Spacer(Modifier.height(12.dp))
                    FunButton("🇰🇪 Maswali ya Kiswahili", Palette.Grass, Modifier.fillMaxWidth()) { questions = QuizMaker.make(band, listOf(Lang.SW)) }
                    Spacer(Modifier.height(12.dp))
                    FunButton("🇬🇧🇰🇪 Mix them up!", Palette.Berry, Modifier.fillMaxWidth()) { questions = QuizMaker.make(band, listOf(Lang.EN, Lang.SW)) }
                }
            } else {
                QuizRun(app, qs, onAgain = { questions = null }, onBack = back)
            }
        }
    }
}

@Composable
private fun QuizRun(app: TalkTownState, qs: List<QuizQ>, onAgain: () -> Unit, onBack: () -> Unit) {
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
                app.say(if (pct >= 60) "Fantastic! You got $score out of ${qs.size}!" else "Good try! You got $score out of ${qs.size}. Let's practise more!", Lang.EN)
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
                FunButton("🔁 Play again", Palette.Grape, Modifier.fillMaxWidth(), onClick = onAgain)
                Spacer(Modifier.height(10.dp))
                FunButton("🏘️ Back to town", Palette.Sea, Modifier.fillMaxWidth(), onClick = onBack)
            }
            CelebrationLayer(cel)
        }
        return
    }

    val q = qs[idx]
    val emojiOptions = q.speak != null
    LaunchedEffect(qs, idx) {
        delay(250)
        app.say(q.prompt.replace("_____", "blank"), q.promptLang)
        q.speak?.let { app.speaker.speak(it, q.promptLang, queue = true) }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        LinearProgressIndicator(progress = { idx.toFloat() / qs.size }, modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(50)),
            color = Palette.Grass, trackColor = Color.White)
        Text("Question ${idx + 1} of ${qs.size}", fontWeight = FontWeight.Bold, color = Palette.Ink, modifier = Modifier.padding(top = 6.dp))
        Spacer(Modifier.height(10.dp))
        WhiteCard(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(q.big, fontSize = 90.sp)
                Text(q.prompt, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = Palette.Ink, textAlign = TextAlign.Center)
                if (q.speak != null) {
                    Spacer(Modifier.height(6.dp))
                    FunButton("🔊 Hear it again", Palette.Sea) { app.say(q.speak, q.promptLang) }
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
                        if (right) { score += 1; app.say(Grader.praise(Lang.EN), Lang.EN) }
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
    SkyBackground(top = Color(0xFF8EE6D9), bottom = Color(0xFFEFFFFB)) {
        Column(Modifier.fillMaxSize()) {
            ScreenHeader("Story Corner", "📚", back, app.progress.stars)
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item { Kiko("Pick a story! I'll read it to you.\nChagua hadithi, nitakusomea!") }
                items(Stories.all) { st ->
                    Row(
                        Modifier.fillMaxWidth().shadow(5.dp, RoundedCornerShape(24.dp)).clip(RoundedCornerShape(24.dp))
                            .background(Color.White).clickable { story = st }.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(st.emoji, fontSize = 46.sp)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(st.titleEn, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = Palette.Ink)
                            Text(st.titleSw, fontSize = 16.sp, color = Palette.Teal, fontWeight = FontWeight.SemiBold)
                        }
                        Text("📖", fontSize = 26.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun StoryReader(app: TalkTownState, story: Story, onExit: () -> Unit) {
    val focus = app.progress.focus
    val showEn = focus != 1
    val showSw = focus != 0
    var page by remember(story) { mutableIntStateOf(0) }
    var qIdx by remember(story) { mutableIntStateOf(0) }
    var picked by remember(story) { mutableIntStateOf(-1) }
    var correct by remember(story) { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val cel = rememberCelebration()
    val reading = page < story.pages.size
    val qLang = if (focus == 1) Lang.SW else Lang.EN

    fun readPage(p: Page) {
        if (showEn) app.speaker.speak(p.en, Lang.EN)
        if (showSw) app.speaker.speak(p.sw, Lang.SW, queue = showEn)
    }
    LaunchedEffect(story, page, qIdx) {
        delay(300)
        if (reading) readPage(story.pages[page])
        else if (qIdx < story.questions.size) {
            val q = story.questions[qIdx]
            app.say(if (qLang == Lang.EN) q.en else q.sw, qLang)
        } else {
            app.progress.recordStory()
            app.progress.addStars(correct + 1)
            cel.fire()
            app.say(if (qLang == Lang.EN) "The end! Well done!" else "Mwisho! Hongera!", qLang)
        }
    }

    SkyBackground(top = Color(0xFF8EE6D9), bottom = Color(0xFFEFFFFB)) {
        Column(Modifier.fillMaxSize()) {
            ScreenHeader(story.titleEn, story.emoji, onExit, app.progress.stars)
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (reading) {
                    val p = story.pages[page]
                    WhiteCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(p.emoji, fontSize = 120.sp)
                            if (showEn) Text(p.en, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Palette.Ink, textAlign = TextAlign.Center)
                            if (showEn && showSw) Spacer(Modifier.height(10.dp))
                            if (showSw) Text(p.sw, fontSize = if (showEn) 20.sp else 24.sp, fontWeight = FontWeight.SemiBold,
                                color = if (showEn) Palette.Teal else Palette.Ink, textAlign = TextAlign.Center)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("Page ${page + 1} / ${story.pages.size}", color = Palette.Ink, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        FunButton("◀", Palette.Sea, Modifier.weight(1f), enabled = page > 0) { page -= 1 }
                        FunButton("🔊", Palette.Orange, Modifier.weight(1f)) { readPage(p) }
                        FunButton("▶", Palette.Grass, Modifier.weight(1f)) { page += 1 }
                    }
                } else if (qIdx < story.questions.size) {
                    val q = story.questions[qIdx]
                    Kiko(if (qLang == Lang.EN) "Question time! • Wakati wa maswali!" else "Wakati wa maswali!")
                    Spacer(Modifier.height(10.dp))
                    WhiteCard(Modifier.fillMaxWidth()) {
                        if (showEn) Text(q.en, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = Palette.Ink)
                        if (showSw) Text(q.sw, fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = Palette.Teal)
                    }
                    Spacer(Modifier.height(10.dp))
                    q.options.forEachIndexed { i, (oEn, oSw) ->
                        val label = when { showEn && showSw -> "$oEn\n$oSw"; showSw -> oSw; else -> oEn }
                        val state = when { picked < 0 -> 0; i == q.answer -> 1; i == picked -> 2; else -> 0 }
                        OptionTile(label, state, false, Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                            if (picked >= 0) return@OptionTile
                            picked = i
                            if (i == q.answer) { correct += 1; app.say(Grader.praise(qLang), qLang) }
                            else app.say(if (qLang == Lang.EN) "Not quite!" else "Si sahihi!", qLang)
                            scope.launch { delay(1500); picked = -1; qIdx += 1 }
                        }
                    }
                } else {
                    Text("🎉", fontSize = 100.sp)
                    Text(if (qLang == Lang.EN) "The End!" else "Mwisho!", fontSize = 40.sp, fontWeight = FontWeight.Black, color = Palette.Ink)
                    Text("$correct / ${story.questions.size} ✔️   +${correct + 1} ⭐", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Palette.Ink)
                    Spacer(Modifier.height(20.dp))
                    FunButton("📖 Read it again", Palette.Teal, Modifier.fillMaxWidth()) { page = 0; qIdx = 0; correct = 0 }
                    Spacer(Modifier.height(10.dp))
                    FunButton("📚 More stories", Palette.Grass, Modifier.fillMaxWidth(), onClick = onExit)
                }
            }
        }
        CelebrationLayer(cel)
    }
}
