package moe.ouom.nerivideo.diagnostics

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 手动开启的诊断日志（默认关闭）。
 * 开启后把播放器关键事件、轨道信息、错误堆栈写入应用私有目录，用户可在设置中一键分享文本文件。
 */
object DiagnosticLog {
    private const val PREFS = "neri_diag_log"
    private const val KEY_ENABLED = "enabled"
    private const val DIR_NAME = "diagnostics"
    private const val FILE_NAME = "nerivideo-diag.log"
    private const val MAX_BYTES = 2 * 1024 * 1024L
    private val lock = Any()
    private val timeFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)

    fun isEnabled(context: Context): Boolean =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_ENABLED, false)

    fun setEnabled(context: Context, enabled: Boolean) {
        val app = context.applicationContext
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_ENABLED, enabled).apply()
        if (enabled) {
            synchronized(lock) {
                rotateIfNeeded(app)
                writeLineLocked(app, "=".repeat(72))
                writeLineLocked(app, "[SESSION] 诊断日志已开启 · ${deviceSummary(app)}")
                writeLineLocked(app, "=".repeat(72))
            }
        } else {
            log(app, "SESSION", "诊断日志已关闭")
        }
    }

    fun log(context: Context, tag: String, message: String) {
        val app = context.applicationContext
        if (!isEnabled(app)) return
        synchronized(lock) {
            rotateIfNeeded(app)
            writeLineLocked(app, "[$tag] ${message.replace("\n", "\n    ")}")
        }
    }

    fun logError(context: Context, tag: String, message: String, throwable: Throwable? = null) {
        val app = context.applicationContext
        if (!isEnabled(app)) return
        val stack = throwable?.let { android.util.Log.getStackTraceString(it) }.orEmpty()
        synchronized(lock) {
            rotateIfNeeded(app)
            writeLineLocked(app, "[$tag] ERROR: $message")
            if (stack.isNotBlank()) {
                stack.trimEnd().lineSequence().forEach { writeLineLocked(app, "    $it") }
            }
        }
    }

    fun logFile(context: Context): File = File(diagnosticsDir(context), FILE_NAME)

    fun readAll(context: Context): String = runCatching { logFile(context).readText() }.getOrDefault("")

    fun clear(context: Context) {
        synchronized(lock) {
            runCatching { logFile(context).delete() }
            runCatching { File(diagnosticsDir(context), "$FILE_NAME.old").delete() }
        }
        log(context, "SESSION", "诊断日志已清空")
    }

    /** 把日志复制到可分享的缓存目录并通过系统分享面板发送 */
    fun share(context: Context) {
        val app = context.applicationContext
        val outDir = File(app.cacheDir, DIR_NAME).apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        val outFile = File(outDir, "NeriVideo-诊断日志-$stamp.txt")
        val logFile = logFile(app)
        if (logFile.exists() && logFile.length() > 0L) {
            logFile.copyTo(outFile, overwrite = true)
        } else {
            outFile.writeText("当前没有诊断日志。请先在设置中开启「诊断日志」，复现问题后再分享。\n设备：${deviceSummary(app)}\n")
        }
        val uri: Uri = FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", outFile)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "NeriVideo 诊断日志")
            putExtra(Intent.EXTRA_TEXT, "音理视频诊断日志（${stamp}）\n设备：${deviceSummary(app)}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(send, "分享诊断日志")
        if (context !is android.app.Activity) {
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun deviceSummary(context: Context): String {
        val app = context.applicationContext
        val pkg = app.packageManager
        val version = runCatching {
            val info = pkg.getPackageInfo(app.packageName, 0)
            "v${info.versionName} (${info.longVersionCode})"
        }.getOrDefault("v?")
        return "App=$version · ${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) · ABI=${Build.SUPPORTED_ABIS.joinToString("/")}"
    }

    private fun diagnosticsDir(context: Context): File =
        File(context.applicationContext.filesDir, DIR_NAME).apply { mkdirs() }

    private fun rotateIfNeeded(context: Context) {
        val file = File(diagnosticsDir(context), FILE_NAME)
        if (file.exists() && file.length() > MAX_BYTES) {
            val old = File(file.parentFile, "$FILE_NAME.old")
            runCatching { old.delete() }
            runCatching { file.renameTo(old) }
        }
    }

    private fun writeLineLocked(context: Context, line: String) {
        runCatching {
            val file = File(diagnosticsDir(context), FILE_NAME)
            val timestamp = synchronized(timeFormat) { timeFormat.format(Date()) }
            file.appendText("$timestamp $line\n", Charsets.UTF_8)
        }
    }
}