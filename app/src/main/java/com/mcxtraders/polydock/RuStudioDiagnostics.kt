package com.mcxtraders.polydock

import android.content.Context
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

    fun read(context: Context): String = synchronized(lock) {
        runCatching {
            val file = File(context.filesDir, FILE_NAME)
            if (!file.exists()) "No RuStudio launch attempts recorded yet."
            else file.readLines().takeLast(35).joinToString("\n").ifBlank { "Diagnostic log is empty." }
        }.getOrElse { "Unable to read diagnostic log: ${it.message}" }
    }
}
