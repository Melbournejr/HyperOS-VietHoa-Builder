package com.melbournejr.hyperosviethoa

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
    val scope = rememberCoroutineScope()
    var themeTitle by remember { mutableStateOf("VietHoa_Mi14Pro") }
    var author by remember { mutableStateOf("Melbournejr") }
    var uiVersion by remember { mutableStateOf("15") }
    var statusLog by remember { mutableStateOf("Sẵn sàng. Hãy cấp quyền bộ nhớ & đồng bộ từ điển trước.") }

    val availablePackages = listOf(
        "com.android.settings" to "Cài đặt (Settings)",
        "com.android.systemui" to "Thanh trạng thái (SystemUI)",
        "framework-miui-res" to "Hệ thống chung (MIUI Framework)",
        "com.miui.securitycenter" to "Bảo mật (Security)"
    )
    val selectedMap = remember {
        mutableStateMapOf(
            "com.android.settings" to true,
            "com.android.systemui" to true,
            "framework-miui-res" to false,
            "com.miui.securitycenter" to false
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("HyperOS VietHoa Builder", style = MaterialTheme.typography.headlineSmall)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onRequestStorage, modifier = Modifier.weight(1f)) {
                Text("Cấp quyền Bộ nhớ")
            }
            OutlinedButton(onClick = { injector.requestShizukuPermission() }, modifier = Modifier.weight(1f)) {
                Text("Quyền Shizuku")
            }
        }

        OutlinedTextField(
            value = themeTitle,
            onValueChange = { themeTitle = it },
            label = { Text("Tên Theme") },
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

        Text("Chọn gói Việt hóa:", style = MaterialTheme.typography.titleMedium)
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
                    statusLog = "Đang đóng gói .mtz chuẩn HyperOS..."
                    val pkgs = selectedMap.filterValues { it }.keys.toList()
                    val res = engine.buildMtz(themeTitle, author, uiVersion, pkgs)
                    statusLog = res.fold(
                        onSuccess = { "Tạo thành công: ${it.absolutePath}" },
                        onFailure = { "Lỗi đóng gói: ${it.message}" }
                    )
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("2. Đóng gói file .mtz") }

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