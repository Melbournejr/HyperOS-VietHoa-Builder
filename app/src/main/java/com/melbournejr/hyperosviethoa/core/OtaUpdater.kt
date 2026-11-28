package com.melbournejr.hyperosviethoa.core

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

class OtaUpdater(private val context: Context) {

    private val apiUrl = "https://api.github.com/repos/Melbournejr/HyperOS-VietHoa-Builder/releases/latest"

    suspend fun checkAndDownloadUpdate(): String = withContext(Dispatchers.IO) {
        try {
            val conn = URL(apiUrl).openConnection() as HttpURLConnection
            conn.setRequestProperty("Accept", "application/vnd.github.v3+json")
            val json = JSONObject(conn.inputStream.bufferedReader().readText())
            val tagName = json.optString("tag_name", "")
            val assets = json.optJSONArray("assets")
            if (assets != null && assets.length() > 0) {
                val apkUrl = assets.getJSONObject(0).getString("browser_download_url")
                val apkFile = File(context.cacheDir, "update.apk")
                URL(apkUrl).openStream().use { input ->
                    apkFile.outputStream().use { output -> input.copyTo(output) }
                }
                installApk(apkFile)
                "Đang mở trình cài đặt bản $tagName..."
            } else {
                "Chưa có file APK nào trong bản Release mới nhất."
            }
        } catch (e: Exception) {
            "Lỗi kiểm tra OTA: ${e.message}"
        }
    }

    private fun installApk(file: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}