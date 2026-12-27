package com.patipan.screenbatterydetail

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.compose.ui.platform.LocalContext
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material3.ExperimentalMaterial3Api
import kotlinx.coroutines.delay
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import rikka.shizuku.Shizuku
import java.util.concurrent.TimeUnit

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 1)
        }
        startForegroundService(Intent(this, TrackingService::class.java))
        val tracker = Tracker.get(this)
        setContent { ScreenBatteryApp(tracker) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScreenBatteryApp(tracker: Tracker) {
    val s = tracker.snapshot
    var shizuku by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        while (true) {
            tracker.tick()
            delay(1000)
        }
    }
    LaunchedEffect(Unit) {
        while (true) {
            shizuku = try { Shizuku.pingBinder() && Shizuku.checkSelfPermission() == android.content.pm.PackageManager.PERMISSION_GRANTED } catch (_: Exception) { false }
            delay(1500)
        }
    }
    MaterialTheme(colorScheme = lightColorScheme(primary = Color(0xFF0097A7))) {
        Scaffold(topBar = {
            TopAppBar(title = { Text("Screen Battery Detail") })
        }) { padding ->
            Column(
                Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(if (s.fromFull) "ตั้งแต่แบตเตอรี่เต็มครั้งล่าสุด" else "ตั้งแต่เริ่มติดตาม", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatCard("Screen ON", "${s.onDrain}%", formatDuration(s.onMs), Color(0xFF16834A), Modifier.weight(1f))
                    StatCard("Screen OFF", "${s.offDrain}%", formatDuration(s.offMs), Color(0xFF546E7A), Modifier.weight(1f))
                }
                Card {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("สถานะแบตเตอรี่", style = MaterialTheme.typography.titleMedium)
                        Text(if (s.level < 0) "ระดับล่าสุด: -" else "ระดับล่าสุด: ${s.level}%")
                        Text("ลดลงช่วงที่ไม่ได้ติดตาม: ${s.gapDrain}%")
                        if (s.plugged) Text("กำลังเสียบชาร์จ (หยุดนับ)")
                        Text("รอบที่เริ่มใหม่เมื่อเต็ม: ${s.cycles}")
                        Text(if (s.screenOn) "หน้าจอ: เปิด" else "หน้าจอ: ปิด")
                    }
                }
                Card {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Shizuku / BatteryStats", style = MaterialTheme.typography.titleMedium)
                        Text(if (shizuku) "Shizuku เชื่อมต่อและได้รับสิทธิ์" else "ยังไม่ได้เชื่อมต่อหรือยังไม่ได้ให้สิทธิ์")
                        Button(onClick = {
                            message = try {
                                when {
                                    !Shizuku.pingBinder() -> "ไม่พบ Shizuku กรุณาเปิดบริการก่อน"
                                    Shizuku.checkSelfPermission() == android.content.pm.PackageManager.PERMISSION_GRANTED -> "ได้รับสิทธิ์แล้ว"
                                    Shizuku.shouldShowRequestPermissionRationale() -> "สิทธิ์ถูกปฏิเสธ ให้อนุญาตในแอป Shizuku"
                                    else -> { Shizuku.requestPermission(1001); "" }
                                }
                            } catch (_: Exception) { "ขอสิทธิ์ไม่สำเร็จ" }
                        }) { Text("ขอสิทธิ์ Shizuku") }
                        if (message.isNotEmpty()) Text(message)
                        OutlinedButton(onClick = {
                            try {
                                context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                            } catch (_: Exception) { message = "เปิดหน้าตั้งค่าไม่ได้" }
                        }) { Text("ตั้งค่าไม่จำกัดแบตของแอป") }
                        Text(
                            "หมายเหตุ: รุ่นเริ่มต้นนี้แยกเวลาจอเปิด/ปิดจริงจากเหตุการณ์ระบบ และนับจุดเปอร์เซ็นต์แบตเตอรี่ที่ลดลงระหว่างแต่ละสถานะ ยังไม่ได้อ่านค่าพลังงาน mAh แบบแยกจาก BatteryStats จึงไม่ควรตีความเป็นสัดส่วนพลังงานที่แม่นยำ",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun StatCard(title: String, percent: String, duration: String, tint: Color, modifier: Modifier = Modifier) {
    Card(modifier) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = tint)
            Text(percent, style = MaterialTheme.typography.headlineLarge)
            Text(duration, style = MaterialTheme.typography.bodyMedium)
            Text("แบตเตอรี่ลดลง", style = MaterialTheme.typography.bodySmall)
        }
    }
}

fun formatDuration(ms: Long): String {
    val h = TimeUnit.MILLISECONDS.toHours(ms)
    val m = TimeUnit.MILLISECONDS.toMinutes(ms) % 60
    val sec = TimeUnit.MILLISECONDS.toSeconds(ms) % 60
    return "${h}h ${m}m ${sec}s"
}
