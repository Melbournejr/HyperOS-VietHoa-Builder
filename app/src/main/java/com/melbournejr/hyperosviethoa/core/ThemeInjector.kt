package com.melbournejr.hyperosviethoa.core

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku
import java.io.File

class ThemeInjector(private val context: Context) {

    fun isShizukuReady(): Boolean {
        return try {
            Shizuku.pingBinder() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        } catch (_: Exception) { false }
    }

    fun requestShizukuPermission() {
        try {
            if (Shizuku.pingBinder() && Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                Shizuku.requestPermission(1001)
            }
        } catch (_: Exception) { }
    }

    suspend fun injectViaShizuku(packages: List<String>): String = withContext(Dispatchers.IO) {
        if (!isShizukuReady()) return@withContext "Shizuku chưa chạy hoặc chưa cấp quyền!"
        val workDir = File(context.cacheDir, "mtz_work")
        val targetDir = "/sdcard/Android/data/com.android.thememanager/files/MIUI/theme/.data/content"
        try {
            val method = Shizuku::class.java.getDeclaredMethod(
                "newProcess", Array<String>::class.java, Array<String>::class.java, String::class.java
            ).apply { isAccessible = true }

            val cmdList = mutableListOf("mkdir -p $targetDir")
            for (pkg in packages) {
                val modFile = File(workDir, pkg)
                if (modFile.exists()) {
                    cmdList.add("cp -f '${modFile.absolutePath}' '$targetDir/$pkg'")
                    cmdList.add("am force-stop $pkg")
                }
            }
            val fullCmd = cmdList.joinToString(" && ")
            val proc = method.invoke(null, arrayOf("sh", "-c", fullCmd), null, null) as Process
            val exitCode = proc.waitFor()
            if (exitCode == 0) "Nạp Shizuku thành công & đã làm mới các gói!" else "Lỗi Shizuku (code $exitCode)"
        } catch (e: Exception) {
            "Lỗi thực thi Shizuku: ${e.message}"
        }
    }

    fun openThemeManager(): Boolean {
        return try {
            val intent = context.packageManager.getLaunchIntentForPackage("com.android.thememanager")
                ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (intent != null) {
                context.startActivity(intent)
                true
            } else false
        } catch (_: Exception) { false }
    }
}