package jp.kirin.ethereal

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class UpdateInfo(val version: String, val url: String)

object UpdateChecker {
    const val RELEASES_API = "https://api.github.com/repos/ethereal-kardia/ethereal-launcher/releases/latest"

    fun fetchLatest(): UpdateInfo? {
        val conn = URL(RELEASES_API).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 8000
            conn.readTimeout = 15000
            conn.setRequestProperty("User-Agent", "EtherealLauncher")
            conn.setRequestProperty("Accept", "application/vnd.github+json")
            if (conn.responseCode != 200) {
                conn.disconnect()
                return null
            }
            val text = conn.inputStream.bufferedReader().use { it.readText() }
            val obj = JSONObject(text)
            val version = obj.getString("tag_name").replace(Regex("^[" + "Vv" + "]+"), "")
            val assets = obj.getJSONArray("assets")
            var url: String? = null
            for (i in 0 until assets.length()) {
                val asset = assets.getJSONObject(i)
                if (asset.getString("name").endsWith(".apk")) {
                    url = asset.getString("browser_download_url")
                    break
                }
            }
            if (url == null) return null
            return UpdateInfo(version, url)
        } catch (e: Exception) {
            return null
        } finally {
            conn.disconnect()
        }
    }

    fun checkUpdate(currentVersion: String): UpdateInfo? {
        val latest = fetchLatest() ?: return null
        val currentParts = currentVersion.split("\\.".toRegex()).take(3).map { it.toIntOrNull() ?: 0 }.let { it + List(3 - it.size) { 0 } }
        val latestParts = latest.version.split("\\.".toRegex()).take(3).map { it.toIntOrNull() ?: 0 }.let { it + List(3 - it.size) { 0 } }
        for (i in 0..2) {
            if (currentParts[i] < latestParts[i]) return latest
            if (currentParts[i] > latestParts[i]) return null
        }
        return null
    }

    fun download(context: Context, url: String): File? {
        val dest = File(context.cacheDir, "update").apply { mkdirs() }.let { File(it, "ethereal.apk") }
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 8000
            conn.readTimeout = 15000
            conn.setRequestProperty("User-Agent", "EtherealLauncher")
            if (conn.responseCode != 200) return null
            conn.inputStream.use { input ->
                dest.outputStream().use { out ->
                    input.copyTo(out, 8192)
                }
            }
            return dest
        } catch (e: Exception) {
            return null
        } finally {
            conn.disconnect()
        }
    }

    fun installIntent(context: Context, apk: File): Intent {
        val authority = "${context.packageName}.fileprovider"
        val uri = FileProvider.getUriForFile(context, authority, apk)
        return Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}