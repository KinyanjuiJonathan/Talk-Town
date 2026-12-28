package com.talktown.app

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import java.security.MessageDigest

// ---------------------------------------------------------------- Kiko's built-in voice (recorded clips, no internet needed)

/**
 * Plays the recorded lines in assets/voice/<language tag>. A line is used only when every sentence in it has a clip,
 * so Kiko never changes voice halfway through. The clips are made by tools/make_voice_clips.py.
 */
class Clips(context: Context) {
    private val assets = context.assets
    private val known: Map<String, Set<String>> by lazy {
        val tags = try { assets.list("voice") } catch (e: Exception) { null }
        tags.orEmpty().associateWith { tag -> assets.list("voice/$tag").orEmpty().toSet() }
    }
    private var player: MediaPlayer? = null

    fun has(tag: String): Boolean = !known[tag].isNullOrEmpty()

    /** The clip files for [text], or null if any part of it has not been recorded. */
    fun find(text: String, tag: String): List<String>? {
        val have = known[tag] ?: return null
        val parts = sentences(text)
        if (parts.isEmpty()) return null
        return parts.map { s ->
            val k = key(s)
            val file = fileName(k)
            if (k.isEmpty() || file !in have) return null
            "voice/$tag/$file"
        }
    }

    /** Plays [files] one after another. [onEnd] gets true if they all played, false if the phone could not play one. */
    fun play(files: List<String>, speed: Float, pitch: Float, onEnd: (Boolean) -> Unit) {
        stop()
        next(files, 0, speed, pitch, onEnd)
    }

    private fun next(files: List<String>, i: Int, speed: Float, pitch: Float, onEnd: (Boolean) -> Unit) {
        if (i >= files.size) { onEnd(true); return }
        val mp = MediaPlayer()
        player = mp
        fun end(ok: Boolean) {
            if (player !== mp) return
            player = null
            mp.release()
            if (ok) next(files, i + 1, speed, pitch, onEnd) else onEnd(false)
        }
        try {
            mp.setAudioAttributes(
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
            )
            assets.openFd(files[i]).use { mp.setDataSource(it.fileDescriptor, it.startOffset, it.length) }
            mp.setOnCompletionListener { end(true) }
            mp.setOnErrorListener { _, _, _ -> end(false); true }
            mp.prepare()
            mp.start()
            // A phone that cannot change the speed still plays the clip as it was recorded.
            try { mp.playbackParams = mp.playbackParams.setSpeed(speed).setPitch(pitch) } catch (_: Exception) {}
        } catch (e: Exception) { end(false) }
    }

    fun stop() {
        val mp = player ?: return
        player = null
        try { mp.stop() } catch (_: Exception) {}
        mp.release()
    }

    // sentences() and key() must stay the same as in tools/voice_lines.py.
    companion object {
        private val split = Regex("(?<=[.!?])\\s+|(?<=[.!?][\"”])\\s+")
        private val symbols = Regex("[+×÷=%<>_/−*#&@]")
        private val minus = Regex("\\d\\s*-|-\\s*\\d")
        private val question = Regex("\\?[\"”')]*$")
        private val picture = Regex("[\\p{So}\\p{Cn}\\uFE0F\\u200D]")

        private fun clean(t: String) = t.replace(picture, " ").replace('’', '\'')

        fun key(t: String): String {
            val c = clean(t).trim()
            if (symbols.containsMatchIn(c) || minus.containsMatchIn(c)) return ""
            val k = c.lowercase().map { if (it.isLetterOrDigit() || it == '\'') it else ' ' }.joinToString("")
                .split(' ').filter { it.isNotEmpty() }.joinToString(" ")
            return if (k.isNotEmpty() && question.containsMatchIn(c)) "$k?" else k
        }

        /** Sentences that hold something to say. One that cannot be recorded (a sum, for example) is kept, so the whole line is spoken by the phone. */
        fun sentences(t: String): List<String> = clean(t).trim().split(split).filter { s -> s.any { it.isLetterOrDigit() } }

        fun fileName(key: String): String =
            MessageDigest.getInstance("SHA-1").digest(key.toByteArray()).joinToString("") { "%02x".format(it) }.take(12) + ".ogg"
    }
}
