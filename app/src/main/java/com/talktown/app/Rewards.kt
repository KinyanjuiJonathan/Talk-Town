package com.talktown.app

import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.random.Random

// ================================================================ Sticker Album

private val stickerList = listOf(
    "🦁" to "simba", "🐘" to "tembo", "🦒" to "twiga", "🦓" to "punda milia", "🐒" to "tumbili", "🦛" to "kiboko",
    "🐆" to "duma", "🦏" to "kifaru", "🐢" to "kobe", "🦋" to "kipepeo", "🐬" to "pomboo", "🦩" to "heroe",
    "🌈" to "upinde wa mvua", "⭐" to "nyota", "🌙" to "mwezi", "☀️" to "jua", "🌸" to "ua", "🌴" to "mnazi",
    "🚀" to "roketi", "✈️" to "ndege", "🚂" to "treni", "⛵" to "mashua", "🎈" to "puto", "🎁" to "zawadi",
    "🍉" to "tikiti maji", "🥭" to "embe", "🍍" to "nanasi", "🍦" to "aiskrimu", "🎂" to "keki", "🍭" to "pipi",
    "⚽" to "mpira", "🎸" to "gitaa", "🥁" to "ngoma", "🎨" to "rangi", "👑" to "taji", "💎" to "almasi",
    "🦄" to "farasi wa ajabu", "🐉" to "joka", "🏆" to "kombe", "🦜" to "Kiko",
)

@Composable
fun StickerAlbumScreen(app: TalkTownState, back: () -> Unit) {
    val unlocked = app.progress.stickers.coerceAtMost(stickerList.size)
    val toNext = 10 - app.progress.stars % 10
    SkyBackground(top = Color(0xFFFFE08A), bottom = Color(0xFFFFF9E6)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            ScreenHeader(tr("Sticker Album", "Albamu ya Stika"), "🌟", back, app.progress.stars)
            Column(Modifier.padding(16.dp)) {
                Kiko(
                    if (unlocked >= stickerList.size) tr("WOW! You collected every sticker! You're a Talk Town champion! 🏆", "Ajabu! Umekusanya stika zote! Wewe ni bingwa wa Talk Town! 🏆")
                    else tr("You have $unlocked stickers! Win $toNext more stars for the next one.", "Una stika $unlocked! Shinda nyota $toNext zaidi upate nyingine.")
                )
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { (app.progress.stars % 10) / 10f },
                    modifier = Modifier.fillMaxWidth().height(14.dp).clip(RoundedCornerShape(50)),
                    color = Palette.Orange, trackColor = Color.White,
                )
                Spacer(Modifier.height(14.dp))
                stickerList.chunked(4).forEachIndexed { r, row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEachIndexed { c, (emoji, sw) ->
                            val i = r * 4 + c
                            Sticker(app, emoji, sw, i < unlocked, Modifier.weight(1f))
                        }
                        repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                    Spacer(Modifier.height(10.dp))
                }
            }
        }
    }
}

@Composable
private fun Sticker(app: TalkTownState, emoji: String, sw: String, open: Boolean, modifier: Modifier) {
    val scale = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    Box(
        modifier.aspectRatio(1f).shadow(if (open) 6.dp else 0.dp, CircleShape).clip(CircleShape)
            .background(if (open) Color.White else Color(0xFFE2E8F0))
            .clickable(enabled = open) {
                if (AppLang.lang == Lang.SW) app.say(sw, Lang.SW)
                scope.launch { scale.snapTo(1.3f); scale.animateTo(1f, spring(dampingRatio = 0.3f)) }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            if (open) emoji else "🔒", fontSize = 34.sp,
            modifier = Modifier.graphicsLayer { scaleX = scale.value; scaleY = scale.value }.alpha(if (open) 1f else 0.5f),
        )
    }
}

// ================================================================ Grown-ups' Corner

@Composable
fun ParentCornerScreen(app: TalkTownState, back: () -> Unit, go: (Screen) -> Unit) {
    var unlocked by remember { mutableStateOf(false) }
    SkyBackground(top = Color(0xFFCBD5E1), bottom = Color(0xFFF1F5F9)) {
        Column(Modifier.fillMaxSize()) {
            ScreenHeader(tr("Grown-ups' Corner", "Kona ya Wazazi"), "🔒", back)
            if (!unlocked) ParentGate { unlocked = true } else ParentPanel(app, go)
        }
    }
}

@Composable
private fun ParentGate(onPass: () -> Unit) {
    val a = remember { Random.nextInt(3, 10) }
    val b = remember { Random.nextInt(3, 10) }
    var answer by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }
    Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("For grown-ups only", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = Palette.Ink)
        Spacer(Modifier.height(10.dp))
        Text("What is $a × $b?", fontSize = 30.sp, fontWeight = FontWeight.Black, color = Palette.Ink)
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = answer, onValueChange = { answer = it.filter(Char::isDigit).take(3); wrong = false },
            singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            textStyle = LocalTextStyle.current.copy(fontSize = 26.sp, textAlign = TextAlign.Center),
            colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = Color.White, unfocusedContainerColor = Color.White),
            modifier = Modifier.width(160.dp),
        )
        if (wrong) Text("Not quite — try again.", color = Palette.Berry)
        Spacer(Modifier.height(14.dp))
        FunButton("Open", Palette.Grape, Modifier.fillMaxWidth()) {
            if (answer.toIntOrNull() == a * b) onPass() else wrong = true
        }
    }
}

@Composable
private fun ParentPanel(app: TalkTownState, go: (Screen) -> Unit) {
    val p = app.progress
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var updateMsg by remember { mutableStateOf<String?>(null) }
    var checking by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }

    fun open(intent: Intent) {
        try { ctx.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (e: Exception) {
            try { ctx.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) {}
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        WhiteCard(Modifier.fillMaxWidth()) {
            SectionTitle("📊 Progress")
            val words = Words.all.size
            Stat("Stars earned", "⭐ ${p.stars}")
            Stat("Maths level reached", "${p.mathUnlocked + 1}")
            TextButton(onClick = { p.unlockMath(99) }) { Text("Open all maths levels") }
            Stat("Stickers", "🌟 ${p.stickers}")
            Stat("Daily streak", "🔥 ${p.streak} days")
            Stat("Words mastered", "${p.learned.size} / $words")
            Stat("Quizzes taken", "${p.quizzes}" + if (p.quizzes > 0) "  (avg ${p.quizPercentTotal / p.quizzes}%)" else "")
            Stat("Conversations", "${p.talks}")
            Stat("Stories read", "${p.storiesRead}")
            Stat("Games played", "${p.gamesPlayed}")
            Spacer(Modifier.height(8.dp))
            Text("Words by topic", fontWeight = FontWeight.Bold, color = Palette.Ink)
            Words.categoryEmoji.forEach { (cat, e) ->
                val total = Words.all.count { it.cat == cat }
                val done = Words.all.count { it.cat == cat && it.id in p.learned }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 3.dp)) {
                    Text("$e $cat", modifier = Modifier.width(130.dp), fontSize = 14.sp, color = Palette.Ink)
                    LinearProgressIndicator(progress = { if (total == 0) 0f else done.toFloat() / total },
                        modifier = Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(50)), color = Palette.Grass, trackColor = Color(0xFFE2E8F0))
                    Text(" $done/$total", fontSize = 13.sp, color = Palette.Ink)
                }
            }
        }

        WhiteCard(Modifier.fillMaxWidth()) {
            SectionTitle("👤 Child profile")
            OutlinedTextField(value = p.name, onValueChange = { p.name = it.take(20); p.saveProfile() }, label = { Text("Name") },
                singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            Text("Age (years)", fontWeight = FontWeight.Bold, color = Palette.Ink)
            ChoiceRow((1..5).map { "$it" }, p.age - 1) { p.chooseAge(it + 1) }
            ChoiceRow((6..10).map { "$it" }, p.age - 6) { p.chooseAge(it + 6) }
            Text("Learning focus", fontWeight = FontWeight.Bold, color = Palette.Ink)
            ChoiceRow(listOf("English", "Kiswahili"), p.focus) { p.focus = it; p.saveProfile() }
            Text("Which English", fontWeight = FontWeight.Bold, color = Palette.Ink)
            ChoiceRow(listOf("🇬🇧 British", "🇺🇸 American"), p.accent) { p.accent = it; p.saveProfile() }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Child can interrupt Kiko", fontWeight = FontWeight.Bold, color = Palette.Ink)
                    Text("Kiko stops talking when your child starts. On some phones this makes listening worse, so it starts switched off.",
                        fontSize = 13.sp, color = Palette.Ink)
                }
                Switch(checked = p.bargeIn, onCheckedChange = { p.bargeIn = it; p.saveProfile() })
            }
            Text("App colour", fontWeight = FontWeight.Bold, color = Palette.Ink)
            Text("Paints the whole app in your child's favourite colour. The rainbow dot keeps every place its own colour.", fontSize = 13.sp, color = Palette.Ink)
            ThemeDots(app, Modifier.padding(vertical = 6.dp), size = 28)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Quiet-voice boost (experimental)", fontWeight = FontWeight.Bold, color = Palette.Ink)
                    Text(
                        when {
                            !app.listener.boostSupported -> "Needs Android 13 or newer, so it is not available on this phone."
                            app.listener.boostBroken -> "This phone's speech service would not accept the boosted sound, so normal listening is being used."
                            else -> "Talk Town records the microphone itself, turns soft voices up, and passes that to the speech service. " +
                                "Try it in the Mic test. If listening gets worse, switch it off."
                        }, fontSize = 13.sp, color = Palette.Ink)
                }
                Switch(checked = app.listener.boost, enabled = app.listener.boostSupported, onCheckedChange = { app.listener.chooseBoost(it) })
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Show answer buttons", fontWeight = FontWeight.Bold, color = Palette.Ink)
                    Text("Turn off so your child must say the answer out loud in Number Land, Animal Farm, Quick Spot and Talk Café. " +
                        "A small \"Show the answers\" link stays in case they get stuck.", fontSize = 13.sp, color = Palette.Ink)
                }
                Switch(checked = p.answerButtons, onCheckedChange = { p.answerButtons = it; p.saveProfile() })
            }
            Text("Brain Games play time per day", fontWeight = FontWeight.Bold, color = Palette.Ink)
            val limits = listOf(10, 20, 30, 45, 60, 0)
            LaunchedEffect(Unit) { PlayClock.load(ctx) }
            ChoiceRow(listOf("10 min", "20", "30", "45", "60", "No limit"), limits.indexOf(PlayClock.limitMin)) { PlayClock.chooseLimit(ctx, limits[it]) }
            Text("Used today: ${PlayClock.usedSec / 60} min. When time runs out, Brain Games locks until tomorrow.", fontSize = 13.sp, color = Palette.Ink)
            Text("Voice speed: ${"%.1f".format(p.speechRate)}×", fontWeight = FontWeight.Bold, color = Palette.Ink)
            Slider(value = p.speechRate, onValueChange = { p.speechRate = it; app.speaker.rate = it }, valueRange = 0.5f..1.3f,
                onValueChangeFinished = { p.saveProfile() })
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FunButton("🇬🇧 Test", Palette.Sea, Modifier.weight(1f), fontSize = 16) { app.say("Hello! Shall we learn some new words today?", Lang.EN) }
                FunButton("🇰🇪 Jaribu", Palette.Grass, Modifier.weight(1f), fontSize = 16) { app.say("Jambo! Tujifunze maneno mapya leo?", Lang.SW) }
            }
        }

        VoicePicker(app)

        WhiteCard(Modifier.fillMaxWidth()) {
            SectionTitle("🧠 What Kiko remembers")
            Text("Kiko uses these in conversations and in the tap-answers, so practice is about your child.",
                fontSize = 14.sp, color = Palette.Ink)
            Spacer(Modifier.height(6.dp))
            Stat("Name", p.fact("name") ?: p.name.ifBlank { "—" })
            Stat("Age", "${p.age}")
            Stat("Favourite colour", p.fact("colour") ?: "—")
            Stat("Favourite fruit", p.fact("fruit") ?: "—")
            Stat("Last feeling", p.fact("feeling") ?: "—")
            TextButton(onClick = { p.clearFacts() }) { Text("Forget these") }
        }

        WhiteCard(Modifier.fillMaxWidth()) {
            SectionTitle("📴 Offline voices & listening")
            Stat("British English voice", if (app.speaker.englishOk) "✅ Ready" else "⚠️ Not installed")
            Stat("American English voice", if (app.speaker.americanOk) "✅ Ready" else "⚠️ Not installed")
            Stat("Kiswahili voice", if (app.speaker.swahiliOk) "✅ Ready" else "⚠️ Not installed")
            Stat("Listening (microphone)", if (app.listener.available) "✅ Available" else "⚠️ Not available")
            Text("Language setup downloads the voices and offline listening packs for you (internet needed once).",
                fontSize = 14.sp, color = Palette.Ink)
            Spacer(Modifier.height(8.dp))
            FunButton("🛠️ Language setup", Palette.Grape, Modifier.fillMaxWidth(), fontSize = 17) { go(Screen.Setup) }
            Spacer(Modifier.height(8.dp))
            FunButton("🎙️ Mic test", Palette.Teal, Modifier.fillMaxWidth(), fontSize = 17) { go(Screen.MicTest) }
            Spacer(Modifier.height(8.dp))
            FunButton("📷 Car photos for Quick Spot", Palette.Orange, Modifier.fillMaxWidth(), fontSize = 17) { go(Screen.CarPhotos) }
            TextButton(onClick = { open(Intent("com.android.settings.TTS_SETTINGS")) }) { Text("Open text-to-speech settings") }
        }

        WhiteCard(Modifier.fillMaxWidth()) {
            SectionTitle("⬇️ Updates")
            Stat("Installed version", BuildConfig.VERSION_NAME)
            Text("When this phone is online, Talk Town checks for a new version by itself and shows a pop-up with an Update button.",
                fontSize = 14.sp, color = Palette.Ink)
            Spacer(Modifier.height(8.dp))
            FunButton(if (checking) "Checking…" else "Check for updates now", Palette.Teal, Modifier.fillMaxWidth(), enabled = !checking, fontSize = 17) {
                if (!Updater.isOnline(ctx)) { updateMsg = "You're offline. Connect to Wi-Fi or data to check for updates."; return@FunButton }
                checking = true
                scope.launch {
                    val info = Updater.check(ctx)
                    checking = false
                    if (info != null) { app.update = info; updateMsg = null } else updateMsg = "Talk Town is up to date. 🎉"
                }
            }
            updateMsg?.let { Text(it, color = Palette.Grape, modifier = Modifier.padding(top = 6.dp)) }
        }

        WhiteCard(Modifier.fillMaxWidth()) {
            SectionTitle("💡 Tips for grown-ups")
            Text(
                "• Little ones (1–3): sit together, tap pictures and repeat the words out loud.\n" +
                    "• Use Talk Café to practise real conversations — answer Kiko in full sentences.\n" +
                    "• Ten minutes a day keeps the streak 🔥 going and builds the habit.\n" +
                    "• Praise effort, not just stars!",
                fontSize = 14.sp, color = Palette.Ink,
            )
            Spacer(Modifier.height(10.dp))
            FunButton("Reset all progress", Palette.Berry, Modifier.fillMaxWidth(), fontSize = 16) { confirmReset = true }
        }
        Spacer(Modifier.height(20.dp))
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Reset everything?") },
            text = { Text("This deletes all stars, stickers and progress on this phone. It can't be undone.") },
            confirmButton = { TextButton(onClick = { p.resetAll(); confirmReset = false }) { Text("Reset", color = Palette.Berry) } },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Cancel") } },
        )
    }
}

/** Lets the grown-up hear every installed voice and choose the most natural one for Kiko. */
@Composable
private fun VoicePicker(app: TalkTownState) {
    val tag = if (AppLang.lang == Lang.SW) "sw-KE" else if (AccentPref.us) "en-US" else "en-GB"
    val ctx = LocalContext.current
    var chosen by remember(tag) { mutableStateOf(app.speaker.preferred[tag]) }
    val voices = remember(tag, app.speaker.ready) { app.speaker.voicesFor(tag) }
    val online = Updater.isOnline(ctx)
    val sample = if (tag == "sw-KE") "Jambo! Mimi ni Kiko. Tujifunze pamoja!" else "Hello! I'm Kiko. Shall we learn together?"
    WhiteCard(Modifier.fillMaxWidth()) {
        SectionTitle("🗣️ Kiko's voice")
        Text(
            "Online voices (🌐) sound the most human and need internet. Offline voices (📴) always work. " +
                "Automatic uses the best online voice when connected and the best offline voice otherwise.",
            fontSize = 14.sp, color = Palette.Ink,
        )
        if (app.speaker.hasClips(tag)) Text(
            "Automatic also uses Kiko's own recorded British voice, which needs no internet. The phone's voice says the parts that change, such as your child's name and sums.",
            fontSize = 14.sp, color = Palette.Ink,
        )
        Spacer(Modifier.height(6.dp))
        VoiceRow("✨ Automatic (recommended)", chosen == null, onTry = { app.say(sample, AppLang.lang) }) {
            chosen = null; app.speaker.preferred.remove(tag); app.progress.saveVoice(tag, null)
        }
        if (voices.isEmpty()) Text("No voices found for this language yet — use Language setup to install one.", fontSize = 14.sp, color = Palette.Berry)
        voices.forEachIndexed { i, v ->
            val label = (if (v.isNetworkConnectionRequired) "🌐 Online voice " else "📴 Offline voice ") + (i + 1) +
                (if (v.quality >= 400) " ★" else "")
            VoiceRow(label, chosen == v.name, enabled = online || !v.isNetworkConnectionRequired, onTry = { app.speaker.preview(sample, v) }) {
                chosen = v.name; app.speaker.preferred[tag] = v.name; app.progress.saveVoice(tag, v.name)
            }
        }
    }
}

@Composable
private fun VoiceRow(label: String, selected: Boolean, enabled: Boolean = true, onTry: () -> Unit, onPick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(14.dp))
            .background(if (selected) Palette.Grape.copy(alpha = 0.15f) else Color(0xFFF6F7FB))
            .clickable(enabled = enabled, onClick = onPick).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text((if (selected) "✅ " else "") + label, modifier = Modifier.weight(1f), color = if (enabled) Palette.Ink else Color.Gray, fontSize = 15.sp)
        TextButton(onClick = onTry, enabled = enabled) { Text("▶ Try") }
    }
}

@Composable
private fun SectionTitle(t: String) {
    Text(t, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = Palette.Grape, modifier = Modifier.padding(bottom = 6.dp))
}

@Composable
private fun Stat(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(label, modifier = Modifier.weight(1f), color = Palette.Ink, fontSize = 15.sp)
        Text(value, fontWeight = FontWeight.Bold, color = Palette.Ink, fontSize = 15.sp)
    }
}

@Composable
private fun ChoiceRow(options: List<String>, selected: Int, onPick: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEachIndexed { i, o ->
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(if (i == selected) Palette.Grape else Color(0xFFF1F5F9))
                    .clickable { onPick(i) }.padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) { Text(o, color = if (i == selected) Color.White else Palette.Ink, fontWeight = FontWeight.Bold) }
        }
    }
}
