package app.cadence.player.data

import android.content.Context
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter

object CrashLog {
    private const val FILE = "last-crash.txt"

    fun install(context: Context) {
        val app = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching { write(app, thread, error) }
            previous?.uncaughtException(thread, error)
        }
    }

    fun read(context: Context): String? {
        val file = File(context.applicationContext.filesDir, FILE)
        if (!file.isFile) return null
        return runCatching { file.readText() }.getOrNull()?.takeIf { it.isNotBlank() }
    }

    private fun write(context: Context, thread: Thread, error: Throwable) {
        val text = StringWriter().also { writer ->
            writer.append("thread=").append(thread.name).append('\n')
            error.printStackTrace(PrintWriter(writer))
        }.toString()
        File(context.filesDir, FILE).writeText(text.take(32_000))
    }
}
