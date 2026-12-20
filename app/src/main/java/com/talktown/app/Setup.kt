package com.talktown.app

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

private fun tagName(tag: String) = when (tag) {
    "en-GB" -> "🇬🇧 English (UK)"
    "en-US" -> "🇺🇸 English (US)"
    else -> "🇰🇪 Kiswahili"
}

/**
 * Gets the phone ready: microphone permission, Kiko's voices and offline listening packs.
 * It starts the downloads by itself and keeps re-checking until everything is ready.
 */
@Composable
fun SetupScreen(app: TalkTownState, onDone: () -> Unit) {
    val ctx = LocalContext.current
    val tags = remember(app.progress.focus, AccentPref.mode) { app.neededTags() }
    var micOk by remember { mutableStateOf(app.micGranted()) }
    val requested = remember { mutableStateListOf<String>() }
    var voicesOpened by remember { mutableStateOf(false) }
    var started by remember { mutableStateOf(false) }
    val online = Updater.isOnline(ctx)

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { micOk = it }

    fun open(intent: Intent) {
        try { ctx.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (e: Exception) {
            try { ctx.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) {}
        }
    }

    fun voiceOk(tag: String) = when (tag) {
        "en-GB" -> app.speaker.englishOk
        "en-US" -> app.speaker.americanOk
        else -> app.speaker.swahiliOk
    }

    fun setUpEverything() {
        started = true
        if (!app.micGranted()) launcher.launch(Manifest.permission.RECORD_AUDIO)
        tags.forEach { t ->
            if (app.listener.offline[t] == OfflineState.CanDownload && t !in requested) {
                if (app.listener.downloadOffline(t)) requested += t
            }
        }
        if (tags.any { !voiceOk(it) } && !voicesOpened) {
            voicesOpened = true
            open(Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA))
        }
    }

    // Keep checking: downloads finish in the background.
    LaunchedEffect(tags) {
        while (true) {
            micOk = app.micGranted()
            app.speaker.refresh()
            app.listener.refreshOffline(tags)
            delay(3000)
        }
    }
    // Start straight away on first open.
    LaunchedEffect(Unit) {
        delay(1200)
        app.say("Let's get Talk Town ready!", Lang.EN)
        if (!app.progress.setupDone) setUpEverything()
    }
    // New listening packs that become downloadable get requested automatically.
    LaunchedEffect(app.listener.offline, started) {
        if (!started) return@LaunchedEffect
        tags.forEach { t ->
            if (app.listener.offline[t] == OfflineState.CanDownload && t !in requested && app.listener.downloadOffline(t)) requested += t
        }
    }

    val listenReady = tags.all { t ->
        val st = app.listener.offline[t]
        st == OfflineState.Installed || ((st == OfflineState.NotOffered || st == OfflineState.Unknown) && app.listener.available)
    }
    val allReady = micOk && tags.all { voiceOk(it) } && listenReady

    SkyBackground(top = Color(0xFFB9F3C9), bottom = Color(0xFFF1FFF5)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
            Text("🛠️ Language setup", fontSize = 28.sp, fontWeight = FontWeight.Black, color = Palette.Ink)
            Spacer(Modifier.height(8.dp))
            Kiko(
                if (allReady) "Everything is ready! I can talk and listen without the internet. 🎉"
                else "I'm getting my voices and ears ready. This needs the internet just once."
            )
            if (!online && !allReady) {
                Spacer(Modifier.height(8.dp))
                Text("📶 Connect to Wi-Fi or mobile data so the language packs can download.", color = Palette.Berry,
                    fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(12.dp))

            WhiteCard(Modifier.fillMaxWidth()) {
                Text("🎤 Microphone", fontWeight = FontWeight.ExtraBold, color = Palette.Grape, fontSize = 18.sp)
                StatusRow("So Kiko can hear your child", if (micOk) "✅ Allowed" else "❌ Not allowed")
                if (!micOk) TextButton(onClick = { launcher.launch(Manifest.permission.RECORD_AUDIO) }) { Text("Allow microphone") }
            }
            Spacer(Modifier.height(12.dp))

            WhiteCard(Modifier.fillMaxWidth()) {
                Text("🗣️ Kiko's voices", fontWeight = FontWeight.ExtraBold, color = Palette.Grape, fontSize = 18.sp)
                tags.forEach { t -> StatusRow(tagName(t), if (voiceOk(t)) "✅ Installed" else "⬇️ Needed") }
                if (tags.any { !voiceOk(it) }) {
                    Text("Tap below, pick Google's speech engine, then download the voices marked ⬇️.", fontSize = 14.sp, color = Palette.Ink)
                    TextButton(onClick = { open(Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA)) }) { Text("Install voices") }
                }
            }
            Spacer(Modifier.height(12.dp))

            WhiteCard(Modifier.fillMaxWidth()) {
                Text("👂 Offline listening", fontWeight = FontWeight.ExtraBold, color = Palette.Grape, fontSize = 18.sp)
                tags.forEach { t ->
                    val st = app.listener.offline[t]
                    val label = when {
                        !app.listener.available -> "⚠️ No speech service"
                        st == OfflineState.Installed -> "✅ Installed"
                        st == OfflineState.Downloading || (st == OfflineState.CanDownload && t in requested) -> "⏳ Downloading…"
                        st == OfflineState.CanDownload -> "⬇️ Ready to download"
                        st == OfflineState.NotOffered -> "🌐 Online only"
                        else -> "❔ Check in settings"
                    }
                    StatusRow(tagName(t), label)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    if (Build.VERSION.SDK_INT >= 33)
                        "\"Online only\" means this phone doesn't offer that language offline. Kiko will use the internet for it when connected, and tap-the-answer mode when offline."
                    else
                        "On this Android version, download them in Settings → Voice input → Offline speech recognition (choose English and Swahili).",
                    fontSize = 14.sp, color = Palette.Ink,
                )
                TextButton(onClick = { open(Intent(Settings.ACTION_VOICE_INPUT_SETTINGS)) }) { Text("Open voice input settings") }
            }
            Spacer(Modifier.height(16.dp))

            FunButton(if (started) "🔄 Try again" else "✨ Set up everything", Palette.Grape, Modifier.fillMaxWidth()) {
                voicesOpened = false
                setUpEverything()
            }
            Spacer(Modifier.height(10.dp))
            FunButton(if (allReady) "Done! Let's play 🏘️" else "Continue for now ▶", Palette.Grass, Modifier.fillMaxWidth()) {
                app.progress.setupDone = true
                app.progress.saveProfile()
                onDone()
            }
            Spacer(Modifier.height(30.dp))
        }
    }
}

@Composable
private fun StatusRow(label: String, value: String) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFFF6F7FB)).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, modifier = Modifier.weight(1f), color = Palette.Ink, fontSize = 15.sp)
        Text(value, fontWeight = FontWeight.Bold, color = Palette.Ink, fontSize = 15.sp)
    }
}
