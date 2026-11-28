package com.melbournejr.hyperosviethoa.core

import android.content.Context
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
        selectedPackages: List<String>
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val workDir = File(context.cacheDir, "mtz_work").apply {
                deleteRecursively()
                mkdirs()
            }

            // 1. Tạo description.xml chuẩn HyperOS
            val descXml = """
                <?xml version="1.0" encoding="UTF-8"?>
                <MIUI-Theme>
                    <title>$themeTitle</title>
                    <designer>$author</designer>
                    <author>$author</author>
                    <version>1.0</version>
                    <uiVersion>$uiVersion</uiVersion>
                </MIUI-Theme>
            """.trimIndent()
            File(workDir, "description.xml").writeText(descXml, Charsets.UTF_8)

            // 2. Tạo từng module con (ZIP không đuôi)
            val dictDir = File(context.filesDir, "dict_packages")
            for (pkg in selectedPackages) {
                val sourceStrings = File(dictDir, "$pkg/strings.xml")
                val xmlContent = if (sourceStrings.exists()) {
                    sourceStrings.readText(Charsets.UTF_8)
                } else {
                    """<?xml version="1.0" encoding="utf-8"?><resources></resources>"""
                }

                val modTemp = File(workDir, "temp_$pkg")
                listOf("values", "values-zh-rCN", "values-zh-rTW").forEach { lang ->
                    val langDir = File(modTemp, "res/$lang").apply { mkdirs() }
                    File(langDir, "strings.xml").writeText(xmlContent, Charsets.UTF_8)
                }

                val modZipFile = File(workDir, pkg)
                ZipFile(modZipFile).addFolder(File(modTemp, "res"))
                modTemp.deleteRecursively()
            }

            // 3. Đóng gói file .mtz tổng vào thư mục Download
            val outDir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "HyperOS_VietHoa").apply { mkdirs() }
            val safeName = themeTitle.replace(Regex("[^a-zA-Z0-9_-]"), "_")
            val outMtz = File(outDir, "${safeName}_v$uiVersion.mtz").apply { if (exists()) delete() }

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