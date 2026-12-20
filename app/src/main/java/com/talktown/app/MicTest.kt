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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Lets a grown-up see exactly what the phone hears, and pick which speech service Talk Town uses. */
@Composable
fun MicTestScreen(app: TalkTownState, back: () -> Unit) {
    val l = app.listener
    val lang = AppLang.lang
    val clipboard = LocalClipboardManager.current
    var result by remember { mutableStateOf<String?>(null) }
    var micOk by remember { mutableStateOf(app.micGranted()) }
    val services = remember { l.services() }
    val active = l.activeService()

    fun run() {
        app.speaker.stop(); app.interrupt.stop()
        result = null
        l.listen(lang, { result = "✅ " + it.joinToString("  |  ") }, { _, m -> result = "❌ $m" })
    }
    val ask = rememberMicRequest { ok -> micOk = ok; if (ok) run() }
    DisposableEffect(Unit) { onDispose { l.stop() } }

    SkyBackground(top = Color(0xFFCBD5E1), bottom = Color(0xFFF1F5F9)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            ScreenHeader("Mic test", "🎙️", back)
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                WhiteCard(Modifier.fillMaxWidth()) {
                    Text("Say a sentence and see what the phone hears", fontWeight = FontWeight.ExtraBold, color = Palette.Grape, fontSize = 18.sp)
                    Text("Language: ${lang.flag} ${lang.label} (${lang.tag}) • ${if (Updater.isOnline(app.context)) "online" else "offline"}",
                        fontSize = 14.sp, color = Palette.Ink)
                    Spacer(Modifier.height(8.dp))
                    FunButton(if (l.listening) "👂 Listening… (tap to stop)" else "🎤 Start test", if (l.listening) Palette.Grass else Palette.Berry,
                        Modifier.fillMaxWidth()) {
                        if (l.listening) l.stop() else if (micOk) run() else ask()
                    }
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(progress = { l.level }, modifier = Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(50)),
                        color = Palette.Grass, trackColor = Color(0xFFE2E8F0))
                    Text("Sound level (should jump when you talk)", fontSize = 12.sp, color = Palette.Ink)
                    LiveCaption(l.partial)
                    result?.let { Text(it, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Palette.Ink, modifier = Modifier.padding(top = 6.dp)) }
                }

                WhiteCard(Modifier.fillMaxWidth()) {
                    Text("Speech service", fontWeight = FontWeight.ExtraBold, color = Palette.Grape, fontSize = 18.sp)
                    Text("Talk Town picks Google's service when it is installed. Try another one here if listening is poor, then run the test again.",
                        fontSize = 14.sp, color = Palette.Ink)
                    Spacer(Modifier.height(6.dp))
                    ServiceRow("✨ Automatic" + (if (l.chosenService == null && active != null) " → ${active.packageName}" else ""), l.chosenService == null) { l.chooseService(null) }
                    services.forEach { (c, label) -> ServiceRow(label, l.chosenService == c.flattenToString()) { l.chooseService(c) } }
                    if (services.isEmpty()) Text("No speech service found. Install or update the Google app from the Play Store.", color = Palette.Berry, fontSize = 14.sp)
                }

                WhiteCard(Modifier.fillMaxWidth()) {
                    Text("Details", fontWeight = FontWeight.ExtraBold, color = Palette.Grape, fontSize = 18.sp)
                    Text(l.log.joinToString("\n").ifEmpty { "Nothing yet — start a test." }, fontSize = 12.sp, fontFamily = FontFamily.Monospace, color = Palette.Ink)
                    Row {
                        TextButton(onClick = {
                            clipboard.setText(AnnotatedString("Talk Town ${BuildConfig.VERSION_NAME} • Android ${android.os.Build.VERSION.RELEASE} • ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}\n" +
                                "Services: ${services.joinToString { it.second }}\n" + l.log.joinToString("\n")))
                        }) { Text("📋 Copy details") }
                        TextButton(onClick = { l.clearLog() }) { Text("Clear") }
                    }
                }
            }
        }
    }
}

@Composable
private fun ServiceRow(label: String, selected: Boolean, onPick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(14.dp))
            .background(if (selected) Palette.Grape.copy(alpha = 0.15f) else Color(0xFFF6F7FB))
            .clickable(onClick = onPick).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) { Text((if (selected) "✅ " else "") + label, color = Palette.Ink, fontSize = 14.sp) }
}
