package moe.ouom.nerivideo.player

import android.app.ActivityManager
import android.content.Context
import android.os.Build

/**
 * 通用设备分级：不再针对某个 SoC（如天玑 9300+）写死策略，
 * 而是按系统公开的「应用内存配额 + CPU 核心数 + 是否低内存设备」把设备分成几档，
 * 用来调节缓冲窗口和后台预读，既避免低端机内存紧张，也避免旗舰机被过度限制导致卡顿。
 */
data class DevicePerformanceTier(
    val label: String,
    val minBufferMs: Int,
    val maxBufferMs: Int,
    val bufferForPlaybackMs: Int,
    val bufferForPlaybackAfterRebufferMs: Int,
    val backBufferMs: Int,
    val prioritizeTimeOverSize: Boolean,
)

object DeviceProfile {

    fun memoryClassMb(context: Context): Int {
        val am = context.applicationContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        return am?.memoryClass ?: 256
    }

    fun cpuCores(): Int = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)

    fun socLabel(): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            listOf(Build.SOC_MANUFACTURER, Build.SOC_MODEL)
                .filter { it.isNotBlank() && it != Build.UNKNOWN }
                .joinToString(" ")
                .ifBlank { Build.HARDWARE ?: "Android" }
        } else {
            Build.HARDWARE ?: "Android"
        }

    fun detect(context: Context): DevicePerformanceTier {
        val am = context.applicationContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val lowRam = am?.isLowRamDevice == true
        val memMb = memoryClassMb(context)
        val cores = cpuCores()
        return when {
            !lowRam && memMb >= 512 && cores >= 8 -> DevicePerformanceTier(
                label = "高性能档",
                minBufferMs = 20_000,
                maxBufferMs = 45_000,
                bufferForPlaybackMs = 1_000,
                bufferForPlaybackAfterRebufferMs = 2_000,
                backBufferMs = 2_000,
                prioritizeTimeOverSize = true,
            )
            !lowRam && memMb >= 320 && cores >= 6 -> DevicePerformanceTier(
                label = "主流档",
                minBufferMs = 15_000,
                maxBufferMs = 35_000,
                bufferForPlaybackMs = 1_000,
                bufferForPlaybackAfterRebufferMs = 2_000,
                backBufferMs = 2_000,
                prioritizeTimeOverSize = true,
            )
            else -> DevicePerformanceTier(
                label = "轻量档",
                minBufferMs = 12_000,
                maxBufferMs = 25_000,
                bufferForPlaybackMs = 1_500,
                bufferForPlaybackAfterRebufferMs = 2_500,
                backBufferMs = 1_000,
                prioritizeTimeOverSize = false,
            )
        }
    }

    fun summary(context: Context): String {
        val tier = detect(context)
        return "${tier.label} · ${memoryClassMb(context)}MB 内存配额 · ${cpuCores()} 核 · ${socLabel()}"
    }
}
