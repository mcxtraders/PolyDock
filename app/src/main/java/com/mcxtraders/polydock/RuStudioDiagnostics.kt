package com.mcxtraders.polydock

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal object RuStudioDiagnostics {
    private const val FILE_NAME = "rustudio-launch-diagnostics.log"
    private val lock = Any()

    fun record(context: Context, tag: String, message: String) {
        synchronized(lock) {
            runCatching {
                val file = File(context.filesDir, FILE_NAME)
                val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).format(Date())
                file.appendText("$timestamp [$tag] $message\n")
                if (file.length() > 262144) {
                    val tail = file.readLines().takeLast(250).joinToString("\n", postfix = "\n")
                    file.writeText(tail)
                }
            }
        }
    }


    /**
     * Collects Android's retained process-exit records on the next app start.
     * This is the key signal when a native Activity kills the whole app process.
     */
    fun recordRecentProcessExits(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            record(context, "EXIT_HISTORY_UNAVAILABLE", "Historical process exit reasons require Android 11 or newer.")
            return
        }

        runCatching {
            val manager = context.getSystemService(ActivityManager::class.java)
            val preferences = context.getSharedPreferences("polydock_diagnostics", Context.MODE_PRIVATE)
            val lastSeenTimestamp = preferences.getLong("last_exit_timestamp", 0L)
            val exits = manager.getHistoricalProcessExitReasons(context.packageName, 0, 12)
            var newestTimestamp = lastSeenTimestamp

            exits.asReversed().forEach { exit ->
                if (exit.timestamp > lastSeenTimestamp) {
                    val reason = when (exit.reason) {
                        android.app.ApplicationExitInfo.REASON_CRASH -> "CRASH"
                        android.app.ApplicationExitInfo.REASON_CRASH_NATIVE -> "CRASH_NATIVE"
                        android.app.ApplicationExitInfo.REASON_ANR -> "ANR"
                        android.app.ApplicationExitInfo.REASON_LOW_MEMORY -> "LOW_MEMORY"
                        android.app.ApplicationExitInfo.REASON_SIGNALED -> "SIGNALED"
                        android.app.ApplicationExitInfo.REASON_EXIT_SELF -> "EXIT_SELF"
                        android.app.ApplicationExitInfo.REASON_USER_REQUESTED -> "USER_REQUESTED"
                        android.app.ApplicationExitInfo.REASON_DEPENDENCY_DIED -> "DEPENDENCY_DIED"
                        android.app.ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> "EXCESSIVE_RESOURCE_USAGE"
                        android.app.ApplicationExitInfo.REASON_FREEZER -> "FREEZER"
                        else -> "OTHER(${exit.reason})"
                    }
                    record(
                        context,
                        "PROCESS_EXIT",
                        "reason=$reason; process=${exit.processName}; pid=${exit.pid}; status=${exit.status}; " +
                            "importance=${exit.importance}; pssKb=${exit.pss}; rssKb=${exit.rss}; " +
                            "timestamp=${exit.timestamp}; description=${exit.description ?: "none"}"
                    )

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        runCatching {
                            val traceStream = exit.traceInputStream
                            if (traceStream == null) {
                                record(
                                    context,
                                    "PROCESS_EXIT_TRACE_UNAVAILABLE",
                                    "process=${exit.processName}; reason=$reason; Android supplied no trace stream"
                                )
                            } else {
                                traceStream.use { input ->
                                    val output = java.io.ByteArrayOutputStream()
                                    val buffer = ByteArray(8192)
                                    var remaining = 262144
                                    while (remaining > 0) {
                                        val count = input.read(buffer, 0, minOf(buffer.size, remaining))
                                        if (count <= 0) break
                                        output.write(buffer, 0, count)
                                        remaining -= count
                                    }
                                    val trace = output.toString(Charsets.UTF_8.name()).trim()
                                    if (trace.isNotEmpty()) {
                                        record(
                                            context,
                                            "PROCESS_EXIT_TRACE",
                                            "process=${exit.processName}; reason=$reason; bytes=${output.size()}\n$trace"
                                        )
                                    } else {
                                        record(
                                            context,
                                            "PROCESS_EXIT_TRACE_EMPTY",
                                            "process=${exit.processName}; reason=$reason; Android supplied an empty trace"
                                        )
                                    }
                                }
                            }
                        }.onFailure {
                            record(
                                context,
                                "TRACE_READ_FAILED",
                                "process=${exit.processName}; reason=$reason; ${it.javaClass.name}: ${it.message ?: "unknown error"}"
                            )
                        }
                    }
                    newestTimestamp = maxOf(newestTimestamp, exit.timestamp)
                }
            }

            if (newestTimestamp > lastSeenTimestamp) {
                preferences.edit().putLong("last_exit_timestamp", newestTimestamp).apply()
            }
            if (exits.isEmpty()) {
                record(context, "PROCESS_EXIT_HISTORY", "Android returned no retained process-exit records.")
            }
        }.onFailure {
            record(context, "PROCESS_EXIT_HISTORY_FAILED", "${it.javaClass.name}: ${it.message ?: "unknown error"}")
        }
    }

    fun read(context: Context): String = synchronized(lock) {
        runCatching {
            val file = File(context.filesDir, FILE_NAME)
            val startupFile = File(context.filesDir, "rustudio-native-startup.log")
            val fatalFile = File(context.filesDir, "polydock-fatal-crash.log")
            val mainLines = if (file.exists()) file.readLines().takeLast(35) else emptyList()
            val startupLines = if (startupFile.exists()) {
                listOf("[RuStudio NativeActivity startup checkpoints]") + startupFile.readLines().takeLast(80)
            } else emptyList()
            val fatalLines = if (fatalFile.exists()) {
                listOf("[PolyDock fatal Java exception trace]") + fatalFile.readLines().takeLast(120)
            } else emptyList()
            (mainLines + startupLines + fatalLines).joinToString("\n")
                .ifBlank { "No PolyDock or RuStudio launch diagnostics recorded yet." }
        }.getOrElse { "Unable to read diagnostic log: ${it.message}" }
    }
}
