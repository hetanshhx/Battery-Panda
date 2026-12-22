package com.phoneconnect.batterymonitor.diag

import android.content.Context
import android.content.Intent
import android.os.Process
import androidx.core.content.FileProvider
import com.phoneconnect.batterymonitor.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class DevDiagStats(
    val bufferedCount: Int,
    val totalEventsLogged: Int,
    val savedFileBytes: Long,
    val processCpuMs: Long,
    val heapUsedMb: Float,
    val avgTickMs: Float,
    val avgFlushMs: Float,
    val lastFlushTimeLabel: String
)

object DevDiagnostics {
    private const val FILE_NAME = "dev_diagnostics.jsonl"
    private const val PREV_FILE_NAME = "dev_diagnostics.prev.jsonl"
    private const val MAX_BUFFER = 400
    private const val MAX_FILE_BYTES = 250_000L
    private const val FLUSH_INTERVAL_MS = 10 * 60_000L

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Any()
    private val pendingBuffer = ArrayList<String>(64)
    private val recentRing = ArrayDeque<String>(MAX_BUFFER)
    private var lastFlushMs = 0L
    private var lastCpuMs = 0L
    private var totalEvents = 0
    private var tickCount = 0
    private var tickDurSumMs = 0L
    private var flushCount = 0
    private var flushDurSumMs = 0L

    fun logEvent(
        context: Context,
        type: String,
        durationMs: Long = -1L,
        details: Map<String, Any?> = emptyMap()
    ) {
        if (!BuildConfig.DEV_DIAGNOSTICS) return
        val now = System.currentTimeMillis()
        val cpuNow = Process.getElapsedCpuTime()
        val rt = Runtime.getRuntime()
        val heapMb = ((rt.totalMemory() - rt.freeMemory()) / (1024f * 1024f))

        val json = JSONObject().apply {
            put("ts", SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS", Locale.US).format(Date(now)))
            put("type", type)
            if (durationMs >= 0L) put("durMs", durationMs)
            put("cpuMs", cpuNow)
            val cpuDelta = if (lastCpuMs > 0L) (cpuNow - lastCpuMs).coerceAtLeast(0L) else 0L
            put("cpuDeltaMs", cpuDelta)
            put("heapMb", String.format(Locale.US, "%.1f", heapMb).toDouble())
            if (details.isNotEmpty()) {
                val d = JSONObject()
                details.forEach { (k, v) -> if (v != null) d.put(k, v) }
                put("data", d)
            }
        }.toString()

        val shouldAsyncFlush: Boolean
        synchronized(lock) {
            lastCpuMs = cpuNow
            totalEvents++
            if (type == "SERVICE_TICK" && durationMs >= 0L) {
                tickCount++
                tickDurSumMs += durationMs
            } else if (type == "DISK_FLUSH" && durationMs >= 0L) {
                flushCount++
                flushDurSumMs += durationMs
            }
            if (recentRing.size >= MAX_BUFFER) recentRing.removeFirst()
            recentRing.addLast(json)
            pendingBuffer.add(json)
            shouldAsyncFlush = lastFlushMs == 0L || now - lastFlushMs >= FLUSH_INTERVAL_MS
        }
        if (shouldAsyncFlush) {
            val appCtx = context.applicationContext
            ioScope.launch { flushNow(appCtx) }
        }
    }

    fun flushNow(context: Context) {
        if (!BuildConfig.DEV_DIAGNOSTICS) return
        val linesToWrite: List<String>
        synchronized(lock) {
            if (pendingBuffer.isEmpty()) {
                lastFlushMs = System.currentTimeMillis()
                return
            }
            linesToWrite = pendingBuffer.toList()
            pendingBuffer.clear()
            lastFlushMs = System.currentTimeMillis()
        }
        runCatching {
            val file = File(context.filesDir, FILE_NAME)
            if (file.exists() && file.length() > MAX_FILE_BYTES) {
                val prev = File(context.filesDir, PREV_FILE_NAME)
                if (prev.exists()) prev.delete()
                file.renameTo(prev)
            }
            file.appendText(linesToWrite.joinToString("\n", postfix = "\n"))
        }
    }

    fun getStats(context: Context): DevDiagStats {
        if (!BuildConfig.DEV_DIAGNOSTICS) {
            return DevDiagStats(0, 0, 0L, 0L, 0f, 0f, 0f, "Disabled")
        }
        val file = File(context.filesDir, FILE_NAME)
        val prev = File(context.filesDir, PREV_FILE_NAME)
        val totalBytes = (if (file.exists()) file.length() else 0L) +
            (if (prev.exists()) prev.length() else 0L)
        val rt = Runtime.getRuntime()
        val heapMb = ((rt.totalMemory() - rt.freeMemory()) / (1024f * 1024f))
        val (bufCount, flushTs, events, avgT, avgF) = synchronized(lock) {
            val aT = if (tickCount > 0) tickDurSumMs.toFloat() / tickCount else 0f
            val aF = if (flushCount > 0) flushDurSumMs.toFloat() / flushCount else 0f
            StatTuple(pendingBuffer.size, lastFlushMs, totalEvents, aT, aF)
        }
        val flushLabel = if (flushTs == 0L) {
            "Pending"
        } else {
            SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(flushTs))
        }
        return DevDiagStats(
            bufferedCount = bufCount,
            totalEventsLogged = events,
            savedFileBytes = totalBytes,
            processCpuMs = Process.getElapsedCpuTime(),
            heapUsedMb = heapMb,
            avgTickMs = avgT,
            avgFlushMs = avgF,
            lastFlushTimeLabel = flushLabel
        )
    }

    private data class StatTuple(
        val buf: Int,
        val flushTs: Long,
        val events: Int,
        val avgT: Float,
        val avgF: Float
    )

    fun readRecentLines(context: Context, limit: Int = 50): List<String> {
        if (!BuildConfig.DEV_DIAGNOSTICS) return emptyList()
        val file = File(context.filesDir, FILE_NAME)
        val diskLines = runCatching {
            if (file.exists()) file.readLines().takeLast(limit) else emptyList()
        }.getOrDefault(emptyList())
        val memLines = synchronized(lock) { recentRing.toList() }
        return (diskLines + memLines).distinct().takeLast(limit).reversed()
    }

    fun createShareIntent(context: Context): Intent? {
        if (!BuildConfig.DEV_DIAGNOSTICS) return null
        flushNow(context)
        val file = File(context.filesDir, FILE_NAME)
        if (!file.exists()) {
            file.writeText("")
        }
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        return Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Battery Panda Dev Diagnostics")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun clear(context: Context) {
        if (!BuildConfig.DEV_DIAGNOSTICS) return
        synchronized(lock) {
            pendingBuffer.clear()
            recentRing.clear()
            lastFlushMs = 0L
            totalEvents = 0
            tickCount = 0
            tickDurSumMs = 0L
            flushCount = 0
            flushDurSumMs = 0L
        }
        runCatching {
            File(context.filesDir, FILE_NAME).delete()
            File(context.filesDir, PREV_FILE_NAME).delete()
        }
    }
}
