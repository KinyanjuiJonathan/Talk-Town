package com.talktown.app

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class UpdateInfo(val versionCode: Int, val versionName: String, val notes: String, val apkUrl: String)

/**
 * Talk Town works fully offline. When the device happens to be online, this quietly checks the
 * GitHub releases of the repository for a newer build, downloads it and hands it to Android's installer.
 */
object Updater {
    private const val LATEST = "https://api.github.com/repos/KinyanjuiJonathan/Talk-Town/releases/latest"

    fun isOnline(ctx: Context): Boolean = try {
        val cm = ctx.getSystemService(ConnectivityManager::class.java)
        val caps = cm?.getNetworkCapabilities(cm.activeNetwork)
        caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    } catch (e: Exception) { false }

    suspend fun check(ctx: Context): UpdateInfo? = withContext(Dispatchers.IO) {
        if (!isOnline(ctx)) return@withContext null
        try {
            val c = (URL(LATEST).openConnection() as HttpURLConnection).apply {
                connectTimeout = 6000
                readTimeout = 8000
                setRequestProperty("Accept", "application/vnd.github+json")
            }
            if (c.responseCode != 200) return@withContext null
            val json = JSONObject(c.inputStream.bufferedReader().use { it.readText() })
            val tag = json.optString("tag_name")
            val code = Regex("(\\d+)$").find(tag)?.groupValues?.get(1)?.toIntOrNull() ?: return@withContext null
            if (code <= BuildConfig.VERSION_CODE) return@withContext null
            val assets = json.optJSONArray("assets") ?: return@withContext null
            var apk: String? = null
            for (i in 0 until assets.length()) {
                val a = assets.getJSONObject(i)
                if (a.optString("name").endsWith(".apk")) { apk = a.optString("browser_download_url"); break }
            }
            val url = apk ?: return@withContext null
            UpdateInfo(code, tag.removePrefix("v"), json.optString("body"), url)
        } catch (e: Exception) {
            null
        }
    }

    suspend fun download(ctx: Context, info: UpdateInfo, onProgress: (Float) -> Unit): File = withContext(Dispatchers.IO) {
        val dir = File(ctx.cacheDir, "updates").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val out = File(dir, "talktown-${info.versionCode}.apk")
        val c = (URL(info.apkUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15000
            readTimeout = 30000
            instanceFollowRedirects = true
        }
        val total = c.contentLength.toLong()
        c.inputStream.use { input ->
            out.outputStream().use { output ->
                val buf = ByteArray(64 * 1024)
                var sum = 0L
                var lastReported = 0L
                while (true) {
                    val read = input.read(buf)
                    if (read == -1) break
                    output.write(buf, 0, read)
                    sum += read
                    if (total > 0 && sum - lastReported > 150_000) {
                        lastReported = sum
                        val f = (sum.toFloat() / total).coerceIn(0f, 1f)
                        withContext(Dispatchers.Main) { onProgress(f) }
                    }
                }
            }
        }
        withContext(Dispatchers.Main) { onProgress(1f) }
        out
    }

    /** Returns true if the installer opened; false if the grown-up first needs to allow installs. */
    fun install(ctx: Context, file: File): Boolean {
        if (Build.VERSION.SDK_INT >= 26 && !ctx.packageManager.canRequestPackageInstalls()) {
            ctx.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + ctx.packageName))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            return false
        }
        val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", file)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        ctx.startActivity(intent)
        return true
    }
}
