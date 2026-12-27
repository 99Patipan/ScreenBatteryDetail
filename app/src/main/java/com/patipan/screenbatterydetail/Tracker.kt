package com.patipan.screenbatterydetail

import android.content.Context
import android.content.Intent
import android.os.BatteryManager
import android.os.PowerManager
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

data class BatterySnapshot(
    val onMs: Long = 0, val offMs: Long = 0,
    val onDrain: Int = 0, val offDrain: Int = 0, val gapDrain: Int = 0,
    val level: Int = -1, val screenOn: Boolean = true, val plugged: Boolean = false,
    val armed: Boolean = false, val fromFull: Boolean = false,
    val cycles: Int = 0, val startedAt: Long = 0
)

/** Main thread only. One instance per process. */
class Tracker private constructor(private val context: Context) {
    private val prefs = context.getSharedPreferences("screen_battery", Context.MODE_PRIVATE)
    var snapshot by mutableStateOf(load())
        private set
    private var lastTick = 0L
    private var active = false
    private var afterGap = false

    fun resume() {
        lastTick = SystemClock.elapsedRealtime()
        active = true
        afterGap = true
        val power = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        snapshot = snapshot.copy(screenOn = power.isInteractive)
    }

    fun pause() {
        tick()
        active = false
    }

    /** Adds the time since the last event to the state that was in effect. */
    fun tick() {
        if (!active) return
        val now = SystemClock.elapsedRealtime()
        val delta = now - lastTick
        lastTick = now
        val s = snapshot
        if (s.plugged) return
        save(if (s.screenOn) s.copy(onMs = s.onMs + delta) else s.copy(offMs = s.offMs + delta))
    }

    fun onScreen(on: Boolean) {
        tick()
        save(snapshot.copy(screenOn = on))
    }

    fun onBattery(intent: Intent) {
        tick()
        val raw = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        if (raw < 0 || scale <= 0) return
        val level = raw * 100 / scale
        val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val s = snapshot
        val drop = if (s.level >= 0) (s.level - level).coerceAtLeast(0) else 0

        var next = when {
            afterGap -> s.copy(gapDrain = s.gapDrain + drop)
            s.plugged -> s
            s.screenOn -> s.copy(onDrain = s.onDrain + drop)
            else -> s.copy(offDrain = s.offDrain + drop)
        }
        afterGap = false

        val full = level == 100 &&
            (status == BatteryManager.BATTERY_STATUS_FULL || (s.plugged && !plugged))
        if (full && (s.armed || s.startedAt == 0L)) {
            next = BatterySnapshot(
                screenOn = s.screenOn, fromFull = true,
                cycles = s.cycles + if (s.startedAt != 0L) 1 else 0,
                startedAt = System.currentTimeMillis()
            )
        } else {
            // Re-arm only after real discharge, so 99/100 on the charger is not a new cycle.
            if (!plugged && level < 100) next = next.copy(armed = true)
            if (next.startedAt == 0L) next = next.copy(startedAt = System.currentTimeMillis())
        }
        save(next.copy(level = level, plugged = plugged))
    }

    private fun load() = with(prefs) {
        BatterySnapshot(
            getLong("onMs", 0), getLong("offMs", 0),
            getInt("onDrain", 0), getInt("offDrain", 0), getInt("gapDrain", 0),
            getInt("level", -1), getBoolean("screenOn", true), getBoolean("plugged", false),
            getBoolean("armed", false), getBoolean("fromFull", false),
            getInt("cycles", 0), getLong("startedAt", 0)
        )
    }

    private fun save(s: BatterySnapshot) {
        snapshot = s
        prefs.edit()
            .putLong("onMs", s.onMs).putLong("offMs", s.offMs)
            .putInt("onDrain", s.onDrain).putInt("offDrain", s.offDrain).putInt("gapDrain", s.gapDrain)
            .putInt("level", s.level).putBoolean("screenOn", s.screenOn).putBoolean("plugged", s.plugged)
            .putBoolean("armed", s.armed).putBoolean("fromFull", s.fromFull)
            .putInt("cycles", s.cycles).putLong("startedAt", s.startedAt)
            .apply()
    }

    companion object {
        private var instance: Tracker? = null
        fun get(context: Context) = instance ?: Tracker(context.applicationContext).also { instance = it }
    }
}
