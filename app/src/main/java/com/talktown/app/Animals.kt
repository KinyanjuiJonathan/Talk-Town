package com.talktown.app

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// ================================================================ Animal Farm — names, sounds and babies

private class Animal(
    val emoji: String, val en: String, val sw: String,
    val soundEn: String, val soundSw: String,
    val babyEn: String, val babySw: String,
    val pitch: Float,
) {
    val name: String get() = tr(en, sw)
    val sound: String get() = tr(soundEn, soundSw)
    val baby: String get() = tr(babyEn, babySw)
    /** True when the baby has its own special name (not just "baby monkey"). */
    val specialBaby: Boolean get() = !babyEn.startsWith("baby") && (AppLang.lang == Lang.EN || !babySw.startsWith("mtoto wa"))
    fun soundLine(): String = if (soundEn.isBlank()) tr("The $en is very quiet.", "${cap(sw)} hana sauti kubwa.")
    else tr("The $en says: $soundEn!", "${cap(sw)} hulia: $soundSw!")
    fun babyLine(): String = tr("A baby $en is called a $babyEn.", "Mtoto wa $sw anaitwa $babySw.")
    private fun cap(s: String) = s.replaceFirstChar { it.uppercase() }
}

private val animals = listOf(
    Animal("🐄", "cow", "ng'ombe", "Moo, moo", "Moo, moo", "calf", "ndama", 0.7f),
    Animal("🐐", "goat", "mbuzi", "Meh-eh-eh", "Mee, mee", "kid", "mwanambuzi", 1.3f),
    Animal("🐑", "sheep", "kondoo", "Baa, baa", "Baa, baa", "lamb", "mwanakondoo", 1.2f),
    Animal("🐶", "dog", "mbwa", "Woof, woof", "Bwe, bwe", "puppy", "mtoto wa mbwa", 0.9f),
    Animal("🐱", "cat", "paka", "Miaow", "Nyau, nyau", "kitten", "mtoto wa paka", 1.5f),
    Animal("🐔", "hen", "kuku", "Cluck, cluck", "Ko, ko, ko", "chick", "kifaranga", 1.4f),
    Animal("🐓", "rooster", "jogoo", "Cock-a-doodle-doo", "Kokoriko", "chick", "kifaranga", 1.3f),
    Animal("🦆", "duck", "bata", "Quack, quack", "Kwak, kwak", "duckling", "mtoto wa bata", 1.3f),
    Animal("🐷", "pig", "nguruwe", "Oink, oink", "Oink, oink", "piglet", "mtoto wa nguruwe", 0.9f),
    Animal("🐴", "horse", "farasi", "Neigh", "Hii-hii-hii", "foal", "mtoto wa farasi", 1.1f),
    Animal("🦁", "lion", "simba", "Roar", "Grrr", "cub", "mtoto wa simba", 0.5f),
    Animal("🐘", "elephant", "tembo", "Pawooo", "Paaa", "calf", "ndama wa tembo", 0.6f),
    Animal("🐒", "monkey", "tumbili", "Ooh ooh, ah ah", "Uu uu, aa aa", "baby monkey", "mtoto wa tumbili", 1.5f),
    Animal("🐸", "frog", "chura", "Croak, croak", "Kroo, kroo", "tadpole", "kiluwiluwi", 0.8f),
    Animal("🐦", "bird", "ndege", "Tweet, tweet", "Chwi, chwi", "chick", "kinda", 1.8f),
    Animal("🦉", "owl", "bundi", "Hoot, hoot", "Huu, huu", "owlet", "mtoto wa bundi", 0.8f),
    Animal("🐍", "snake", "nyoka", "Hisss", "Sssss", "baby snake", "mtoto wa nyoka", 1.0f),
    Animal("🦋", "butterfly", "kipepeo", "", "", "caterpillar", "kiwavi", 1.2f),
)

/** If [text] mentions an animal Kiko knows, a little fact about its sound and its baby. */
fun animalFact(text: String): String? {
    val t = " " + Grader.normalize(text) + " "
    val a = animals.filter { t.contains(" " + Grader.normalize(it.name) + " ") }.maxByOrNull { it.name.length } ?: return null
    return "${a.emoji} ${a.soundLine()} ${a.babyLine()}"
}

@Composable
fun AnimalsScreen(app: TalkTownState, back: () -> Unit) {
    val lang = AppLang.lang
    var open by remember { mutableStateOf<Animal?>(null) }
    var playing by remember { mutableStateOf(false) }
    if (playing) { AnimalQuiz(app) { playing = false }; return }

    SkyBackground(top = Color(0xFFB6F0A8), bottom = Color(0xFFF3FFEF)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            ScreenHeader(tr("Animal Farm", "Shamba la Wanyama"), "🐾", back, app.progress.stars)
            Column(Modifier.padding(horizontal = 16.dp)) {
                Kiko(tr("Tap an animal to hear its name, its sound and its baby!", "Gusa mnyama usikie jina lake, sauti yake na mtoto wake!"))
                Spacer(Modifier.height(10.dp))
                FunButton(tr("🎮 Play the animal game", "🎮 Cheza mchezo wa wanyama"), Palette.Berry, Modifier.fillMaxWidth()) { playing = true }
                Spacer(Modifier.height(12.dp))
                animals.chunked(3).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { a ->
                            Column(
                                Modifier.weight(1f).padding(vertical = 5.dp).shadow(5.dp, RoundedCornerShape(22.dp)).clip(RoundedCornerShape(22.dp))
                                    .background(Color.White).clickable { open = a }.padding(vertical = 12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(a.emoji, fontSize = 50.sp)
                                Text(a.name, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = Palette.Ink)
                            }
                        }
                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
                Spacer(Modifier.height(30.dp))
            }
        }
        open?.let { a -> AnimalCard(app, a, lang) { open = null } }
    }
}

@Composable
private fun AnimalCard(app: TalkTownState, a: Animal, lang: Lang, onClose: () -> Unit) {
    val scale = remember(a) { Animatable(0.6f) }
    val scope = rememberCoroutineScope()
    fun bounce() { scope.launch { scale.snapTo(1.25f); scale.animateTo(1f, spring(dampingRatio = 0.3f)) } }
    fun playSound() {
        bounce()
        if (a.soundEn.isBlank()) app.say(a.soundLine(), lang)
        else app.speaker.speak(a.sound, lang, pitch = a.pitch)
    }
    LaunchedEffect(a) {
        scale.animateTo(1f, spring(dampingRatio = 0.4f))
        app.speaker.speak(a.name, lang)
        if (a.soundEn.isNotBlank()) app.speaker.speak(a.sound, lang, queue = true, pitch = a.pitch)
    }
    Dialog(onDismissRequest = { app.speaker.stop(); onClose() }) {
        Column(
            Modifier.clip(RoundedCornerShape(30.dp)).background(Palette.Cream).padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(a.emoji, fontSize = 120.sp, modifier = Modifier.graphicsLayer { scaleX = scale.value; scaleY = scale.value }.clickable { playSound() })
            Text(a.name, fontSize = 34.sp, fontWeight = FontWeight.Black, color = Palette.Ink)
            Spacer(Modifier.height(8.dp))
            Text(a.soundLine(), fontSize = 18.sp, color = Palette.Ink, textAlign = TextAlign.Center)
            Text("🍼 " + a.babyLine(), fontSize = 18.sp, color = Palette.Grape, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FunButton(tr("🔊 Name", "🔊 Jina"), Palette.Sea, Modifier.weight(1f), fontSize = 16) { bounce(); app.say(a.name, lang) }
                FunButton(tr("🎵 Sound", "🎵 Sauti"), Palette.Orange, Modifier.weight(1f), fontSize = 16) { playSound() }
                FunButton(tr("🍼 Baby", "🍼 Mtoto"), Palette.Grape, Modifier.weight(1f), fontSize = 16) { app.say(a.babyLine(), lang) }
            }
            Spacer(Modifier.height(10.dp))
            TextButton(onClick = { app.speaker.stop(); onClose() }) { Text(tr("Close", "Funga"), fontSize = 17.sp) }
        }
    }
}

private class AnimalQ(val big: String, val prompt: String, val options: List<Animal>, val answer: Int, val teach: String)

private fun makeAnimalQ(): AnimalQ {
    val type = (0..2).random()
    val pool = when (type) {
        0 -> animals.filter { it.soundEn.isNotBlank() }
        1 -> animals.filter { it.specialBaby }.distinctBy { it.baby }
        else -> animals
    }
    val target = pool.random()
    val others = animals.filter { it.en != target.en && (type != 1 || it.baby != target.baby) }.shuffled().take(3)
    val opts = (others + target).shuffled()
    val teach = target.soundLine() + " " + target.babyLine()
    return when (type) {
        0 -> AnimalQ("🎵", tr("Who says: ${target.sound}?", "Nani hulia: ${target.sound}?"), opts, opts.indexOf(target), teach)
        1 -> AnimalQ("🍼", tr("Whose baby is the ${target.baby}?", "${target.baby} ni mtoto wa nani?"), opts, opts.indexOf(target), teach)
        else -> AnimalQ(target.emoji, tr("What animal is this?", "Huyu ni mnyama gani?"), opts, opts.indexOf(target), teach)
    }
}

@Composable
private fun AnimalQuiz(app: TalkTownState, onExit: () -> Unit) {
    val lang = AppLang.lang
    val total = 8
    var round by remember { mutableIntStateOf(0) }
    val qs = remember(round) { List(total) { makeAnimalQ() } }
    var qi by remember { mutableIntStateOf(0) }
    var score by remember { mutableIntStateOf(0) }
    var picked by remember { mutableIntStateOf(-1) }
    var done by remember { mutableStateOf(false) }
    val ear = remember { AnswerEar(app) }
    val cel = rememberCelebration()
    DisposableEffect(Unit) { onDispose { ear.stop() } }
    var reveal by remember(round, qi) { mutableStateOf(false) }
    val showKeys = app.progress.answerButtons || !ear.micOn || reveal || picked >= 0

    val q = qs[qi.coerceIn(0, total - 1)]
    // When the picture is the question, the tiles show only words so the picture doesn't give it away.
    val nameOnly = q.big != "🎵" && q.big != "🍼"
    val choose: (Int) -> Unit = { i ->
        if (picked < 0 && !done) {
            picked = i
            val right = i == q.answer
            if (right) score++
            // A right answer just gets praise; the explanation is only for a wrong one.
            ear.say(if (right) Grader.praise(lang) else Grader.tryAgain(lang) + " " + tr("It is the ${q.options[q.answer].name}. ", "Ni ${q.options[q.answer].name}. ") + q.teach, lang) {
                picked = -1
                if (qi + 1 >= total) done = true else qi++
            }
        }
    }
    LaunchedEffect(round, qi, done) {
        delay(300)
        if (!done) ear.ask(q.prompt, lang, q.options.map { listOf(it.name) }) { choose(it) }
        else {
            app.progress.addStars(score / 2 + 1)
            app.progress.recordGame()
            if (score >= 6) cel.fire()
            ear.say(tr("You got $score out of $total. Well done!", "Umepata $score kati ya $total. Hongera!"), lang)
        }
    }

    SkyBackground(top = Color(0xFFB6F0A8), bottom = Color(0xFFF3FFEF)) {
        Column(Modifier.fillMaxSize()) {
            ScreenHeader(tr("Animal Game", "Mchezo wa Wanyama"), "🐾", onExit, app.progress.stars)
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                if (done) {
                    Text(if (score >= 6) "🏆" else "💪", fontSize = 100.sp)
                    Text("$score / $total", fontSize = 46.sp, fontWeight = FontWeight.Black, color = Palette.Ink)
                    StarsEarned(when { score >= 8 -> 3; score >= 6 -> 2; else -> 1 }, size = 46)
                    Spacer(Modifier.height(20.dp))
                    FunButton(tr("🔁 Play again", "🔁 Cheza tena"), Palette.Berry, Modifier.fillMaxWidth()) { score = 0; qi = 0; done = false; round++ }
                    Spacer(Modifier.height(10.dp))
                    FunButton(tr("🐾 Back to the animals", "🐾 Rudi kwa wanyama"), Palette.Grass, Modifier.fillMaxWidth(), onClick = onExit)
                } else {
                    LinearProgressIndicator(progress = { qi.toFloat() / total }, modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(50)),
                        color = Palette.Grass, trackColor = Color.White)
                    Spacer(Modifier.height(10.dp))
                    WhiteCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(q.big, fontSize = 96.sp)
                            Text(q.prompt, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = Palette.Ink, textAlign = TextAlign.Center)
                            if (picked >= 0 && picked != q.answer) Text(q.teach, fontSize = 16.sp, color = Palette.Grape, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    (if (showKeys) q.options else emptyList()).chunked(2).forEachIndexed { r, pair ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            pair.forEachIndexed { c, a ->
                                val i = r * 2 + c
                                val state = when { picked < 0 -> 0; i == q.answer -> 1; i == picked -> 2; else -> 0 }
                                OptionTile(if (nameOnly) a.name else "${a.emoji} ${a.name}", state, false, Modifier.weight(1f).padding(vertical = 6.dp)) { choose(i) }
                            }
                        }
                    }
                    if (!showKeys) TextButton(onClick = { reveal = true }) { Text(tr("👀 Show the answers", "👀 Onyesha majibu"), fontSize = 16.sp) }
                    if (ear.micOn && picked < 0) {
                        Spacer(Modifier.height(6.dp))
                        TurnIndicator(app, ear.talker.phase, lang)
                    }
                }
                Spacer(Modifier.height(30.dp))
            }
        }
        CelebrationLayer(cel)
    }
}
