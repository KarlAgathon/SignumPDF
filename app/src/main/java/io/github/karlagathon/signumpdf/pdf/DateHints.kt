package io.github.karlagathon.signumpdf.pdf

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class DateHint(val pattern: String? = null, val time: Boolean = false) {
    fun suggestions(now: Date, language: String): List<String> {
        val continental = language == "de" || language == "bs"
        val date = if (continental) "dd.MM.yyyy" else "MM/dd/yyyy"
        val clock = if (continental) "HH:mm" else "hh:mm a"
        val locale = Locale.forLanguageTag(language)
        fun format(pattern: String, fallback: String) = runCatching { SimpleDateFormat(pattern, locale) }
            .getOrElse { SimpleDateFormat(fallback, locale) }.format(now)
        return listOf(
            format(if (time) date else pattern ?: date, date),
            format(if (time) pattern ?: clock else clock, clock),
            format("$date $clock", "$date $clock"),
        )
    }

    companion object {
        private val action = Regex("""AF(Date|Time)_FormatEx\s*\(\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
        private val dateName = Regex("""(?i)(geburtsdatum|datum|date)""")
        private val timeName = Regex("""(?i)(uhrzeit|zeit|time|vrijeme)""")
        private val label = Regex("""(?i)(?:ort[,/ ]+)?(datum|date|uhrzeit|time|vrijeme)\s*:?$""")

        fun field(name: String, formatAction: String?): DateHint? {
            val match = formatAction?.let(action::find)
            if (match != null) {
                val pattern = match.groupValues[2].replace("tt", "a")
                val time = match.groupValues[1].equals("Time", ignoreCase = true)
                return DateHint(if (time) pattern else pattern.replace('m', 'M'), time)
            }
            return when {
                dateName.containsMatchIn(name) -> DateHint()
                timeName.containsMatchIn(name) -> DateHint(time = true)
                else -> null
            }
        }

        fun near(chars: List<CharBox>, x: Float, y: Float): DateHint? {
            if (chars.any { it.box.contains(x, y, 2f) }) return null
            return chars.groupBy { it.run }.values.asSequence().mapNotNull { line ->
                val text = line.joinToString("") { (if (it.spaceBefore) " " else "") + it.text }.trim()
                val match = label.find(text) ?: return@mapNotNull null
                val top = line.minOf { it.box.top }
                val bottom = line.maxOf { it.box.bottom }
                val left = line.minOf { it.box.left }
                val right = line.maxOf { it.box.right }
                val verticalDistance = maxOf(top - y, y - bottom, 0f)
                val horizontalDistance = maxOf(left - x, x - right, 0f)
                if (verticalDistance > (bottom - top).coerceIn(12f, 27f) || horizontalDistance > 72f) return@mapNotNull null
                (horizontalDistance + verticalDistance) to field(match.groupValues[1], null)
            }.minByOrNull { it.first }?.second
        }
    }
}
