package io.github.karlagathon.signumpdf.pdf

import java.util.Calendar
import java.util.TimeZone

/** 1.5.3: dates of notes as PDF writes them, "D:20261222081200+01'00'" (without a zone = local time) */
object PdfDate153 {
    private val SHAPE = Regex("""^(?:D:)?(\d{4})(\d{2})?(\d{2})?(\d{2})?(\d{2})?(\d{2})?(?:(Z)|([+-])(\d{2})'?(\d{2})?'?)?""")

    fun parse(text: String?, local: TimeZone = TimeZone.getDefault()): Long? {
        val m = SHAPE.find(text?.trim() ?: return null)?.groupValues ?: return null
        val year = m[1].toInt(); if (year !in 1980..2200) return null
        fun n(i: Int, def: Int) = m[i].toIntOrNull() ?: def
        val zone = when {
            m[7] == "Z" -> TimeZone.getTimeZone("GMT")
            m[8].isNotEmpty() -> TimeZone.getTimeZone("GMT${m[8]}${m[9]}:${m[10].ifEmpty { "00" }}")
            else -> local
        }
        return runCatching { Calendar.getInstance(zone).apply { isLenient = false; clear()
            set(year, n(2, 1) - 1, n(3, 1), n(4, 0), n(5, 0), n(6, 0)) }.timeInMillis }.getOrNull()
    }

    fun now(at: Calendar = Calendar.getInstance()): String {
        val off = (at.get(Calendar.ZONE_OFFSET) + at.get(Calendar.DST_OFFSET)) / 60000
        val a = kotlin.math.abs(off)
        return String.format(java.util.Locale.ROOT, "D:%04d%02d%02d%02d%02d%02d%s%02d'%02d'", at.get(Calendar.YEAR), at.get(Calendar.MONTH) + 1, at.get(Calendar.DAY_OF_MONTH),
            at.get(Calendar.HOUR_OF_DAY), at.get(Calendar.MINUTE), at.get(Calendar.SECOND), if (off < 0) "-" else "+", a / 60, a % 60)
    }
}
