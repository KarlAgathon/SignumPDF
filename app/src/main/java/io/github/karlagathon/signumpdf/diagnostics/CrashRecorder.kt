package io.github.karlagathon.signumpdf.diagnostics

import android.content.Context
import java.io.File

/**
 * 1.2.10 — when SIGNUM crashes, the type of the error and where it happened in the code are kept on the phone
 * (exception types and code positions only — never messages, file names or document content), so the next
 * diagnostics report says exactly where. Android's own exit history has no detail for Java crashes.
 */
object CrashRecorder {
    private lateinit var file: File
    @Volatile var screen: String = "?"

    fun init(ctx: Context) {
        file = File(ctx.filesDir, "diagnostics/last-crash.txt").apply { parentFile?.mkdirs() }
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching { file.writeText(describe(thread.name, error)) }
            previous?.uncaughtException(thread, error)
        }
    }

    /** exception chain (types only) and the first frames of each — class.method:line */
    internal fun describe(thread: String, error: Throwable): String = buildString {
        appendLine("time=${java.time.Instant.now()}")
        appendLine("thread=${thread.replace(Regex("[^A-Za-z0-9 _#-]"), "").take(40)}")
        appendLine("screen=$screen")
        var e: Throwable? = error; var depth = 0
        while (e != null && depth < 4) {
            appendLine("${if (depth == 0) "exception" else "caused_by"}=${e.javaClass.name}")
            e.stackTrace.take(if (depth == 0) 25 else 12).forEach { f -> appendLine("  at ${f.className}.${f.methodName}:${f.lineNumber}") }
            e = e.cause.takeIf { it !== e }; depth++
        }
    }

    fun last(): String? = runCatching { file.takeIf { it.exists() }?.readText() }.getOrNull()
}
