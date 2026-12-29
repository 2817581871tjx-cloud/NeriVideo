package moe.ouom.nerivideo.player

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import kotlin.math.abs

/**
 * 实时功耗采样（纯 Android 公开 API，无需 root / 额外权限）。
 *
 * 方案参考 AOSP「Measure device power」与开源电量应用 PlusPlus Battery / Battery Monitor 的通用做法：
 *  - BatteryManager.BATTERY_PROPERTY_CURRENT_NOW 读取电池瞬时电流（µA，放电为负、充电为正）；
 *  - 粘性广播 ACTION_BATTERY_CHANGED 读取电池电压（mV）与温度；
 *  - 功耗 P(W) = |I(µA)| × U(mV) / 1e9；
 *  - 部分机型电量计不支持 CURRENT_NOW，回退 BATTERY_PROPERTY_CURRENT_AVERAGE；仍读不到则返回不支持。
 *
 * 是否采样由播放设置里的「实时功耗监测」开关控制，默认关闭；关闭时不会创建任何定时器/广播接收器，
 * 仅开关打开且播放页在前台时每秒采样一次，尽量降低监测本身的功耗。
 */
data class PowerSample(
    val powerWatts: Float?,
    val currentMilliAmps: Float?,
    val voltageVolts: Float?,
    val temperatureC: Float?,
    val levelPercent: Int?,
    val charging: Boolean,
    val source: String,
)

object PowerMonitor {

    fun sample(context: Context): PowerSample {
        val app = context.applicationContext
        val battery = app.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val statusIntent: Intent? = runCatching {
            app.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()
        val voltageMv = statusIntent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1)?.takeIf { it > 0 }
        val tempTenths = statusIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
            ?.takeIf { it != Int.MIN_VALUE && it > -500 && it < 1500 }
        val level = statusIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)?.takeIf { it in 0..100 }
        val status = statusIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL ||
            (statusIntent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0) != 0

        var rawUa = runCatching {
            battery?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
        }.getOrNull() ?: Int.MIN_VALUE
        var source = "CURRENT_NOW"
        if (rawUa == Int.MIN_VALUE || rawUa == Integer.MIN_VALUE) {
            rawUa = runCatching {
                battery?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_AVERAGE)
            }.getOrNull() ?: Int.MIN_VALUE
            source = "CURRENT_AVERAGE"
        }
        if (rawUa == Int.MIN_VALUE || rawUa == Integer.MIN_VALUE) {
            return PowerSample(
                powerWatts = null,
                currentMilliAmps = null,
                voltageVolts = voltageMv?.let { it / 1000f },
                temperatureC = tempTenths?.let { it / 10f },
                levelPercent = level,
                charging = charging,
                source = "设备不支持电池电流读取",
            )
        }
        val currentMa = rawUa / 1000f
        val voltageV = voltageMv?.let { it / 1000f }
        val powerW = if (voltageV != null && voltageV > 0f) {
            abs(rawUa.toDouble()) * voltageMv!! / 1_000_000_000.0
        } else {
            null
        }?.toFloat()
        return PowerSample(
            powerWatts = powerW,
            currentMilliAmps = currentMa,
            voltageVolts = voltageV,
            temperatureC = tempTenths?.let { it / 10f },
            levelPercent = level,
            charging = charging,
            source = source,
        )
    }

    fun formatWatts(w: Float?): String = when {
        w == null || !w.isFinite() -> "—"
        w >= 10f -> String.format(java.util.Locale.US, "%.1f W", w)
        else -> String.format(java.util.Locale.US, "%.2f W", w)
    }

    fun formatCurrent(ma: Float?): String =
        if (ma == null || !ma.isFinite()) "—" else String.format(java.util.Locale.US, "%.0f mA", ma)

    fun formatVoltage(v: Float?): String =
        if (v == null || !v.isFinite()) "—" else String.format(java.util.Locale.US, "%.2f V", v)

    fun formatTemp(c: Float?): String =
        if (c == null || !c.isFinite()) "—" else String.format(java.util.Locale.US, "%.1f ℃", c)
}
