package com.melbournejr.hyperosviethoa.core

import android.content.Context
import android.net.Uri
import android.os.Environment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import net.lingala.zip4j.ZipFile
import java.io.File
import java.net.URL

class MtzBuilderEngine(private val context: Context) {

    private val rawBaseUrl = "https://raw.githubusercontent.com/Melbournejr/HyperOS-VietHoa-Builder/main/dict_packages"

    suspend fun syncDictFromGithub(packages: List<String>): String = withContext(Dispatchers.IO) {
        val dictDir = File(context.filesDir, "dict_packages").apply { mkdirs() }
        var successCount = 0
        for (pkg in packages) {
            try {
                val content = URL("$rawBaseUrl/$pkg/strings.xml").readText(Charsets.UTF_8)
                val pkgDir = File(dictDir, pkg).apply { mkdirs() }
                File(pkgDir, "strings.xml").writeText(content, Charsets.UTF_8)
                successCount++
            } catch (_: Exception) { }
        }
        "Đã đồng bộ $successCount/${packages.size} gói từ điển từ GitHub."
    }

    suspend fun buildMtz(
        themeTitle: String,
        author: String,
        uiVersion: String,
        selectedPackages: List<String>,
        baseMtzUri: Uri? = null
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val workDir = File(context.cacheDir, "mtz_work").apply {
                deleteRecursively()
                mkdirs()
            }

            // Nếu người dùng chọn file .mtz gốc -> Giải nén toàn bộ ra workDir để giữ nguyên icon/giao diện
            if (baseMtzUri != null) {
                val tempBaseFile = File(context.cacheDir, "base_input.mtz")
                context.contentResolver.openInputStream(baseMtzUri)?.use { input ->
                    tempBaseFile.outputStream().use { output -> input.copyTo(output) }
                }
                ZipFile(tempBaseFile).extractAll(workDir.absolutePath)
                tempBaseFile.delete()
            } else {
                // Tạo mới description.xml chuẩn HyperOS nếu dựng theme độc lập
                val descXml = """
                    <?xml version="1.0" encoding="UTF-8"?>
                    <MIUI-Theme>
                        <title>$themeTitle</title>
                        <designer>$author</designer>
                        <author>$author</author>
                        <version>1.1</version>
                        <uiVersion>$uiVersion</uiVersion>
                    </MIUI-Theme>
                """.trimIndent()
                File(workDir, "description.xml").writeText(descXml, Charsets.UTF_8)
            }

            // Chèn hoặc gộp từng module tiếng Việt vào workDir
            val dictDir = File(context.filesDir, "dict_packages")
            for (pkg in selectedPackages) {
                val sourceStrings = File(dictDir, "$pkg/strings.xml")
                if (!sourceStrings.exists()) continue
                val xmlContent = sourceStrings.readText(Charsets.UTF_8)

                val modTemp = File(workDir, "temp_$pkg").apply { mkdirs() }
                val existingModFile = File(workDir, pkg)

                // Nếu theme gốc đã có sẵn module này (ví dụ icon SystemUI), giải nén ra để gộp chung
                if (existingModFile.exists() && existingModFile.isFile) {
                    try {
                        ZipFile(existingModFile).extractAll(modTemp.absolutePath)
                    } catch (_: Exception) { }
                    existingModFile.delete()
                }

                // Ghi đè strings.xml tiếng Việt vào cả 3 nhánh ngôn ngữ
                listOf("values", "values-zh-rCN", "values-zh-rTW").forEach { lang ->
                    val langDir = File(modTemp, "res/$lang").apply { mkdirs() }
                    File(langDir, "strings.xml").writeText(xmlContent, Charsets.UTF_8)
                }

                // Đóng gói lại thành file module không đuôi
                val modZip = ZipFile(existingModFile)
                modTemp.listFiles()?.forEach { f ->
                    if (f.isDirectory) modZip.addFolder(f) else modZip.addFile(f)
                }
                modTemp.deleteRecursively()
            }

            // Xuất file .mtz tổng vào thư mục Download/HyperOS_VietHoa
            val outDir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                "HyperOS_VietHoa"
            ).apply { mkdirs() }
            val prefix = if (baseMtzUri != null) "Merged_" else ""
            val safeName = themeTitle.replace(Regex("[^a-zA-Z0-9_-]"), "_")
            val outMtz = File(outDir, "${prefix}${safeName}_v$uiVersion.mtz").apply { if (exists()) delete() }

            val finalZip = ZipFile(outMtz)
            workDir.listFiles()?.forEach { file ->
                if (file.isDirectory) finalZip.addFolder(file) else finalZip.addFile(file)
            }

            Result.success(outMtz)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}