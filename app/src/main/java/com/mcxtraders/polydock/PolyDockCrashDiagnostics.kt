package com.mcxtraders.polydock

import android.content.Context
import android.os.Process
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Captures Java/Kotlin fatal exceptions in the PolyDock launcher process.
 * The previous handler is always invoked so Android keeps its normal crash behavior.
 * Native signal crashes still require Android tombstone/logcat evidence.
 */
internal object PolyDockCrashDiagnostics {
    @Volatile private var installed = false

    @Synchronized
    fun install(context: Context) {
        if (installed) return
        val appContext = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching {
                val trace = StringWriter().also { writer ->
                    error.printStackTrace(PrintWriter(writer))
                }.toString()
                val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)
                    .format(Date())
                val process = android.app.Application.getProcessName()
                val file = File(appContext.filesDir, "polydock-fatal-crash.log")
                synchronized(PolyDockCrashDiagnostics::class.java) {
                    file.appendText(
                        "$timestamp [FATAL_JAVA_EXCEPTION] process=$process; pid=${Process.myPid()}; thread=${thread.name}\\n$trace\\n"
                    )
                    // Keep the diagnostic bounded without truncating the newest crash.
                    if (file.length() > 524288L) {
                        val tail = file.readLines().takeLast(1200).joinToString("\\n", postfix = "\\n")
                        file.writeText(tail)
                    }
                }
                android.util.Log.e("PolyDockCrash", "Uncaught exception in ${thread.name}", error)
            }
            previous?.uncaughtException(thread, error)
                ?: Process.killProcess(Process.myPid()).also { kotlin.system.exitProcess(10) }
        }
        installed = true
    }
}
