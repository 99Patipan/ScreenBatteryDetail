package com.patipan.screenbatterydetail

import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import rikka.shizuku.Shizuku
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Teal = Color(0xFF00838F)
private val Sun = Color(0xFFF5A623)
private val SunInk = Color(0xFF2B1B00)
private val Night = Color(0xFF263238)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 1)
        }
        startForegroundService(Intent(this, TrackingService::class.java))
        val tracker = Tracker.get(this)
        setContent { ScreenBatteryApp(tracker) }
    }
}

@Composable
private fun ScreenBatteryApp(tracker: Tracker) {
    val colors = if (isSystemInDarkTheme()) {
        darkColorScheme(
            primary = Color(0xFF4DD0E1), background = Color(0xFF0E1A1D),
            surface = Color(0xFF172629), onSurface = Color(0xFFE4F1F2)
        )
    } else {
        lightColorScheme(
            primary = Teal, background = Color(0xFFEDF6F7),
            surface = Color.White, onSurface = Color(0xFF12272B)
        )
    }
    LaunchedEffect(Unit) {
        while (true) {
            tracker.tick()
            delay(1000)
        }
    }
    MaterialTheme(colorScheme = colors) {
        Scaffold(containerColor = MaterialTheme.colorScheme.background) { inset ->
            val s = tracker.snapshot
            Column(
                Modifier.padding(inset).verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column {
                    Text("แบตเตอรี่", fontSize = 28.sp, fontWeight = FontWeight.Bold)
                    val since = if (s.startedAt == 0L) "รอข้อมูลแรก" else {
                        val time = SimpleDateFormat("d MMM HH:mm", Locale("th", "TH")).format(Date(s.startedAt))
                        (if (s.fromFull) "ตั้งแต่เต็มเมื่อ " else "ติดตามตั้งแต่ ") + time
                    }
                    Text(since)
                }
                LevelBattery(s.level, s.plugged)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    UsagePanel("จอเปิด", s.onMs, s.onDrain, s.level, Sun, SunInk, Modifier.weight(1f))
                    UsagePanel("จอปิด", s.offMs, s.offDrain, s.level, Night, Color.White, Modifier.weight(1f))
                }
                Surface(shape = RoundedCornerShape(16.dp)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        InfoRow("ลดช่วงที่ไม่ได้ติดตาม", "${s.gapDrain}%")
                        InfoRow("รอบชาร์จเต็มที่บันทึก", "${s.cycles}")
                    }
                }
                Actions()
            }
        }
    }
}

@Composable
private fun LevelBattery(level: Int, plugged: Boolean) {
    val ink = MaterialTheme.colorScheme.onSurface
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.weight(1f).height(112.dp)
                .border(4.dp, ink, RoundedCornerShape(24.dp)).padding(10.dp)
        ) {
            Box(
                Modifier.fillMaxHeight().fillMaxWidth(level.coerceIn(0, 100) / 100f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (level in 0..20) Color(0xFFE5533D) else Teal)
            )
            Surface(
                Modifier.align(Alignment.Center), shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(if (level < 0) "–" else "$level%", fontSize = 34.sp, fontWeight = FontWeight.Bold)
                    if (plugged) Text("กำลังชาร์จ หยุดนับ", fontSize = 12.sp)
                }
            }
        }
        Box(Modifier.size(width = 10.dp, height = 40.dp).background(ink, RoundedCornerShape(topEnd = 6.dp, bottomEnd = 6.dp)))
    }
}

@Composable
private fun UsagePanel(title: String, ms: Long, drain: Int, level: Int, color: Color, ink: Color, modifier: Modifier) {
    Surface(modifier, shape = RoundedCornerShape(20.dp), color = color, contentColor = ink) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, fontSize = 16.sp)
            Text(duration(ms), fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Text("ใช้ไป $drain%")
            // Too little time gives a meaningless rate.
            val rate = if (ms >= 600_000) String.format(Locale.US, "%.1f%% ต่อชม.", drain * 3_600_000.0 / ms) else "รอครบ 10 นาที"
            Text(rate, fontSize = 13.sp)
            // Remaining time at this average rate, from the current level.
            val left = if (ms >= 600_000 && drain > 0 && level >= 0) {
                String.format(Locale.US, "อยู่ได้อีกราว %.1f ชม.", level * (ms / 3_600_000.0) / drain)
            } else "ยังประมาณไม่ได้"
            Text(left, fontSize = 13.sp)
        }
    }
}

private fun duration(ms: Long): String {
    val total = ms / 1000
    return if (total >= 3600) "${total / 3600} ชม. ${total % 3600 / 60} น." else "${total / 60} น. ${total % 60} วิ"
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, Modifier.weight(1f))
        Text(value, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun Actions() {
    val context = LocalContext.current
    var message by remember { mutableStateOf("") }
    Column(Modifier.fillMaxWidth()) {
        Button(
            onClick = {
                try {
                    context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                } catch (_: Exception) {
                    message = "เปิดไม่ได้ ให้ตั้งค่าจากหน้าข้อมูลแอปแทน"
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("ตั้งค่าไม่จำกัดแบตของแอป") }
        TextButton(
            onClick = {
                message = try {
                    when {
                        !Shizuku.pingBinder() -> "ไม่พบ Shizuku กรุณาเปิดบริการก่อน"
                        Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED -> "ได้รับสิทธิ์แล้ว"
                        Shizuku.shouldShowRequestPermissionRationale() -> "ให้อนุญาตในแอป Shizuku"
                        else -> {
                            Shizuku.requestPermission(1001)
                            ""
                        }
                    }
                } catch (_: Exception) {
                    "ขอสิทธิ์ไม่สำเร็จ"
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("ขอสิทธิ์ Shizuku (ยังไม่จำเป็น)") }
        if (message.isNotEmpty()) Text(message)
    }
}
