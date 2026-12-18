package jp.kirin.ethereal

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class UpdateInfo(val version: String, val url: String)

enum class UpdateStatus { AVAILABLE, UP_TO_DATE, FAILED }
data class UpdateCheckResult(val status: UpdateStatus, val info: UpdateInfo? = null)

object UpdateChecker {
    const val RELEASES_API = "https://api.github.com/repos/ethereal-kardia/ethereal-launcher/releases/latest"

    fun fetchLatest(): UpdateInfo? {
        var conn: HttpURLConnection? = null
        try {
            val c = (URL(RELEASES_API).openConnection() as? HttpURLConnection) ?: return null
            conn = c
            c.connectTimeout = 8000
            c.readTimeout = 15000
            c.setRequestProperty("User-Agent", "EtherealLauncher")
            c.setRequestProperty("Accept", "application/vnd.github+json")
            if (c.responseCode != 200) return null
            val text = c.inputStream.bufferedReader().use { it.readText() }
            val obj = JSONObject(text)
            val version = obj.getString("tag_name").replace(Regex("^[Vv]+"), "")
            val assets = obj.getJSONArray("assets")
            var url: String? = null
            for (i in 0 until assets.length()) {
                val asset = assets.getJSONObject(i)
                if (asset.getString("name").endsWith(".apk")) {
                    url = asset.getString("browser_download_url")
                    break
                }
            }
            if (url == null || !url.startsWith("https://")) return null
            return UpdateInfo(version, url)
        } catch (e: Exception) {
            return null
        } finally {
            conn?.disconnect()
        }
    }

    fun isNewer(currentVersion: String, latestVersion: String): Boolean {
        fun parse(v: String): List<Int> {
            val clean = v.trim().removePrefix("v").removePrefix("V")
            val nums = clean.split(".").take(3).map { part ->
                Regex("^\\d+").find(part)?.value?.toIntOrNull() ?: 0
            }
            return nums + List((3 - nums.size).coerceAtLeast(0)) { 0 }
        }
        val currentParts = parse(currentVersion)
        val latestParts = parse(latestVersion)
        for (i in 0..2) {
            if (currentParts[i] < latestParts[i]) return true
            if (currentParts[i] > latestParts[i]) return false
        }
        return false
    }

    /** 通信失敗と最新版を区別して返す（設定画面の「更新を確認」用） */
    fun checkDetailed(currentVersion: String): UpdateCheckResult {
        val latest = fetchLatest() ?: return UpdateCheckResult(UpdateStatus.FAILED)
        return if (isNewer(currentVersion, latest.version)) UpdateCheckResult(UpdateStatus.AVAILABLE, latest)
        else UpdateCheckResult(UpdateStatus.UP_TO_DATE)
    }

    fun checkUpdate(currentVersion: String): UpdateInfo? = checkDetailed(currentVersion).info

    fun download(context: Context, url: String): File? {
        if (!url.startsWith("https://")) return null
        val dir = File(context.cacheDir, "update").apply { mkdirs() }
        val tmp = File(dir, "ethereal.apk.tmp")
        val dest = File(dir, "ethereal.apk")
        var conn: HttpURLConnection? = null
        try {
            val c = (URL(url).openConnection() as? HttpURLConnection) ?: return null
            conn = c
            c.connectTimeout = 8000
            c.readTimeout = 15000
            c.setRequestProperty("User-Agent", "EtherealLauncher")
            if (c.responseCode != 200) return null
            c.inputStream.use { input ->
                tmp.outputStream().use { out ->
                    input.copyTo(out, 8192)
                }
            }
            val expected = c.contentLengthLong
            if (tmp.length() <= 0L || (expected > 0L && tmp.length() != expected)) {
                tmp.delete()
                return null
            }
            if (dest.exists()) dest.delete()
            if (!tmp.renameTo(dest)) {
                tmp.copyTo(dest, overwrite = true)
                tmp.delete()
            }
            return dest
        } catch (e: Exception) {
            tmp.delete()
            return null
        } finally {
            conn?.disconnect()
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