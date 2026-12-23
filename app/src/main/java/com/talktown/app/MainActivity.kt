package com.talktown.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

class MainActivity : ComponentActivity() {
    private lateinit var app: TalkTownState

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        app = TalkTownState(applicationContext)
        setContent { TalkTownTheme { TalkTownApp(app) } }
    }

    override fun onPause() {
        super.onPause()
        app.quietBeeps(false)
        app.interrupt.stop()
        app.listener.stop()
        app.speaker.stop()
    }

    override fun onDestroy() {
        app.release()
        super.onDestroy()
    }
}

enum class Screen { Onboarding, Town, WordHouse, TalkCafe, SayIt, Quiz, Stories, Games, Memory, Bubbles, Spell, KikoSays, Stickers, Parent, Setup, MicTest, Maths, Animals, Spot, CarPhotos, Art, Virtues, Brain, Friend, Geo }

@Composable
fun TalkTownApp(app: TalkTownState) {
    var stack by remember {
        mutableStateOf(
            when {
                !app.progress.onboarded -> listOf(Screen.Onboarding)
                !app.progress.setupDone -> listOf(Screen.Town, Screen.Setup)
                else -> listOf(Screen.Town)
            }
        )
    }
    val go: (Screen) -> Unit = { s -> app.speaker.stop(); stack = stack + s }
    val back: () -> Unit = {
        app.speaker.stop(); app.listener.stop()
        if (stack.size > 1) stack = stack.dropLast(1)
    }
    BackHandler(enabled = stack.size > 1) { back() }
    // Each part of the town has its own voice.
    VoiceNow.style = when (stack.last()) {
        Screen.Friend -> VoiceStyle.Friend
        Screen.Maths, Screen.Quiz, Screen.Spell, Screen.Brain, Screen.Geo -> VoiceStyle.Teacher
        Screen.Stories, Screen.Virtues -> VoiceStyle.Storyteller
        else -> VoiceStyle.Kiko
    }

    LaunchedEffect(Unit) {
        app.progress.registerVisit()
        app.listener.refreshOffline(listOf("en-GB", "en-US", "sw-KE"))
        delay(1500)
        app.update = Updater.check(app.context)
    }

    Box(Modifier.fillMaxSize().background(if (AppTheme.on) AppTheme.look.top else Palette.Sky).systemBarsPadding()) {
        when (stack.last()) {
            Screen.Onboarding -> OnboardingScreen(app) { stack = listOf(Screen.Town, Screen.Setup) }
            Screen.Town -> TownScreen(app, go)
            Screen.WordHouse -> WordHouseScreen(app, back)
            Screen.TalkCafe -> TalkCafeScreen(app, back)
            Screen.SayIt -> SayItScreen(app, back)
            Screen.Quiz -> QuizScreen(app, back)
            Screen.Stories -> StoriesScreen(app, back)
            Screen.Games -> GamesHubScreen(app, back, go)
            Screen.Memory -> MemoryGame(app, back)
            Screen.Bubbles -> BubblePopGame(app, back)
            Screen.Spell -> SpellGame(app, back)
            Screen.KikoSays -> KikoSaysGame(app, back)
            Screen.Stickers -> StickerAlbumScreen(app, back)
            Screen.Parent -> ParentCornerScreen(app, back, go)
            Screen.MicTest -> MicTestScreen(app, back)
            Screen.Maths -> MathsScreen(app, back)
            Screen.Art -> ArtScreen(app, back)
            Screen.Brain -> BrainScreen(app, back)
            Screen.Friend -> FriendScreen(app, back)
            Screen.Geo -> GeoScreen(app, back)
            Screen.Virtues -> VirtuesScreen(app, back)
            Screen.Animals -> AnimalsScreen(app, back)
            Screen.Spot -> SpotScreen(app, back, go)
            Screen.CarPhotos -> CarPhotosScreen(app, back)
            Screen.Setup -> SetupScreen(app) {
                app.listener.refreshOffline(listOf("en-GB", "en-US", "sw-KE"))
                back()
            }
        }
        UpdateDialog(app)
    }
}

// ---------------------------------------------------------------- Update pop-up

@Composable
fun UpdateDialog(app: TalkTownState) {
    val info = app.update
    if (info != null) UpdateDialogContent(app, info)
}

@Composable
private fun UpdateDialogContent(app: TalkTownState, info: UpdateInfo) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var downloading by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var message by remember { mutableStateOf<String?>(null) }
    var file by remember { mutableStateOf<File?>(null) }

    fun installNow(f: File) {
        val opened = Updater.install(ctx, f)
        message = if (opened) "Tap Install to finish the update. 🎉"
        else "Please allow Talk Town to install updates, then come back and tap Update now again."
    }

    AlertDialog(
        onDismissRequest = { if (!downloading) app.update = null },
        containerColor = Color.White,
        title = { Text("🎉 A new Talk Town is here!", fontWeight = FontWeight.ExtraBold) },
        text = {
            Column {
                Text("Version ${info.versionName} has new fun things to learn.", fontSize = 16.sp)
                if (info.notes.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(info.notes.take(280), fontSize = 14.sp, color = Palette.Ink.copy(alpha = 0.75f))
                }
                if (downloading) {
                    Spacer(Modifier.height(12.dp))
                    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth(), color = Palette.Grass)
                    Text("Downloading… ${(progress * 100).toInt()}%", fontSize = 14.sp)
                }
                message?.let { Spacer(Modifier.height(8.dp)); Text(it, fontSize = 14.sp, color = Palette.Grape) }
            }
        },
        confirmButton = {
            Button(
                enabled = !downloading,
                colors = ButtonDefaults.buttonColors(containerColor = Palette.Grass),
                onClick = {
                    val ready = file
                    if (ready != null && ready.exists()) installNow(ready) else {
                    downloading = true
                    message = null
                    scope.launch {
                        try {
                            val f = Updater.download(ctx, info) { progress = it }
                            file = f
                            installNow(f)
                        } catch (e: Exception) {
                            message = "The download didn't work. Check the internet and try again."
                        } finally {
                            downloading = false
                        }
                    }
                    }
                },
            ) { Text("Update now", fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(enabled = !downloading, onClick = { app.update = null }) { Text("Later") }
        },
    )
}

// ---------------------------------------------------------------- Onboarding

private val avatars = listOf("🦁", "🐘", "🦒", "🦓", "🐒", "🐢", "🦋", "🐬", "🦄", "🐼", "🐯", "🐸")

@Composable
fun OnboardingScreen(app: TalkTownState, onDone: () -> Unit) {
    val p = app.progress
    var step by remember { mutableIntStateOf(0) }
    LaunchedEffect(step) {
        delay(400)
        when (step) {
            0 -> { app.say("Hello! I'm Kiko. Welcome to Talk Town!", Lang.EN); app.speaker.speak("Jambo! Karibu!", Lang.SW, queue = true) }
            1 -> app.say("What's your name?", Lang.EN)
            2 -> app.say("Pick your animal friend!", Lang.EN)
            3 -> app.say("How old are you?", Lang.EN)
            4 -> app.say("What would you like to learn?", Lang.EN)
        }
    }
    SkyBackground {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(24.dp))
            Text("Talk Town", fontSize = 46.sp, fontWeight = FontWeight.Black, color = Color.White)
            Text("English • Kiswahili", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Palette.Ink)
            Spacer(Modifier.height(20.dp))
            when (step) {
                0 -> {
                    Kiko("Hello! I'm Kiko the parrot. 🦜\nJambo! Karibu Talk Town!", size = 90)
                    Spacer(Modifier.height(30.dp))
                    FunButton("Let's go! ▶", Palette.Grass, Modifier.fillMaxWidth()) { step = 1 }
                }
                1 -> {
                    Kiko("What's your name? A grown-up can type it.\nJina lako ni nani?")
                    Spacer(Modifier.height(20.dp))
                    OutlinedTextField(
                        value = p.name, onValueChange = { p.name = it.take(20) },
                        singleLine = true, placeholder = { Text("Your name") },
                        shape = RoundedCornerShape(20.dp), textStyle = LocalTextStyle.current.copy(fontSize = 24.sp),
                        colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = Color.White, unfocusedContainerColor = Color.White),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(20.dp))
                    FunButton("Next ▶", Palette.Grass, Modifier.fillMaxWidth()) { step = 2 }
                }
                2 -> {
                    Kiko("Pick your animal friend!\nChagua rafiki yako!")
                    Spacer(Modifier.height(16.dp))
                    avatars.chunked(4).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            row.forEach { a ->
                                val sel = a == p.avatar
                                Box(
                                    Modifier.padding(6.dp).size(72.dp).shadow(4.dp, CircleShape).clip(CircleShape)
                                        .background(if (sel) Palette.Sun else Color.White)
                                        .border(if (sel) 4.dp else 0.dp, Palette.Orange, CircleShape)
                                        .clickable { p.avatar = a },
                                    contentAlignment = Alignment.Center,
                                ) { Text(a, fontSize = 38.sp) }
                            }
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                    FunButton("Next ▶", Palette.Grass, Modifier.fillMaxWidth()) { step = 3 }
                }
                3 -> {
                    Kiko("How old are you?\nUna miaka mingapi?")
                    Spacer(Modifier.height(16.dp))
                    (1..10).chunked(5).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            row.forEach { n ->
                                val sel = p.age == n
                                Box(
                                    Modifier.padding(5.dp).size(60.dp).shadow(4.dp, CircleShape).clip(CircleShape)
                                        .background(if (sel) Palette.Sun else Color.White)
                                        .border(if (sel) 4.dp else 0.dp, Palette.Orange, CircleShape)
                                        .clickable { p.chooseAge(n) },
                                    contentAlignment = Alignment.Center,
                                ) { Text("$n", fontSize = 28.sp, fontWeight = FontWeight.Black, color = Palette.Ink) }
                            }
                        }
                    }
                    Text(
                        when (p.ageBand) { 0 -> "🐣 Tiny Talkers"; 1 -> "🐥 Little Explorers"; else -> "🦅 Super Speakers" },
                        fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = Palette.Ink, modifier = Modifier.padding(top = 8.dp),
                    )
                    Spacer(Modifier.height(20.dp))
                    FunButton("Next ▶", Palette.Grass, Modifier.fillMaxWidth()) { step = 4 }
                }
                else -> {
                    Kiko("Which language shall we learn first? You can switch any time on the home screen.\nTujifunze lugha gani kwanza?")
                    Spacer(Modifier.height(16.dp))
                    listOf("🗣️ English", "🇰🇪 Kiswahili").forEachIndexed { i, label ->
                        val sel = p.focus == i
                        Box(
                            Modifier.fillMaxWidth().padding(vertical = 6.dp).shadow(4.dp, RoundedCornerShape(24.dp))
                                .clip(RoundedCornerShape(24.dp)).background(if (sel) Palette.Sun else Color.White)
                                .clickable { p.focus = i }.padding(18.dp),
                        ) { Text(label, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = Palette.Ink) }
                    }
                    if (p.focus != 1) {
                        Spacer(Modifier.height(14.dp))
                        Text("Which English? • Kiingereza kipi?", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = Palette.Ink)
                        Spacer(Modifier.height(6.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("🇬🇧 British", "🇺🇸 American").forEachIndexed { i, label ->
                                val sel = p.accent == i
                                Box(
                                    Modifier.weight(1f).shadow(4.dp, RoundedCornerShape(20.dp)).clip(RoundedCornerShape(20.dp))
                                        .background(if (sel) Palette.Sun else Color.White)
                                        .clickable {
                                            p.accent = i
                                            if (i == 1) app.speaker.speak("Hi! This is American English.", Lang.EN, us = true)
                                            else app.speaker.speak("Hello! This is British English.", Lang.EN, us = false)
                                        }
                                        .padding(vertical = 14.dp),
                                    contentAlignment = Alignment.Center,
                                ) { Text(label, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = Palette.Ink, textAlign = TextAlign.Center) }
                            }
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                    FunButton("Open Talk Town! 🏘️", Palette.Berry, Modifier.fillMaxWidth()) {
                        p.onboarded = true
                        p.saveProfile()
                        onDone()
                    }
                }
            }
            Spacer(Modifier.height(40.dp))
        }
    }
}

// ---------------------------------------------------------------- Town map (home)

private data class Place(val screen: Screen, val emoji: String, val title: String, val sub: String, val color: Color)

private fun places() = listOf(
    Place(Screen.Friend, "🤗", tr("Friend's Corner", "Kona ya Rafiki"), tr("Play with your friend", "Cheza na rafiki yako"), Color(0xFF7B61FF)),
    Place(Screen.TalkCafe, "☕", tr("Talk Café", "Mgahawa"), tr("Chat with Kiko", "Ongea na Kiko"), Color(0xFFFF8C42)),
    Place(Screen.WordHouse, "📖", tr("Word House", "Kamusi"), tr("Dictionary", "Maana ya maneno"), Color(0xFF00A6F4)),
    Place(Screen.SayIt, "🎤", tr("Say It!", "Sema!"), tr("Speak & win stars", "Ongea, shinda nyota"), Color(0xFFFF5C8A)),
    Place(Screen.Maths, "🔢", tr("Number Land", "Hesabu"), tr("Maths from the start", "Hesabu tangu mwanzo"), Color(0xFFE8A200)),
    Place(Screen.Animals, "🐾", tr("Animal Farm", "Wanyama"), tr("Sounds & babies", "Sauti na watoto wao"), Color(0xFF5BB450)),
    Place(Screen.Art, "🎨", tr("Art Studio", "Sanaa"), tr("Draw and colour", "Chora na upake rangi"), Color(0xFFD6336C)),
    Place(Screen.Virtues, "🕊️", tr("Good Heart", "Moyo Mwema"), tr("Bible stories & virtues", "Hadithi za Biblia na maadili"), Color(0xFFB7791F)),
    Place(Screen.Brain, "🧩", tr("Brain Games", "Michezo ya Akili"), tr("Chess, draughts, puzzles", "Sataranji, drafti, mafumbo"), Color(0xFF3B5BDB)),
    Place(Screen.Geo, "🌍", tr("World Explorer", "Mvumbuzi wa Dunia"), tr("Countries, maps & flags", "Nchi, ramani na bendera"), Color(0xFF14B8A6)),
    Place(Screen.Spot, "⏱️", tr("Quick Spot", "Tambua Haraka"), tr("Beat the clock", "Shindana na saa"), Color(0xFFE8590C)),
    Place(Screen.Quiz, "🏫", tr("Quiz School", "Maswali"), tr("Test yourself", "Jipime"), Color(0xFF8E5CF7)),
    Place(Screen.Stories, "📚", tr("Story Corner", "Hadithi"), tr("Listen to stories", "Sikiliza hadithi"), Color(0xFF14B8A6)),
    Place(Screen.Games, "🎡", tr("Games Park", "Michezo"), tr("Play & learn", "Cheza ujifunze"), Color(0xFF3CC46A)),
    Place(Screen.Stickers, "🌟", tr("Sticker Album", "Stika"), tr("Your prizes", "Zawadi zako"), Color(0xFFF2A900)),
    Place(Screen.Parent, "🔒", tr("Grown-ups", "Wazazi"), tr("Progress & settings", "Maendeleo na mipangilio"), Color(0xFF64748B)),
)

private fun tips() = if (AppLang.lang == Lang.SW) listOf(
    "Gusa jengo ili uanze! 🏘️",
    "Asante ni neno la shukrani! 🙏",
    "Kila nyota 10 zinakupa stika mpya! 🌟",
    "Jaribu Mgahawa uongee nami! ☕",
    "Haraka haraka haina baraka! 🐢",
    "Tafadhali ni neno la adabu! 🥺",
) else listOf(
    "Tap a building to start! 🏘️",
    if (AccentPref.us) "In Britain, a sweater is called a jumper! 🧶" else "In America, a jumper is called a sweater! 🧶",
    "Every 10 stars wins you a new sticker! 🌟",
    "Try Talk Café and chat with me! ☕",
    if (AccentPref.us) "In Britain, trucks are called lorries! 🚚" else "In America, lorries are called trucks! 🚚",
    "Please and thank you are magic words! ✨",
)

@Composable
fun TownScreen(app: TalkTownState, go: (Screen) -> Unit) {
    val p = app.progress
    var tipIdx by remember { mutableIntStateOf(0) }
    val tips = tips()
    LaunchedEffect(Unit) { while (true) { delay(6500); tipIdx += 1 } }
    val cel = rememberCelebration()
    var giftText by remember { mutableStateOf<String?>(null) }
    val wotd = remember { Words.wordOfTheDay() }

    SkyBackground {
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(58.dp).shadow(4.dp, CircleShape).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) {
                        Text(p.avatar, fontSize = 32.sp)
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (p.name.isBlank()) tr("Hello, friend!", "Jambo, rafiki!") else tr("Hello, ${p.name}!", "Jambo, ${p.name}!"),
                            fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = Palette.Ink, maxLines = 1,
                        )
                        Text(tr("🔥 ${p.streak}-day streak", "🔥 siku ${p.streak} mfululizo"), fontSize = 15.sp, color = Palette.Ink, fontWeight = FontWeight.SemiBold)
                    }
                    StarPill(p.stars)
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                // One language at a time: this switch changes the whole app.
                Row(
                    Modifier.fillMaxWidth().shadow(4.dp, RoundedCornerShape(50)).clip(RoundedCornerShape(50)).background(Color.White).padding(5.dp),
                ) {
                    listOf(Lang.EN to "${Lang.EN.flag} English", Lang.SW to "🇰🇪 Kiswahili").forEach { (l, label) ->
                        val sel = AppLang.lang == l
                        Box(
                            Modifier.weight(1f).clip(RoundedCornerShape(50)).background(if (sel) AppTheme.accent else Color.Transparent)
                                .clickable {
                                    if (!sel) {
                                        p.focus = if (l == Lang.SW) 1 else 0
                                        p.saveProfile()
                                        app.say(if (l == Lang.SW) "Sasa tunajifunza Kiswahili!" else "Now we're learning English!", l)
                                    }
                                }.padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) { Text(label, color = if (sel) Color.White else Palette.Ink, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp) }
                    }
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }) { Kiko(tips[tipIdx % tips.size]) }
            if (p.giftAvailable || giftText != null) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Row(
                        Modifier.fillMaxWidth().shadow(6.dp, RoundedCornerShape(26.dp)).clip(RoundedCornerShape(26.dp))
                            .background(Brush.horizontalGradient(listOf(Palette.Berry, Palette.Grape)))
                            .clickable(enabled = giftText == null) {
                                val n = p.openGift()
                                giftText = tr("You got $n stars! Come back tomorrow for another gift. 🎁", "Umepata nyota $n! Rudi kesho upate zawadi nyingine. 🎁")
                                app.say(tr("Hooray! You got $n stars!", "Hongera! Umepata nyota $n!"), AppLang.lang)
                                cel.fire()
                            }
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("🎁", fontSize = 44.sp)
                        Spacer(Modifier.width(12.dp))
                        Text(giftText ?: tr("Daily gift! Tap to open", "Zawadi ya leo! Gusa kufungua"), color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                WhiteCard(Modifier.fillMaxWidth()) {
                    Text(tr("✨ Word of the Day", "✨ Neno la Leo"), fontWeight = FontWeight.ExtraBold, color = Palette.Grape, fontSize = 16.sp)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(wotd.emoji, fontSize = 52.sp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(wotd.text(AppLang.lang), fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = Palette.Ink)
                            Text(wotd.example(AppLang.lang), fontSize = 15.sp, color = Palette.Ink.copy(alpha = 0.75f))
                        }
                        SpeakChip(app, wotd.text(AppLang.lang), AppLang.lang)
                    }
                }
            }
            items(places()) { place ->
                Column(
                    Modifier.fillMaxWidth().height(150.dp).shadow(8.dp, RoundedCornerShape(28.dp)).clip(RoundedCornerShape(28.dp))
                        .background(Brush.verticalGradient(listOf(place.color, place.color.copy(alpha = 0.78f))))
                        .clickable { go(place.screen) }.padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(place.emoji, fontSize = 50.sp)
                    Text(place.title, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, textAlign = TextAlign.Center)
                    Text(place.sub, fontSize = 13.sp, color = Color.White, textAlign = TextAlign.Center, maxLines = 1)
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }) { Spacer(Modifier.height(30.dp)) }
        }
        CelebrationLayer(cel)
    }
}
