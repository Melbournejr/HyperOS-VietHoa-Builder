package com.melbournejr.hyperosviethoa

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.provider.OpenableColumns
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.melbournejr.hyperosviethoa.core.MtzBuilderEngine
import com.melbournejr.hyperosviethoa.core.OtaUpdater
import com.melbournejr.hyperosviethoa.core.ThemeInjector
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val engine = MtzBuilderEngine(this)
        val injector = ThemeInjector(this)
        val ota = OtaUpdater(this)

        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    MainScreen(
                        engine = engine,
                        injector = injector,
                        ota = ota,
                        onRequestStorage = {
                            if (!Environment.isExternalStorageManager()) {
                                val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION)
                                intent.data = Uri.parse("package:$packageName")
                                startActivity(intent)
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun MainScreen(
    engine: MtzBuilderEngine,
    injector: ThemeInjector,
    ota: OtaUpdater,
    onRequestStorage: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var themeTitle by remember { mutableStateOf("VietHoa_Mi14Pro") }
    var author by remember { mutableStateOf("Melbournejr") }
    var uiVersion by remember { mutableStateOf("15") }
    var baseMtzUri by remember { mutableStateOf<Uri?>(null) }
    var baseMtzName by remember { mutableStateOf("Chưa chọn (Tạo theme Việt hóa độc lập)") }
    var statusLog by remember { mutableStateOf("Sẵn sàng (v1.1). Có thể chọn file .mtz gốc để Việt hóa hoặc tạo mới.") }

    val mtzPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            baseMtzUri = uri
            var name = "File .mtz đã chọn"
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && cursor.moveToFirst()) name = cursor.getString(idx)
            }
            baseMtzName = name
            statusLog = "Đã chọn theme gốc: $name"
        }
    }

    val availablePackages = listOf(
        "com.android.settings" to "Cài đặt (Settings)",
        "com.android.systemui" to "Thanh trạng thái (SystemUI)",
        "framework-miui-res" to "Hệ thống chung (MIUI Framework)",
        "com.miui.securitycenter" to "Bảo mật (Security)",
        "com.miui.home" to "Màn hình chính (Launcher)",
        "com.android.camera" to "Máy ảnh (Camera)",
        "com.miui.gallery" to "Thư viện ảnh (Gallery)",
        "com.miui.weather2" to "Thời tiết (Weather)",
        "com.android.deskclock" to "Đồng hồ (Clock)",
        "com.android.mms" to "Tin nhắn (Messages)"
    )

    val selectedMap = remember {
        mutableStateMapOf<String, Boolean>().apply {
            availablePackages.forEachIndexed { i, pair -> put(pair.first, i < 4) }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("HyperOS VietHoa Builder v1.1", style = MaterialTheme.typography.headlineSmall)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onRequestStorage, modifier = Modifier.weight(1f)) {
                Text("Cấp quyền Bộ nhớ")
            }
            OutlinedButton(onClick = { injector.requestShizukuPermission() }, modifier = Modifier.weight(1f)) {
                Text("Quyền Shizuku")
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Việt hóa file .mtz có sẵn (Tùy chọn):", style = MaterialTheme.typography.titleSmall)
                Text(baseMtzName, style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { mtzPicker.launch(arrayOf("*/*")) },
                        modifier = Modifier.weight(1f)
                    ) { Text("Chọn file .mtz gốc") }
                    if (baseMtzUri != null) {
                        OutlinedButton(onClick = {
                            baseMtzUri = null
                            baseMtzName = "Chưa chọn (Tạo theme Việt hóa độc lập)"
                        }) { Text("Bỏ chọn") }
                    }
                }
            }
        }

        OutlinedTextField(
            value = themeTitle,
            onValueChange = { themeTitle = it },
            label = { Text("Tên Theme đầu ra") },
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = author,
                onValueChange = { author = it },
                label = { Text("Tác giả") },
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = uiVersion,
                onValueChange = { uiVersion = it },
                label = { Text("uiVersion (15/16)") },
                modifier = Modifier.width(140.dp)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Chọn gói Việt hóa (${selectedMap.count { it.value }}/${availablePackages.size}):", style = MaterialTheme.typography.titleMedium)
            TextButton(onClick = {
                val selectAll = selectedMap.values.any { !it }
                availablePackages.forEach { selectedMap[it.first] = selectAll }
            }) { Text("Chọn tất cả") }
        }

        availablePackages.forEach { (pkg, label) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = selectedMap[pkg] == true,
                    onCheckedChange = { selectedMap[pkg] = it }
                )
                Text(label)
            }
        }

        Button(
            onClick = {
                scope.launch {
                    statusLog = "Đang tải từ điển mới nhất từ GitHub..."
                    val pkgs = selectedMap.filterValues { it }.keys.toList()
                    statusLog = engine.syncDictFromGithub(pkgs)
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("1. Đồng bộ từ điển từ GitHub") }

        Button(
            onClick = {
                scope.launch {
                    statusLog = if (baseMtzUri != null) "Đang gộp Việt hóa vào file .mtz gốc..." else "Đang đóng gói .mtz mới..."
                    val pkgs = selectedMap.filterValues { it }.keys.toList()
                    val res = engine.buildMtz(themeTitle, author, uiVersion, pkgs, baseMtzUri)
                    statusLog = res.fold(
                        onSuccess = { "Thành công: ${it.absolutePath}" },
                        onFailure = { "Lỗi đóng gói: ${it.message}" }
                    )
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (baseMtzUri != null) "2. Việt hóa & Xuất file .mtz" else "2. Đóng gói file .mtz mới") }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    scope.launch {
                        val pkgs = selectedMap.filterValues { it }.keys.toList()
                        statusLog = injector.injectViaShizuku(pkgs)
                    }
                },
                modifier = Modifier.weight(1f)
            ) { Text("3. Nạp Shizuku") }

            OutlinedButton(
                onClick = {
                    if (!injector.openThemeManager()) statusLog = "Không tìm thấy app Chủ đề Xiaomi."
                },
                modifier = Modifier.weight(1f)
            ) { Text("Mở Chủ đề") }
        }

        TextButton(
            onClick = {
                scope.launch {
                    statusLog = "Đang kiểm tra bản cập nhật OTA..."
                    statusLog = ota.checkAndDownloadUpdate()
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Kiểm tra Update OTA") }

        Card(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = statusLog,
                modifier = Modifier.padding(12.dp),
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}